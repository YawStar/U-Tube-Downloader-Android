package com.yawstar.utubedownloader

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/**
 * Patch 115: the bottom sheet of the app. The screen is not rebuilt when the phone is rotated (Patch 114), but the window of a
 * Material bottom sheet keeps the size it had when it opened (a narrow sheet on the left in landscape). Opening a new sheet window
 * when the orientation changes fixes that; everything the sheet shows is kept by the screen, so nothing is lost.
 * The sheet may also grow as wide as the screen in landscape (the default stops at 640dp).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(onDismissRequest: () -> Unit, skipPartiallyExpanded: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val orientation = LocalConfiguration.current.orientation
    key(orientation) {
        ModalBottomSheet(onDismissRequest = onDismissRequest,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = skipPartiallyExpanded),
            sheetMaxWidth = 2000.dp, content = content)
    }
}
