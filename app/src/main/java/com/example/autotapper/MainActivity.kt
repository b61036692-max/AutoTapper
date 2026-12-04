package com.example.autotapper

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var countInput: EditText
    private lateinit var gapInput: EditText
    private lateinit var status: TextView

    private fun numberField(hint: String, default: String) = EditText(this).apply {
        this.hint = hint
        setText(default)
        inputType = InputType.TYPE_CLASS_NUMBER
    }

    private fun label(text: String) = TextView(this).apply {
        this.text = text
        setPadding(0, 24, 0, 0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }

        countInput = numberField("Kitne actions", "30")
        gapInput = numberField("Gap (second, kam az kam 3)", "5")
        status = TextView(this).apply {
            text = "Ready"; gravity = Gravity.CENTER; textSize = 18f; setPadding(0, 48, 0, 0)
        }

        val enable = Button(this).apply {
            text = "1. Accessibility service on karein"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        val startFollow = Button(this).apply {
            text = "2a. Start FOLLOW"
            setOnClickListener { begin(false) }
        }
        val startUnfollow = Button(this).apply {
            text = "2b. Start UNFOLLOW"
            setOnClickListener { begin(true) }
        }
        val stop = Button(this).apply {
            text = "Stop"
            setOnClickListener { TapService.instance?.stop(); status.text = "Stopped" }
        }

        root.addView(label("Kitne actions karne hain"))
        root.addView(countInput)
        root.addView(label("Har action ke beech gap (second)"))
        root.addView(gapInput)
        listOf(enable, startFollow, startUnfollow, stop, status).forEach { root.addView(it) }
        setContentView(root)
    }

    private fun begin(unfollow: Boolean) {
        val service = TapService.instance
        if (service == null) {
            Toast.makeText(this, "Pehle accessibility service on karein", Toast.LENGTH_LONG).show()
            return
        }
        val count = countInput.text.toString().toIntOrNull() ?: 30
        val gap = gapInput.text.toString().toLongOrNull() ?: 5L

        val launch = packageManager.getLaunchIntentForPackage("com.zhiliaoapp.musically.go")
        if (launch == null) {
            Toast.makeText(this, "TikTok Lite installed nahi hai", Toast.LENGTH_SHORT).show()
            return
        }
        startActivity(launch)
        val hint = if (unfollow) "Ab apni Following list kholein" else "Ab Suggested / Followers list kholein"
        Toast.makeText(this, hint, Toast.LENGTH_LONG).show()

        service.start(unfollow, count, gap) { msg, _ -> runOnUiThread { status.text = msg } }
    }
}
