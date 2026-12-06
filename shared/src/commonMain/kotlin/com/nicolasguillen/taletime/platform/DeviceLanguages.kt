package com.nicolasguillen.taletime.platform

/**
 * The languages the device is set to, most preferred first, as language tags ("de-CH", "es-419", "en-US"). Only the
 * first launch's question reads them, for the words it asks in (feature/welcome): the stories' language is a grown-up's
 * pick, since a child may listen in another language than the device's.
 */
expect fun deviceLanguages(): List<String>
