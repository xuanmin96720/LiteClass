package com.liteclass.app

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions

class MainActivity : AppCompatActivity() {

    private lateinit var rvCourses: RecyclerView
    private lateinit var tvSummary: TextView
    private lateinit var adapter: CourseAdapter
    private var courses = mutableListOf<Course>()

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) runOcrImport(uri)
    }

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            AlarmScheduler.rescheduleAll(this)
        } else {
            Toast.makeText(this, "未開啟通知權限，課前提醒將無法跳出", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        rvCourses = findViewById(R.id.rv_courses)
        tvSummary = findViewById(R.id.tv_summary)

        adapter = CourseAdapter(emptyList()) { course ->
            showEditDialog(course)
        }
        rvCourses.layoutManager = LinearLayoutManager(this)
        rvCourses.adapter = adapter

        findViewById<MaterialButton>(R.id.btn_add).setOnClickListener {
            showEditDialog(null)
        }
        findViewById<MaterialButton>(R.id.btn_import_image).setOnClickListener {
            pickImageLauncher.launch("image/*")
        }
        findViewById<MaterialButton>(R.id.btn_import_json).setOnClickListener {
            showJsonImportDialog()
        }
        findViewById<MaterialButton>(R.id.btn_settings).setOnClickListener {
            showReminderSettingDialog()
        }

        requestNotificationPermissionIfNeeded()
        reloadData()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun reloadData() {
        courses = CourseStore.loadCourses(this)
        adapter.submit(courses)
        val min = CourseStore.getRemindMinutes(this)
        val label = if (min < 0) "已關閉" else "課前 $min 分鐘"
        tvSummary.text = "共 ${courses.size} 堂課  ·  提醒：$label"
        AlarmScheduler.rescheduleAll(this)
        ClassWidgetProvider.refreshAll(this)
    }

    private fun showEditDialog(existing: Course?) {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_edit_course, null)
        val etName = view.findViewById<EditText>(R.id.et_name)
        val etRoom = view.findViewById<EditText>(R.id.et_room)
        val spinnerDay = view.findViewById<Spinner>(R.id.spinner_day)
        val etStart = view.findViewById<EditText>(R.id.et_start)
        val etEnd = view.findViewById<EditText>(R.id.et_end)

        val days = listOf("週一", "週二", "週三", "週四", "週五", "週六", "週日")
        spinnerDay.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, days)

        if (existing != null) {
            etName.setText(existing.name)
            etRoom.setText(existing.room)
            spinnerDay.setSelection((existing.dayOfWeek - 1).coerceIn(0, 6))
            etStart.setText(existing.startTime)
            etEnd.setText(existing.endTime)
        } else {
            etStart.setText("09:10")
            etEnd.setText("11:00")
        }

        val builder = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "新增課程" else "編輯課程")
            .setView(view)
            .setPositiveButton("儲存") { _, _ ->
                val name = etName.text.toString().trim()
                if (name.isBlank()) {
                    Toast.makeText(this, "請輸入課程名稱", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val day = spinnerDay.selectedItemPosition + 1
                val updated = Course(
                    id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                    name = name,
                    room = etRoom.text.toString().trim(),
                    dayOfWeek = day,
                    startTime = Course.normalizeTime(etStart.text.toString()),
                    endTime = Course.normalizeTime(etEnd.text.toString()),
                    colorHex = existing?.colorHex ?: Course.PALETTE[(day - 1) % Course.PALETTE.size]
                )
                if (existing != null) {
                    courses.removeAll { it.id == existing.id }
                }
                courses.add(updated)
                CourseStore.saveCourses(this, courses)
                reloadData()
            }
            .setNegativeButton("取消", null)

        if (existing != null) {
            builder.setNeutralButton("刪除") { _, _ ->
                courses.removeAll { it.id == existing.id }
                CourseStore.saveCourses(this, courses)
                reloadData()
            }
        }
        builder.show()
    }

    private fun runOcrImport(uri: Uri) {
        Toast.makeText(this, "正在辨識課表圖片…", Toast.LENGTH_SHORT).show()
        try {
            val image = InputImage.fromFilePath(this, uri)
            val recognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val parsed = TimetableOcrParser.parse(visionText)
                    if (parsed.isEmpty()) {
                        AlertDialog.Builder(this)
                            .setTitle("未辨識到完整課程")
                            .setMessage("圖片中沒有偵測到「課程 + 時間」。你也可以改用「文字匯入」，貼上課表 JSON 最準確。\n\n辨識到的文字：\n${visionText.text.take(400)}")
                            .setPositiveButton("確定", null)
                            .show()
                    } else {
                        val preview = parsed.joinToString("\n") {
                            "• ${it.dayLabel()} ${it.startTime} ${it.name} ${it.room}"
                        }
                        AlertDialog.Builder(this)
                            .setTitle("辨識到 ${parsed.size} 堂課")
                            .setMessage("$preview\n\n是否覆蓋現有課表？")
                            .setPositiveButton("覆蓋匯入") { _, _ ->
                                CourseStore.saveCourses(this, parsed)
                                reloadData()
                                Toast.makeText(this, "已匯入 ${parsed.size} 堂課", Toast.LENGTH_SHORT).show()
                            }
                            .setNeutralButton("加到後面") { _, _ ->
                                CourseStore.saveCourses(this, courses + parsed)
                                reloadData()
                            }
                            .setNegativeButton("取消", null)
                            .show()
                    }
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "辨識失敗：${e.localizedMessage}", Toast.LENGTH_LONG).show()
                }
        } catch (e: Exception) {
            Toast.makeText(this, "無法讀取圖片：${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    private fun showJsonImportDialog() {
        val et = EditText(this).apply {
            hint = "[{\"name\":\"微積分\",\"room\":\"15-0607\",\"day\":3,\"start\":\"13:10\",\"end\":\"15:00\"}]"
            minLines = 5
            setText(Course.listToJson(courses))
        }
        AlertDialog.Builder(this)
            .setTitle("JSON 課表匯入 / 備份")
            .setMessage("可直接複製備份，或貼上整理好的課表 JSON：")
            .setView(et)
            .setPositiveButton("匯入並儲存") { _, _ ->
                try {
                    val list = Course.listFromJson(et.text.toString())
                    CourseStore.saveCourses(this, list)
                    reloadData()
                    Toast.makeText(this, "已匯入 ${list.size} 堂課", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(this, "格式錯誤：${e.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showReminderSettingDialog() {
        val labels = arrayOf("課前 10 分鐘", "課前 15 分鐘", "課前 20 分鐘", "課前 30 分鐘", "關閉提醒")
        val values = intArrayOf(10, 15, 20, 30, -1)
        val current = CourseStore.getRemindMinutes(this)
        val checked = values.indexOf(current).let { if (it < 0) 2 else it }

        AlertDialog.Builder(this)
            .setTitle("課前提醒時間")
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                CourseStore.setRemindMinutes(this, values[which])
                reloadData()
                dialog.dismiss()
            }
            .setNegativeButton("取消", null)
            .show()
    }
}
