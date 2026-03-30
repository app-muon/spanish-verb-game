package com.example.spanishconjugation.ui.game

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun ExitConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Leave this test?") },
        text = { Text("Your progress in this test will be lost.") },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text("Leave")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Stay")
            }
        }
    )
}
