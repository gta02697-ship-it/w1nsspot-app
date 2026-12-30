package com.w1nsspot.cpf906boot

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 48, 32, 32)
        }
        layout.addView(TextView(this).apply {
            text = "CPF906 — автозапуск W1NSSPOT\n\nНажми кнопку один раз, чтобы проверить и разрешить root-доступ. После этого приложение будет запускать сервер при каждой полной загрузке Android."
            textSize = 18f
        })
        layout.addView(Button(this).apply {
            text = "Разрешить root и проверить"
            setOnClickListener {
                BootRunner.start()
                text = "Команда запуска отправлена. Проверь журнал на роутере."
            }
        })
        setContentView(layout)
    }
}
