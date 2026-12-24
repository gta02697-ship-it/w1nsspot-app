package com.w1nsspot.app

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.drawerlayout.widget.DrawerLayout
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Random
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var etTask: EditText
    private lateinit var tvStatus: TextView
    private lateinit var tvLog: TextView
    private lateinit var btnRecord: Button
    private lateinit var btnStop: Button
    private lateinit var btnSend: Button
    private lateinit var drawer: DrawerLayout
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
        "[Explorer] проверяю data/index.html",
        "[Worker C] пишу роутер...",
        "[Critic] смотрю diff...",
        "[Orchestrator] задача #13 в очереди",
        "[Worker A] компилирую...",
        "[Worker A] прошивка готова",
        "[Critic] прошиваю M5Stick...",
        "[Critic] ONLINE",
        "[Orchestrator] ждём ответа от ноутбука 3",
        "[Worker B] читаю flash_addresses.md",
        "[Worker B] 0x310000 — LittleFS",
        "[Explorer] ищу зависимости...",
        "[Critic] ревью пройдено",
        "[Orchestrator] передаю задачу ноутбуку 5"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etTask = findViewById(R.id.etTask)
        tvStatus = findViewById(R.id.tvStatus)
        tvLog = findViewById(R.id.tvLog)
        btnRecord = findViewById(R.id.btnRecord)
        btnStop = findViewById(R.id.btnStop)
        btnSend = findViewById(R.id.btnSend)
        drawer = findViewById(R.id.drawerLayout)
        scrollLog = findViewById(R.id.scrollLog)

        val btnMenu = findViewById<ImageButton>(R.id.btnMenu)
        btnMenu.setOnClickListener { drawer.openDrawer(findViewById(R.id.drawerPanel)) }

        btnRecord.setOnClickListener { startListening() }
        btnStop.setOnClickListener {
            btnRecord.isEnabled = true
            btnStop.isEnabled = false
            tvStatus.text = "Статус: остановлено"
        }
        btnSend.setOnClickListener { sendTask() }

        findViewById<Button>(R.id.btnMenuStatus).setOnClickListener {
            drawer.closeDrawers()
            tvStatus.text = "Статус: сервер недоступен"
        }
        findViewById<Button>(R.id.btnMenuLogs).setOnClickListener {
            drawer.closeDrawers()
        }
        findViewById<Button>(R.id.btnMenuSettings).setOnClickListener {
            drawer.closeDrawers()
        }
        findViewById<Button>(R.id.btnMenuAbout).setOnClickListener {
            drawer.closeDrawers()
            tvStatus.text = "Статус: W1NSSPOT v1.0"
        }

        startFakeLogs()
        pollStatus()
    }

    private fun startFakeLogs() {
        thread {
            while (true) {
                val line = fakeLogs[rnd.nextInt(fakeLogs.size)]
                handler.post {
                    tvLog.append("$line\n")
                    scrollLog.post { scrollLog.fullScroll(ScrollView.FOCUS_DOWN) }
                }
                Thread.sleep(1200)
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
            btnRecord.isEnabled = false
            btnStop.isEnabled = true
            tvStatus.text = "Статус: слушаю..."
        } catch (e: Exception) {
            tvStatus.text = "Ошибка: ${e.message}"
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 100 && resultCode == RESULT_OK && data != null) {
            val results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            if (!results.isNullOrEmpty()) {
                etTask.setText(results[0])
            }
        }
        btnRecord.isEnabled = true
        btnStop.isEnabled = false
        tvStatus.text = "Статус: готово"
    }

    private fun sendTask() {
        val task = etTask.text.toString().trim()
        if (task.isEmpty()) {
            tvStatus.text = "Статус: пустая задача"
            return
        }
        tvStatus.text = "Статус: отправка..."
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
                    tvStatus.text = "Статус: HTTP $code"
                    tvLog.append("> $task\n< $response\n")
                }
            } catch (e: Exception) {
                runOnUiThread {
                    tvStatus.text = "Ошибка: ${e.message}"
                    tvLog.append("! ${e.message}\n")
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
                    runOnUiThread { tvStatus.text = "Статус: $response" }
                } catch (_: Exception) {
                    runOnUiThread { tvStatus.text = "Статус: сервер недоступен" }
                }
                Thread.sleep(5000)
            }
        }
    }
}
