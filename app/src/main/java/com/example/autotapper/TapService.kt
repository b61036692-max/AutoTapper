package com.example.autotapper

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlin.random.Random

class TapService : AccessibilityService() {

    companion object {
        var instance: TapService? = null
        const val MIN_GAP_MS = 3000L
        private val TIKTOK = setOf(
            "com.zhiliaoapp.musically.go",
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill"
        )
    }

    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var followed = 0
    private var misses = 0

    fun start(maxFollows: Int, gapSec: Long, report: (String, Boolean) -> Unit) {
        stop()
        running = true
        followed = 0
        misses = 0
        val gap = (gapSec * 1000).coerceAtLeast(MIN_GAP_MS)

        val loop = object : Runnable {
            override fun run() {
                if (!running) return

                if (followed >= maxFollows) {
                    running = false
                    report("Complete: $followed follow", true)
                    return
                }

                val root = rootInActiveWindow
                val pkg = root?.packageName?.toString()
                if (root == null || pkg !in TIKTOK) {
                    report("TikTok Lite mein follow wali list kholein", false)
                    handler.postDelayed(this, 2000)
                    return
                }

                val button = findFollowButton(root)
                if (button != null) {
                    misses = 0
                    if (clickNode(button)) {
                        followed++
                        report("Follow: $followed / $maxFollows", false)
                    }
                } else {
                    misses++
                    if (misses >= 6) {
                        running = false
                        report("List khatam ya Follow button nahi mila ($followed follow)", true)
                        return
                    }
                    findScrollable(root)?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                    report("Scroll kar raha hun... ($followed follow)", false)
                }

                handler.postDelayed(this, gap + Random.nextLong(0, 2000))
            }
        }
        handler.post(loop)
    }

    fun stop() {
        running = false
        handler.removeCallbacksAndMessages(null)
    }

    private fun findFollowButton(root: AccessibilityNodeInfo): AccessibilityNodeInfo? =
        root.findAccessibilityNodeInfosByText("Follow").firstOrNull {
            val t = it.text?.toString()?.trim()
            t.equals("Follow", true) || t.equals("Follow back", true)
        }

    private fun clickNode(node: AccessibilityNodeInfo): Boolean {
        var n: AccessibilityNodeInfo? = node
        while (n != null) {
            if (n.isClickable) return n.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            n = n.parent
        }
        return false
    }

    private fun findScrollable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val found = node.getChild(i)?.let { findScrollable(it) }
            if (found != null) return found
        }
        return null
    }

    override fun onServiceConnected() { instance = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() { stop() }
    override fun onDestroy() { stop(); instance = null; super.onDestroy() }
}
