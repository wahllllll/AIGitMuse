package com.aigitmuse.settings

object I18n {
    fun isZh(lang: String = GlobalSettingsState.getInstance().language): Boolean =
        lang.equals("zh", ignoreCase = true)

    fun t(en: String, zh: String, lang: String = GlobalSettingsState.getInstance().language): String =
        if (isZh(lang)) zh else en
}
