package com.example.macro

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.macro.db.AppDatabase
import com.example.macro.db.WordEntity
import com.example.macro.model.WordItem
import com.example.macro.ocr.OcrMatcher
import com.example.macro.service.FloatingButtonService
import com.example.macro.ui.WordAdapter
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var btnAccessibilitySettings: Button
    private lateinit var btnFloatingButton: Button
    private lateinit var btnPickImage: Button
    private lateinit var ivPreview: ImageView
    private lateinit var progressBar: ProgressBar
    private lateinit var btnAddRow: Button
    private lateinit var rvWords: RecyclerView
    private lateinit var tvStatus: TextView
    private lateinit var btnSaveToDb: Button

    private val wordAdapter = WordAdapter(mutableListOf())

    private val pickMedia = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            ivPreview.setImageURI(uri)
            ivPreview.visibility = View.VISIBLE
            processImageOcr(uri)
        } else {
            Toast.makeText(this, "사진이 선택되지 않았습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        initViews()
    }

    private fun initViews() {
        btnAccessibilitySettings = findViewById(R.id.btnAccessibilitySettings)
        btnFloatingButton = findViewById(R.id.btnFloatingButton)
        btnPickImage = findViewById(R.id.btnPickImage)
        ivPreview = findViewById(R.id.ivPreview)
        progressBar = findViewById(R.id.progressBar)
        btnAddRow = findViewById(R.id.btnAddRow)
        rvWords = findViewById(R.id.rvWords)
        tvStatus = findViewById(R.id.tvStatus)
        btnSaveToDb = findViewById(R.id.btnSaveToDb)

        rvWords.layoutManager = LinearLayoutManager(this)
        rvWords.adapter = wordAdapter

        btnAccessibilitySettings.setOnClickListener {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            startActivity(intent)
        }

        btnFloatingButton.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "다른 앱 위에 표시 권한을 허용해주세요.", Toast.LENGTH_SHORT).show()
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName"),
                )
                startActivity(intent)
            } else {
                startService(Intent(this, FloatingButtonService::class.java))
                Toast.makeText(this, "플로팅 버튼 서비스가 실행되었습니다.", Toast.LENGTH_SHORT).show()
            }
        }

        btnPickImage.setOnClickListener {
            pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }

        btnAddRow.setOnClickListener {
            wordAdapter.addItem(WordItem("", ""))
        }

        btnSaveToDb.setOnClickListener {
            saveWordsToDb()
        }
    }

    private fun processImageOcr(imageUri: Uri) {
        progressBar.visibility = View.VISIBLE
        tvStatus.text = "이미지에서 텍스트 추출 중..."

        try {
            val inputImage = InputImage.fromFilePath(this, imageUri)
            val recognizer = TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())

            recognizer.process(inputImage)
                .addOnSuccessListener { visionText ->
                    progressBar.visibility = View.GONE
                    val matchedList = OcrMatcher.matchLinesToWordItems(visionText)
                    wordAdapter.setItems(matchedList)

                    tvStatus.text = "총 ${matchedList.size}개 단어 쌍이 추출되었습니다. 내용을 확인 및 수정 후 저장하세요."
                }
                .addOnFailureListener { e ->
                    progressBar.visibility = View.GONE
                    tvStatus.text = "OCR 인식 실패: ${e.message}"
                    Toast.makeText(this, "텍스트 추출 실패: ${e.message}", Toast.LENGTH_LONG).show()
                }
        } catch (e: Exception) {
            progressBar.visibility = View.GONE
            tvStatus.text = "이미지 로드 오류: ${e.message}"
            Toast.makeText(this, "이미지 로드 오류: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveWordsToDb() {
        val currentItems = wordAdapter.getItems().filter { it.english.isNotBlank() || it.korean.isNotBlank() }

        if (currentItems.isEmpty()) {
            Toast.makeText(this, "저장할 단어가 없습니다.", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            val entities = currentItems.map { item ->
                WordEntity(
                    english = item.english.trim(),
                    korean = item.korean.trim(),
                )
            }

            val db = AppDatabase.getInstance(applicationContext)
            db.wordDao().insertAll(entities)

            withContext(Dispatchers.Main) {
                Toast.makeText(this@MainActivity, "${entities.size}개의 단어가 DB에 저장되었습니다!", Toast.LENGTH_SHORT).show()
                tvStatus.text = "DB 저장 완료! (${entities.size}개 항목)"
            }
        }
    }
}
