package com.nisredvoznje.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.nisredvoznje.app.R

/** The privacy policy on the web (empty until it's published; then Help and about shows a "Read online" button). */
const val PRIVACY_URL = ""

/**
 * Google Play's "prominent disclosure": before Android's location question is shown for the first time, the app
 * says in its own words what location is used for and where it goes. Shown once; every place that asks for
 * location goes through [ask] (the dialog itself is [LocationNoticeHost], at the top of the app).
 */
object LocationNotice {
    private const val PREFS = "location_notice"
    private const val SHOWN = "shown"

    /** What to do after Continue (the permission request); non-null = the dialog is showing. */
    var pending by mutableStateOf<(() -> Unit)?>(null)
        private set

    private fun granted(context: Context) = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    private fun shown(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(SHOWN, false)

    /** Runs [askPermission] right away if location is allowed or the note was already read, else after the note. */
    fun ask(context: Context, askPermission: () -> Unit) {
        if (granted(context) || shown(context)) askPermission() else pending = askPermission
    }

    internal fun accept(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(SHOWN, true).apply()
        val next = pending
        pending = null
        next?.invoke()
    }

    internal fun dismiss() { pending = null }
}

@Composable
fun LocationNoticeHost() {
    if (LocationNotice.pending == null) return
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = { LocationNotice.dismiss() },
        icon = { Icon(Icons.Rounded.MyLocation, null) },
        title = { Text(stringResource(R.string.loc_notice_title)) },
        text = { Text(stringResource(R.string.loc_notice_text)) },
        confirmButton = { Button(onClick = { LocationNotice.accept(context) }) { Text(stringResource(R.string.loc_notice_continue)) } },
        dismissButton = { TextButton(onClick = { LocationNotice.dismiss() }) { Text(stringResource(R.string.loc_notice_later)) } },
    )
}
