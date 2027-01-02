package fabrika.mobile

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.ImageDecoder
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.text.SpannableString
import android.text.style.ImageSpan
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.text.InputType
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlin.concurrent.thread

class ChatActivity : Activity() {
    private val config by lazy { File(noBackupFilesDir, "chat.json") }
    private var settings = JSONObject()
    private val history = JSONArray()
    private lateinit var root: LinearLayout
    private lateinit var feed: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var draft: EditText
    private lateinit var controls: LinearLayout
    private lateinit var preview: ImageView
    private var attachment: String? = null
    private var unlocked = false
    private var failures = 0

    private fun dp(n: Int) = (resources.displayMetrics.density * n).toInt()
    private val atlas by lazy { assets.open("font.png").use { BitmapFactory.decodeStream(it) } }
    private val mint = 0xff64ffda.toInt()
    private val gold = 0xffffbf46.toInt()
    private fun panel(fill: Int, edge: Int) = GradientDrawable().apply {
        setColor(fill)
        setStroke(dp(1), edge)
    }

    // Same 16-column bitmap font and half-cell advance as the map HUD.
    private fun caption(value: String, step: Int, tint: Int): SpannableString {
        val title = value.uppercase().replace('Ё', 'Е').replace('…', '.')
        val unit = dp(step)
        val bitmap = Bitmap.createBitmap((title.length + 1) * unit, 2 * unit, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint().apply { isFilterBitmap = false }
        title.forEachIndexed { index, ch ->
            val n = if (ch in 'А'..'Я') ch.code - 1040 + 96 else ch.code - 32
            val x = n % 16 * 48
            val y = n / 16 * 40
            canvas.drawBitmap(atlas, Rect(x, y, x + 48, y + 40),
                Rect(index * unit, 0, (index + 2) * unit, 2 * unit), paint)
        }
        val icon = BitmapDrawable(resources, bitmap).apply {
            setBounds(0, 0, bitmap.width, bitmap.height)
            setTint(tint)
        }
        return SpannableString(title).apply { setSpan(ImageSpan(icon), 0, length, 0) }
    }

    private fun heading(size: Int) = label("").apply {
        gravity = Gravity.CENTER
        text = caption("ChatGPT", size, gold)
    }
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun row() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun label(value: String, size: Float = 16f) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(0xffedf6fa.toInt())
        setPadding(dp(12), dp(8), dp(12), dp(8))
    }
    private fun button(value: String, action: () -> Unit) = Button(this).apply {
        isAllCaps = false
        val active = value in listOf("Открыть", "Отправить", "Открыть ChatGPT")
        val edge = if (active) mint else 0xff395b6c.toInt()
        background = android.graphics.drawable.StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), panel(0xff285d63.toInt(), gold))
            addState(intArrayOf(), panel(if (active) 0xff214e56.toInt() else 0xff152b38.toInt(), edge))
        }
        setPadding(dp(7), dp(6), dp(7), dp(6))
        minHeight = dp(46)
        text = caption(value, 9, if (active) mint else 0xffedf6fa.toInt())
        minWidth = 0
        minimumWidth = 0
        setOnClickListener { action() }
    }
    private fun field(prompt: String) = EditText(this).apply {
        hint = prompt
        background = panel(0xff102432.toInt(), 0xff395b6c.toInt())
        setPadding(dp(10), dp(8), dp(10), dp(8))
        setHintTextColor(0xffaecbd4.toInt())
        minHeight = dp(46)
        isSaveEnabled = false
        setSingleLine()
    }
    private fun toast(value: String) = Toast.makeText(this, value, Toast.LENGTH_LONG).show()

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        root = column().apply {
            setBackgroundColor(0xff091725.toInt())
            gravity = Gravity.CENTER
            setOnApplyWindowInsetsListener { view, insets ->
                val pad = insets.getInsets(android.view.WindowInsets.Type.systemBars() or
                    android.view.WindowInsets.Type.displayCutout() or android.view.WindowInsets.Type.ime())
                view.setPadding(pad.left + dp(8), pad.top, pad.right + dp(8), pad.bottom)
                insets
            }
        }
        setContentView(root)
        root.addView(heading(18))
        val pin = field("PIN").apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            gravity = Gravity.CENTER
        }
        root.addView(pin, dp(200), dp(54))
        val enter = button("Открыть") {
            if (pin.text.toString() == "13579") {
                pin.text.clear()
                unlocked = true
                settings = runCatching { JSONObject(config.readText()) }.getOrDefault(JSONObject())
                showChat()
            } else {
                pin.text.clear()
                pin.error = "Неверный PIN"
                if (++failures >= 5) finish()
            }
        }
        root.addView(enter, LinearLayout.LayoutParams(dp(200), dp(48)).apply { topMargin = dp(6) })
        pin.setOnEditorActionListener { _, _, _ -> enter.performClick() }
    }

    private fun showChat() {
        root.removeAllViews()
        root.addView(row().apply {
            addView(button("Назад") { finish() })
            setBackgroundColor(0xff152b38.toInt())
            addView(heading(11), LinearLayout.LayoutParams(0, -2, 1f))
            addView(button("Сайт") { website() })
            addView(button("Сервер") { configure() })
        }, -1, -2)
        feed = column()
        scroll = ScrollView(this).apply { addView(feed) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        if (!settings.has("url")) {
            feed.addView(label("Можно открыть ChatGPT в браузере. Для переписки прямо в игре подключите свой сервер."))
            feed.addView(button("Открыть ChatGPT") { website() })
        } else {
            feed.addView(label("Новый диалог · " + Uri.parse(settings.getString("url")).host +
                "\nПри выходе из вкладки история удаляется."))
        }
        preview = ImageView(this).apply {
            visibility = View.GONE
            contentDescription = "Убрать фото"
            setOnClickListener { clearPhoto() }
        }
        root.addView(preview, dp(90), dp(64))
        draft = field("Сообщение").apply {
            setSingleLine(false)
            maxLines = 4
            filters = arrayOf(android.text.InputFilter.LengthFilter(6000))
        }
        root.addView(draft, -1, -2)
        controls = row().apply {
            addView(button("Фото") {
                launch(Intent(Intent.ACTION_GET_CONTENT).setType("image/*")
                    .addCategory(Intent.CATEGORY_OPENABLE), 1)
            })
            addView(button("Голос") {
                launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU"), 2)
            })
            addView(button("Отправить") { send() })
        }
        root.addView(controls)
    }

    private fun website() {
        // Browsers supporting Custom Tabs use the session extra to show an in-app tab.
        val extras = Bundle().apply { putBinder("android.support.customtabs.extra.SESSION", null) }
        launch(Intent(Intent.ACTION_VIEW, Uri.parse("https://chatgpt.com/")).putExtras(extras), 3)
    }

    private fun launch(intent: Intent, code: Int) {
        try {
            startActivityForResult(intent, code)
        } catch (_: android.content.ActivityNotFoundException) {
            toast("На телефоне нет приложения для этого действия")
        }
    }

    private fun configure() {
        val url = field("https://…").apply { setText(settings.optString("url")) }
        val token = field("Токен игры").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(settings.optString("token"))
        }
        val form = column().apply {
            addView(label("Сервер получит сообщения и фото. Используйте свой адрес и отдельный токен игры. Ключ OpenAI вводить сюда нельзя."))
            addView(url)
            addView(token)
        }
        AlertDialog.Builder(this).setTitle("Сервер чата").setView(ScrollView(this).apply { addView(form) })
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Сохранить") { _, _ ->
                val address = url.text.toString().trim()
                val secret = token.text.toString().trim()
                val uri = Uri.parse(address)
                if (uri.scheme != "https" || uri.host.isNullOrBlank() || uri.userInfo != null ||
                    secret.length < 32 || secret.startsWith("sk-")) {
                    toast("Нужны HTTPS и токен игры от 32 символов")
                } else {
                    val next = JSONObject().put("url", address).put("token", secret)
                    runCatching { config.writeText(next.toString()) }
                        .onSuccess {
                            settings = next
                            while (history.length() > 0) history.remove(0)
                            attachment = null
                            showChat()
                        }.onFailure { toast("Не удалось сохранить настройки") }
                }
            }.show()
    }

    private fun busy(value: Boolean) {
        for (i in 0 until controls.childCount) controls.getChildAt(i).isEnabled = !value
        val header = root.getChildAt(0) as LinearLayout
        header.getChildAt(3).isEnabled = !value
        draft.isEnabled = !value
        preview.isEnabled = !value
        (controls.getChildAt(2) as Button).text = caption(if (value) "Ждите…" else "Отправить", 9, mint)
    }

    private fun clearPhoto() {
        attachment = null
        preview.setImageDrawable(null)
        preview.visibility = View.GONE
    }

    @Deprecated("Activity result")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (!unlocked || resultCode != RESULT_OK || data == null) return
        if (requestCode == 2) {
            data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let {
                draft.append(if (draft.length() == 0) it else " $it")
            }
        }
        if (requestCode != 1) return
        val uri = data.data ?: return
        if (uri.scheme != "content") return
        busy(true)
        thread {
            val result = runCatching {
                val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
                    val scale = maxOf(info.size.width, info.size.height) / 1280.0
                    if (scale > 1) decoder.setTargetSize((info.size.width / scale).toInt().coerceAtLeast(1),
                        (info.size.height / scale).toInt().coerceAtLeast(1))
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
                val bytes = ByteArrayOutputStream()
                check(bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, bytes))
                bitmap to Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
            }
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                busy(false)
                result.onSuccess { (bitmap, encoded) ->
                    attachment = encoded
                    preview.setImageBitmap(bitmap)
                    preview.visibility = View.VISIBLE
                    toast("Нажмите на фото, чтобы убрать")
                }.onFailure { toast("Не удалось прочитать фото") }
            }
        }
    }

    private fun bubble(value: String, mine: Boolean) {
        feed.addView(label(value).apply {
            setTextIsSelectable(true)
            background = if (mine) panel(0xff214e56.toInt(), mint)
                else panel(0xff152b38.toInt(), 0xff395b6c.toInt())
        }, LinearLayout.LayoutParams(-2, -2).apply {
            gravity = if (mine) Gravity.END else Gravity.START
            bottomMargin = dp(8)
        })
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun send() {
        val message = draft.text.toString().trim()
        val photo = attachment
        if (!settings.has("url")) return configure()
        if (message.isEmpty() && photo == null) return
        val prompt = message.ifEmpty { "Опиши изображение" }
        busy(true)
        thread {
            val result = runCatching {
                val connection = URL(settings.getString("url")).openConnection() as HttpsURLConnection
                try {
                    connection.instanceFollowRedirects = false
                    connection.connectTimeout = 15000
                    connection.readTimeout = 90000
                    connection.requestMethod = "POST"
                    connection.doOutput = true
                    connection.setRequestProperty("Authorization", "Bearer " + settings.getString("token"))
                    connection.setRequestProperty("Content-Type", "application/json")
                    connection.outputStream.bufferedWriter().use {
                        it.write(JSONObject().put("history", history).put("text", prompt).put("photo", photo).toString())
                    }
                    check(connection.responseCode == 200) { "HTTP ${connection.responseCode}" }
                    JSONObject(connection.inputStream.bufferedReader().use { it.readText() }).getString("reply")
                } finally { connection.disconnect() }
            }
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                busy(false)
                result.onSuccess { reply ->
                    val sent = if (photo != null) "[Фото] $prompt" else prompt
                    bubble(sent, true)
                    bubble(reply, false)
                    history.put(sent).put(reply)
                    while (history.length() > 12) history.remove(0)
                    draft.text.clear()
                    clearPhoto()
                }.onFailure {
                    toast("Ответ не получен. Проверьте сеть и сервер. " + (it.message?.takeIf { m -> m.startsWith("HTTP ") } ?: ""))
                }
            }
        }
    }
}
