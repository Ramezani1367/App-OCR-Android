# مدیر OCR فارسی (Persian OCR Manager)

اپ اندرویدی آفلاین برای تبدیل عکس، اسکرین‌شات و PDF به متن فارسی — با **چند موتور OCR**،
کتابخانهٔ مدل‌های قابل دانلود و انتخاب موتور از طریق تنظیمات.

> پردازش کاملاً روی دستگاه انجام می‌شود؛ هیچ تصویر یا متنی به سرور اپ ارسال نمی‌شود.
> تنها ارتباط شبکه، دانلود مدل‌ها از مخازن عمومی است.

---

## ✨ ویژگی‌ها

- **چند موتور OCR** در یک اپ: Ketab OCR (اختصاصی فارسی)، Tesseract 5 (فارسی/انگلیسی)، PaddleOCR (خط عربی/فارسی)
- **کتابخانهٔ مدل‌ها**: دانلود آخرین نسخهٔ هر مدل از مخازن عمومی (GitHub / HuggingFace) با گزارش پیشرفت
- **تنظیمات**: موتور پیش‌فرض، زبان OCR، نسخهٔ مدل Tesseract (fast / standard / best)، به‌روزرسانی خودکار، تم تاریک
- ورودی: دوربین، گالری، فایل PDF (رندر صفحهٔ اول)
- خروجی: متن قابل کپی و اشتراک‌گذاری با درصد اطمینان
- رابط کاربری کاملاً فارسی و راست‌چین با **فونت وزیرمتن**

---

## 🧩 موتورها و مدل‌ها

| موتور | مدل | منبع | مجوز | حجم |
|---|---|---|---|---|
| **Ketab OCR** | `models/v10.onnx` | [iw4p/ketab-ocr](https://huggingface.co/iw4p/ketab-ocr) | Apache-2.0 | ~۲۳ مگ |
| **Ketab OCR** | `book/lines.onnx` | [iw4p/ketab-ocr](https://huggingface.co/iw4p/ketab-ocr) | Apache-2.0 | ~۵ مگ |
| **Tesseract 5** | `fas.traineddata` (fast) | [tessdata_fast](https://github.com/tesseract-ocr/tessdata_fast) | Apache-2.0 | ~۰٫۴ مگ |
| **Tesseract 5** | `eng.traineddata` (fast) | [tessdata_fast](https://github.com/tesseract-ocr/tessdata_fast) | Apache-2.0 | ~۴ مگ |
| **Tesseract 5** | `fas.traineddata` (standard/best) | [tessdata](https://github.com/tesseract-ocr/tessdata) / [tessdata_best](https://github.com/tesseract-ocr/tessdata_best) | Apache-2.0 | تا ~۳٫۳ مگ |
| **PaddleOCR** | `inference.onnx` (PP-OCRv5 عربی/فارسی) | [itextresearch](https://huggingface.co/itextresearch/itext-arabic_PP-OCRv5_mobile_rec_infer) | Apache-2.0 | ~۸ مگ |

فرهنگ نویسهٔ موتور PaddleOCR به‌صورت فایل متنی در `app/src/main/assets/paddle_dict.txt` باندل شده است.

### موتورهایی که نمی‌شود «مدلشان» را دانلود کرد

برنامه‌های **abc OCR** و **IMG2TXT** مدل‌های بسته دارند و کتابخانهٔ عمومی برای دانلود ارائه نمی‌کنند؛
در اپ فقط به‌عنوان «موتور خارجی» نمایش داده می‌شوند و در صورت نصب بودن روی گوشی با دکمهٔ «باز کردن» صدا زده می‌شوند.

---

## 🛠 ساخت و بیuild

### با GitHub Actions (پیشنهادی)

این مخزن یک workflow آماده دارد (`.github/workflows/build.yml`). با هر push به شاخهٔ `main`
یک APK ساخته و در بخش **Actions → Build APK → Artifacts** به‌عنوان `app-release` قابل دانلود است.

خروجی: `app/build/outputs/apk/release/app-release.apk`

### محلی

به Android Studio (Ladybug یا جدیدتر) باز کنید و Run بزنید، یا از خط فرمان:

```bash
./gradlew assembleRelease
```

نیازمندی‌ها: JDK 17 و Android SDK (compileSdk 35).

---

## 📁 ساختار پروژه

```
app/src/main/java/com/persianocr/manager/
├── MainActivity.kt
├── data/SettingsRepository.kt        # ذخیرهٔ تنظیمات با DataStore
├── ocr/
│   ├── ModelCatalog.kt               # فهرست مدل‌ها و منابع دانلود
│   ├── ModelManager.kt               # دانلود/نصب/حذف مدل‌ها (OkHttp)
│   ├── OcrEngine.kt                  # رابط موتورها + نتیجه
│   ├── TesseractEngine.kt            # Tesseract 5
│   ├── KetabEngine.kt                # Ketab OCR (ONNX)
│   ├── PaddleEngine.kt               # PaddleOCR PP-OCRv5 (ONNX)
│   ├── LineSplitter.kt               # جدا کردن خطوط از تصویر
│   ├── DefaultAlphabets.kt           # الفبای ایمن برای رمزگشایی
│   └── OcrViewModel.kt
├── ui/
│   ├── AppRoot.kt                    # چیدمان اصلی، ناوبری، نتیجه، اعلان
│   ├── components/Components.kt      # اجزای مشترک (badge، نوار پیشرفت، سوییچ …)
│   ├── screens/HomeScreen.kt
│   ├── screens/ModelsScreen.kt
│   ├── screens/SettingsScreen.kt
│   └── theme/Theme.kt                # رنگ‌ها، تایپوگرافی وزیرمتن
└── util/                             # ابزارها (تصویر، PDF، قالب‌بندی اعداد فارسی)
```

---

## ➕ افزودن مدل جدید

کافی است یک ورودی به `ModelCatalog.models` در `ocr/ModelCatalog.kt` اضافه کنید:

```kotlin
ModelSpec(
    id = "my_model",
    engineId = "ketab",
    title = "مدل جدید",
    fileName = "model.onnx",
    url = "https://example.com/model.onnx",
    sizeBytes = 12345678,
    kind = ModelKind.ONNX
)
```

اگر مدل نیاز به پردازش قبلی خاص دارد، منطق آن را در موتور متناظر (`KetabEngine` / `PaddleEngine`) اضافه کنید.

---

## 📄 مجوزها

- کد این پروژه: آزاد برای استفادهٔ شخصی و آموزشی
- فونت **وزیرمتن**: SIL Open Font License (OFL)
- مدل‌ها: Apache-2.0 (Tesseract tessdata، Ketab OCR، PaddleOCR)
- کتابخانه‌ها: Tesseract4Android (Apache-2.0)، ONNX Runtime (MIT)، OkHttp (Apache-2.0)

---

## ⚠️ محدودیت‌ها

- **دست‌نویس** خارج از توان مطمئن این موتورهاست؛ برای متون **چاپی** بهترین نتیجه را می‌گیرید.
- دقت موتورهای ONNX به کیفیت عکس (نور یکنواخت، صفحهٔ صاف، رزولوشن مناسب) وابسته است.
- جدا کردن خطوط در این نسخه با روش تصویری ساده انجام می‌شود؛ برای چیدمان‌های پیچیده (ستونی، جدول) می‌توان از مدل line-finder استفاده کرد.
- اپ در حالت رشد است (نسخهٔ ۰٫۱٫۰)؛ ساختار موتورها به‌گونه‌ای است که افزودن موتور جدید ساده است.
