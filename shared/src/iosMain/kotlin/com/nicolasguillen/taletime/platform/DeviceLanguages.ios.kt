package com.nicolasguillen.taletime.platform

import platform.Foundation.NSLocale
import platform.Foundation.preferredLanguages

actual fun deviceLanguages(): List<String> = NSLocale.preferredLanguages.map { it.toString() }
