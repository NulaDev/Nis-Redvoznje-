package com.nisredvoznje.app.ui

import androidx.compose.runtime.Composable

/** Testing tools exist only in Master. */
const val HAS_MASTER_TOOLS = false

@Composable
fun MasterTools() = Unit

/** Only Master can pretend a date or a location, so there is nothing to remind about. */
@Composable
fun TestModeBanner() = Unit

/** Only Beta keeps a GitHub token. */
fun githubToken(context: android.content.Context): String? = null
