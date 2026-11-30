#include <jni.h>
#include "llama.h"

// الاسم الطويل ده لازم يتطابق مع الباكدج والكلاس
// (الشرطة السفلية في ai_engine بتتكتب _1 في JNI)
extern "C" JNIEXPORT jstring JNICALL
Java_com_alphabot_app_ai_1engine_LlamaBridge_systemInfo(JNIEnv *env, jobject /* this */) {
    const char *info = llama_print_system_info();
    return env->NewStringUTF(info);
}
