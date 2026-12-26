package com.venice.spawnsender

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var statusService: TextView
    private lateinit var txtApp: TextView
    private lateinit var etMessage: EditText
    private lateinit var etCount: EditText
    private lateinit var etDelay: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusService = findViewById(R.id.statusService)
        txtApp = findViewById(R.id.txtApp)
        etMessage = findViewById(R.id.etMessage)
        etCount = findViewById(R.id.etCount)
        etDelay = findViewById(R.id.etDelay)

        findViewById<Button>(R.id.btnService).setOnClickListener { showEnableDialog() }

        findViewById<Button>(R.id.btnPick).setOnClickListener {
            startActivity(Intent(this, AppPickerActivity::class.java))
        }

        findViewById<Button>(R.id.btnStart).setOnClickListener { startSpawn() }

        findViewById<Button>(R.id.btnStop).setOnClickListener {
            SpawnAccessibilityService.instance?.stop()
            toast("Detenido")
        }
    }

    override fun onResume() {
        super.onResume()
        refreshServiceStatus()
        refreshTarget()
    }

    private fun refreshServiceStatus() {
        if (isAccessibilityEnabled()) {
            statusService.text = "Servicio de accesibilidad: ACTIVO"
            statusService.setTextColor(getColor(R.color.accent))
        } else {
            statusService.text = "Servicio de accesibilidad: DESACTIVADO"
            statusService.setTextColor(getColor(R.color.muted))
        }
    }

    private fun refreshTarget() {
        val target = Prefs.target(this)
        txtApp.text = target?.second ?: "Ninguna seleccionada"
    }

    private fun startSpawn() {
        val target = Prefs.target(this)
        if (target == null) {
            toast("Elige una app primero")
            return
        }
        val message = etMessage.text.toString()
        if (message.isBlank()) {
            toast("Escribe un mensaje")
            return
        }
        val count = etCount.text.toString().toIntOrNull()?.coerceIn(1, 9999) ?: 1
        val delay = etDelay.text.toString().toLongOrNull()?.coerceIn(300, 60_000) ?: 1500

        if (!isAccessibilityEnabled() || SpawnAccessibilityService.instance == null) {
            showEnableDialog()
            return
        }

        SpawnAccessibilityService.instance?.start(
            SpawnConfig(target.first, target.second, message, count, delay)
        )
        toast("Abriendo ${target.second}… abre el chat")
    }

    private fun showEnableDialog() {
        AlertDialog.Builder(this)
            .setTitle("Activar accesibilidad")
            .setMessage("Abre Ajustes > Accesibilidad > Apps instaladas > Spawn Sender y actívalo. Sin esto la app no puede escribir ni pulsar Enviar.")
            .setPositiveButton("Abrir ajustes") { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun isAccessibilityEnabled(): Boolean {
        val expected = ComponentName(this, SpawnAccessibilityService::class.java)
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabled)
        while (splitter.hasNext()) {
            if (ComponentName.unflattenFromString(splitter.next()) == expected) return true
        }
        return false
    }

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }
}
