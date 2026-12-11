# Video Fox — Android

تطبيق Android أصلي مبني بـ Kotlin وJetpack Compose، يحوّل وظائف أداة `movie.py` إلى واجهة هاتف عربية/إنجليزية.

## عقد API المستخرج من movie.py

- الأساس: `https://arabypros.dfkz.site/{API_KEY}/api`
- البحث: `GET /search?q={query}&type={movie|series}&page={page}`
  - الغلاف: `ok`, `data[]`, `meta.total`
  - حقول نتيجة البحث التي يعتمد عليها المصدر: `id`, `type`, `title`, `year`, `rating.tmdb`, `genres[]`
- تفاصيل الفيلم: `GET /movies/{work_id}` ثم `data`
- تفاصيل المسلسل: `GET /series/{work_id}` ثم `data`
- الحلقة: `GET /episodes/{episode_id}` ثم `data`
- تفاصيل العمل: `id`, `type`, `title`, `year`, `rating.tmdb`, `runtime`, `genres[]`, `description`, `trailer`, `servers[]`, `seasons[]`
- السيرفر: `name`, `quality`, `url`
- الموسم: `id`, `name`, `episodes_count`, `episodes[]`
- الحلقة ضمن الموسم: `id`, `label`; ويستخدم endpoint الحلقة المستقل لإحضار السيرفرات.

الحقول أعلاه هي الحقول التي يقرأها سكربت Python المرفق. لم يثبت السكربت وجود صور أغلفة أو حقول أخرى؛ لذلك لا يفترض التطبيق توفرها.

## إعداد مفتاح API

1. شغّل التطبيق.
2. أدخل مفتاح الخدمة الذي تستخدمه حالياً.
3. يحفظ التطبيق المفتاح مشفراً محلياً باستخدام Android Keystore (AES-GCM).

**تنبيه أمني:** كان مفتاح API مضمناً كنص صريح داخل ملف Python المرفق. اعتبره مكشوفاً وقم بتدويره/إلغائه من مزود الخدمة إن أمكن. إدخال المفتاح داخل تطبيق عميل لا يجعله سراً عن مستخدم متقدم؛ الحل الأقوى هو وسيط Backend تملكه يحتفظ بالمفتاح على الخادم.

## التشغيل والبناء

- Android Studio: افتح مجلد المشروع ثم Sync Gradle ثم Build > Build APK.
- GitHub Actions: ارفع المجلد إلى مستودع GitHub وشغّل workflow `Video Fox Android Build`.
- الناتج: `app/build/outputs/apk/debug/app-debug.apk`.

## حدود التحقق الحالية

تمت مطابقة مسارات API وأسماء الحقول مع الاستعمال الفعلي في `movie.py`. تعذر اختبار الاتصال الحي من بيئة الإنشاء بسبب فشل DNS للشبكة (`Temporary failure in name resolution`)، لذا يلزم اختبار المفتاح والخدمة من هاتف متصل بالإنترنت.

مشغل Media3 يحاول تشغيل روابط HTTP(S) التي يعيدها API. بعض الروابط قد تتطلب Headers أو Cookies أو DRM أو صيغة غير مدعومة؛ سكربت Python لا يحدد هذه المتطلبات. في هذه الحالة استخدم زر الفتح بمشغل خارجي أو اطلب من مزود السيرفر مواصفات التشغيل.
