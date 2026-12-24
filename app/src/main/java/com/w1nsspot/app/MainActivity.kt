package com.w1nsspot.app

import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.*
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var etTask: EditText
    private lateinit var tvStatus: TextView
    private lateinit var tvLog: TextView
    private lateinit var btnRecord: Button
    private lateinit var btnStop: Button
    private lateinit var btnSend: Button

    private var listening = false
    private val SERVER = "http://100.80.118.40:8080"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etTask = findViewById(R.id.etTask)
        tvStatus = findViewById(R.id.tvStatus)
        tvLog = findViewById(R.id.tvLog)
        btnRecord = findViewById(R.id.btnRecord)
        btnStop = findViewById(R.id.btnStop)
        btnSend = findViewById(R.id.btnSend)

        btnRecord.setOnClickListener { startListening() }
        btnStop.setOnClickListener { stopListening() }
        btnSend.setOnClickListener { sendTask() }

        pollStatus()
    }

    private fun startListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        try {
            startActivityForResult(intent, 100)
            listening = true
            btnRecord.isEnabled = false
            btnStop.isEnabled = true
            tvStatus.text = "Статус: слушаю..."
        } catch (e: Exception) {
            tvStatus.text = "Ошибка: ${e.message}"
        }
    }

    private fun stopListening() {
        listening = false
        btnRecord.isEnabled = true
        btnStop.isEnabled = false
        tvStatus.text = "Статус: остановлено"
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
        listening = false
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
                val reader = BufferedReader(InputStreamReader(conn.inputStream))
                val response = reader.readText()
                runOnUiThread {
                    tvStatus.text = "Статус: HTTP $code"
                    appendLog("> $task\n< $response\n")
                }
            } catch (e: Exception) {
                runOnUiThread {
                    tvStatus.text = "Ошибка: ${e.message}"
                    appendLog("! ${e.message}\n")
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
                    runOnUiThread {
                        tvStatus.text = "Статус: $response"
                    }
                } catch (_: Exception) {
                    runOnUiThread {
                        tvStatus.text = "Статус: сервер недоступен"
                    }
                }
                Thread.sleep(5000)
            }
        }
    }

    private fun appendLog(text: String) {
        tvLog.append(text)
    }
}
