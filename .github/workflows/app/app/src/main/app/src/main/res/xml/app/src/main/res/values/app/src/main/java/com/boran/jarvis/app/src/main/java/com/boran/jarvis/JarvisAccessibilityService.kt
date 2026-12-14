
package com.boran.jarvis

import android.accessibilityservice.AccessibilityService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import org.json.JSONArray

class JarvisAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: JarvisAccessibilityService? = null
            private set
    }

    private val handler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Ekran değişiklikleri Android tarafından bildirilir.
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    fun readScreen(): String {
        val root = rootInActiveWindow ?: return
            "Aktif ekran okunamadı."

        val result = StringBuilder()
        var count = 0

        fun walk(node: AccessibilityNodeInfo?) {
            if (node == null || count >= 250) return

            count++

            val text = node.text?.toString()?.trim().orEmpty()
            val description =
                node.contentDescription?.toString()?.trim().orEmpty()

            if (text.isNotEmpty()) {
                result.append(text).append('\n')
            }

            if (description.isNotEmpty() &&
                description != text
            ) {
                result.append(description).append('\n')
            }

            for (i in 0 until node.childCount) {
                walk(node.getChild(i))
            }
        }

        walk(root)

        return result.toString()
            .take(12000)
            .ifBlank { "Ekranda okunabilir metin bulunamadı." }
    }

    fun executeActions(
        actions: JSONArray,
        onStep: (String) -> Unit
    ) {
        var index = 0

        fun next() {
            if (index >= actions.length()) {
                onStep("İşlem planı tamamlandı.")
                return
            }

            val action = actions.optJSONObject(index)
            index++

            if (action == null) {
                next()
                return
            }

            val type = action.optString("type")

            try {
                when (type) {

                    "open_app" -> {
                        val packageName =
                            action.optString("package")

                        if (packageName != "ru.zdevs.zarchiver") {
                            onStep("Güvenlik nedeniyle bu uygulama açılamadı.")
                        } else {
                            val intent =
                                packageManager.getLaunchIntentForPackage(
                                    packageName
                                )

                            if (intent != null) {
                                intent.addFlags(
                                    android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                                )
                                startActivity(intent)
                                onStep("ZArchiver açılıyor.")
                            } else {
                                onStep("ZArchiver telefonda bulunamadı.")
                            }
                        }
                    }

                    "click" -> {
                        val target =
                            action.optString("text")

                        if (target.isBlank()) {
                            onStep("Tıklama metni boş.")
                        } else {
                            val success = clickText(target)

                            onStep(
                                if (success)
                                    "Tıklandı: $target"
                                else
                                    "Düğme bulunamadı: $target"
                            )
                        }
                    }

                    "scroll" -> {
                        val direction =
                            action.optString("direction")

                        val root = rootInActiveWindow

                        val actionId = when (direction) {
                            "up" ->
                                AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                            "down" ->
                                AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                            else -> -1
                        }

                        val success =
                            actionId != -1 &&
                            root?.performAction(actionId) == true

                        onStep(
                            if (success)
                                "Ekran kaydırıldı: $direction"
                            else
                                "Kaydırma yapılamadı."
                        )
                    }

                    "back" -> {
                        performGlobalAction(
                            GLOBAL_ACTION_BACK
                        )
                        onStep("Geri gidildi.")
                    }

                    "wait" -> {
                        val ms = action.optInt("ms", 500)
                            .coerceIn(100, 5000)

                        onStep("$ms ms bekleniyor.")

                        handler.postDelayed(
                            { next() },
                            ms.toLong()
                        )
                        return
                    }

                    "type" -> {
                        val value =
                            action.optString("text")

                        val root = rootInActiveWindow
                        val focused = root?.findFocus(
                            AccessibilityNodeInfo.FOCUS_INPUT
                        )

                        val arguments = Bundle().apply {
                            putCharSequence(
                                AccessibilityNodeInfo
                                    .ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                                value
                            )
                        }

                        val success =
                            focused?.performAction(
                                AccessibilityNodeInfo.ACTION_SET_TEXT,
                                arguments
                            ) == true

                        onStep(
                            if (success)
                                "Metin girildi."
                            else
                                "Metin girilemedi."
                        )
                    }

                    else -> {
                        onStep("Desteklenmeyen işlem: $type")
                    }
                }
            } catch (e: Exception) {
                onStep("İşlem hatası: ${e.message}")
            }

            handler.postDelayed(
                { next() },
                900
            )
        }

        next()
    }

    private fun clickText(target: String): Boolean {
        val root = rootInActiveWindow ?: return false

        fun search(
            node: AccessibilityNodeInfo?
        ): Boolean {
            if (node == null) return false

            val text = node.text?.toString().orEmpty()
            val desc =
                node.contentDescription?.toString().orEmpty()

            val matches =
                text.equals(target, ignoreCase = true) ||
                desc.equals(target, ignoreCase = true)

            if (matches) {
                if (node.isClickable &&
                    node.performAction(
                        AccessibilityNodeInfo.ACTION_CLICK
                    )
                ) {
                    return true
                }

                var parent = node.parent
                var depth = 0

                while (parent != null && depth < 5) {
                    if (parent.isClickable &&
                        parent.performAction(
                            AccessibilityNodeInfo.ACTION_CLICK
                        )
                    ) {
                        return true
                    }

                    parent = parent.parent
                    depth++
                }
            }

            for (i in 0 until node.childCount) {
                if (search(node.getChild(i))) {
                    return true
                }
            }

            return false
        }

        return search(root)
    }
}
