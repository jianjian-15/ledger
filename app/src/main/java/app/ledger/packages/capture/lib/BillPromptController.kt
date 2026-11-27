package app.ledger.packages.capture.lib

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.PowerManager
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import androidx.core.content.ContextCompat
import app.ledger.packages.capture.PromptQueue
import app.ledger.packages.contracts.CategoryRepository
import app.ledger.packages.contracts.PendingTransactionRepository
import app.ledger.packages.contracts.WalletRepository
import app.ledger.packages.model.CategoryType
import app.ledger.packages.model.Money
import app.ledger.packages.model.PendingTransaction
import app.ledger.packages.model.Transaction
import app.ledger.packages.processing.PendingTransactionProcessingService
import app.ledger.packages.processing.TransactionTextParser
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Owned by the accessibility service. No overlay permission, Activity launch or auto-confirm. */
class BillPromptController(
    private val service: AccessibilityService,
    private val scope: CoroutineScope,
    private val pendingRepository: PendingTransactionRepository,
    private val categoriesRepository: CategoryRepository,
    private val walletsRepository: WalletRepository,
    private val processor: PendingTransactionProcessingService
) {
    private val manager = service.getSystemService(WindowManager::class.java)
    private val queue = PromptQueue()
    private val prefs = service.getSharedPreferences("bill_prompt_receipts", Context.MODE_PRIVATE)
    private val green = Color.rgb(40, 92, 73)
    private val ink = Color.rgb(29, 48, 43)
    private var root: View? = null
    private var current: String? = null
    private var loading = false
    private var busy = false
    private var closed = false
    private val lockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) { hideAll() }
    }
    init {
        ContextCompat.registerReceiver(service, lockReceiver,
            IntentFilter().apply { addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_USER_PRESENT) },
            ContextCompat.RECEIVER_NOT_EXPORTED)
    }
    private fun unlocked(): Boolean =
        service.getSystemService(PowerManager::class.java).isInteractive &&
            !service.getSystemService(KeyguardManager::class.java).isKeyguardLocked

    fun offer(bill: PendingTransaction, source: String) {
        if (closed || !unlocked() || prefs.contains(bill.id)) return
        if (!queue.offer(bill.id)) return
        sources[bill.id] = source
        next()
    }
    private val sources = mutableMapOf<String, String>()

    private fun next() {
        if (closed || root != null || loading || busy || !unlocked()) return
        val id = queue.peek() ?: return
        loading = true
        scope.launch {
            try {
                val bill = pendingRepository.getPendingTransactionById(id)
                if (bill == null) { queue.remove(id); sources.remove(id); return@launch }
                val detected = TransactionTextParser.inferType(bill.rawData)
                val categories = categoriesRepository.getAllCategories().first()
                    .filter { detected == null || (it.type == CategoryType.INCOME) == (detected == Transaction.TxType.INCOME) }
                    .sortedBy { it.sortingOrder }
                val wallets = walletsRepository.getAllWallets().first().sortedBy { it.sortingOrder }
                if (closed || queue.peek() != id || !unlocked()) return@launch
                show(bill, categories, wallets, detected)
                // Persist only after successful display. Bound receipts; they hold IDs, not bill text.
                withContext(Dispatchers.IO) {
                    val edit = prefs.edit().putLong(id, System.currentTimeMillis())
                    prefs.all.entries.sortedByDescending { (it.value as? Long) ?: 0L }.drop(499).forEach { edit.remove(it.key) }
                    edit.commit()
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { queue.remove(id); sources.remove(id) /* pending remains available in app */ }
            finally {
                loading = false
                if (root == null && !closed) { delay(800); next() }
            }
        }
    }

    private fun dp(value: Int) = (value * service.resources.displayMetrics.density).toInt()
    private fun background(color: Int, radius: Int = 16) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }
    private fun text(value: String, size: Float = 14f, color: Int = ink) = TextView(service).apply {
        text = value; textSize = size; setTextColor(color)
    }
    private fun show(bill: PendingTransaction, categories: List<app.ledger.packages.model.Category>,
                     wallets: List<app.ledger.packages.model.Wallet>, detected: Transaction.TxType?) {
        val overlay = object : FrameLayout(service) {
            override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
                if (event.keyCode == android.view.KeyEvent.KEYCODE_BACK) {
                    if(event.action == android.view.KeyEvent.ACTION_UP && !busy) hideAll()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            setBackgroundColor(0x66000000); isFocusableInTouchMode = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            setOnClickListener { if (!busy) hideAll() }
        }
        val scroll = ScrollView(service).apply { isFillViewport = false; setOnClickListener { } }
        val card = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(18), dp(20), dp(16))
            background = background(Color.rgb(255,254,249), 26); setOnClickListener { }
        }
        fun add(view: View, top: Int = 10) { card.addView(view, LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(top) }) }
        val header = LinearLayout(service).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(text("轻记 · 自动识别\n这笔要记账吗？", 19f).apply { setTypeface(null, Typeface.BOLD) }, LinearLayout.LayoutParams(0,-2,1f))
        val close = Button(service).apply { text = "×"; contentDescription = "稍后处理并关闭"; setOnClickListener { if (!busy) hideAll() } }
        header.addView(close, LinearLayout.LayoutParams(dp(48),dp(48))); add(header,0)
        add(text("${sources[bill.id] ?: "自动识别"} · ${when(detected){Transaction.TxType.INCOME -> "收入";Transaction.TxType.EXPENSE -> "支出";else -> "请通过分类核对收支"}}",12f,green))
        val amount = Money.requireAmount(bill.extractedAmount).setScale(2).toPlainString()
        add(text("${when(detected){Transaction.TxType.INCOME -> "+";Transaction.TxType.EXPENSE -> "−";else -> ""}}¥ $amount",36f,
            if(detected == Transaction.TxType.INCOME) green else Color.rgb(168,83,57)).apply { setTypeface(null,Typeface.BOLD) })
        // The parser currently stores the entire accessibility text as description: do not expose it.
        add(text("识别到账单，请核对金额与分类",14f))
        val dateKnown = TransactionTextParser.parse(bill.rawData)?.date != null
        add(text((if(dateKnown) "交易时间 · " else "采集时间 · ") + SimpleDateFormat("MM-dd HH:mm",Locale.getDefault()).format(Date(bill.extractedDate)),12f))
        fun spinner(label: String, names: List<String>): Spinner {
            add(text(label,12f,green))
            return Spinner(service).apply {
                adapter = ArrayAdapter(service, android.R.layout.simple_spinner_dropdown_item, listOf("请选择$label") + names)
                minimumHeight = dp(48); background = background(Color.rgb(239,243,232),10)
            }.also { add(it,4) }
        }
        val category = spinner("分类",categories.map { if(detected == null) "${if(it.type == CategoryType.INCOME) "收入" else "支出"} · ${it.name}" else it.name })
        val wallet = spinner("记入账户",wallets.map { it.name })
        categories.indexOfFirst { it.id == bill.suggestedCategoryId }.takeIf { it >= 0 }?.let { category.setSelection(it+1) }
        wallets.indexOfFirst { it.id == bill.suggestedWalletId }.takeIf { it >= 0 }?.let { wallet.setSelection(it+1) }
        val error = text("",12f,Color.rgb(170,61,46)).apply { visibility = View.GONE; accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }; add(error)
        if(categories.isEmpty() || wallets.isEmpty()) {
            error.text = "请先到轻记创建${if(categories.isEmpty()) "对应收支分类" else ""}${if(categories.isEmpty() && wallets.isEmpty()) "和" else ""}${if(wallets.isEmpty()) "账户" else ""}，这笔可以稍后处理。"
            error.visibility = View.VISIBLE
        }
        add(text("确认后才入账；识别不准确可稍后到待确认页编辑。",11f),12)
        val actions = LinearLayout(service).apply { orientation = LinearLayout.HORIZONTAL }
        val skip = Button(service).apply { text = "不记账"; setTextColor(green) }
        val save = Button(service).apply { text = "✓ 记一笔"; setTextColor(Color.WHITE); background = background(green,12) }
        actions.addView(skip,LinearLayout.LayoutParams(0,dp(52),1f).apply { marginEnd = dp(10) })
        actions.addView(save,LinearLayout.LayoutParams(0,dp(52),1.4f)); add(actions,14)
        val later = Button(service).apply { text = "稍后处理 · 保留到待确认"; setTextColor(green); setOnClickListener { if(!busy) hideAll() } }; add(later,6)
        add(text("仅本地处理 · 不会自动付款",10f).apply { gravity = Gravity.CENTER },4)
        fun enable(enabled: Boolean) {
            listOf<View>(skip, save, close, later, category, wallet).forEach { it.isEnabled = enabled }
            save.isEnabled = enabled && categories.isNotEmpty() && wallets.isNotEmpty()
        }
        fun submit(reject: Boolean) {
            if(busy) return
            val c = categories.getOrNull(category.selectedItemPosition-1)
            val w = wallets.getOrNull(wallet.selectedItemPosition-1)
            if(!reject && (c == null || w == null)) { error.text = "请选择分类和记入账户"; error.visibility = View.VISIBLE; return }
            busy = true; enable(false); error.visibility = View.GONE; save.text = if(reject) "处理中…" else "正在记账…"
            scope.launch {
                try {
                    if(reject) processor.rejectPendingTransaction(bill.id)
                    else check(processor.confirmPendingTransaction(bill.id,c!!.id,w!!.id,null,null,bill)) { "账单已处理" }
                    removeWindow(); queue.remove(bill.id); sources.remove(bill.id)
                } catch(e: CancellationException) { throw e }
                catch(_: Exception) {
                    error.text = "处理未成功，请重试；可到待确认页核对账单状态。"; error.visibility = View.VISIBLE
                } finally {
                    busy = false; enable(true); save.text = "✓ 记一笔"
                    if(root == null) { delay(1200); next() }
                }
            }
        }
        skip.setOnClickListener { submit(true) }; save.setOnClickListener { submit(false) }; enable(true)
        scroll.addView(card)
        val params = FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM).apply { setMargins(dp(12),dp(16),dp(12),dp(24)) }
        overlay.addView(scroll,params)
        overlay.setOnApplyWindowInsetsListener { view,insets ->
            view.setPadding(insets.systemWindowInsetLeft,insets.systemWindowInsetTop,insets.systemWindowInsetRight,insets.systemWindowInsetBottom)
            insets
        }
        val window = WindowManager.LayoutParams(-1,-1,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_SECURE,PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.BOTTOM; title = "轻记账单确认"; softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        manager.addView(overlay,window); root = overlay; current = bill.id
        overlay.requestFocus(); overlay.requestApplyInsets(); overlay.announceForAccessibility("轻记识别到账单，请选择是否记账")
    }
    private fun removeWindow() {
        root?.let { try { manager.removeViewImmediate(it) } catch(_: IllegalArgumentException) { } }
        root = null; current = null
    }
    fun hideAll() { queue.clear(); sources.clear(); removeWindow() }
    fun close() {
        closed = true; hideAll()
        try { service.unregisterReceiver(lockReceiver) } catch(_: IllegalArgumentException) { }
    }
}
