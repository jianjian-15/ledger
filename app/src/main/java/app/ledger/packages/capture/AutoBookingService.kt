package app.ledger.packages.capture

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import app.ledger.packages.processing.PendingTransactionProcessingService
import app.ledger.packages.capture.lib.BillPromptController
import app.ledger.packages.contracts.PendingTransactionRepository
import app.ledger.packages.contracts.CategoryRepository
import app.ledger.packages.contracts.WalletRepository
import dagger.hilt.android.AndroidEntryPoint
import java.security.MessageDigest
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay

/** Captures only explicit transaction detail screens; never confirms automatically. */
@AndroidEntryPoint
class AutoBookingService : AccessibilityService() {
    @Inject lateinit var transactionProcessor: PendingTransactionProcessingService
    @Inject lateinit var pendingRepository: PendingTransactionRepository
    @Inject lateinit var categoryRepository: CategoryRepository
    @Inject lateinit var walletRepository: WalletRepository
    private var promptController: BillPromptController? = null

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val captured = linkedMapOf<String, Long>()
    private val inFlight = mutableSetOf<String>()
    private var lastCaptureTime = -CAPTURE_INTERVAL_MS
    private var trailingCapture: Job? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        val config = serviceInfo ?: AccessibilityServiceInfo()
        config.eventTypes = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        config.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
        config.packageNames = BILL_PACKAGES.toTypedArray()
        config.notificationTimeout = 300
        serviceInfo = config
        promptController?.close()
        promptController = BillPromptController(this, serviceScope, pendingRepository,
            categoryRepository, walletRepository, transactionProcessor)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType !in setOf(
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            )) return
        val packageName = event.packageName?.toString() ?: return
        if (packageName !in BILL_PACKAGES) return
        val now = SystemClock.elapsedRealtime()
        val wait = (CAPTURE_INTERVAL_MS - (now - lastCaptureTime)).coerceAtLeast(0L)
        trailingCapture?.cancel()
        if (wait > 0) {
            trailingCapture = serviceScope.launch {
                delay(wait)
                lastCaptureTime = SystemClock.elapsedRealtime()
                captureWindow(packageName)
            }
        } else {
            lastCaptureTime = now
            captureWindow(packageName)
        }
    }

    private fun captureWindow(packageName: String) {
        val now = SystemClock.elapsedRealtime()
        val root = rootInActiveWindow ?: return
        val text = try {
            if (root.packageName?.toString() != packageName) return
            val lines = mutableListOf<String>()
            val traversal = intArrayOf(0, 0)
            collectText(root, lines, 0, traversal)
            // Incomplete windows may hide a second amount: never guess from a truncated scan.
            if (traversal[1] != 0) return
            lines.joinToString("\n").trim()
        } finally {
            @Suppress("DEPRECATION")
            root.recycle()
        }
        if (text.isBlank() || text.length > MAX_TEXT_LENGTH) return
        if (DETAIL_MARKERS.none(text::contains)) return
        // A full bill list or order history is not an individual payment.
        if (LIST_MARKERS.any(text::contains)) return
        val digest = MessageDigest.getInstance("SHA-256")
            .digest((packageName + "\n" + text).toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        captured.entries.removeAll { now - it.value >= DEDUP_WINDOW_MS }
        if (digest in captured || !inFlight.add(digest)) return
        serviceScope.launch {
            try {
                val pending = transactionProcessor.capturePendingTransaction(text)
                val source = when (packageName) {
                    "com.tencent.mm" -> "微信"
                    "com.eg.android.AlipayGphone" -> "支付宝"
                    else -> "淘宝"
                }
                promptController?.offer(pending, source)
                captured[digest] = SystemClock.elapsedRealtime()
                while (captured.size > MAX_RECENT_CAPTURES) {
                    captured.remove(captured.keys.first())
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IllegalArgumentException) {
                // Ambiguous amounts are deliberately not saved as zero/wrong entries.
                captured[digest] = SystemClock.elapsedRealtime()
            } catch (_: Exception) {
                // Do not log bill contents, account identifiers, or exception messages.
                Log.w(TAG, "账单捕获失败，保留原始账单并等待重试")
            } finally {
                inFlight.remove(digest)
            }
        }
    }

    private fun collectText(
        node: AccessibilityNodeInfo,
        output: MutableList<String>,
        depth: Int,
        visited: IntArray
    ) {
        if (depth > MAX_DEPTH || visited[0] >= MAX_NODES) {
            visited[1] = 1
            return
        }
        visited[0]++
        if (!node.isVisibleToUser) return
        node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let(output::add)
        for (index in 0 until node.childCount) {
            if (visited[0] >= MAX_NODES) {
                visited[1] = 1
                break
            }
            val child = node.getChild(index) ?: continue
            try {
                collectText(child, output, depth + 1, visited)
            } finally {
                @Suppress("DEPRECATION")
                child.recycle()
            }
        }
    }

    override fun onInterrupt() { promptController?.hideAll() }

    override fun onDestroy() {
        promptController?.close()
        promptController = null
        serviceScope.cancel()
        captured.clear()
        inFlight.clear()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "AutoBookingService"
        const val MAX_DEPTH = 16
        const val MAX_NODES = 300
        const val MAX_TEXT_LENGTH = 12000
        const val CAPTURE_INTERVAL_MS = 1000L
        const val DEDUP_WINDOW_MS = 5 * 60 * 1000L
        const val MAX_RECENT_CAPTURES = 100
        val BILL_PACKAGES = setOf("com.taobao.taobao", "com.eg.android.AlipayGphone", "com.tencent.mm")
        val DETAIL_MARKERS = listOf("账单详情", "交易详情", "支付成功", "付款成功", "收款成功")
        val LIST_MARKERS = listOf("账单列表", "交易记录", "全部订单")
    }
}
