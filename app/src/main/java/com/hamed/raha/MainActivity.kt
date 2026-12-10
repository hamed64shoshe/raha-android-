package com.hamed.raha

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private val ink = Color.rgb(31, 42, 55)
    private val accent = Color.rgb(22, 125, 112)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 48, 28, 28)
            setBackgroundColor(Color.rgb(247, 249, 248))
            layoutDirection = LinearLayout.LayoutDirection.RTL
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
            setPadding(0, 8, 0, 36)
        }
        page.addView(subtitle, matchWidthWrap())

        val welcome = TextView(this).apply {
            text = "سلام حامد.\nمن رها هستم. این نسخهٔ اولیهٔ برنامه است.\n\nدر این مرحله صفحهٔ اصلی آماده شده؛ برای گفت‌وگوی هوشمند و امکانات صوتی، باید اتصال‌های لازم را در مرحله‌های بعد اضافه کنیم."
            textSize = 17f
            setTextColor(ink)
            gravity = Gravity.CENTER
            setPadding(18, 24, 18, 24)
            setBackgroundColor(Color.WHITE)
        }
        page.addView(welcome, matchWidthWrap())

        val message = EditText(this).apply {
            hint = "پیامت را اینجا بنویس"
            textSize = 16f
            minLines = 2
            gravity = Gravity.TOP or Gravity.RIGHT
            setPadding(16, 14, 16, 14)
            layoutDirection = LinearLayout.LayoutDirection.RTL
            setBackgroundColor(Color.WHITE)
        }
        val messageParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 28 }
        page.addView(message, messageParams)

        val send = Button(this).apply {
            text = "ارسال"
            textSize = 16f
            setTextColor(Color.WHITE)
            setBackgroundColor(accent)
            setOnClickListener {
                val typed = message.text.toString().trim()
                if (typed.isNotEmpty()) {
                    welcome.text = "پیامت ثبت شد:\n\n$typed\n\nدر نسخهٔ فعلی هنوز پاسخ هوشمند فعال نشده است."
                    message.text.clear()
                }
            }
        }
        val buttonParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 12 }
        page.addView(send, buttonParams)

        setContentView(page)
    }

    private fun matchWidthWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )
}
