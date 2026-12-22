package com.zenflow.app.ui.theme

import android.app.TimePickerDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

@Composable
fun TimeButton(label: String, time: String, modifier: Modifier = Modifier, onPick: (String) -> Unit) {
    val context = LocalContext.current
    OutlinedButton(
        modifier = modifier,
        onClick = {
            TimePickerDialog(context, { _, hour, minute ->
                onPick(String.format(Locale.ROOT, "%02d:%02d", hour, minute))
            }, time.substringBefore(':').toInt(), time.substringAfter(':').toInt(), true).show()
        }
    ) { Text("$label  $time") }
}
