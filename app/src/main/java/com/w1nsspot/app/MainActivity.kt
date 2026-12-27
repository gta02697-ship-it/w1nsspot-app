package com.w1nsspot.app

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.view.Gravity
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
    private lateinit var chipLogs: TextView
    private lateinit var chipAction: TextView
    private lateinit var messagesContainer: LinearLayout
    private lateinit var scrollLog: ScrollView

    private val SERVER = "http://100.80.118.40:8080"
    private val handler = Handler(Looper.getMainLooper())
    private val rnd = Random()
    @Volatile private var fakeLogThread: Thread? = null
    @Volatile private var statusThread: Thread? = null

    private var logsEnabled = true
    private var actionsEnabled = false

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
        chipLogs = findViewById(R.id.chipLogs)
        chipAction = findViewById(R.id.chipAction)
        messagesContainer = findViewById(R.id.messagesContainer)
        scrollLog = findViewById(R.id.scrollLog)

        btnRecord.setOnClickListener { startListening() }
        btnSend.setOnClickListener { sendTask() }

        chipLogs.setOnClickListener {
            logsEnabled = !logsEnabled
            chipLogs.background = ContextCompat.getDrawable(
                this, if (logsEnabled) R.drawable.bg_chip_active else R.drawable.bg_chip
            )
            chipLogs.setTextColor(if (logsEnabled) 0xFF6FA0FF.toInt() else 0xFFD8D8DF.toInt())
        }

        chipAction.setOnClickListener {
            actionsEnabled = !actionsEnabled
            chipAction.background = ContextCompat.getDrawable(
                this, if (actionsEnabled) R.drawable.bg_chip_active else R.drawable.bg_chip
            )
            chipAction.setTextColor(if (actionsEnabled) 0xFF6FA0FF.toInt() else 0xFFD8D8DF.toInt())
        }

        startFakeLogs()
        pollStatus()
    }

    private fun addMessage(text: String, isUser: Boolean) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = 8
        lp.bottomMargin = 8
        row.layoutParams = lp
        row.gravity = if (isUser) Gravity.END else Gravity.START

        val bubble = TextView(this)
        bubble.text = text
        bubble.textSize = 14f
        bubble.setTextColor(ContextCompat.getColor(this, android.R.color.white))
        bubble.setPadding(28, 20, 28, 20)
        bubble.background = ContextCompat.getDrawable(
            this,
            if (isUser) R.drawable.bg_bubble_user else R.drawable.bg_bubble_ai
        )
        bubble.maxWidth = (resources.displayMetrics.widthPixels * 0.78).toInt()

        row.addView(bubble)
        messagesContainer.addView(row)
        scrollLog.post { scrollLog.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun startFakeLogs() {
        fakeLogThread = thread(name = "w1nsspot-demo-logs") {
            while (!Thread.currentThread().isInterrupted) {
                if (logsEnabled) {
                    val line = fakeLogs[rnd.nextInt(fakeLogs.size)]
                    handler.post { addMessage(line, false) }
                }
                try {
                    Thread.sleep(1400)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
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
                conn.connectTimeout = 5000
                conn.readTimeout = 10000
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
                conn.outputStream.use { it.write(task.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val responseStream = if (code in 200..299) conn.inputStream else conn.errorStream
                val response = responseStream?.bufferedReader()?.use { it.readText() } ?: "HTTP $code"
                conn.disconnect()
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
        statusThread = thread(name = "w1nsspot-status-poll") {
            while (!Thread.currentThread().isInterrupted) {
                try {
                    val url = URL("$SERVER/status")
                    val conn = url.openConnection() as HttpURLConnection
                    conn.connectTimeout = 2000
                    conn.readTimeout = 2000
                    val code = conn.responseCode
                    conn.disconnect()
                    runOnUiThread { tvStatus.text = if (code in 200..299) "online" else "HTTP $code" }
                } catch (_: Exception) {
                    runOnUiThread { tvStatus.text = "offline" }
                }
                try {
                    Thread.sleep(5000)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
        }
    }

    override fun onDestroy() {
        fakeLogThread?.interrupt()
        statusThread?.interrupt()
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
