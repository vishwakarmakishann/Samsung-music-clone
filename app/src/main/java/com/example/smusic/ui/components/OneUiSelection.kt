package com.example.smusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smusic.ui.theme.LocalSamsungPalette

/**
 * Exact Samsung Music 16.2.46.0 Edit / Multi-Select top bar:
 * - Left: circular "All" toggle checkbox
 * - Title: "Select <items>" or "<N> selected" (no Done/Cancel — Back exits)
 */
@Composable
fun OneUiSelectionTopBar(
    emptyTitle: String,
    selectedCount: Int,
    allSelected: Boolean,
    onToggleSelectAll: () -> Unit,
    trailingContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(72.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clickable(onClick = onToggleSelectAll)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                OneUiCheckCircle(
                    checked = allSelected,
                    accentColor = palette.accentBlue,
                    uncheckedBorderColor = palette.textSecondary.copy(alpha = 0.75f),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "All",
                    fontSize = 11.sp,
                    lineHeight = 12.sp,
                    color = palette.textPrimary,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (selectedCount == 0) emptyTitle else "$selectedCount selected",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailingContent != null) {
            trailingContent()
        }
    }
}

data class OneUiEditAction(
    val icon: ImageVector,
    val label: String,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * Exact Samsung Music 16.2.46.0 bottom action bar shown in multi-select Edit mode
 * (Play | Add | Share | Delete / Remove / Rename).
 */
@Composable
fun OneUiEditActionBar(
    actions: List<OneUiEditAction>,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSamsungPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.outerBackground)
            .height(64.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        actions.forEach { action ->
            val tint = if (action.enabled) {
                palette.textPrimary
            } else {
                palette.textSecondary.copy(alpha = 0.42f)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(enabled = action.enabled, onClick = action.onClick)
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = action.label,
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = action.label,
                    fontSize = 11.sp,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Top-left circular checkmark badge overlaid on grid cards in Samsung Music Edit mode
 * (matches edit_albums_selected.png & edit_favorites_selected.png).
 */
@Composable
fun OneUiCardCheckBadge(
    checked: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(24.dp)
            .background(
                color = if (checked) Color.White else Color.Black.copy(alpha = 0.25f),
                shape = CircleShape,
            )
            .border(
                width = if (checked) 0.dp else 1.5.dp,
                color = Color.White,
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(
                imageVector = SamsungIcons.Check,
                contentDescription = "Selected",
                tint = Color(0xFF1A1A1D),
                modifier = Modifier.size(15.dp),
            )
        }
    }
}
