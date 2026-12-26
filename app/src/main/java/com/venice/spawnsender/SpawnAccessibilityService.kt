package com.venice.spawnsender

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class SpawnAccessibilityService : AccessibilityService() {

    companion object {
        var instance: SpawnAccessibilityService? = null
            private set

        private const val TICK_MS = 350L

        private val SEND_LABELS = listOf(
            "send", "enviar", "enviar mensaje", "send message", "senden", "envoyer",
            "invia", "versturen", "enviar agora", "send now", "ir", "go"
        )
    }

    private enum class Phase { IDLE, WAIT_FIELD, WAIT_SEND, COOLDOWN }

    private val handler = Handler(Looper.getMainLooper())
    private var config: SpawnConfig? = null
    private var running = false
    private var sent = 0
    private var phase = Phase.IDLE
    private var cooldownUntil = 0L
    private var overlayView: View? = null
    private var overlayText: TextView? = null

    override fun onServiceConnected() {
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        stop()
        instance = null
        super.onDestroy()
    }

    fun start(cfg: SpawnConfig) {
        stop()
        config = cfg
        sent = 0
        running = true
        phase = Phase.WAIT_FIELD
        showOverlay(cfg)
        launchTarget(cfg.packageName)
        handler.postDelayed(tick, 1200L)
    }

    fun stop() {
        running = false
        phase = Phase.IDLE
        handler.removeCallbacks(tick)
        hideOverlay()
    }

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            runCatching { step() }
            if (running) handler.postDelayed(this, TICK_MS)
        }
    }

    private fun step() {
        val cfg = config ?: return
        if (sent >= cfg.count) {
            finishAll()
            return
        }

        val now = System.currentTimeMillis()

        if (phase == Phase.COOLDOWN) {
            if (now >= cooldownUntil) phase = Phase.WAIT_FIELD
            return
        }

        val root = rootInActiveWindow ?: return
        val field = findEditable(root)

        when (phase) {
            Phase.WAIT_FIELD -> {
                if (field == null) return
                if (field.text?.toString()?.trim() == cfg.message.trim()) {
                    phase = Phase.WAIT_SEND
                    return
                }
                setText(field, cfg.message)
                phase = Phase.WAIT_SEND
            }

            Phase.WAIT_SEND -> {
                if (field == null) return
                if (field.text?.toString().isNullOrBlank()) return

                val button = findSendButton(root)
                val clicked = if (button != null) clickNode(button) else tryImeSend(field)

                if (clicked) {
                    sent++
                    updateOverlay()
                    phase = Phase.COOLDOWN
                    cooldownUntil = now + cfg.delayMs
                }
            }

            else -> Unit
        }
    }

    private fun finishAll() {
        val total = sent
        stop()
        toast("Listo: $total mensaje(s) enviados")
    }

    private fun launchTarget(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg) ?: run {
            toast("No se pudo abrir la app destino")
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        runCatching { startActivity(intent) }
    }

    private fun findEditable(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var guard = 0
        while (queue.isNotEmpty() && guard++ < 5000) {
            val node = queue.removeFirst()
            if (node.isEditable && node.isVisibleToUser && node.isEnabled) return node
            for (i in 0 until node.childCount) node.getChild(i)?.let { queue.add(it) }
        }
        return null
    }

    private fun findSendButton(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var guard = 0
        var byId: AccessibilityNodeInfo? = null

        while (queue.isNotEmpty() && guard++ < 5000) {
            val node = queue.removeFirst()
            val id = node.viewIdResourceName.orEmpty().lowercase()
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            val text = node.text?.toString()?.lowercase().orEmpty()

            if (node.isVisibleToUser) {
                if (SEND_LABELS.any { it == desc || it == text }) return node
                if (byId == null && id.contains("send") && node.isClickable) byId = node
            }
            for (i in 0 until node.childCount) node.getChild(i)?.let { queue.add(it) }
        }
        return byId
    }

    private fun clickNode(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth++ < 6) {
            if (current.isClickable && current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            current = current.parent
        }
        return false
    }

    private fun setText(node: AccessibilityNodeInfo, text: String) {
        val args = Bundle()
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        if (!node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
            node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        }
    }

    private fun tryImeSend(node: AccessibilityNodeInfo): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
    }

    private fun showOverlay(cfg: SpawnConfig) {
        hideOverlay()
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager

        val container = LinearLayout(this)
        container.orientation = LinearLayout.HORIZONTAL
        container.gravity = Gravity.CENTER_VERTICAL
        container.setPadding(dp(16), dp(10), dp(10), dp(10))
        container.background = GradientDrawable().apply {
            cornerRadius = dp(18).toFloat()
            setColor(Color.parseColor("#EE101A28"))
            setStroke(dp(1), Color.parseColor("#4F8CFF"))
        }

        val label = TextView(this)
        label.setTextColor(Color.parseColor("#E6EDF7"))
        label.textSize = 13f
        label.text = "0/${cfg.count} · ${cfg.appLabel}"
        container.addView(label)
        overlayText = label

        val stopButton = Button(this)
        stopButton.text = "Detener"
        stopButton.textSize = 12f
        stopButton.setPadding(dp(10), 0, dp(10), 0)
        stopButton.setOnClickListener { stop() }
        container.addView(stopButton)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        params.y = dp(90)

        runCatching { wm.addView(container, params) }
        overlayView = container
    }

    private fun updateOverlay() {
        val cfg = config ?: return
        overlayText?.text = "$sent/${cfg.count} · ${cfg.appLabel}"
    }

    private fun hideOverlay() {
        val view = overlayView ?: return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        runCatching { wm.removeView(view) }
        overlayView = null
        overlayText = null
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }
}
