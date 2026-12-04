package com.nisredvoznje.app.ui

import androidx.compose.runtime.Composable

/** Only Master has release approval; the public app contains none of it. */
const val HAS_CHANNEL_PANEL = false

@Composable
fun ChannelPanel(checkButton: @Composable () -> Unit) = Unit
