package ru.cs2a.helper

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.webkit.JavascriptInterface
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
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.text.NumberFormat
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private val site = "https://ezcash116.casino/"
    private val telegram = "https://t.me/+IYq2TNZ--fM2Mjc0"
    private val bg = Color.rgb(13, 16, 29)
    private val panel = Color.rgb(25, 31, 51)
    private val gold = Color.rgb(255, 190, 83)
    private val muted = Color.rgb(166, 174, 195)

    private var web: WebView? = null
    private var apiWebView: WebView? = null
    private var tokenDetected = false
    private var activeTab = true
    private var activeGiveaways = JSONArray()
    private var finishedGiveaways = JSONArray()
    private var giveawayStatus: TextView? = null
    private var giveawayCards: LinearLayout? = null
    private var giveawayLoading = false
    private var giveawaysScreenVisible = false
    private val refreshHandler = Handler(Looper.getMainLooper())
    private var nextRefreshDelayMs = 60_000L
    private val autoRefreshTask = object : Runnable {
        override fun run() {
            if (giveawaysScreenVisible && apiWebView != null && !giveawayLoading) loadGiveawayIndex()
        }
    }

    private fun stopGiveawayAutoRefresh() {
        giveawaysScreenVisible = false
        refreshHandler.removeCallbacks(autoRefreshTask)
    }

    private fun scheduleGiveawayAutoRefresh(delayMs: Long = nextRefreshDelayMs) {
        refreshHandler.removeCallbacks(autoRefreshTask)
        if (giveawaysScreenVisible) refreshHandler.postDelayed(autoRefreshTask, delayMs)
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        tokenDetected = SecureTokenStore(this).exists()
        showHome()
    }

    private fun base() = LinearLayout(this).apply {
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

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setTextColor(Color.WHITE)
        setBackgroundTintList(android.content.res.ColorStateList.valueOf(panel))
        setOnClickListener { action() }
    }

    private fun heading(label: String) = text(label, 25f, gold, true)

    private fun card(title: String, subtitle: String, actionLabel: String? = null, action: (() -> Unit)? = null) =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14, 12, 14, 10)
            setBackgroundColor(panel)
            addView(text(title, 17f, Color.WHITE, true))
            addView(text(subtitle, 13f, muted))
            if (actionLabel != null && action != null) addView(button(actionLabel, action))
        }

    private fun disposeSiteWebView() {
        web?.let {
            it.stopLoading()
            it.loadUrl("about:blank")
            it.destroy()
        }
        web = null
    }

    private fun disposeApiWebView() {
        stopGiveawayAutoRefresh()
        apiWebView?.let {
            it.stopLoading()
            it.loadUrl("about:blank")
            it.destroy()
        }
        apiWebView = null
    }

    private fun showHome() {
        disposeSiteWebView()
        disposeApiWebView()
        val root = base()
        root.addView(heading("EZCASH HELPER"))
        root.addView(text("Помощник для розыгрышей EZCASH", 14f, muted))
        root.addView(card("РОЗЫГРЫШИ", "Активные и завершённые розыгрыши, суммы призов, условия и количество участников.", "Открыть розыгрыши") { showGiveaways() })
        root.addView(card("Сайт EZCASH", "Открыть официальный сайт и войти в свой аккаунт.", "Открыть сайт") { requestSessionConsent(site) })
        root.addView(card("Промокоды", "Раздел пока пустой. Подключение Telegram и получение промокодов добавим позже.", "Открыть раздел") { showPromos() })
        root.addView(card("Telegram EZCASH", "Официальный канал новостей и розыгрышей.", "Открыть канал") { openExternal(telegram) })
        root.addView(text(if (tokenDetected) "● Локальная сессия сайта сохранена" else "○ Войдите на сайт, чтобы приложение могло использовать вашу сессию", 12f, if (tokenDetected) gold else muted))
        root.addView(card("Локальная сессия", "Сохранённые данные хранятся на устройстве в зашифрованном виде.", "Удалить сессию") {
            SecureTokenStore(this).clear()
            tokenDetected = false
            Toast.makeText(this, "Локальная сессия удалена", Toast.LENGTH_SHORT).show()
            showHome()
        })
        root.addView(text("18+. Азартные игры связаны с риском зависимости. Играйте ответственно.", 11f, muted))
        setContentView(root)
    }

    private fun showPromos() {
        disposeSiteWebView()
        disposeApiWebView()
        val root = base()
        root.addView(heading("ПРОМОКОДЫ"))
        root.addView(text("Раздел временно не подключён", 17f, Color.WHITE, true))
        root.addView(card("Скоро", "Позже добавим отдельное подключение Telegram, получение промокодов из канала и инструменты для работы с ними. Сейчас эта вкладка намеренно пустая."))
        root.addView(button("Назад") { showHome() })
        setContentView(root)
    }

    private fun showGiveaways() {
        disposeSiteWebView()
        disposeApiWebView()
        activeTab = true
        giveawayLoading = false
        giveawaysScreenVisible = true
        nextRefreshDelayMs = 60_000L

        val root = base()
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        top.addView(button("Домой") { showHome() }, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(button("Обновить") { refreshGiveaways() }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(top)
        root.addView(heading("РОЗЫГРЫШИ"))
        root.addView(text("Список загружается с официального API EZCASH.", 12f, muted))
        giveawayStatus = text("Подключаемся к EZCASH…", 13f, muted)
        root.addView(giveawayStatus)

        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tabs.addView(button("Активные") { activeTab = true; renderGiveaways() }, LinearLayout.LayoutParams(0, -2, 1f))
        tabs.addView(button("Завершённые") { activeTab = false; renderGiveaways() }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(tabs)

        val scroll = ScrollView(this)
        giveawayCards = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 8, 0, 12)
        }
        scroll.addView(giveawayCards)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(text("Участие подтверждается на официальной странице EZCASH. CAPTCHA и проверки аккаунта выполняет сам сайт.", 11f, muted))
        setContentView(root)

        val hidden = WebView(this)
        apiWebView = hidden
        hidden.visibility = View.GONE
        hidden.settings.javaScriptEnabled = true
        hidden.settings.domStorageEnabled = true
        hidden.settings.databaseEnabled = true
        hidden.webChromeClient = WebChromeClient()
        hidden.addJavascriptInterface(GiveawayBridge(), "EZCASHApp")
        hidden.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, pageUrl: String) {
                super.onPageFinished(view, pageUrl)
                if (Uri.parse(pageUrl).host == "ezcash116.casino") {
                    if (getSharedPreferences("ezcash_app_settings", MODE_PRIVATE).getBoolean("session_capture_allowed", false)) captureOwnSession(view)
                    loadGiveawayIndex()
                }
            }
        }
        root.addView(hidden, LinearLayout.LayoutParams(1, 1))
        hidden.loadUrl(site)
        scheduleGiveawayAutoRefresh(60_000L)
    }

    private fun refreshGiveaways() {
        if (apiWebView == null) {
            showGiveaways()
            return
        }
        refreshHandler.removeCallbacks(autoRefreshTask)
        giveawayStatus?.text = "Обновляем список…"
        loadGiveawayIndex()
    }

    private fun loadGiveawayIndex() {
        if (giveawayLoading) return
        val browser = apiWebView ?: return
        giveawayLoading = true
        giveawayStatus?.text = "Запрашиваем список розыгрышей…"
        val script = """
            (async function() {
              const authNames = /token|auth|session|jwt/i;
              function findToken(value, depth) {
                if (depth > 3 || value == null) return null;
                if (typeof value === 'string') {
                  const s = value.trim();
                  if (!s) return null;
                  try { return findToken(JSON.parse(s), depth + 1) || s; } catch (_) { return s; }
                }
                if (typeof value === 'object') {
                  for (const [k, v] of Object.entries(value)) {
                    if (/access.?token|auth.?token|jwt/i.test(k) && typeof v === 'string' && v.trim()) return v.trim();
                  }
                  for (const v of Object.values(value)) {
                    const found = findToken(v, depth + 1);
                    if (found) return found;
                  }
                }
                return null;
              }
              try {
                const headers = {'Accept': 'application/json', 'X-Requested-With': 'XMLHttpRequest'};
                let authFound = false;
                for (const storage of [localStorage, sessionStorage]) {
                  for (let i=0; i<storage.length; i++) {
                    const key = storage.key(i);
                    if (!key || !authNames.test(key)) continue;
                    const token = findToken(storage.getItem(key), 0);
                    if (token && token.length < 12000) {
                      headers['Authorization'] = /^Bearer\\s/i.test(token) ? token : 'Bearer ' + token;
                      authFound = true;
                      break;
                    }
                  }
                  if (authFound) break;
                }
                const response = await fetch('/api/refshare/giveaways/index', {
                  method: 'GET', credentials: 'include', cache: 'no-store', headers
                });
                const body = await response.text();
                let data = null;
                try { data = JSON.parse(body); } catch (_) {}
                window.EZCASHApp.onResult(JSON.stringify({
                  ok: response.ok, status: response.status,
                  contentType: response.headers.get('content-type') || '',
                  authFound: authFound, data: data, body: body.slice(0, 1800)
                }));
              } catch (error) {
                window.EZCASHApp.onResult(JSON.stringify({ok: false, error: String(error)}));
              }
            })();
        """.trimIndent()
        browser.evaluateJavascript(script, null)
    }

    private inner class GiveawayBridge {
        @JavascriptInterface
        fun onResult(payload: String) {
            runOnUiThread { handleGiveawayIndexResponse(payload) }
        }
    }

    private fun handleGiveawayIndexResponse(payload: String) {
        giveawayLoading = false
        try {
            val wrapper = JSONObject(payload)
            if (!wrapper.optBoolean("ok")) {
                val status = wrapper.optInt("status", 0)
                val detail = wrapper.optString("body", wrapper.optString("error", "нет ответа"))
                val cloudflare = detail.contains("cloudflare", true) ||
                    detail.contains("cf-ray", true) || detail.contains("<!DOCTYPE html", true)
                if (status == 403 && cloudflare) {
                    nextRefreshDelayMs = 120_000L
                    giveawayStatus?.text = "EZCASH временно блокирует запросы (Cloudflare HTTP 403). Повторим автоматически через 2 минуты. Открой сайт кнопкой «Домой», проверь доступность и вернись сюда."
                } else {
                    nextRefreshDelayMs = 60_000L
                    giveawayStatus?.text = "Ошибка API (HTTP $status). Повторим автоматически через минуту."
                }
                return
            }
            nextRefreshDelayMs = 60_000L
            val data = wrapper.optJSONObject("data") ?: JSONObject()
            val nested = data.optJSONObject("data") ?: data
            activeGiveaways = nested.optJSONArray("active") ?: JSONArray()
            finishedGiveaways = nested.optJSONArray("finished") ?: JSONArray()
            if (activeGiveaways.length() == 0 && finishedGiveaways.length() == 0) {
                val keys = nested.keys().asSequence().toList().joinToString(", ").ifBlank { "нет ключей" }
                giveawayStatus?.text = "API ответил, но список не распознан. Ключи: $keys"
                return
            }
            giveawayStatus?.text = "Активных: ${activeGiveaways.length()} · Завершённых: ${finishedGiveaways.length()} · автообновление 1 мин."
            renderGiveaways()
        } catch (error: Exception) {
            nextRefreshDelayMs = 60_000L
            giveawayStatus?.text = "Ошибка разбора ответа EZCASH. Повторим автоматически через минуту."
        } finally {
            scheduleGiveawayAutoRefresh(nextRefreshDelayMs)
        }
    }

    private fun renderGiveaways() {
        val container = giveawayCards ?: return
        container.removeAllViews()
        val list = if (activeTab) activeGiveaways else finishedGiveaways
        if (list.length() == 0) {
            container.addView(text(if (activeTab) "Сейчас активных розыгрышей нет." else "Завершённых розыгрышей пока нет.", 14f, muted))
            return
        }

        for (index in 0 until list.length()) {
            val item = list.optJSONObject(index) ?: continue
            val code = item.optString("code")
            val amount = formatMoney(item.optString("amount"))
            val rules = item.optJSONObject("rules") ?: JSONObject()
            val winners = rules.optInt("winners", 0)
            val participants = item.optInt("users_count", 0)
            val finishedAt = item.optString("finished_at")
            val deposit = rules.optLong("deposits", 0L)
            val period = periodName(rules.optString("deposits_type"))
            val wager = rules.optDouble("wager", 0.0)
            val details = mutableListOf<String>()
            if (winners > 0) details.add("${winners} победителей")
            details.add("${participants} участников")
            if (deposit > 0) details.add("депозит от ${formatMoney(deposit.toString())} ₽ ${period}".trim())
            if (wager > 0) details.add("вейджер x${wager.toInt()}")
            if (rules.optString("phone") == "required") details.add("нужен подтверждённый телефон")
            val state = if (activeTab) "Завершится: $finishedAt" else "Завершён: $finishedAt"

            container.addView(card(
                "$amount ₽",
                state + "\n" + details.joinToString(" · "),
                if (activeTab) "Подробнее и участие" else "Посмотреть результаты"
            ) {
                if (code.isBlank()) Toast.makeText(this, "У розыгрыша отсутствует код", Toast.LENGTH_SHORT).show()
                else requestSessionConsent("https://ezcash116.casino/s/$code")
            })
            container.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(1, 8) })
        }
    }

    private fun formatMoney(value: String): String {
        val amount = value.toDoubleOrNull() ?: 0.0
        return NumberFormat.getNumberInstance(Locale("ru", "RU")).apply {
            maximumFractionDigits = 0
            minimumFractionDigits = 0
        }.format(amount)
    }

    private fun periodName(value: String): String = when (value.lowercase(Locale.ROOT)) {
        "daily" -> "за день"
        "hourly" -> "за час"
        "weekly" -> "за неделю"
        "monthly" -> "за месяц"
        "yearly" -> "за год"
        "all" -> "за всё время"
        else -> ""
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun openSite(url: String) {
        disposeSiteWebView()
        disposeApiWebView()
        val root = base()
        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        nav.addView(button("Домой") { showHome() }, LinearLayout.LayoutParams(0, -2, 1f))
        nav.addView(button("Розыгрыши") { showGiveaways() }, LinearLayout.LayoutParams(0, -2, 1f))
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
                if (Uri.parse(pageUrl).host == "ezcash116.casino" &&
                    getSharedPreferences("ezcash_app_settings", MODE_PRIVATE).getBoolean("session_capture_allowed", false)
                ) captureOwnSession(view)
            }
        }
        root.addView(browser, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        browser.loadUrl(url)
    }

    private fun requestSessionConsent(url: String) {
        val prefs = getSharedPreferences("ezcash_app_settings", MODE_PRIVATE)
        if (prefs.getBoolean("session_capture_allowed", false)) {
            openSite(url)
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Данные сессии EZCASH")
            .setMessage("Приложение может обнаруживать данные авторизации внутри встроенного сайта и сохранять их локально в зашифрованном виде. Они не отправляются разработчику или сторонним серверам. Разрешение необязательно: сайт можно открыть и без сохранения данных сессии.")
            .setPositiveButton("Разрешить") { _, _ ->
                prefs.edit().putBoolean("session_capture_allowed", true).apply()
                openSite(url)
            }
            .setNeutralButton("Продолжить без сохранения") { _, _ -> openSite(url) }
            .setNegativeButton("Отмена", null)
            .show()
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
                // Never log session values.
            }
        }
    }

    private fun openExternal(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        val browser = web
        if (browser != null && browser.canGoBack()) browser.goBack() else showHome()
    }

    override fun onDestroy() {
        disposeSiteWebView()
        disposeApiWebView()
        super.onDestroy()
    }
}
