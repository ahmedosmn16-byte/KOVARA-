package com.example.localization

enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val englishName: String,
    val isRtl: Boolean = false
) {
    TR("tr", "Türkçe", "Turkish"),
    EN("en", "English", "English"),
    DE("de", "Deutsch", "German"),
    FR("fr", "Français", "French"),
    ES("es", "Español", "Spanish"),
    IT("it", "Italiano", "Italian"),
    PT("pt", "Português", "Portuguese"),
    AR("ar", "العربية", "Arabic", isRtl = true),
    RU("ru", "Русский", "Russian"),
    JA("ja", "日本語", "Japanese"),
    KO("ko", "한국어", "Korean"),
    ZH("zh", "中文", "Chinese"),
    NL("nl", "Nederlands", "Dutch"),
    PL("pl", "Polski", "Polish"),
    HI("hi", "हिन्दी", "Hindi"),
    SV("sv", "Svenska", "Swedish");

    companion object {
        fun fromCode(code: String): AppLanguage {
            return entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: TR
        }
    }
}
