package com.example.expressivelauncher.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** A bottom sheet that is one pane of soft light glass in Hyper, and a normal sheet otherwise. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoftSheet(onDismissRequest: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    if (!softGlassOn()) {
        ModalBottomSheet(onDismissRequest = onDismissRequest, content = content)
        return
    }
    val color = BottomSheetDefaults.ContainerColor
    ModalBottomSheet(onDismissRequest = onDismissRequest, containerColor = softColor(color), dragHandle = null) {
        Column(Modifier.fillMaxWidth().softGlass(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), color, blur = false)) {
            Box(Modifier.align(Alignment.CenterHorizontally)) { BottomSheetDefaults.DragHandle() }
            content()
        }
    }
}
