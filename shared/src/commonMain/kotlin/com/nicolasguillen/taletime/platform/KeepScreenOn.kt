package com.nicolasguillen.taletime.platform

import androidx.compose.runtime.Composable

/**
 * Keeps the screen on while this is shown, though no finger touches it: for an agent letting the reader turn its
 * pages by itself ([AgentFlags.autoTurn]), so the device doesn't lock in the middle of a measurement.
 */
@Composable
expect fun KeepScreenOn()
