package com.nicolasguillen.taletime.platform

import android.os.LocaleList

actual fun deviceLanguages(): List<String> {
    val locales = LocaleList.getDefault()
    return (0 until locales.size()).map { locales[it].toLanguageTag() }
}
