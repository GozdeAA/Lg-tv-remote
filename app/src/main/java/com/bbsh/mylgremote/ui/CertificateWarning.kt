package com.bbsh.mylgremote.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Shown when the TV's certificate no longer matches the one pinned at pairing time. */
@Composable
fun CertificateWarning(onRepair: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("TV certificate changed", style = MaterialTheme.typography.titleSmall)
            Text(
                "The TV's security certificate changed. This happens after some TV updates; " +
                    "if you didn't update the TV, someone may be impersonating it. " +
                    "The app won't connect until you pair again.",
                style = MaterialTheme.typography.bodySmall,
            )
            Button(
                onClick = onRepair,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) { Text("Re-pair") }
        }
    }
}
