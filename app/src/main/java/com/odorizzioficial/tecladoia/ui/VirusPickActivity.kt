package com.odorizzioficial.tecladoia.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.odorizzioficial.tecladoia.data.VirusScan

/** Tela invisivel: abre o seletor de arquivos para o teclado (um teclado nao consegue abrir sozinho). */
class VirusPickActivity : ComponentActivity() {
    private val pick = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            // Garante a leitura do arquivo depois que esta tela fechar.
            runCatching { contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            VirusScan.scanFile(applicationContext, uri)
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) pick.launch(arrayOf("*/*"))
    }
}
