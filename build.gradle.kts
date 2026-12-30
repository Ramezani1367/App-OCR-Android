// فایل ساختار ریشهٔ پروژه — نسخه‌ها در gradle/libs.versions.toml نگه داشته می‌شوند
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
