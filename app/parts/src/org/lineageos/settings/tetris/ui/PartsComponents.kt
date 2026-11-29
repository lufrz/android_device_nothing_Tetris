/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.tetris.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.settingslib.spa.framework.compose.LocalNavController
import com.android.settingslib.spa.framework.compose.NavControllerWrapper
import com.android.settingslib.spa.framework.theme.SettingsDimension
import com.android.settingslib.spa.framework.theme.SettingsShape
import com.android.settingslib.spa.widget.preference.Preference
import com.android.settingslib.spa.widget.preference.PreferenceModel
import com.android.settingslib.spa.widget.preference.SwitchPreference
import com.android.settingslib.spa.widget.preference.SwitchPreferenceModel
import com.android.settingslib.spa.widget.scaffold.SettingsScaffold
import com.android.settingslib.spa.widget.ui.Category
import com.android.settingslib.spa.widget.ui.CategoryTitle

val PartsPageGutter = 16.dp

// The device banner and specifications keep their existing shape.
val PartsGroupShape: Shape
    @Composable @ReadOnlyComposable get() = RoundedCornerShape(20.dp)

private val LocalPartsCategory = staticCompositionLocalOf { false }

@Composable
fun PartsScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val navigation = remember(onBack) {
        object : NavControllerWrapper {
            override fun navigate(route: String, popUpCurrent: Boolean) = Unit
            override fun navigateBack() = onBack()
        }
    }
    CompositionLocalProvider(LocalNavController provides navigation) {
        SettingsScaffold(title = title, content = content)
    }
}

@Composable
fun PartsPreferenceGroup(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    CompositionLocalProvider(LocalPartsCategory provides true) {
        Category(title = title, modifier = modifier.fillMaxWidth(), content = content)
    }
}

@Composable
fun PartsCategoryTitle(title: String, modifier: Modifier = Modifier) {
    Box(modifier.padding(horizontal = PartsPageGutter)) {
        CategoryTitle(title)
    }
}

@Composable
fun PartsPreference(
    title: String,
    summary: String? = null,
    icon: ImageVector? = null,
    iconBitmap: ImageBitmap? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    destructive: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val preferenceTitle = title
    val summaryText = summary.orEmpty()
    val isEnabled = enabled
    val onPreferenceClick = onClick
    val leadingIcon: (@Composable () -> Unit)? = if (icon != null || iconBitmap != null) {
        { PartsPreferenceIcon(icon, iconBitmap, destructive) }
    } else null

    if (trailing == null && !selected && !destructive) {
        Box(modifier.fillMaxWidth()) {
            Preference(object : PreferenceModel {
                override val title = preferenceTitle
                override val summary = { summaryText }
                override val icon = leadingIcon
                override val enabled = { isEnabled }
                override val onClick = onPreferenceClick
            })
        }
        return
    }

    // Keep independent trailing actions accessible, using the same layout as Settings rows.
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SettingsDimension.preferenceMinHeight)
                .alpha(if (enabled) 1f else 0.38f)
                .semantics(mergeDescendants = true) {}
                .padding(
                    horizontal = SettingsDimension.itemPaddingStart,
                    vertical = SettingsDimension.itemPaddingVertical,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            leadingIcon?.invoke()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (destructive) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurface,
                )
                if (summaryText.isNotBlank()) {
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            trailing?.invoke()
        }
    }
    val shape = if (LocalPartsCategory.current) SettingsShape.CornerExtraSmall2
        else SettingsShape.CornerLarge2
    val color = if (selected) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceBright
    if (onClick != null) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = color,
            content = content,
        )
    } else {
        Surface(modifier = modifier.fillMaxWidth(), shape = shape, color = color, content = content)
    }
}

@Composable
private fun PartsPreferenceIcon(
    icon: ImageVector?,
    iconBitmap: ImageBitmap? = null,
    destructive: Boolean = false,
) {
    if (iconBitmap != null) {
        Image(bitmap = iconBitmap, contentDescription = null, modifier = Modifier.size(32.dp))
    } else if (icon != null) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(SettingsDimension.itemIconSize),
            tint = if (destructive) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun PartsSwitchPreference(
    title: String,
    summary: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val preferenceTitle = title
    val summaryText = summary.orEmpty()
    val isChecked = checked
    val isEnabled = enabled
    val onChange = onCheckedChange
    val leadingIcon: (@Composable () -> Unit)? = icon?.let { { PartsPreferenceIcon(it) } }
    SwitchPreference(object : SwitchPreferenceModel {
        override val title = preferenceTitle
        override val summary = { summaryText }
        override val icon = leadingIcon
        override val checked = { isChecked }
        override val changeable = { isEnabled }
        override val onCheckedChange = onChange
    })
}

@Composable
fun PartsSelectionPreference(
    title: String,
    summary: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = null,
) {
    PartsPreference(
        title = title,
        summary = summary,
        icon = icon,
        selected = selected,
        onClick = onClick,
        trailing = { RadioButton(selected = selected, onClick = null) },
    )
}

@Composable
fun PartsInfoCard(
    body: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector = Icons.Outlined.Info,
    accent: Boolean = false,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PartsPageGutter, vertical = 6.dp),
        shape = PartsGroupShape,
        color = if (accent) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceBright
        },
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = if (accent) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (title != null) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (accent) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

/** Compact live-value tile shared by the battery and memory screens. */
@Composable
fun PartsMetricCard(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    Surface(
        modifier = modifier.heightIn(min = 104.dp),
        shape = PartsGroupShape,
        color = MaterialTheme.colorScheme.surfaceBright,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = tint,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
