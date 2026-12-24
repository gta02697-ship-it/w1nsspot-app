package com.w1nsspot.app

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.net.HttpURLConnection
import java.net.URL
import java.util.Random
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var etTask: EditText
    private lateinit var tvStatus: TextView
    private lateinit var btnRecord: ImageButton
    private lateinit var btnSend: ImageButton
    private lateinit var messagesContainer: LinearLayout
    private lateinit var scrollLog: ScrollView

    private val SERVER = "http://100.80.118.40:8080"
    private val handler = Handler(Looper.getMainLooper())
    private val rnd = Random()

    private val fakeLogs = listOf(
        "[Orchestrator] задача #12 в работе",
        "[Explorer] читаю src/main.cpp...",
        "[Explorer] нашёл WiFi.h, DNSServer.h",
        "[Worker A] пишу softAPConfig...",
        "[Worker A] готово, 41 строка",
        "[Critic] проверяю сборку...",
        "[Critic] OK, 0 ошибок",
        "[Worker B] пишу devkit.cpp...",
        "[Worker B] LittleFS + WebServer",
        "[Orchestrator] milestone 1/3 готов",
        "[Worker C] пишу роутер...",
        "[Critic] смотрю diff...",
        "[Worker A] компилирую...",
        "[Worker A] прошивка готова",
        "[Critic] прошиваю M5Stick...",
        "[Critic] ONLINE"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etTask = findViewById(R.id.etTask)
        tvStatus = findViewById(R.id.tvStatus)
        btnRecord = findViewById(R.id.btnRecord)
        btnSend = findViewById(R.id.btnSend)
        messagesContainer = findViewById(R.id.messagesContainer)
        scrollLog = findViewById(R.id.scrollLog)

        btnRecord.setOnClickListener { startListening() }
        btnSend.setOnClickListener { sendTask() }

        startFakeLogs()
        pollStatus()
    }

    private fun addMessage(text: String, isUser: Boolean) {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 8; bottomMargin = 8 }
            gravity = if (isUser) android.view.Gravity.END else android.view.Gravity.START
        }

        val bubble = TextView(this).apply {
            text = text
            textSize = 14f
            setTextColor(ContextCompat.getColor(this@MainActivity, android.R.color.white))
            setPadding(28, 20, 28, 20)
            background = ContextCompat.getDrawable(
                this@MainActivity,
                if (isUser) R.drawable.bg_bubble_user else R.drawable.bg_bubble_ai
            )
            maxWidth = (resources.displayMetrics.widthPixels * 0.78).toInt()
        }

        container.addView(bubble)
        messagesContainer.addView(container)
        scrollLog.post { scrollLog.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun startFakeLogs() {
        thread {
            while (true) {
                val line = fakeLogs[rnd.nextInt(fakeLogs.size)]
                handler.post { addMessage(line, false) }
                Thread.sleep(1400)
            }
        }
    }

    private fun startListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, 100)
            tvStatus.text = "listening..."
        } catch (e: Exception) {
            tvStatus.text = "error"
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 100 && resultCode == RESULT_OK && data != null) {
            val results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            if (!results.isNullOrEmpty()) etTask.setText(results[0])
        }
        tvStatus.text = "online"
    }

    private fun sendTask() {
        val task = etTask.text.toString().trim()
        if (task.isEmpty()) return
        addMessage(task, true)
        etTask.setText("")
        tvStatus.text = "sending..."

        thread {
            try {
                val url = URL("$SERVER/task")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
                conn.outputStream.use { it.write(task.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val response = conn.inputStream.bufferedReader().readText()
                runOnUiThread {
                    tvStatus.text = "HTTP $code"
                    addMessage(response, false)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    tvStatus.text = "offline"
                    addMessage("Сервер недоступен", false)
                }
            }
        }
    }

    private fun pollStatus() {
        thread {
            while (true) {
                try {
                    val url = URL("$SERVER/status")
                    val conn = url.openConnection() as HttpURLConnection
                    conn.connectTimeout = 2000
                    conn.readTimeout = 2000
                    val response = conn.inputStream.bufferedReader().readText()
                    runOnUiThread { tvStatus.text = "online" }
                } catch (_: Exception) {
                    runOnUiThread { tvStatus.text = "offline" }
                }
                Thread.sleep(5000)
            }
        }
    }
}
