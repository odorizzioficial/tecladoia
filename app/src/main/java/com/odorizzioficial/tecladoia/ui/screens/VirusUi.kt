package com.odorizzioficial.tecladoia.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.odorizzioficial.tecladoia.R
import com.odorizzioficial.tecladoia.data.VirusScan
import kotlinx.coroutines.launch

/** Configuracao do verificador de virus: explica, leva ao site da chave e guarda a chave (cifrada). */
@Composable
fun VirusSection() {
    val context = LocalContext.current
    val store = remember { VirusScan.store(context) }
    var saved by remember { mutableStateOf(store.hasApiKey()) }
    var masked by remember { mutableStateOf(store.maskedApiKey()) }
    var input by remember { mutableStateOf("") }
    var test by remember { mutableStateOf<Int?>(null) }
    var testing by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    fun runTest(k: String) {
        testing = true; test = null
        scope.launch {
            test = VirusScan.testKey(k)
            testing = false
        }
    }

    Column(Modifier.padding(16.dp)) {
        Text(stringResource(R.string.kb_virus_desc), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(
            stringResource(R.string.kb_virus_steps), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp)
        )
        Row {
            TextButton(onClick = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(VirusScan.SIGNUP_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }) { Text(stringResource(R.string.kb_virus_site_signup)) }
            TextButton(onClick = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(VirusScan.KEY_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }) { Text(stringResource(R.string.kb_virus_site_key)) }
        }
        Row {
            TextButton(
                enabled = !testing && (saved || input.isNotBlank()),
                onClick = { runTest(input.ifBlank { store.readApiKey() }) }
            ) { Text(stringResource(R.string.kb_virus_test)) }
        }
        val t = test
        if (testing || t != null) {
            Text(
                stringResource(
                    when {
                        testing -> R.string.kb_virus_test_running
                        t == 200 -> R.string.kb_virus_test_ok
                        t == 401 || t == 403 -> R.string.kb_virus_test_bad
                        t == -1 -> R.string.kb_virus_test_net
                        else -> R.string.kb_virus_test_other
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = if (t == 200) androidx.compose.ui.graphics.Color(0xFF2E9E5B) else MaterialTheme.colorScheme.onSurface
            )
        }
        if (saved) {
            Text(
                stringResource(R.string.kb_virus_saved) + "  " + masked,
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface
            )
            TextButton(onClick = { store.clearApiKey(); saved = false; masked = "" }) {
                Text(stringResource(R.string.kb_virus_remove))
            }
        } else {
            OutlinedTextField(
                value = input, onValueChange = { input = it }, singleLine = true,
                label = { Text(stringResource(R.string.kb_virus_key_label)) },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            TextButton(
                enabled = input.trim().length >= 20,
                onClick = {
                    val k = input.trim()
                    store.saveApiKey(k)
                    saved = store.hasApiKey(); masked = store.maskedApiKey(); input = ""
                    // Ja confere na hora se a chave funciona.
                    runTest(k)
                }
            ) { Text(stringResource(R.string.kb_virus_save)) }
        }
    }
}
