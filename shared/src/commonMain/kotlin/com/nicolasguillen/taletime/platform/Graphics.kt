package com.nicolasguillen.taletime.platform

import androidx.compose.ui.graphics.ImageBitmap

/**
 * A picture drawn once in code (a sparkle, the fold's arrow) that won't change again, so the GPU keeps it rather than
 * receiving it again on every draw. Call it once it's drawn. On iOS, Skia copies a picture that can still change and
 * uploads the copy every time it's drawn: measured on an iPhone 18 Pro on 2026-12-07, the sparkles' copies took a
 * fifth of the app's time. Android keeps a picture on the GPU until it changes anyway.
 */
expect fun ImageBitmap.immutable(): ImageBitmap

/**
 * The renderer builds its GPU pipelines again in every launch, the first time each is needed, while the screen waits
 * (feature/Warmup). True on iOS, where Skia compiles them with Metal as it goes. Android keeps its compiled shaders on
 * the device from one launch to the next.
 */
expect val buildsPipelinesEveryLaunch: Boolean
