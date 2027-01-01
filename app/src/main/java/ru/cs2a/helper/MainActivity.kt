package ru.cs2a.helper

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private val site = "https://ezcash116.casino/"
    private val giveaways = "https://ezcash116.casino/giveaways"
    private val telegram = "https://t.me/+IYq2TNZ--fM2Mjc0"
    private val accent = Color.rgb(255, 184, 76)
    private val card = Color.rgb(31, 38, 62)
    private lateinit var web: WebView
    private lateinit var content: LinearLayout

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.statusBarColor = Color.rgb(18, 22, 38)
        showHome()
    }

    private fun base() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(16, 18, 16, 12)
        setBackgroundColor(Color.rgb(18, 22, 38))
    }

    private fun title(text: String, size: Float = 24f) = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(Color.WHITE)
        setPadding(4, 4, 4, 12)
    }

    private fun button(text: String, action: () -> Unit) = Button(this).apply {
        this.text = text
        isAllCaps = false
        setTextColor(Color.WHITE)
        setOnClickListener { action() }
    }

    private fun showHome() {
        content = base()
        content.addView(title("EZCASH Helper"))
        content.addView(TextView(this).apply {
            text = "Быстрый доступ к сайту, розыгрышам и промокодам EZCASH"
            textSize = 15f
            setTextColor(Color.LTGRAY)
            setPadding(4, 0, 4, 18)
        })
        content.addView(button("Открыть EZCASH") { showSite(site) })
        content.addView(button("Розыгрыши") { showSite(giveaways) })
        content.addView(button("Промо в Telegram") { openExternal(telegram) })
        content.addView(button("Разобрать пост с промо") { showPromo() })
        content.addView(TextView(this).apply {
            text = "18+ Играйте ответственно. Приложение не выполняет ставки, пополнения или выводы автоматически."
            textSize = 12f
            setTextColor(Color.GRAY)
            setPadding(4, 22, 4, 4)
        })
        setContentView(content)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun showSite(url: String) {
        val root = base()
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bar.addView(button("←") { showHome() }, LinearLayout.LayoutParams(56, -2))
        bar.addView(button("Розыгрыши") { web.loadUrl(giveaways) }, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(button("Промо") { showPromo() }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(bar)
        web = WebView(this).apply {
            setBackgroundColor(Color.WHITE)
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            settings.userAgentString = settings.userAgentString + " EZCASHHelper/1.0"
            loadUrl(url)
        }
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun showPromo() {
        val root = base()
        root.addView(title("Промо EZCASH"))
        root.addView(TextView(this).apply {
            text = "Вставьте текст поста из Telegram — приложение найдёт коды и даст скопировать их."
            setTextColor(Color.LTGRAY)
            setPadding(4, 0, 4, 12)
        })
        val input = EditText(this).apply {
            hint = "Текст поста с промокодами"
            minLines = 7
            gravity = Gravity.TOP
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setBackgroundColor(card)
            setPadding(14, 14, 14, 14)
        }
        root.addView(input, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(button("Найти промокоды") { renderCodes(root, input.text.toString()) })
        root.addView(button("Открыть Telegram") { openExternal(telegram) })
        root.addView(button("На сайт") { showSite(site) })
        setContentView(root)
    }

    private fun renderCodes(root: LinearLayout, text: String) {
        val codes = Regex("\\bEZ-[A-Z0-9]{5,}-SH\\b", RegexOption.IGNORE_CASE)
            .findAll(text).map { it.value.uppercase() }.distinct().toList()
        if (codes.isEmpty()) {
            Toast.makeText(this, "Промокоды EZCASH не найдены", Toast.LENGTH_SHORT).show()
            return
        }
        codes.forEach { code ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, 6, 0, 0) }
            row.addView(TextView(this).apply {
                this.text = code
                textSize = 16f
                setTextColor(accent)
                gravity = Gravity.CENTER_VERTICAL
            }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(button("Копировать") {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("EZCASH promo", code))
                Toast.makeText(this, "Код скопирован", Toast.LENGTH_SHORT).show()
            })
            root.addView(row, root.childCount - 3)
        }
    }

    private fun openExternal(url: String) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (::web.isInitialized && web.canGoBack()) web.goBack() else showHome()
    }
}

