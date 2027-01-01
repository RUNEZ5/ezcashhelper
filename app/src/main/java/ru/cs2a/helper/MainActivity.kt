package ru.cs2a.helper

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import org.json.JSONTokener

class MainActivity : AppCompatActivity() {
    private val site = "https://ezcash116.casino/"
    private val giveaways = "https://ezcash116.casino/giveaways"
    private val telegram = "https://t.me/+IYq2TNZ--fM2Mjc0"
    private val bg = Color.rgb(13, 16, 29)
    private val panel = Color.rgb(25, 31, 51)
    private val gold = Color.rgb(255, 190, 83)
    private val muted = Color.rgb(166, 174, 195)
    private lateinit var root: LinearLayout
    private var web: WebView? = null
    private var tokenDetected = false
    private var currentPromo = ""

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        tokenDetected = SecureTokenStore(this).exists()
        showHome()
    }

    private fun base(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(18, 18, 18, 12)
        setBackgroundColor(bg)
    }

    private fun text(value: String, size: Float = 14f, color: Int = Color.WHITE, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(2, 4, 2, 8)
        }

    private fun button(label: String, action: () -> Unit): Button = Button(this).apply {
        text = label
        isAllCaps = false
        setTextColor(Color.WHITE)
        setBackgroundTintList(android.content.res.ColorStateList.valueOf(panel))
        setOnClickListener { action() }
    }

    private fun heading(label: String): TextView = text(label, 25f, gold, true)

    private fun card(title: String, subtitle: String, actionLabel: String? = null, action: (() -> Unit)? = null) =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14, 12, 14, 10)
            setBackgroundColor(panel)
            addView(text(title, 17f, Color.WHITE, true))
            addView(text(subtitle, 13f, muted))
            if (actionLabel != null && action != null) addView(button(actionLabel, action))
        }

    private fun showHome() {
        web = null
        root = base()
        root.addView(heading("EZCASH HELPER"))
        root.addView(text("Промокоды и розыгрыши — в одном месте", 14f, muted))
        root.addView(card("Сайт EZCASH", "Авторизуйтесь в своём аккаунте. Сессия остаётся внутри приложения.", "Открыть сайт") { requestSessionConsent(site) })
        root.addView(card("Розыгрыши", "Список розыгрышей на официальной странице EZCASH.", "Открыть розыгрыши") { requestSessionConsent(giveaways) })
        root.addView(card("Промокоды", "Разбор Telegram-постов, копирование и подготовка к активации.", "Перейти к промокодам") { showPromos() })
        root.addView(card("Telegram EZCASH", "Источник промокодов и новостей.", "Открыть канал") { openExternal(telegram) })
        root.addView(card("Мониторинг Telegram", "Находит EZCASH-коды в уведомлениях Telegram. Доступ включается вручную в настройках Android.", "Настроить мониторинг") { enableTelegramMonitor() })
        root.addView(text(if (tokenDetected) "● Сессия сайта обнаружена и хранится локально" else "○ Войдите на сайт, чтобы приложение обнаружило сессию", 12f, if (tokenDetected) gold else muted))
        root.addView(card("Локальная сессия", "Токен авторизации не отправляется на сторонние серверы. Его можно удалить в любой момент.", "Удалить сохранённую сессию") { SecureTokenStore(this).clear(); tokenDetected = false; Toast.makeText(this, "Локальная сессия удалена", Toast.LENGTH_SHORT).show(); showHome() })
        root.addView(text("18+. Азартные игры связаны с риском зависимости. Играйте ответственно.", 11f, muted))
        setContentView(root)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun openSite(url: String) {
        root = base()
        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        nav.addView(button("Домой") { showHome() }, LinearLayout.LayoutParams(0, -2, 1f))
        nav.addView(button("Розыгрыши") { web?.loadUrl(giveaways) }, LinearLayout.LayoutParams(0, -2, 1f))
        nav.addView(button("Промо") { showPromos() }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(nav)
        val browser = WebView(this)
        web = browser
        browser.setBackgroundColor(Color.WHITE)
        browser.settings.javaScriptEnabled = true
        browser.settings.domStorageEnabled = true
        browser.settings.databaseEnabled = true
        browser.settings.javaScriptCanOpenWindowsAutomatically = false
        browser.webChromeClient = WebChromeClient()
        browser.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, pageUrl: String) {
                super.onPageFinished(view, pageUrl)
                if (Uri.parse(pageUrl).host == "ezcash116.casino" && getSharedPreferences("ezcash_app_settings", MODE_PRIVATE).getBoolean("session_capture_allowed", false)) captureOwnSession(view)
            }
        }
        root.addView(browser, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        browser.loadUrl(url)
    }

    private fun captureOwnSession(view: WebView) {
        val script = """
            (function() {
              const names = /token|auth|session|jwt/i;
              const found = [];
              for (const storage of [window.localStorage, window.sessionStorage]) {
                try {
                  for (let i=0; i<storage.length; i++) {
                    const k=storage.key(i), v=storage.getItem(k);
                    if (k && names.test(k) && v && v.length < 12000) found.push({source:'storage',name:k,value:v});
                  }
                } catch(e) {}
              }
              try {
                document.cookie.split(';').forEach(part => {
                  const p=part.trim().split('='), k=p.shift();
                  if (k && names.test(k)) found.push({source:'cookie',name:k,value:p.join('=')});
                });
              } catch(e) {}
              return JSON.stringify({origin:location.origin,items:found});
            })();
        """.trimIndent()
        view.evaluateJavascript(script) { result ->
            try {
                val decoded = JSONTokener(result ?: "null").nextValue() as? String ?: return@evaluateJavascript
                val data = JSONObject(decoded)
                if (data.optString("origin") != "https://ezcash116.casino") return@evaluateJavascript
                val items = data.optJSONArray("items") ?: return@evaluateJavascript
                if (items.length() > 0) {
                    SecureTokenStore(this).save(decoded)
                    tokenDetected = true
                }
            } catch (_: Exception) {
                // Never write session material to logs.
            }
        }
    }

    private fun showPromos() {
        web = null
        root = base()
        root.addView(heading("ПРОМОКОДЫ"))
        root.addView(text("Вставьте полный текст публикации из Telegram или используйте коды, найденные мониторингом.", 13f, muted))
        val savedCodes = getSharedPreferences(TelegramPromoListener.PREFS, MODE_PRIVATE)
            .getStringSet(TelegramPromoListener.CODES, emptySet())?.toList()?.sorted().orEmpty()
        if (savedCodes.isNotEmpty()) {
            root.addView(text("НАЙДЕННЫЕ В TELEGRAM", 13f, gold, true))
            savedCodes.forEach { code ->
                root.addView(card(code, "Найдено в уведомлении Telegram", "Копировать") {
                    val clip = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clip.setPrimaryClip(ClipData.newPlainText("EZCASH promo", code))
                    Toast.makeText(this, "Код скопирован", Toast.LENGTH_SHORT).show()
                })
            }
        }
        val input = EditText(this).apply {
            hint = "Текст поста EZCASH…"
            minLines = 7
            gravity = Gravity.TOP
            setTextColor(Color.WHITE)
            setHintTextColor(muted)
            setPadding(14, 12, 14, 12)
            setBackgroundColor(panel)
        }
        root.addView(input, LinearLayout.LayoutParams(-1, 0, 1f))
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(button("Найти промокоды") {
            results.removeAllViews()
            val source = input.text.toString()
            val codes = Regex("\\bEZ-[A-Z0-9]{4,12}-SH\\b", RegexOption.IGNORE_CASE)
                .findAll(source).map { it.value.uppercase() }.distinct().toList()
            if (codes.isEmpty()) results.addView(text("Коды EZCASH не найдены.", 13f, muted))
            codes.forEach { code ->
                results.addView(card(code, source.lines().firstOrNull { it.contains(code, true) }?.trim() ?: "Промокод найден") {
                    currentPromo = code
                    val clip = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clip.setPrimaryClip(ClipData.newPlainText("EZCASH promo", code))
                    Toast.makeText(this, "Код скопирован", Toast.LENGTH_SHORT).show()
                })
            }
            if (codes.isNotEmpty()) results.addView(button("Открыть сайт с выбранным кодом") {
                if (currentPromo.isBlank()) currentPromo = codes.first()
                val clip = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clip.setPrimaryClip(ClipData.newPlainText("EZCASH promo", currentPromo))
                requestSessionConsent(site)
                Toast.makeText(this, "Код скопирован. Вставьте его в форму на сайте.", Toast.LENGTH_LONG).show()
            })
        })
        root.addView(ScrollView(this).apply { addView(results) }, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(button("Назад") { showHome() })
        setContentView(root)
    }

    private fun enableTelegramMonitor() {
        AlertDialog.Builder(this)
            .setTitle("Мониторинг Telegram")
            .setMessage("Android попросит разрешить доступ к уведомлениям. Приложение будет проверять уведомления Telegram только на наличие промокодов EZ-…-SH. Текст сообщений не отправляется в интернет и не сохраняется целиком.")
            .setPositiveButton("Открыть настройки") { _, _ ->
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun openExternal(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        val browser = web
        if (browser != null && browser.canGoBack()) browser.goBack() else showHome()
    }
}
