package com.nicolasguillen.taletime.platform

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap

/** Skia then shares the pixels instead of copying them, and its GPU cache finds the picture again by their ID. */
actual fun ImageBitmap.immutable(): ImageBitmap = apply { asSkiaBitmap().setImmutable() }

actual val buildsPipelinesEveryLaunch: Boolean = true
