package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.screens.catalog.BrandIndigo
import com.example.ui.screens.catalog.DarkText

/**
 * Compact square toggle button for switching product grid column counts (e.g. 2-column <-> 3-column).
 * Shared across Catalogue and Billing screens to ensure a consistent, recognizable control.
 */
@Composable
fun GridColumnToggleButton(
    gridColumns: Int,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "grid_column_toggle"
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        shadowElevation = 0.5.dp,
        modifier = modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onToggle() }
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(
                imageVector = Icons.Default.GridView,
                contentDescription = "Toggle Grid Columns (${if (gridColumns == 2) "Switch to 3 Columns" else "Switch to 2 Columns"})",
                tint = if (gridColumns == 3) BrandIndigo else DarkText,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}
