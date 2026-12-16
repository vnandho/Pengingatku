package com.pengingatku.widget

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.*

class MainActivity : Activity() {
    private val bg = Color.rgb(16, 22, 18)
    private val surface = Color.rgb(29, 38, 32)
    private val mint = Color.rgb(181, 238, 162)
    private val muted = Color.rgb(170, 187, 174)
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private lateinit var next: TextView
    private lateinit var permissions: LinearLayout
    private lateinit var undo: Button
    private lateinit var stop: Button
    private lateinit var filterButtons: List<Button>
    private var filter = 0
    private var query = ""
    private var deleted: AlarmItem? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        filter = savedInstanceState?.getInt("filter") ?: 0
        query = savedInstanceState?.getString("query").orEmpty()
        buildScreen()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("filter", filter)
        outState.putString("query", query)
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        if (!::list.isInitialized) return
        val prefs = getSharedPreferences("eling_scheduler_v2", MODE_PRIVATE)
        val exact = exactAllowed()
        if (!prefs.contains("exact") || prefs.getBoolean("exact", false) != exact) {
            AlarmScheduler.syncAll(this)
            TaskBellWidgetProvider.updateAll(this)
            prefs.edit().putBoolean("exact", exact).apply()
        }
        renderPermissions()
        render()
    }

    private fun buildScreen() {
        val scroll = ScrollView(this).apply { setBackgroundColor(bg); isFillViewport = true }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(28))
        }
        scroll.addView(content)
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titles.addView(label("Eling", 34f, Color.WHITE, true))
        titles.addView(label("Ingat yang penting.", 13f, muted))
        header.addView(titles, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(action("Bantuan", false) { showHelp() })
        content.addView(header, margins(20))
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(Color.rgb(38, 59, 43), 24)
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }
        hero.addView(label("PENGINGAT BERIKUTNYA", 11f, mint, true))
        next = label("Belum ada alarm aktif", 25f, Color.WHITE, true)
        next.setPadding(0, dp(8), 0, dp(6))
        hero.addView(next)
        status = label("", 13f, muted)
        hero.addView(status)
        content.addView(hero, margins(12))
        content.addView(action("+  Tambah pengingat", true) { openEditor(null) }, margins(16))
        stop = action("Matikan alarm yang berbunyi", false) {
            stopService(Intent(this, AlarmRingService::class.java))
            stop.visibility = View.GONE
        }
        content.addView(stop, margins(10))
        permissions = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(permissions)
        content.addView(label("Pengingat saya", 20f, Color.WHITE, true), margins(9))
        val search = EditText(this).apply {
            hint = "Cari catatan atau jam…"
            setText(query)
            setSingleLine(true)
            textSize = 14f
            setTextColor(Color.WHITE)
            setHintTextColor(muted)
            background = shape(surface, 16)
            setPadding(dp(15), 0, dp(15), 0)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    query = s?.toString().orEmpty()
                    if (::list.isInitialized) render()
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        content.addView(search, margins(10).apply { height = dp(52) })
        val filters = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        filterButtons = listOf("Semua", "Aktif", "Nonaktif").mapIndexed { i, name ->
            action(name, false) { filter = i; render() }.also {
                filters.addView(it, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                    if (i != 0) leftMargin = dp(6)
                })
            }
        }
        content.addView(filters, margins(12))
        undo = action("Pengingat dihapus · Urungkan", false) {
            deleted?.let { item ->
                TaskStore.upsert(this, item)
                AlarmScheduler.schedule(this, item)
                TaskBellWidgetProvider.updateAll(this)
            }
            deleted = null
            render()
        }.apply { visibility = View.GONE }
        content.addView(undo, margins(8))
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(list)
        content.addView(label("Data tersimpan di perangkat · Offline", 12f, muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, 0)
        })
        setContentView(scroll)
        if (Build.VERSION.SDK_INT >= 35) scroll.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(android.view.WindowInsets.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        content.isFocusableInTouchMode = true
        content.requestFocus()
    }

    private fun render() {
        val items = TaskStore.load(this)
        val active = items.filter { it.enabled }
        val nearest = active.minByOrNull { AlarmScheduler.nextTriggerAt(it) }
        next.text = nearest?.let {
            val whenText = java.text.SimpleDateFormat("EEE, HH:mm", java.util.Locale("id", "ID"))
                .format(java.util.Date(AlarmScheduler.nextTriggerAt(it)))
            "$whenText\n${it.note}"
        } ?: "Belum ada alarm aktif"
        status.text = "${active.size} aktif  ·  ${items.size} pengingat"
        stop.visibility = if (AlarmRingService.activeItemId != null) View.VISIBLE else View.GONE
        undo.visibility = if (deleted != null) View.VISIBLE else View.GONE
        filterButtons.forEachIndexed { i, button ->
            button.background = shape(if (i == filter) mint else surface, 16)
            button.setTextColor(if (i == filter) bg else Color.WHITE)
        }
        val shown = items.filter {
            (filter == 0 || (filter == 1 && it.enabled) || (filter == 2 && !it.enabled)) &&
                (query.isBlank() || "${it.note} ${it.detail} ${it.timeLabel()}".contains(query.trim(), ignoreCase = true))
        }.sortedWith(compareBy<AlarmItem> { !it.enabled }.thenBy { AlarmScheduler.nextTriggerAt(it) }.thenBy { it.id })
        list.removeAllViews()
        if (shown.isEmpty()) {
            list.addView(label(if (items.isEmpty()) "Belum ada pengingat. Tambahkan yang pertama." else "Tidak ada hasil.", 15f, muted).apply {
                background = shape(surface, 20)
                setPadding(dp(16), dp(25), dp(16), dp(25))
            })
        }
        shown.forEach { addRow(it) }
    }

    private fun addRow(item: AlarmItem) {
        val holder = FrameLayout(this).apply { background = shape(Color.rgb(98, 45, 45), 20) }
        holder.addView(label("HAPUS", 13f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(-1, -1))
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(12), dp(12))
            background = shape(surface, 20)
            minimumHeight = dp(84)
        }
        val time = label(item.timeLabel(), 22f, if (item.enabled) mint else muted, true)
        time.setOnClickListener { openEditor(item.id, AlarmEditActivity.MODE_TIME) }
        row.addView(time, LinearLayout.LayoutParams(dp(76), -2))
        val notes = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        notes.addView(label(item.note, 16f, Color.WHITE, true).apply { maxLines = 2 })
        if (item.detail.isNotBlank()) notes.addView(label(item.detail, 12f, muted).apply { maxLines = 2 })
        notes.addView(label(item.repeatLabel(), 11f, muted).apply { setPadding(0, dp(5), 0, 0) })
        row.addView(notes, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(Switch(this).apply {
            contentDescription = "Alarm ${item.note}"
            isChecked = item.enabled
            setOnCheckedChangeListener { _, checked ->
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                val updated = item.copy(enabled = checked)
                TaskStore.upsert(this@MainActivity, updated)
                AlarmScheduler.schedule(this@MainActivity, updated)
                if (!checked) AlarmRingService.stopIfMatches(this@MainActivity, item.id)
                TaskBellWidgetProvider.updateAll(this@MainActivity)
                render()
                renderPermissions()
            }
        })
        holder.addView(row, FrameLayout.LayoutParams(-1, -2))
        var startX = 0f
        var startY = 0f
        var swipe = false
        var thresholdHit = false
        notes.isClickable = true
        notes.setOnClickListener { openEditor(item.id) }
        notes.setOnLongClickListener {
            AlertDialog.Builder(this).setTitle("Hapus pengingat?").setMessage(item.note)
                .setNegativeButton("Batal", null).setPositiveButton("Hapus") { _, _ -> remove(item) }.show()
            true
        }
        notes.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> { startX = event.rawX; startY = event.rawY; swipe = false; thresholdHit = false; false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - startX
                    val dy = event.rawY - startY
                    if (!swipe && kotlin.math.abs(dx) > ViewConfiguration.get(this).scaledTouchSlop &&
                        kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.3f) {
                        swipe = true
                        v.parent.requestDisallowInterceptTouchEvent(true)
                    }
                    if (swipe) {
                        row.translationX = dx.coerceIn(-dp(150).toFloat(), dp(150).toFloat())
                        if (!thresholdHit && kotlin.math.abs(dx) > dp(100)) {
                            thresholdHit = true
                            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        }
                    }
                    swipe
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val wasSwipe = swipe
                    v.parent.requestDisallowInterceptTouchEvent(false)
                    if (swipe && event.actionMasked == MotionEvent.ACTION_UP && kotlin.math.abs(event.rawX - startX) >= dp(100)) {
                        row.animate().translationX(if (event.rawX > startX) holder.width.toFloat() else -holder.width.toFloat())
                            .alpha(0f).setDuration(160).withEndAction { remove(item) }.start()
                    } else if (swipe) {
                        row.animate().translationX(0f).setDuration(160).start()
                    }
                    swipe = false
                    wasSwipe
                }
                else -> false
            }
        }
        list.addView(holder, margins(8))
    }

    private fun remove(item: AlarmItem) {
        deleted = item
        TaskStore.remove(this, item.id)
        AlarmScheduler.cancel(this, item.id)
        AlarmRingService.stopIfMatches(this, item.id)
        TaskBellWidgetProvider.updateAll(this)
        render()
    }

    private fun exactAllowed(): Boolean = Build.VERSION.SDK_INT < 31 ||
        (getSystemService(ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()

    private fun renderPermissions() {
        permissions.removeAllViews()
        if (!exactAllowed()) {
            permissions.addView(label("Alarm bisa terlambat tanpa izin alarm tepat waktu.", 13f, mint), margins(5))
            permissions.addView(action("Aktifkan alarm tepat waktu", false) {
                try { startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))) }
                catch (_: Exception) { openSettings() }
            }, margins(10))
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permissions.addView(action("Izinkan notifikasi alarm", false) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1201)
            }, margins(10))
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        renderPermissions()
    }

    private fun showHelp() {
        AlertDialog.Builder(this).setTitle("Widget & alarm")
            .setMessage("Widget: tekan lama layar utama, pilih Widget → Eling. Ketuk jam atau catatan untuk mengedit; bel untuk menyalakan atau mematikan alarm.\n\nMIUI: bila alarm terlambat, cek Autostart (jika tersedia), pengaturan baterai aplikasi → Tanpa batasan, serta izin alarm tepat waktu. Nama menu bisa berbeda. Jangan paksa berhenti aplikasi.\n\nGeser catatan untuk menghapus, lalu pilih Urungkan jika perlu. Alarm berhenti otomatis setelah 10 menit.")
            .setNegativeButton("Tutup", null).setPositiveButton("Info aplikasi") { _, _ -> openSettings() }.show()
    }

    private fun openSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    private fun openEditor(id: Long?, mode: String = if (id == null) AlarmEditActivity.MODE_NEW else AlarmEditActivity.MODE_EDIT) {
        startActivity(Intent(this, AlarmEditActivity::class.java).apply {
            if (id != null) putExtra(AlarmEditActivity.EXTRA_ITEM_ID, id)
            putExtra(AlarmEditActivity.EXTRA_MODE, mode)
        })
    }

    private fun action(value: String, primary: Boolean, run: () -> Unit): Button = Button(this).apply {
        text = value
        isAllCaps = false
        textSize = 14f
        minHeight = dp(48)
        minimumHeight = dp(48)
        setTextColor(if (primary) bg else Color.WHITE)
        background = shape(if (primary) mint else surface, 16)
        setPadding(dp(12), dp(8), dp(12), dp(8))
        setOnClickListener {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            animate().cancel()
            scaleX = .97f
            scaleY = .97f
            animate().scaleX(1f).scaleY(1f).setDuration(120).start()
            run()
        }
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun shape(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }
    private fun margins(bottom: Int) = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(bottom) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density + .5f).toInt()
}
