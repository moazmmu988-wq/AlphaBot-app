#include <jni.h>
#include <android/log.h>
#include <algorithm>
#include <atomic>
#include <string>
#include <vector>
#include "llama.h"

#define TAG "AlphaBotNative"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

static const int N_CTX = 4096;
static const int N_BATCH = 512;

static llama_model *g_model = nullptr;
static int g_threads = 4;
static std::atomic<bool> g_stop{false};

// بيرجّع طول أطول جزء من الأول كل حروفه كاملة (UTF-8)
// عشان الحرف العربي ممكن ييجي مقسوم على توكنين
static size_t valid_utf8_prefix(const std::string &s) {
    size_t i = 0;
    const size_t n = s.size();
    while (i < n) {
        unsigned char c = static_cast<unsigned char>(s[i]);
        size_t len;
        if (c < 0x80) len = 1;
        else if ((c >> 5) == 0x6) len = 2;
        else if ((c >> 4) == 0xE) len = 3;
        else if ((c >> 3) == 0x1E) len = 4;
        else { i += 1; continue; }
        if (i + len > n) break;
        i += len;
    }
    return i;
}

static jbyteArray to_bytes(JNIEnv *env, const std::string &s) {
    jbyteArray arr = env->NewByteArray(static_cast<jsize>(s.size()));
    env->SetByteArrayRegion(arr, 0, static_cast<jsize>(s.size()),
                            reinterpret_cast<const jbyte *>(s.data()));
    return arr;
}

// بينضّف الذاكرة أوتوماتيك لما الدالة تخلص
struct Session {
    llama_context *ctx = nullptr;
    llama_sampler *smpl = nullptr;
    ~Session() {
        if (smpl) llama_sampler_free(smpl);
        if (ctx) llama_free(ctx);
    }
};

extern "C" JNIEXPORT jstring JNICALL
Java_com_alphabot_app_ai_1engine_LlamaBridge_systemInfo(JNIEnv *env, jobject) {
    return env->NewStringUTF(llama_print_system_info());
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_alphabot_app_ai_1engine_LlamaBridge_loadModel(JNIEnv *env, jobject, jstring path, jint threads) {
    if (g_model != nullptr) return JNI_TRUE;
    const char *cpath = env->GetStringUTFChars(path, nullptr);
    llama_backend_init();
    llama_model_params mparams = llama_model_default_params();
    mparams.n_gpu_layers = 0;
    g_model = llama_model_load_from_file(cpath, mparams);
    env->ReleaseStringUTFChars(path, cpath);
    g_threads = threads;
    if (g_model == nullptr) {
        LOGE("فشل تحميل الموديل");
        return JNI_FALSE;
    }
    return JNI_TRUE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_alphabot_app_ai_1engine_LlamaBridge_unloadModel(JNIEnv *, jobject) {
    if (g_model != nullptr) {
        llama_model_free(g_model);
        g_model = nullptr;
        llama_backend_free();
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_alphabot_app_ai_1engine_LlamaBridge_stop(JNIEnv *, jobject) {
    g_stop = true;
}

// بترجّع عدد التوكنز اللي اتولّدت، أو رقم سالب لو فيه مشكلة:
// -1 الموديل مش محمّل، -2 فشل تقطيع النص، -3 النص طويل أوي،
// -4 فشل إنشاء السياق، -5 فشل المعالجة
extern "C" JNIEXPORT jint JNICALL
Java_com_alphabot_app_ai_1engine_LlamaBridge_generate(JNIEnv *env, jobject, jbyteArray prompt,
                                                       jint maxTokens, jobject listener) {
    if (g_model == nullptr) return -1;
    g_stop = false;

    // النص بييجي بايتات UTF-8 من كوتلن
    jsize plen = env->GetArrayLength(prompt);
    std::string text(static_cast<size_t>(plen), '\0');
    env->GetByteArrayRegion(prompt, 0, plen, reinterpret_cast<jbyte *>(&text[0]));

    const llama_vocab *vocab = llama_model_get_vocab(g_model);

    // تقطيع النص لتوكنز
    int n_prompt = -llama_tokenize(vocab, text.c_str(), static_cast<int32_t>(text.size()),
                                   nullptr, 0, true, true);
    if (n_prompt <= 0) return -2;
    if (n_prompt >= N_CTX - 16) return -3;
    std::vector<llama_token> tokens(static_cast<size_t>(n_prompt));
    if (llama_tokenize(vocab, text.c_str(), static_cast<int32_t>(text.size()),
                       tokens.data(), static_cast<int32_t>(tokens.size()), true, true) < 0) {
        return -2;
    }

    Session session;
    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx = N_CTX;
    cparams.n_batch = N_BATCH;
    cparams.n_threads = g_threads;
    cparams.n_threads_batch = g_threads;
    session.ctx = llama_init_from_model(g_model, cparams);
    if (session.ctx == nullptr) return -4;

    // طريقة اختيار الكلمة: مرنة شوية عشان الكلام يبقى طبيعي
    session.smpl = llama_sampler_chain_init(llama_sampler_chain_default_params());
    llama_sampler_chain_add(session.smpl, llama_sampler_init_top_k(40));
    llama_sampler_chain_add(session.smpl, llama_sampler_init_top_p(0.9f, 1));
    llama_sampler_chain_add(session.smpl, llama_sampler_init_temp(0.6f));
    llama_sampler_chain_add(session.smpl, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));

    jclass cls = env->GetObjectClass(listener);
    jmethodID onToken = env->GetMethodID(cls, "onToken", "([B)V");
    if (onToken == nullptr) return -5;

    // معالجة النص الأصلي على دفعات
    for (int i = 0; i < n_prompt; i += N_BATCH) {
        if (g_stop.load()) return 0;
        int n = std::min(N_BATCH, n_prompt - i);
        llama_batch batch = llama_batch_get_one(tokens.data() + i, n);
        if (llama_decode(session.ctx, batch) != 0) return -5;
    }

    int n_pos = n_prompt;
    int generated = 0;
    std::string pending;

    while (generated < maxTokens && n_pos < N_CTX && !g_stop.load()) {
        llama_token tok = llama_sampler_sample(session.smpl, session.ctx, -1);
        if (llama_vocab_is_eog(vocab, tok)) break;

        char buf[256];
        int n = llama_token_to_piece(vocab, tok, buf, sizeof(buf), 0, true);
        if (n > 0) {
            pending.append(buf, static_cast<size_t>(n));
            size_t ok = valid_utf8_prefix(pending);
            if (ok > 0) {
                std::string out = pending.substr(0, ok);
                pending.erase(0, ok);
                jbyteArray arr = to_bytes(env, out);
                env->CallVoidMethod(listener, onToken, arr);
                env->DeleteLocalRef(arr);
                if (env->ExceptionCheck()) {
                    env->ExceptionClear();
                    break;
                }
            }
        }

        llama_batch next = llama_batch_get_one(&tok, 1);
        if (llama_decode(session.ctx, next) != 0) break;
        n_pos++;
        generated++;
    }
    return generated;
}
