package com.pengingatku.widget

import android.app.Activity
import android.app.AlarmManager
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar

class AlarmEditActivity : Activity() {
    companion object {
        const val EXTRA_ITEM_ID = "item_id"
        const val EXTRA_MODE = "edit_mode"
        const val EXTRA_FROM_WIDGET = "from_widget"
        const val MODE_NEW = "new"
        const val MODE_EDIT = "edit"
        const val MODE_TIME = "time"
    }

    private val fromWidget: Boolean get() = intent.getBooleanExtra(EXTRA_FROM_WIDGET, false)
    private var itemId: Long = 0L
    private var hour: Int = 8
    private var minute: Int = 0
    private var isExisting = false
    private lateinit var noteInput: EditText
    private lateinit var detailInput: EditText
    private lateinit var timeButton: TextView
    private lateinit var activeSwitch: Switch
    private lateinit var repeatInput: Spinner
    private lateinit var deleteButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        val timeOnly = intent.getStringExtra(EXTRA_MODE) == MODE_TIME
        if (timeOnly) setTheme(R.style.TimeEditTheme)
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(16, 22, 18)
        window.navigationBarColor = Color.rgb(16, 22, 18)

        itemId = intent.getLongExtra(EXTRA_ITEM_ID, 0L)
        val existing = if (itemId != 0L) TaskStore.find(this, itemId) else null
        isExisting = existing != null
        if (existing != null) {
            hour = existing.hour
            minute = existing.minute
        } else {
            val now = Calendar.getInstance().apply { add(Calendar.MINUTE, 1) }
            hour = now.get(Calendar.HOUR_OF_DAY)
            minute = now.get(Calendar.MINUTE)
        }

        if (timeOnly) {
            if (existing == null) {
                Toast.makeText(this, "Pengingat tidak ditemukan", Toast.LENGTH_SHORT).show()
                finish()
                return
            }
            showNumericTimePanel(existing, savedInstanceState, direct = true)
            return
        }
        buildScreen(existing)
    }

    private var quickHour: EditText? = null
    private var quickMinute: EditText? = null

    override fun onSaveInstanceState(outState: Bundle) {
        quickHour?.let { outState.putString("quick_hour", it.text.toString()) }
        quickMinute?.let { outState.putString("quick_minute", it.text.toString()) }
        super.onSaveInstanceState(outState)
    }

    private fun showNumericTimePanel(item: AlarmItem?, state: Bundle?, direct: Boolean) {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(10), dp(24), dp(8))
        }
        if (direct && item != null) panel.addView(TextView(this).apply {
            text = item.note
            textSize = 14f
            setTextColor(Color.LTGRAY)
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(0, 0, 0, dp(16))
        })
        val fields = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        fun timeField(label: String, value: String, inputAction: Int): EditText = EditText(this).apply {
            id = View.generateViewId()
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            keyListener = android.text.method.DigitsKeyListener.getInstance("0123456789")
            setRawInputType(android.text.InputType.TYPE_CLASS_NUMBER)
            filters = arrayOf(android.text.InputFilter.LengthFilter(2))
            setSingleLine(true)
            imeOptions = inputAction
            setText(value)
            setSelectAllOnFocus(true)
            contentDescription = label
            gravity = Gravity.CENTER
            textSize = 36f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(Color.WHITE)
            background = roundedDrawable(Color.rgb(33, 45, 37), Color.rgb(83, 100, 87), 16)
            setPadding(dp(6), dp(8), dp(6), dp(8))
        }
        val h = timeField("Jam", state?.getString("quick_hour") ?: String.format(java.util.Locale.ROOT, "%02d", hour), EditorInfo.IME_ACTION_NEXT)
        val m = timeField("Menit", state?.getString("quick_minute") ?: String.format(java.util.Locale.ROOT, "%02d", minute), EditorInfo.IME_ACTION_DONE)
        quickHour = h
        quickMinute = m
        h.nextFocusForwardId = m.id
        h.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                h.error = null
                if (h.hasFocus() && s?.length == 2) {
                    val value = s.toString().toIntOrNull()
                    if (value == null || value !in 0..23) {
                        h.error = "Jam harus 00–23"
                    } else {
                        h.post {
                            if (h.hasFocus() && h.text.length == 2 && (h.text.toString().toIntOrNull() ?: -1) in 0..23) {
                                m.requestFocus()
                                m.selectAll()
                            }
                        }
                    }
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        fun fieldColumn(label: String, field: EditText): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(field, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(76)))
            addView(TextView(this@AlarmEditActivity).apply {
                text = label
                gravity = Gravity.CENTER
                textSize = 12f
                setTextColor(Color.LTGRAY)
                setPadding(0, dp(6), 0, 0)
            })
        }
        fields.addView(fieldColumn("Jam (00–23)", h), LinearLayout.LayoutParams(0, -2, 1f))
        fields.addView(TextView(this).apply {
            text = ":"
            textSize = 34f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
        }, LinearLayout.LayoutParams(dp(24), dp(76)).apply { gravity = Gravity.TOP })
        fields.addView(fieldColumn("Menit (00–59)", m), LinearLayout.LayoutParams(0, -2, 1f))
        panel.addView(fields)
        panel.addView(TextView(this).apply {
            text = "Format 24 jam"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.LTGRAY)
            setPadding(0, dp(12), 0, 0)
        })
        var accepted = false
        val dialog = AlertDialog.Builder(this)
            .setTitle("Ubah jam")
            .setView(panel)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan", null)
            .create()
        dialog.setOnDismissListener {
            if (!isFinishing && !isChangingConfigurations && (direct || (fromWidget && !accepted))) closeEditor()
            quickHour = null
            quickMinute = null
        }
        dialog.setOnShowListener {
            fun save() {
                val hourValue = h.text.toString().toIntOrNull()
                val minuteValue = m.text.toString().toIntOrNull()
                if (hourValue == null || hourValue !in 0..23) {
                    h.error = "Jam harus 00–23"
                    h.requestFocus()
                    h.selectAll()
                    return
                }
                if (minuteValue == null || minuteValue !in 0..59) {
                    m.error = "Menit harus 00–59"
                    m.requestFocus()
                    m.selectAll()
                    return
                }
                if (!direct) {
                    hour = hourValue
                    minute = minuteValue
                    timeButton.text = formatTime()
                    accepted = true
                    dialog.dismiss()
                    return
                }
                val current = item?.let { TaskStore.find(this, it.id) }
                if (current == null) {
                    Toast.makeText(this, "Pengingat tidak ditemukan", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                    return
                }
                val updated = current.copy(hour = hourValue, minute = minuteValue)
                TaskStore.upsert(this, updated)
                AlarmScheduler.schedule(this, updated)
                TaskBellWidgetProvider.updateAll(this)
                Toast.makeText(this, "Jam disimpan", Toast.LENGTH_SHORT).show()
                accepted = true
                closeEditor()
                dialog.dismiss()
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { save() }
            h.setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_NEXT) {
                    val value = h.text.toString().toIntOrNull()
                    if (value == null || value !in 0..23) {
                        h.error = "Jam harus 00–23"
                        h.selectAll()
                    } else {
                        m.requestFocus()
                        m.selectAll()
                    }
                    true
                } else false
            }
            m.setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_DONE) { save(); true } else false
            }
            dialog.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
            dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            h.requestFocus()
            h.selectAll()
            h.post {
                if (dialog.isShowing) {
                    (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager)
                        .showSoftInput(h, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
                }
            }
        }
        dialog.show()
    }

    private fun buildScreen(existing: AlarmItem?) {
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.rgb(16, 22, 18)); isFillViewport = true }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(25), dp(20), dp(28))
        }
        scroll.addView(content)
        content.addView(TextView(this).apply {
            text = if (isExisting) "Edit catatan" else "Catatan baru"
            textSize = 25f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        })
        content.addView(TextView(this).apply {
            text = "Atur jam, isi catatan, lalu aktifkan bell."
            textSize = 12f
            setTextColor(Color.GRAY)
            setPadding(0, dp(5), 0, dp(22))
        })

        content.addView(fieldLabel("JAM ALARM"))
        timeButton = TextView(this).apply {
            text = formatTime()
            textSize = 30f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = roundedDrawable(Color.rgb(33, 45, 37), Color.rgb(83, 83, 83), 22)
            setOnClickListener { tapFeedback(this) { showNumericTimePanel(null, null, direct = false) } }
        }
        content.addView(timeButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(78)).apply { bottomMargin = dp(20) })

        content.addView(fieldLabel("CATATAN"))
        noteInput = editField("Contoh: mengerjakan tugas skill chat", existing?.note ?: "")
        noteInput.maxLines = 2
        content.addView(noteInput, fieldParams())

        content.addView(fieldLabel("DETAIL TAMBAHAN (OPSIONAL)"))
        detailInput = editField("Contoh: email, lokasi, atau keterangan lain", existing?.detail ?: "")
        detailInput.maxLines = 2
        content.addView(detailInput, fieldParams())

        content.addView(fieldLabel("ULANGI ALARM"))
        repeatInput = Spinner(this).apply {
            adapter = ArrayAdapter(this@AlarmEditActivity, android.R.layout.simple_spinner_item,
                listOf("Setiap hari", "Senin–Jumat", "Sabtu–Minggu")).also {
                it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            setSelection(listOf("daily", "weekdays", "weekends").indexOf(existing?.repeatMode ?: "daily").coerceAtLeast(0))
            contentDescription = "Jadwal pengulangan alarm"
            background = roundedDrawable(Color.rgb(30, 39, 34), Color.rgb(60, 76, 66), 18)
            setPadding(dp(12), 0, dp(12), 0)
        }
        content.addView(repeatInput, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)).apply { bottomMargin = dp(16) })

        val alarmCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(15), dp(10), dp(12), dp(10))
            background = roundedDrawable(Color.rgb(28, 37, 31), Color.rgb(61, 61, 61), 20)
        }
        val alarmText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        alarmText.addView(TextView(this).apply { text = "Aktifkan alarm"; textSize = 15f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD })
        alarmText.addView(TextView(this).apply { text = "Berbunyi sesuai jadwal saat aktif"; textSize = 11f; setTextColor(Color.GRAY); setPadding(0, dp(3), 0, 0) })
        alarmCard.addView(alarmText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        activeSwitch = Switch(this).apply { isChecked = existing?.enabled ?: false }
        alarmCard.addView(activeSwitch)
        content.addView(alarmCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(68)).apply { topMargin = dp(7); bottomMargin = dp(20) })

        val saveButton = Button(this).apply {
            text = "Simpan"
            isAllCaps = false
            textSize = 15f
            setTextColor(Color.BLACK)
            background = roundedDrawable(Color.rgb(181, 238, 162), Color.rgb(181, 238, 162), 20)
            setOnClickListener { tapFeedback(this) { saveItem() } }
        }
        content.addView(saveButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)).apply { bottomMargin = dp(10) })

        val cancelButton = Button(this).apply {
            text = "Batal"
            isAllCaps = false
            textSize = 15f
            setTextColor(Color.WHITE)
            background = roundedDrawable(Color.rgb(28, 37, 31), Color.rgb(66, 66, 66), 18)
            setOnClickListener { closeEditor() }
        }
        content.addView(cancelButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply { bottomMargin = dp(10) })

        deleteButton = Button(this).apply {
            text = "Hapus catatan"
            isAllCaps = false
            textSize = 13f
            setTextColor(Color.rgb(255, 140, 140))
            background = roundedDrawable(Color.rgb(30, 20, 20), Color.rgb(90, 50, 50), 18)
            visibility = if (isExisting) View.VISIBLE else View.GONE
            setOnClickListener { confirmDelete() }
        }
        content.addView(deleteButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)))
        content.addView(TextView(this).apply {
            text = "Catatan tersimpan di perangkat. Tidak perlu koneksi internet."
            textSize = 11f
            setTextColor(Color.GRAY)
            gravity = Gravity.CENTER
            setPadding(0, dp(20), 0, 0)
        })
        setContentView(scroll)
        if (Build.VERSION.SDK_INT >= 35) scroll.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(android.view.WindowInsets.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    private fun saveItem() {
        val note = noteInput.text?.toString()?.trim().orEmpty()
        if (note.isBlank()) {
            noteInput.error = "Isi catatan terlebih dahulu"
            noteInput.requestFocus()
            return
        }
        if (itemId == 0L) itemId = System.currentTimeMillis()
        val item = AlarmItem(
            id = itemId,
            hour = hour,
            minute = minute,
            note = note,
            detail = detailInput.text?.toString()?.trim().orEmpty(),
            enabled = activeSwitch.isChecked,
            repeatMode = listOf("daily", "weekdays", "weekends")[repeatInput.selectedItemPosition.coerceIn(0, 2)]
        )
        TaskStore.upsert(this, item)
        AlarmScheduler.schedule(this, item)
        if (!item.enabled) AlarmRingService.stopIfMatches(this, item.id)
        TaskBellWidgetProvider.updateAll(this)
        Toast.makeText(this, "Catatan disimpan", Toast.LENGTH_SHORT).show()

        val needsExactPermission = item.enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !(getSystemService(ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()
        if (fromWidget) {
            if (needsExactPermission) {
                Toast.makeText(this, "Izinkan alarm tepat waktu di pengaturan Eling", Toast.LENGTH_LONG).show()
            }
            returnToHome()
            return
        }
        if (needsExactPermission) {
            try {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
            } catch (_: Exception) {
                Toast.makeText(this, "Aktifkan Alarm & pengingat melalui Info aplikasi", Toast.LENGTH_LONG).show()
            }
        }
        finish()
    }

    private fun closeEditor() {
        if (isFinishing) return
        if (fromWidget) returnToHome() else finish()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        closeEditor()
    }

    private fun returnToHome() {
        // Hide the active system IME before returning to the launcher.
        val imm = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
        val focused = quickHour?.takeIf { it.hasFocus() } ?: quickMinute?.takeIf { it.hasFocus() } ?: currentFocus
        focused?.let { imm.hideSoftInputFromWindow(it.windowToken, 0) }
        try {
            startActivity(Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: android.content.ActivityNotFoundException) {
            // Finishing still returns to the previous screen on unusual launchers.
        }
        finish()
    }

    private fun confirmDelete() {
        AlertDialog.Builder(this)
            .setTitle("Hapus catatan?")
            .setMessage("Alarm untuk catatan ini juga akan dimatikan.")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                TaskStore.remove(this, itemId)
                AlarmScheduler.cancel(this, itemId)
                AlarmRingService.stopIfMatches(this, itemId)
                TaskBellWidgetProvider.updateAll(this)
                closeEditor()
            }
            .show()
    }

    private fun formatTime(): String = String.format(java.util.Locale.ROOT, "%02d:%02d", hour, minute)

    private fun fieldLabel(textValue: String): TextView = TextView(this).apply {
        text = textValue
        textSize = 10f
        letterSpacing = 0.08f
        setTextColor(Color.rgb(160, 160, 160))
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(2), 0, 0, dp(8))
    }

    private fun editField(hintValue: String, value: String): EditText = EditText(this).apply {
        setText(value)
        hint = hintValue
        textSize = 14f
        setTextColor(Color.WHITE)
        setHintTextColor(Color.rgb(115, 115, 115))
        setPadding(dp(15), dp(12), dp(15), dp(12))
        background = roundedDrawable(Color.rgb(28, 37, 31), Color.rgb(66, 66, 66), 18)
        imeOptions = EditorInfo.IME_ACTION_NEXT
        setSingleLine(false)
    }

    private fun fieldParams(): LinearLayout.LayoutParams = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, dp(62)
    ).apply { bottomMargin = dp(17) }

    private fun roundedDrawable(fill: Int, stroke: Int, radiusDp: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(radiusDp).toFloat()
        setColor(fill)
        setStroke(dp(1), stroke)
    }

    private fun tapFeedback(view: View, action: () -> Unit) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        view.animate().cancel()
        view.animate().scaleX(0.975f).scaleY(0.975f).setDuration(75)
            .setInterpolator(AccelerateDecelerateInterpolator()).withEndAction {
                view.animate().scaleX(1f).scaleY(1f).setDuration(115)
                    .setInterpolator(AccelerateDecelerateInterpolator()).withEndAction { action() }.start()
            }.start()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
