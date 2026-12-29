package com.haooz.chedule.ui.activities.campus

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.chedule.data.campus.PickupBridge
import com.haooz.chedule.data.campus.PickupDestination
import com.haooz.chedule.data.platform.showToast
import com.haooz.chedule.i18n.CampusStr
import com.haooz.chedule.ui.components.DocumentPageScaffold
import com.haooz.chedule.ui.components.text.material.Text
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.navigationback.NavigationBackHandlerFor
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle

internal val PickupCodeDestinations: List<PickupDestination> =
    PickupDestination.entries.filter { !it.isPendingList }

internal val PickupPendingDestinations: List<PickupDestination> =
    PickupDestination.entries.filter { it.isPendingList }

internal fun dispatchPickupShortcutAction(
    destination: PickupDestination,
    canPinShortcut: Boolean,
    onPinShortcut: (PickupDestination) -> Unit,
    onCopyShortcutUrl: (String) -> Unit,
) {
    if (canPinShortcut) {
        onPinShortcut(destination)
    } else {
        onCopyShortcutUrl(PickupDestination.deepLinkUrl(destination))
    }
}

private fun PickupDestination.accentColor(): Color = when (this) {
    PickupDestination.CAINIAO -> Color(0xFF2E7DFF)
    PickupDestination.TAOBAO, PickupDestination.TAOBAO_PENDING -> Color(0xFFFF6A2B)
    PickupDestination.PINDUODUO, PickupDestination.PINDUODUO_PENDING -> Color(0xFFE02E24)
}

/** 校园「快递取件」页：直达菜鸟/淘宝/拼多多取件身份码、待取列表，以及桌面快捷入口。 */
@Composable
internal fun CampusPickupScreen(
    onBack: () -> Unit,
    canPinShortcut: Boolean = PickupBridge.canPinShortcut,
    onOpen: (PickupDestination) -> Unit = { destination ->
        PickupBridge.open?.invoke(destination) ?: showToast(CampusStr.pickupNoBridge())
    },
    onPinShortcut: (PickupDestination) -> Unit = { destination ->
        PickupBridge.pinShortcut?.invoke(destination)
    },
    onCopyShortcutUrl: (String) -> Unit = { url ->
        PickupBridge.copyShortcutUrl?.invoke(url)
    },
) {
    NavigationBackHandlerFor(enabled = true, onBackCompleted = onBack, onBackCancelled = {})
    DocumentPageScaffold(
        title = CampusService.Pickup.title(),
        onBack = onBack,
        recordKey = listOf(canPinShortcut),
    ) { behavior, _ ->
        CampusList(behavior) {
            campusPickupSections(
                canPinShortcut = canPinShortcut,
                onOpen = onOpen,
                onPinShortcut = onPinShortcut,
                onCopyShortcutUrl = onCopyShortcutUrl,
            )
        }
    }
}

internal fun LazyListScope.campusPickupSections(
    canPinShortcut: Boolean,
    onOpen: (PickupDestination) -> Unit,
    onPinShortcut: (PickupDestination) -> Unit,
    onCopyShortcutUrl: (String) -> Unit,
) {
    item(key = "pickup_codes") {
        PickupDestinationSection(
            title = CampusStr.pickupSectionCodes(),
            destinations = PickupCodeDestinations,
            onOpen = onOpen,
        )
    }
    item(key = "pickup_pending") {
        PickupDestinationSection(
            title = CampusStr.pickupSectionPending(),
            destinations = PickupPendingDestinations,
            onOpen = onOpen,
        )
    }
    item(key = "pickup_shortcuts") {
        PickupShortcutSection(
            canPinShortcut = canPinShortcut,
            onPinShortcut = onPinShortcut,
            onCopyShortcutUrl = onCopyShortcutUrl,
        )
    }
}

@Composable
internal fun PickupDestinationSection(
    title: String,
    destinations: List<PickupDestination>,
    onOpen: (PickupDestination) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Column(Modifier.fillMaxWidth()) {
        SmallTitle(text = title)
        Card(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(0.dp),
            cornerRadius = CampusEntryRadius,
        ) {
            Column(Modifier.fillMaxWidth()) {
                destinations.forEachIndexed { index, destination ->
                    if (index > 0) {
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    }
                    PickupDestinationRow(
                        destination = destination,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                            onOpen(destination)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PickupDestinationRow(
    destination: PickupDestination,
    onClick: () -> Unit,
) {
    val colors = NexioTheme.colorScheme
    val styles = NexioTheme.textStyles
    val dark = NexioTheme.isDark
    val accent = destination.accentColor()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(ContinuousRoundedRectangle(12.dp))
                .background(accent.copy(alpha = if (dark) 0.22f else 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = destination.mark,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = destination.displayTitle,
                style = styles.headline1,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = destination.subtitle,
                style = styles.footnote1,
                color = colors.onSurfaceVariantSummary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = NexioIcons.ChevronForward,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = colors.onSurfaceVariantSummary,
        )
    }
}

@Composable
internal fun PickupShortcutSection(
    canPinShortcut: Boolean,
    onPinShortcut: (PickupDestination) -> Unit,
    onCopyShortcutUrl: (String) -> Unit,
) {
    val colors = NexioTheme.colorScheme
    val styles = NexioTheme.textStyles
    val dark = NexioTheme.isDark
    val haptic = LocalHapticFeedback.current
    val buttonColors = ButtonDefaults.textButtonColors(
        color = if (dark) Color.White else Color.Black,
        alpha = if (dark) 0.1f else 0.06f,
        textColor = colors.onSurface,
    )
    Column(Modifier.fillMaxWidth()) {
        SmallTitle(text = CampusStr.pickupSectionShortcuts())
        Card(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(16.dp),
            cornerRadius = CampusEntryRadius,
        ) {
            Text(
                text = if (canPinShortcut) {
                    CampusStr.pickupAndroidShortcutHint()
                } else {
                    CampusStr.pickupIosShortcutHint()
                },
                style = styles.footnote1,
                color = colors.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(14.dp))
            ShortcutButtonRow(
                destinations = PickupCodeDestinations,
                buttonColors = buttonColors,
                onClick = { dest ->
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    dispatchPickupShortcutAction(dest, canPinShortcut, onPinShortcut, onCopyShortcutUrl)
                },
            )
            Spacer(Modifier.height(8.dp))
            ShortcutButtonRow(
                destinations = PickupPendingDestinations,
                buttonColors = buttonColors,
                onClick = { dest ->
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    dispatchPickupShortcutAction(dest, canPinShortcut, onPinShortcut, onCopyShortcutUrl)
                },
            )
        }
    }
}

@Composable
private fun ShortcutButtonRow(
    destinations: List<PickupDestination>,
    buttonColors: com.haooz.nexioui.button.TextButtonColors,
    onClick: (PickupDestination) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        destinations.forEach { destination ->
            FlatTextButton(
                text = destination.shortLabel,
                onClick = { onClick(destination) },
                modifier = Modifier.weight(1f),
                colors = buttonColors,
                insideMargin = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
            )
        }
    }
}
