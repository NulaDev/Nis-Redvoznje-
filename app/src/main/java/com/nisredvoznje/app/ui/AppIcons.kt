package com.nisredvoznje.app.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nisredvoznje.app.BuildConfig
import com.nisredvoznje.app.R

/**
 * Premium extras. For now nothing is sold: the GitHub and Beta apps have everything (PREMIUM_FREE), and the
 * Play app shows premium things locked ("coming soon") until Google Play Billing is added.
 */
object Premium {
    /** Beta / Preview only: pretend not to be a supporter, to see what everyone else sees (saved). */
    var testLocked by mutableStateOf(false)
        private set
    val unlocked: Boolean get() = (BuildConfig.PREMIUM_FREE || Billing.owned) && !testLocked

    fun load(context: Context) {
        testLocked = HAS_MASTER_TOOLS && context.getSharedPreferences("premium", Context.MODE_PRIVATE).getBoolean("test_locked", false)
    }
    fun setTestLocked(context: Context, on: Boolean) {
        testLocked = on
        context.getSharedPreferences("premium", Context.MODE_PRIVATE).edit().putBoolean("test_locked", on).apply()
    }

    /** Free looks: Default (and Dynamic), Niš, and the Christmas look in its season. The rest are in the Supporter pack. */
    fun styleFree(s: com.nisredvoznje.app.data.AppStyle) = s == com.nisredvoznje.app.data.AppStyle.MATERIAL ||
        s == com.nisredvoznje.app.data.AppStyle.NIS || s == com.nisredvoznje.app.data.AppStyle.CHRISTMAS
    /** The look to draw: a premium one falls back to Default for non-supporters. */
    fun style(s: com.nisredvoznje.app.data.AppStyle) = if (unlocked || styleFree(s)) s else com.nisredvoznje.app.data.AppStyle.MATERIAL

    /** Only the phone's own font is free. */
    fun fontFree(f: com.nisredvoznje.app.ui.theme.AppFont) = f == com.nisredvoznje.app.ui.theme.AppFont.PHONE
    fun font(f: com.nisredvoznje.app.ui.theme.AppFont) = if (unlocked || fontFree(f)) f else com.nisredvoznje.app.ui.theme.AppFont.PHONE
}

/**
 * App icons: each one is an <activity-alias> in the manifest and exactly one is switched on.
 * The default is ".MainActivity" (its old name, so icons already on home screens keep working).
 */
object AppIcons {
    class AppIcon(
        val key: String, val alias: String, val foreground: Int, val background: Int, val name: Int, val premium: Boolean,
        /** Start screen: the app's own (Android 8–11) and the one Android draws (13+); 0 = the default from the manifest. */
        val startTheme: Int = 0, val systemSplash: Int = 0,
    )

    val all = listOf(
        AppIcon("default", "MainActivity", R.drawable.ic_launcher_foreground, R.color.ic_launcher_background, R.string.icon_default, false),
        AppIcon("dark", "IconDark", R.drawable.ic_launcher_dark_foreground, R.color.ic_launcher_dark_background, R.string.icon_dark, true,
            R.style.Theme_NisRedvoznje_Starting_Dark, R.style.SplashIcon_Dark),
        AppIcon("night", "IconNight", R.drawable.ic_launcher_night_foreground, R.color.ic_launcher_night_background, R.string.icon_night, true,
            R.style.Theme_NisRedvoznje_Starting_Night, R.style.SplashIcon_Night),
        AppIcon("retro", "IconRetro", R.drawable.ic_launcher_retro_foreground, R.color.ic_launcher_retro_background, R.string.icon_retro, true,
            R.style.Theme_NisRedvoznje_Starting_Retro, R.style.SplashIcon_Retro),
        AppIcon("mint", "IconMint", R.drawable.ic_launcher_mint_foreground, R.color.ic_launcher_mint_background, R.string.icon_mint, true,
            R.style.Theme_NisRedvoznje_Starting_Mint, R.style.SplashIcon_Mint),
        AppIcon("sunset", "IconSunset", R.drawable.ic_launcher_sunset_foreground, R.color.ic_launcher_sunset_background, R.string.icon_sunset, true,
            R.style.Theme_NisRedvoznje_Starting_Sunset, R.style.SplashIcon_Sunset),
    )

    private fun component(context: Context, icon: AppIcon) = ComponentName(context.packageName, "com.nisredvoznje.app." + icon.alias)

    /** The icon that is on now (manifest default: only MainActivity). */
    fun current(context: Context): String {
        val pm = context.packageManager
        return all.firstOrNull { icon ->
            when (pm.getComponentEnabledSetting(component(context, icon))) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon.key == "default"
                else -> false
            }
        }?.key ?: "default"
    }

    /**
     * The start screen follows the icon. Android 13+ remembers it (it draws the screen before the app runs);
     * call on every start too, so it's right after a reinstall or a restore. Android 12 always shows the classic one.
     */
    fun syncSplash(activity: android.app.Activity, key: String = current(activity)) {
        if (android.os.Build.VERSION.SDK_INT < 33) return
        val icon = all.firstOrNull { it.key == key } ?: return
        runCatching { activity.splashScreen.setSplashScreenTheme(icon.systemSplash) }
    }

    /** Android 8–11: the app draws its start screen itself, from this theme (set before installSplashScreen). */
    fun startTheme(context: Context): Int = all.firstOrNull { it.key == current(context) }?.startTheme ?: 0

    /** Switch on [key] first, then the others off (so there's never a moment with no icon at all). */
    fun set(context: Context, key: String) {
        val pm = context.packageManager
        val chosen = all.firstOrNull { it.key == key } ?: return
        pm.setComponentEnabledSetting(component(context, chosen), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        all.filter { it != chosen }.forEach {
            pm.setComponentEnabledSetting(component(context, it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
        (context as? android.app.Activity)?.let { syncSplash(it, key) }
    }
}

/** Settings → Look → App icon: the six icons in two rows; the five new ones are premium. */
@Composable
fun AppIconPicker() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var current by remember { mutableStateOf(AppIcons.current(context)) }
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        AppIcons.all.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { icon ->
                    val locked = icon.premium && !Premium.unlocked
                    val selected = icon.key == current
                    Column(
                        Modifier.clip(RoundedCornerShape(16.dp)).clickable {
                            when {
                                locked -> eggToast(context, context.getString(R.string.sup_locked))
                                selected -> {}
                                else -> {
                                    AppIcons.set(context, icon.key)
                                    current = icon.key
                                    android.widget.Toast.makeText(context, R.string.icon_changed, android.widget.Toast.LENGTH_LONG).show()
                                }
                            }
                        }.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                Modifier.size(64.dp)
                                    .border(3.dp, if (selected) cs.primary else androidx.compose.ui.graphics.Color.Transparent, CircleShape)
                                    .padding(5.dp).clip(CircleShape).background(colorResource(icon.background)),
                                contentAlignment = Alignment.Center,
                            ) {
                                // The foreground is drawn for 108 dp with the icon in the middle 72: show it a bit bigger
                                Image(painterResource(icon.foreground), null, Modifier.requiredSize(81.dp))
                            }
                            if (locked) Box(
                                Modifier.size(64.dp).clip(CircleShape).background(cs.scrim.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Rounded.Lock, null, tint = androidx.compose.ui.graphics.Color.White) }
                        }
                        Text(
                            stringResource(icon.name),
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        if (icon.premium) Text(
                            stringResource(R.string.premium_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.tertiary,
                        )
                    }
                }
            }
        }
        Text(
            stringResource(R.string.icon_note),
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}
