package com.example.expressivelauncher.ui.settings

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.expressivelauncher.data.Diagnostics

@Composable
internal fun DiagnosticsPage() {
    val context = LocalContext.current
    var report by remember { mutableStateOf(Diagnostics.report(context)) }
    var finding by remember { mutableStateOf(Diagnostics.isFinding(context)) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        Diagnostics.reading = true
        com.example.expressivelauncher.data.CompileStatus.refresh()
        onDispose { Diagnostics.reading = false }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                report = Diagnostics.report(context)
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report)
                context.startActivity(Intent.createChooser(send, null))
            }) { Text("Share") }
            OutlinedButton(onClick = { report = Diagnostics.report(context) }) { Text("Refresh") }
            OutlinedButton(onClick = {
                Diagnostics.clear(context)
                report = Diagnostics.report(context)
            }) { Text("Clear") }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            androidx.compose.material3.Switch(finding, onCheckedChange = {
                finding = it
                Diagnostics.setFinding(context, it)
                report = Diagnostics.report(context)
            })
            Text("Find causes", color = MaterialTheme.colorScheme.onSurface)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                com.example.expressivelauncher.data.SwipeTest.arm()
                report = Diagnostics.report(context)
            }) { Text("Swipe test") }
            Button(onClick = {
                com.example.expressivelauncher.data.DeepProfile.start()
                report = Diagnostics.report(context)
            }) { Text("Deep profile 30 s") }
        }
        Text(
            "Swipe test: tap it, press Home, then don't touch for about 90 seconds. Deep profile: tap it, press Home and use the launcher for 30 seconds. Then come back and Share.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SelectionContainer(Modifier) {
            Text(report, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
