# ALPHA BOT (Aura)

مساعد ذكي للأندرويد شغال **أوفلاين بالكامل**، بيفهم ويتكلم عامية مصرية وإنجليزي.
الموديل (Qwen2.5 1.5B) **مدموج جوه الـ APK**، فمفيش حاجة تتحمّل بعد التثبيت.

## المميزات الأساسية
- موديل ذكاء اصطناعي محلي (llama.cpp) بصيغة GGUF
- قاموس عامية مصرية بيرجعله لما مبيفهمش كلمة
- واجهة زجاجية بـ Jetpack Compose
- ذاكرة محلية مشفرة (Room + SQLCipher)
- أتمتة عن طريق AccessibilityService
- مفيش إذن إنترنت في التطبيق خالص

## البناء على جيت هاب
ارفع المشروع وهيبني الـ APK لوحده من تبويب **Actions**.
الـ workflow بيحمّل الموديل من Hugging Face ويحطه جوه الـ APK وقت البناء.

## البناء على جهازك
1. اسحب المشروع مع llama.cpp:

   ```
   git clone --recursive https://github.com/USERNAME/ALPHA-BOT.git
   ```

   ولو سحبته من غير `--recursive`:

   ```
   git submodule add https://github.com/ggml-org/llama.cpp app/src/main/cpp/llama.cpp
   ```

2. حمّل الموديل وسمّيه بالاسم ده بالظبط:

   ```
   mkdir -p app/src/main/assets/models
   curl -L -o app/src/main/assets/models/model.gguf https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf
   ```

3. افتح المشروع في Android Studio وشغّله على موبايل arm64 فيه 6 جيجا رامات.

## الأذونات
- **المساعد الافتراضي:** الإعدادات ← التطبيقات الافتراضية ← المساعد الرقمي
- **الأكسسبيلتي:** الإعدادات ← إمكانية الوصول ← ALPHA BOT
- **الظهور فوق التطبيقات:** الإعدادات ← التطبيقات ← ALPHA BOT

## هيكل الكود
`domain` / `data` / `presentation` / `ai_engine` / `automation` / `assistant` / `overlay`

## الحالة
المرحلة 1: الهيكل والإعدادات. باقي الكود جاي على مراحل.
