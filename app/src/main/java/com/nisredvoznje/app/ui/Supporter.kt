package com.nisredvoznje.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nisredvoznje.app.R

/*
 * The Supporter pack: one payment (250 or 500 RSD), all the extra looks (app icons, screen transitions, themes,
 * fonts). Bus times, alerts, maps and accessibility always stay free. Payment comes with Google Play Billing
 * (not added yet: "coming soon"); the GitHub and Beta apps have everything already.
 */

private val Gold = Color(0xFFE3BD6A)
private val GoldDark = Color(0xFF2B2008)

/** The gold card at the top of Look: what the pack gives, or a thank-you for supporters. */
@Composable
fun SupporterCard(onOpenExtras: () -> Unit) {
    var sheet by remember { mutableStateOf(false) }
    val supporter = Premium.unlocked
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Gold.copy(alpha = 0.16f))
            .border(1.5.dp, Gold, RoundedCornerShape(24.dp))
            .clickable { if (supporter) onOpenExtras() else sheet = true }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Favorite, null, tint = Gold, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(if (supporter) R.string.sup_thanks else R.string.sup_title),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            )
        }
        Text(
            stringResource(if (supporter) R.string.sup_thanks_desc else R.string.sup_desc),
            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
        )
        if (!supporter) {
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(R.string.sup_chip_icons, R.string.sup_chip_transitions, R.string.sup_chip_themes, R.string.sup_chip_fonts).forEach {
                    Text(
                        stringResource(it),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Gold.copy(alpha = 0.25f)).padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
        Button(
            onClick = { if (supporter) onOpenExtras() else sheet = true },
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDark),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(if (supporter) R.string.sup_your_extras else R.string.sup_from)) }
    }
    if (sheet) SupporterSheet(onDismiss = { sheet = false }, onSeeExtras = { sheet = false; onOpenExtras() })
}

/** What opens from "From 250 RSD": what you get, the two choices, and Continue (Google Play). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupporterSheet(onDismiss: () -> Unit, onSeeExtras: () -> Unit) {
    val context = LocalContext.current
    val activity = androidx.activity.compose.LocalActivity.current
    val cs = MaterialTheme.colorScheme
    var choice by remember { mutableIntStateOf(0) }
    // Check again when the sheet opens (a promo code may have just been redeemed); close once it's bought
    androidx.compose.runtime.LaunchedEffect(Unit) { Billing.refresh() }
    if (Premium.unlocked) androidx.compose.runtime.LaunchedEffect(Unit) { onDismiss() }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Favorite, null, tint = Gold)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.sup_sheet_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Text(stringResource(R.string.sup_sheet_desc), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            listOf(R.string.sup_get_icons, R.string.sup_get_transitions, R.string.sup_get_themes, R.string.sup_get_later).forEach {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Check, null, tint = Gold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(it), style = MaterialTheme.typography.bodyMedium)
                }
            }
            listOf(
                // The price as Play shows it (the person's currency); the planned price until Play answers
                Triple(R.string.sup_opt_small, R.string.sup_opt_small_desc, Billing.prices[Billing.SMALL] ?: "250 RSD"),
                Triple(R.string.sup_opt_big, R.string.sup_opt_big_desc, Billing.prices[Billing.BIG] ?: "500 RSD"),
            ).forEachIndexed { i, (name, desc, price) ->
                val on = choice == i
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .border(if (on) 2.dp else 1.dp, if (on) Gold else cs.outlineVariant, RoundedCornerShape(18.dp))
                        .background(if (on) Gold.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable { choice = i }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(name), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(stringResource(desc), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                    Text(price, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
            Button(
                // Google Play (the Play app); the GitHub/Beta apps have no store
                onClick = {
                    if (Billing.available && activity != null) Billing.buy(activity, if (choice == 0) Billing.SMALL else Billing.BIG)
                    else eggToast(context, context.getString(R.string.premium_soon))
                },
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = GoldDark),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.sup_continue)) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onSeeExtras) { Text(stringResource(R.string.sup_see_extras)) }
                TextButton(onClick = {
                    if (Billing.available) { Billing.refresh(); eggToast(context, context.getString(R.string.sup_restoring)) }
                    else eggToast(context, context.getString(R.string.premium_soon))
                }) { Text(stringResource(R.string.sup_restore)) }
            }
        }
    }
}
