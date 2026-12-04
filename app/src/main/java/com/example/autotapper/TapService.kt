package com.example.autotapper

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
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
    private var done = 0
    private var misses = 0
    private var pendingConfirm = false

    fun start(unfollow: Boolean, maxActions: Int, gapSec: Long, report: (String, Boolean) -> Unit) {
        stop()
        running = true
        done = 0
        misses = 0
        pendingConfirm = false
        val gap = (gapSec * 1000).coerceAtLeast(MIN_GAP_MS)
        val name = if (unfollow) "Unfollow" else "Follow"

        val loop = object : Runnable {
            override fun run() {
                if (!running) return

                if (done >= maxActions) {
                    running = false
                    report("Complete: $done $name", true)
                    return
                }

                val root = rootInActiveWindow
                val pkg = root?.packageName?.toString()
                if (root == null || pkg !in TIKTOK) {
                    report("TikTok Lite mein $name wali list kholein", false)
                    handler.postDelayed(this, 2000)
                    return
                }

                if (pendingConfirm) {
                    pendingConfirm = false
                    findExact(root, "Unfollow")?.let { clickNode(it) }
                    done++
                    report("$name: $done / $maxActions", false)
                    handler.postDelayed(this, gap + Random.nextLong(0, 2000))
                    return
                }

                val button = if (unfollow) findFollowingButton(root) else findFollowButton(root)
                if (button != null) {
                    if (clickNode(button)) {
                        misses = 0
                        if (unfollow) {
                            pendingConfirm = true
                            handler.postDelayed(this, 1200)
                            return
                        }
                        done++
                        report("$name: $done / $maxActions", false)
                    } else {
                        misses++
                    }
                } else {
                    misses++
                    if (misses >= 6) {
                        running = false
                        report("List khatam ya button nahi mila ($done $name)", true)
                        return
                    }
                    findScrollable(root)?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                    report("Scroll kar raha hun... ($done $name)", false)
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

    private fun findExact(root: AccessibilityNodeInfo, text: String): AccessibilityNodeInfo? =
        root.findAccessibilityNodeInfosByText(text).firstOrNull {
            it.text?.toString()?.trim().equals(text, true)
        }

    private fun findFollowButton(root: AccessibilityNodeInfo): AccessibilityNodeInfo? =
        root.findAccessibilityNodeInfosByText("Follow").firstOrNull {
            val t = it.text?.toString()?.trim()
            t.equals("Follow", true) || t.equals("Follow back", true)
        }

    // "Following" / "Friends" button, sirf screen ke right hisse mein (tab ka title chhodne ke liye)
    private fun findFollowingButton(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val screenW = resources.displayMetrics.widthPixels
        val candidates = root.findAccessibilityNodeInfosByText("Following") +
                root.findAccessibilityNodeInfosByText("Friends")
        return candidates.firstOrNull {
            val t = it.text?.toString()?.trim()
            val r = Rect()
            it.getBoundsInScreen(r)
            (t.equals("Following", true) || t.equals("Friends", true)) &&
                    r.centerX() > screenW * 0.6
        }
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
