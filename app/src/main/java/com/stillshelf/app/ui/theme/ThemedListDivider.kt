package com.stillshelf.app.ui.theme

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DividerDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal fun usesOutlinedListItems(definition: AppThemeDefinition): Boolean =
    !definition.preserveLegacyStyling && definition.cardBorderWidth > 0.dp

/** Use one card gap across backends while preserving each legacy list's spacing. */
@Composable
fun themedListItemSpacing(legacySpacing: Dp, outlinedSpacing: Dp = 8.dp): Dp =
    if (usesOutlinedListItems(LocalAppThemeDefinition.current)) outlinedSpacing else legacySpacing

/** Separates whole list cards. Menu/section/group dividers keep their original treatment. */
@Composable
fun ThemedListDivider(
    modifier: Modifier = Modifier,
    thickness: Dp = DividerDefaults.Thickness,
    color: Color = DividerDefaults.color,
    outlinedSpacing: Dp = 8.dp
) {
    if (usesOutlinedListItems(LocalAppThemeDefinition.current)) {
        Spacer(modifier.height(outlinedSpacing))
    } else {
        HorizontalDivider(modifier, thickness, color)
    }
}
