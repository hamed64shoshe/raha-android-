package com.hamed.raha

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private val ink = Color.rgb(31, 42, 55)
    private val accent = Color.rgb(22, 125, 112)
    private val requestAudioPermission = 101

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var firebaseAuth: FirebaseAuth? = null
    private lateinit var transcript: TextView
    private lateinit var message: EditText
    private lateinit var listenButton: Button
    private lateinit var status: TextView
    private val prefs by lazy {
        val masterKey = MasterKey.Builder(this)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            this,
            "raha_memory",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        textToSpeech = TextToSpeech(this, this)
        initializeFirebaseAuth()

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 32, 28, 28)
            setBackgroundColor(Color.rgb(247, 249, 248))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val title = TextView(this).apply {
            text = "رها"
            textSize = 34f
            setTextColor(accent)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        page.addView(title, matchWidthWrap())

        val subtitle = TextView(this).apply {
            text = "دستیار شخصی تو"
            textSize = 18f
            setTextColor(ink)
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 20)
        }
        page.addView(subtitle, matchWidthWrap())

        status = TextView(this).apply {
            text = "آماده‌ام. برای صحبت، دکمهٔ میکروفن را بزن."
            textSize = 14f
            setTextColor(accent)
            gravity = Gravity.CENTER
            setPadding(8, 8, 8, 16)
        }
        page.addView(status, matchWidthWrap())

        transcript = TextView(this).apply {
            text = prefs.getString("conversation", null) ?: "رها: نسخهٔ اولیه آماده است. برای فعال‌شدن پاسخ هوشمند، تنظیمات امن سرور و فایربیس باید تکمیل شوند."
            textSize = 17f
            setTextColor(ink)
            gravity = Gravity.RIGHT
            setPadding(18, 20, 18, 20)
            setBackgroundColor(Color.WHITE)
        }
        val transcriptScroll = ScrollView(this).apply {
            addView(transcript)
        }
        page.addView(transcriptScroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        message = EditText(this).apply {
            hint = "پیامت را اینجا بنویس"
            textSize = 16f
            minLines = 2
            gravity = Gravity.TOP or Gravity.RIGHT
            setPadding(16, 14, 16, 14)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(Color.WHITE)
        }
        val messageParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 18 }
        page.addView(message, messageParams)

        val send = Button(this).apply {
            text = "ثبت پیام"
            setOnClickListener { submitTypedMessage() }
        }
        page.addView(send, matchWidthWrap())

        val clearMemoryButton = Button(this).apply {
            text = "پاک‌کردن گفت‌وگوها"
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("پاک‌کردن حافظهٔ گفت‌وگو")
                    .setMessage("همهٔ پیام‌های ذخیره‌شدهٔ این برنامه پاک شوند؟")
                    .setNegativeButton("انصراف", null)
                    .setPositiveButton("پاک‌کردن") { _, _ -> clearConversation() }
                    .show()
            }
        }
        page.addView(clearMemoryButton, matchWidthWrap())

        listenButton = Button(this).apply {
            text = "شروع گفتار"
            setOnClickListener { startListening() }
        }
        page.addView(listenButton, matchWidthWrap())

        val speakButton = Button(this).apply {
            text = "خواندن پاسخ با صدا"
            setOnClickListener {
                val text = transcript.text.toString()
                if (ttsReady) {
                    textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "raha_reply")
                } else {
                    status.text = "موتور گفتار فارسی دستگاه هنوز آماده نیست."
                }
            }
        }
        page.addView(speakButton, matchWidthWrap())

        val setupVoiceButton = Button(this).apply {
            text = "راه‌اندازی صدای فارسی"
            setOnClickListener { openPersianVoiceSetup() }
        }
        page.addView(setupVoiceButton, matchWidthWrap())

        setContentView(page)
    }

    private fun openPersianVoiceSetup() {
        try {
            startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
        } catch (_: Exception) {
            status.text = "تنظیمات نصب صدای موتور گفتار در این دستگاه در دسترس نیست."
        }
    }

    private fun initializeFirebaseAuth() {
        if (BuildConfig.FIREBASE_API_KEY.isBlank() ||
            BuildConfig.FIREBASE_APP_ID.isBlank() ||
            BuildConfig.FIREBASE_PROJECT_ID.isBlank()) return
        try {
            val options = FirebaseOptions.Builder()
                .setApiKey(BuildConfig.FIREBASE_API_KEY)
                .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                .build()
            val app = FirebaseApp.initializeApp(this, options, "raha")
            firebaseAuth = FirebaseAuth.getInstance(app)
        } catch (_: Exception) {
            firebaseAuth = null
        }
    }

    private fun submitTypedMessage() {
        val typed = message.text.toString().trim()
        if (typed.isEmpty()) return
        appendConversation("\n\nتو: " + typed + "\n\nرها: در حال آماده‌سازی پاسخ…")
        message.text.clear()
        val baseUrl = BuildConfig.RAHA_API_BASE_URL.trim()
        val auth = firebaseAuth
        if (baseUrl.isBlank() || auth == null) {
            appendConversation("\n\nرها: اتصال هوشمند هنوز پیکربندی نشده است. نشانی سرور و تنظیمات ورود فایربیس باید در نسخهٔ ساخت ثبت شوند.")
            status.text = "اتصال هوشمند هنوز پیکربندی نشده است."
            return
        }
        status.text = "در حال اتصال امن به رها…"
        fun sendWithToken() {
            val user = auth.currentUser
            if (user == null) {
                appendConversation("\n\nرها: ورود امن انجام نشد. تنظیمات ورود فایربیس را بررسی کن.")
                status.text = "ورود امن ناموفق بود."
                return
            }
            user.getIdToken(false).addOnSuccessListener { tokenResult ->
                val token = tokenResult.token
                if (token.isNullOrBlank()) {
                    appendConversation("\n\nرها: دریافت مجوز امن ناموفق بود.")
                    status.text = "دریافت مجوز امن ناموفق بود."
                    return@addOnSuccessListener
                }
                ChatGateway.send(baseUrl, token, buildConversationMessages()) { reply, error ->
                    runOnUiThread {
                        if (reply != null) {
                            appendConversation("\n\nرها: " + reply)
                            status.text = "پاسخ دریافت شد."
                            if (ttsReady) textToSpeech?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "raha_reply")
                        } else {
                            appendConversation("\n\nرها: " + (error ?: "پاسخی دریافت نشد."))
                            status.text = "دریافت پاسخ ناموفق بود."
                        }
                    }
                }
            }.addOnFailureListener {
                appendConversation("\n\nرها: دریافت مجوز امن ناموفق بود.")
                status.text = "دریافت مجوز امن ناموفق بود."
            }
        }
        if (auth.currentUser != null) {
            sendWithToken()
        } else {
            auth.signInAnonymously()
                .addOnSuccessListener { sendWithToken() }
                .addOnFailureListener {
                    appendConversation("\n\nرها: ورود اولیه انجام نشد. ورود ناشناس فایربیس باید فعال باشد.")
                    status.text = "ورود اولیه ناموفق بود."
                }
        }
    }

    private fun buildConversationMessages(): org.json.JSONArray {
        val parsed = mutableListOf<org.json.JSONObject>()
        val entries = transcript.text.toString().split(Regex("\\n\\n(?=تو: |رها: )"))
        entries.forEach { entry ->
            val line = entry.trim()
            when {
                line.startsWith("تو:") -> {
                    val content = line.removePrefix("تو:").trim()
                    if (content.isNotEmpty()) parsed.add(
                        org.json.JSONObject().put("role", "user").put("content", content)
                    )
                }
                line.startsWith("رها:") -> {
                    val content = line.removePrefix("رها:").trim()
                    val isPlaceholder = content.contains("در حال آماده‌سازی پاسخ")
                    val isWelcome = content.startsWith("نسخهٔ اولیه آماده است.")
                    val isClearNotice = content == "حافظهٔ گفت‌وگو پاک شد."
                    if (content.isNotEmpty() && !isPlaceholder && !isWelcome && !isClearNotice) {
                        parsed.add(org.json.JSONObject().put("role", "assistant").put("content", content))
                    }
                }
            }
        }
        val recent = parsed.takeLast(30)
        return org.json.JSONArray().apply { recent.forEach { put(it) } }
    }

    private fun clearConversation() {
        prefs.edit().remove("conversation").apply()
        transcript.text = "رها: حافظهٔ گفت‌وگو پاک شد."
        status.text = "گفت‌وگوهای ذخیره‌شده پاک شدند."
    }

    private fun appendConversation(text: String) {
        transcript.append(text)
        prefs.edit().putString("conversation", transcript.text.toString()).apply()
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.text = "سرویس تشخیص گفتار روی این دستگاه در دسترس نیست."
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), requestAudioPermission)
            return
        }
        beginRecognition()
    }

    private fun beginRecognition() {
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).also { recognizer ->
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    status.text = "گوش می‌دهم؛ صحبت کن."
                    listenButton.text = "در حال شنیدن…"
                }
                override fun onBeginningOfSpeech() {
                    status.text = "صدایت دریافت می‌شود."
                }
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    status.text = "در حال تبدیل صدا به متن…"
                    listenButton.text = "شروع گفتار"
                }
                override fun onError(error: Int) {
                    status.text = "تشخیص گفتار کامل نشد. دوباره امتحان کن."
                    listenButton.text = "شروع گفتار"
                }
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                    if (spoken.isNotBlank()) {
                        message.setText(spoken)
                        status.text = "پیامت دریافت شد؛ در حال ارسال…"
                        submitTypedMessage()
                    } else {
                        status.text = "صدای روشنی دریافت نشد؛ دوباره تلاش کن."
                    }
                    listenButton.text = "شروع گفتار"
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        status.text = "در حال آماده‌سازی میکروفن…"
        speechRecognizer?.startListening(intent)
    }

    override fun onInit(statusCode: Int) {
        if (statusCode == TextToSpeech.SUCCESS) {
            val result = textToSpeech?.setLanguage(Locale("fa", "IR"))
            ttsReady = result != null &&
                result != TextToSpeech.LANG_MISSING_DATA &&
                result != TextToSpeech.LANG_NOT_SUPPORTED
            if (!ttsReady) {
                status.text = "صدای فارسی نصب نیست. دکمهٔ راه‌اندازی صدای فارسی را بزن."
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == requestAudioPermission) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                beginRecognition()
            } else {
                status.text = "برای دریافت صدایت، اجازهٔ میکروفن لازم است."
            }
        }
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        super.onDestroy()
    }

    private fun matchWidthWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )
}
