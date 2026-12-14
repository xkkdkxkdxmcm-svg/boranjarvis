
package com.boran.jarvis

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.text.InputType
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private val executor = Executors.newSingleThreadExecutor()

    private lateinit var apiKeyInput: EditText
    private lateinit var modelInput: EditText
    private lateinit var commandInput: EditText
    private lateinit var statusText: TextView
    private lateinit var resultText: TextView

    private var pendingActions = JSONArray()

    private val preferences by lazy {
        getSharedPreferences("jarvis_settings", MODE_PRIVATE)
    }

    private val blue = Color.rgb(0, 190, 255)
    private val background = Color.rgb(10, 15, 27)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        buildInterface()
        loadSettings()
        updateServiceStatus()
    }

    private fun buildInterface() {

        val scroll = ScrollView(this)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 28)
            setBackgroundColor(background)
        }

        scroll.addView(layout)
        setContentView(scroll)

        val title = TextView(this).apply {
            text = "BORAN JARVIS"
            textSize = 30f
            setTextColor(blue)
            gravity = Gravity.CENTER
        }

        layout.addView(title)

        val subtitle = TextView(this).apply {
            text = "AKILLI ERİŞİLEBİLİRLİK ASİSTANI"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.LTGRAY)
        }

        layout.addView(subtitle)

        addSpace(layout, 25)

        addHeading(layout, "OPENROUTER BAĞLANTISI")

        apiKeyInput = EditText(this).apply {
            hint = "OpenRouter API anahtarını yapıştır"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            inputType =
                InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
            setBackgroundColor(Color.rgb(28, 38, 55))
            setPadding(15, 12, 15, 12)
        }

        layout.addView(apiKeyInput, matchParams())

        modelInput = EditText(this).apply {
            hint = "Model: openrouter/free"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setSingleLine(true)
            setBackgroundColor(Color.rgb(28, 38, 55))
            setPadding(15, 12, 15, 12)
        }

        layout.addView(modelInput, matchParams())

        addButton(
            layout,
            "API BİLGİLERİNİ KAYDET"
        ) {
            saveSettings()
            showMessage("API bilgileri kaydedildi.")
        }

        addSpace(layout, 20)

        addHeading(layout, "ERİŞİLEBİLİRLİK İZNİ")

        statusText = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.YELLOW)
            setPadding(5, 12, 5, 12)
        }

        layout.addView(statusText)

        addButton(
            layout,
            "EKRAN KONTROL İZNİNİ AÇ"
        ) {
            startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            )
        }

        addButton(
            layout,
            "İZİN DURUMUNU KONTROL ET"
        ) {
            updateServiceStatus()
        }

        addSpace(layout, 20)

        addHeading(layout, "JARVIS KOMUT MERKEZİ")

        commandInput = EditText(this).apply {
            hint = "Örnek: ZArchiver uygulamasını aç."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            minLines = 3
            gravity = Gravity.TOP
            setPadding(15, 15, 15, 15)
            setBackgroundColor(Color.rgb(28, 38, 55))
        }

        layout.addView(
            commandInput,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                120
            )
        )

        addButton(
            layout,
            "YAPAY ZEKÂ İLE PLAN OLUŞTUR"
        ) {
            createPlan()
        }

        addSpace(layout, 15)

        addHeading(layout, "YAPAY ZEKÂ YANITI")

        resultText = TextView(this).apply {
            text = "Jarvis hazır. Önce API bilgilerini gir."
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(15, 15, 15, 15)
            setBackgroundColor(Color.rgb(22, 31, 46))
        }

        layout.addView(resultText, matchParams())

        addSpace(layout, 15)

        addButton(
            layout,
            "PLANI ONAYLA VE ÇALIŞTIR"
        ) {
            approveAndExecute()
        }

        addButton(
            layout,
            "PLANI İPTAL ET"
        ) {
            pendingActions = JSONArray()
            resultText.text = "Bekleyen plan iptal edildi."
        }

        addSpace(layout, 20)

        addHeading(layout, "GÜVENLİK")

        val security = TextView(this).apply {
            text = """
                • İşlemler kullanıcı onayıyla başlatılır.
                • Silme ve diğer yıkıcı işlemler desteklenmez.
                • API anahtarını kimseyle paylaşma.
                • Ekran metinleri OpenRouter modeline gönderilir.
                • Bazı uygulamalar erişilebilirlik ağacını gizleyebilir.
            """.trimIndent()

            textSize = 13f
            setTextColor(Color.LTGRAY)
        }

        layout.addView(security)
    }

    private fun createPlan() {

        val key = apiKeyInput.text.toString().trim()
        val model = modelInput.text.toString().trim()
        val command = commandInput.text.toString().trim()

        if (key.isEmpty()) {
            showMessage("Önce API anahtarını gir.")
            return
        }

        if (model.isEmpty()) {
            showMessage("Model adını gir.")
            return
        }

        if (command.isEmpty()) {
            showMessage("Bir komut yaz.")
            return
        }

        val service =
            JarvisAccessibilityService.instance

        if (service == null) {
            showMessage(
                "Önce erişilebilirlik hizmetini etkinleştir."
            )
            return
        }

        saveSettings()

        resultText.text =
            "Jarvis ekranı inceliyor ve plan oluşturuyor..."

        executor.execute {

            try {
                val screen = service.readScreen()

                val response = OpenRouterClient.ask(
                    key,
                    model,
                    screen,
                    command
                )

                val json = JSONObject(response)

                val reply = json.optString(
                    "reply",
                    "Plan hazır."
                )

                val actions = json.optJSONArray("actions")
                    ?: JSONArray()

                runOnUiThread {

                    pendingActions = actions

                    val output = StringBuilder()
                    output.append(reply)
                    output.append("\n\nPLAN:\n")

                    for (i in 0 until actions.length()) {
                        output.append(i + 1)
                            .append(". ")
                            .append(actions.getJSONObject(i).toString())
                            .append("\n")
                    }

                    if (actions.length() == 0) {
                        output.append(
                            "\nÇalıştırılacak işlem bulunamadı."
                        )
                    } else {
                        output.append(
                            "\nİşlemleri kontrol et. " +
                            "Uygunsa onay düğmesine bas."
                        )
                    }

                    resultText.text = output.toString()
                }

            } catch (e: Exception) {

                runOnUiThread {
                    resultText.text =
                        "Yapay zekâ bağlantı hatası:\n${e.message}"
                }
            }
        }
    }

    private fun approveAndExecute() {

        if (pendingActions.length() == 0) {
            showMessage("Onaylanacak bir plan yok.")
            return
        }

        val service =
            JarvisAccessibilityService.instance

        if (service == null) {
            showMessage("Erişilebilirlik izni etkin değil.")
            return
        }

        val actions = pendingActions
        pendingActions = JSONArray()

        resultText.text = "Jarvis işlemleri gerçekleştiriyor..."

        service.executeActions(actions) { message ->

            runOnUiThread {
                resultText.append("\n$message")
            }
        }
    }

    private fun saveSettings() {

        preferences.edit()
            .putString(
                "api_key",
                apiKeyInput.text.toString().trim()
            )
            .putString(
                "model",
                modelInput.text.toString().trim()
            )
            .apply()
    }

    private fun loadSettings() {

        apiKeyInput.setText(
            preferences.getString("api_key", "")
        )

        modelInput.setText(
            preferences.getString(
                "model",
                "openrouter/free"
            )
        )
    }

    private fun updateServiceStatus() {

        val enabled = JarvisAccessibilityService.instance != null

        statusText.text =
            if (enabled) {
                "● JARVIS EKRAN KONTROLÜ AKTİF"
            } else {
                "● EKRAN KONTROLÜ KAPALI"
            }

        statusText.setTextColor(
            if (enabled) Color.GREEN else Color.YELLOW
        )
    }

    private fun addHeading(
        layout: LinearLayout,
        text: String
    ) {
        val view = TextView(this).apply {
            this.text = text
            textSize = 15f
            setTextColor(blue)
            setPadding(0, 8, 0, 10)
        }

        layout.addView(view)
    }

    private fun addButton(
        layout: LinearLayout,
        text: String,
        action: () -> Unit
    ) {

        val button = Button(this).apply {
            this.text = text
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(0, 100, 165))
            setOnClickListener {
                action()
            }
        }

        layout.addView(
            button,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 7
                bottomMargin = 7
            }
        )
    }

    private fun addSpace(
        layout: LinearLayout,
        height: Int
    ) {
        val space = View(this)
        layout.addView(
            space,
            LinearLayout.LayoutParams(1, height)
        )
    }

    private fun matchParams() =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = 10
        }

    private fun showMessage(message: String) {
        Toast.makeText(
            this,
            message,
            Toast.LENGTH_LONG
        ).show()
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}
