package com.nicolasguillen.taletime.platform

import androidx.compose.ui.graphics.ImageBitmap

/** Android's renderer keeps a bitmap's texture until its pixels change. */
actual fun ImageBitmap.immutable(): ImageBitmap = this

actual val buildsPipelinesEveryLaunch: Boolean = false
