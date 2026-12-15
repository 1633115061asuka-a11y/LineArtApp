package com.example.lineartapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import java.io.InputStream

class MainActivity : AppCompatActivity() {

    private lateinit var originalImageView: ImageView
    private lateinit var resultImageView: ImageView
    private lateinit var thicknessSeekBar: SeekBar
    private lateinit var thicknessText: TextView
    private lateinit var edgeSeekBar: SeekBar
    private lateinit var edgeText: TextView
    private lateinit var smoothSeekBar: SeekBar
    private lateinit var smoothText: TextView
    private lateinit var closeSeekBar: SeekBar
    private lateinit var closeText: TextView
    private lateinit var bgRemoveSwitch: SwitchCompat
    private lateinit var btnTakePhoto: Button
    private lateinit var btnPickImage: Button
    private lateinit var btnConvert: Button
    private lateinit var btnSave: Button
    private lateinit var btnResetRect: Button
    private lateinit var btnResetParams: Button
    private lateinit var tvTime: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var rectOverlayView: RectOverlayView

    private var currentPhoto: Bitmap? = null
    private var currentLineArt: Bitmap? = null
    private var photoUri: Uri? = null
    private var selectedRect: Rect? = null
    private var isProcessing = false
    private val handler = Handler(Looper.getMainLooper())
    private var refreshRunnable: Runnable? = null

    private val takePhotoLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && photoUri != null) {
            loadImageFromUri(photoUri!!)
        }
    }

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            result.data?.data?.let { uri ->
                loadImageFromUri(uri)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        initViews()
        setupListeners()
        checkPermissions()
    }

    private fun initViews() {
        originalImageView = findViewById(R.id.originalImage)
        resultImageView = findViewById(R.id.resultImage)
        thicknessSeekBar = findViewById(R.id.thicknessSeekBar)
        thicknessText = findViewById(R.id.thicknessText)
        edgeSeekBar = findViewById(R.id.edgeSeekBar)
        edgeText = findViewById(R.id.edgeText)
        smoothSeekBar = findViewById(R.id.smoothSeekBar)
        smoothText = findViewById(R.id.smoothText)
        closeSeekBar = findViewById(R.id.closeSeekBar)
        closeText = findViewById(R.id.closeText)
        bgRemoveSwitch = findViewById(R.id.bgRemoveSwitch)
        btnTakePhoto = findViewById(R.id.btnTakePhoto)
        btnPickImage = findViewById(R.id.btnPickImage)
        btnConvert = findViewById(R.id.btnConvert)
        btnSave = findViewById(R.id.btnSave)
        btnResetRect = findViewById(R.id.btnResetRect)
        btnResetParams = findViewById(R.id.btnResetParams)
        tvTime = findViewById(R.id.tvTime)
        progressBar = findViewById(R.id.progressBar)
        rectOverlayView = findViewById(R.id.rectOverlayView)

        updateSliderTexts()

        rectOverlayView.setOnRectSelectedListener { rect ->
            selectedRect = rect
            if (rect != null && bgRemoveSwitch.isChecked && currentPhoto != null && !isProcessing) {
                scheduleRefresh()
            }
        }
    }

    private fun updateSliderTexts() {
        thicknessText.text = "Value: ${thicknessSeekBar.progress + 1}"
        edgeText.text = "Value: ${edgeSeekBar.progress + 10}"
        smoothText.text = "Value: ${smoothSeekBar.progress}"
        closeText.text = "Value: ${closeSeekBar.progress}"
    }

    private fun setupListeners() {
        btnTakePhoto.setOnClickListener { takePhoto() }
        btnPickImage.setOnClickListener { pickImage() }
        btnSave.setOnClickListener { saveToGallery() }
        btnResetRect.setOnClickListener {
            selectedRect = null
            rectOverlayView.resetRect()
            if (currentPhoto != null && !isProcessing) scheduleRefresh()
        }
        btnResetParams.setOnClickListener {
            thicknessSeekBar.progress = 3
            edgeSeekBar.progress = 38
            smoothSeekBar.progress = 2
            closeSeekBar.progress = 2
            updateSliderTexts()
            if (currentPhoto != null && !isProcessing) scheduleRefresh()
        }

        btnConvert.setOnClickListener {
            if (currentPhoto != null && !isProcessing) {
                convertToLineArt()
            } else if (currentPhoto == null) {
                Toast.makeText(this, "Please select or take a photo first", Toast.LENGTH_SHORT).show()
            }
        }

        thicknessSeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, p: Int, fromUser: Boolean) {
                thicknessText.text = "Value: ${p + 1}"
                if (fromUser && currentPhoto != null && !isProcessing) scheduleRefresh()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        edgeSeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, p: Int, fromUser: Boolean) {
                edgeText.text = "Value: ${p + 10}"
                if (fromUser && currentPhoto != null && !isProcessing) scheduleRefresh()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        smoothSeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, p: Int, fromUser: Boolean) {
                smoothText.text = "Value: $p"
                if (fromUser && currentPhoto != null && !isProcessing) scheduleRefresh()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        closeSeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, p: Int, fromUser: Boolean) {
                closeText.text = "Value: $p"
                if (fromUser && currentPhoto != null && !isProcessing) scheduleRefresh()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        bgRemoveSwitch.setOnCheckedChangeListener { _, _ ->
            if (currentPhoto != null && !isProcessing) scheduleRefresh()
        }
    }

    private fun scheduleRefresh() {
        refreshRunnable?.let { handler.removeCallbacks(it) }
        refreshRunnable = Runnable { convertToLineArt() }
        handler.postDelayed(refreshRunnable!!, 500)
    }

    private fun loadImageFromUri(uri: Uri) {
        try {
            val inputStream: InputStream? = contentResolver.openInputStream(uri)
            val original = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()

            if (original == null) {
                Toast.makeText(this, "Failed to load image", Toast.LENGTH_SHORT).show()
                return
            }

            // 压缩到最大800px
            currentPhoto = LineArtProcessor.scaleBitmap(original, 800)
            originalImageView.setImageBitmap(currentPhoto)
            rectOverlayView.setImageBitmap(currentPhoto)
            resultImageView.setImageBitmap(null)
            resultImageView.setImageResource(android.R.color.transparent)
            currentLineArt = null
            selectedRect = null
            rectOverlayView.resetRect()
            tvTime.text = ""

            Toast.makeText(this, "Image loaded successfully", Toast.LENGTH_SHORT).show()

            // 自动生成线稿
            convertToLineArt()
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Load failed: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun takePhoto() {
        val timeStamp = System.currentTimeMillis()
        val photoFile = File(cacheDir, "photo_$timeStamp.jpg")
        photoUri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", photoFile)
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, photoUri)
        takePhotoLauncher.launch(intent)
    }

    private fun pickImage() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        pickImageLauncher.launch(intent)
    }

    private fun convertToLineArt() {
        if (currentPhoto == null || isProcessing) return

        val thickness = thicknessSeekBar.progress + 1
        val edgeThreshold = edgeSeekBar.progress + 10
        val smoothStrength = smoothSeekBar.progress
        val closeStrength = closeSeekBar.progress
        val enableBgRemove = bgRemoveSwitch.isChecked

        isProcessing = true
        progressBar.visibility = View.VISIBLE
        btnConvert.isEnabled = false

        Thread {
            try {
                val startTime = System.currentTimeMillis()

                val result = LineArtProcessor.convertToLineArt(
                    bitmap = currentPhoto!!,
                    thickness = thickness,
                    edgeThreshold = edgeThreshold,
                    smoothStrength = smoothStrength,
                    closeStrength = closeStrength,
                    enableBgRemove = enableBgRemove,
                    roiRect = if (enableBgRemove) selectedRect else null
                )

                val elapsed = System.currentTimeMillis() - startTime

                runOnUiThread {
                    currentLineArt = result
                    resultImageView.setImageBitmap(result)
                    tvTime.text = "Time: ${elapsed}ms | Thickness: $thickness | Threshold: $edgeThreshold"
                    progressBar.visibility = View.GONE
                    btnConvert.isEnabled = true
                    isProcessing = false
                }
            } catch (e: Exception) {
                e.printStackTrace()
                runOnUiThread {
                    Toast.makeText(this, "Conversion failed: ${e.message}", Toast.LENGTH_SHORT).show()
                    progressBar.visibility = View.GONE
                    btnConvert.isEnabled = true
                    isProcessing = false
                }
            }
        }.start()
    }

    private fun saveToGallery() {
        if (currentLineArt == null) {
            Toast.makeText(this, "No line art to save", Toast.LENGTH_SHORT).show()
            return
        }
        ImageUtils.saveToGallery(this, currentLineArt!!)
    }

    private fun checkPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val permissions = mutableListOf<String>()
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.CAMERA)
            }
            if (Build.VERSION.SDK_INT <= 32) {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                    permissions.add(Manifest.permission.READ_EXTERNAL_STORAGE)
                }
            } else {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES)
                    != PackageManager.PERMISSION_GRANTED) {
                    permissions.add(Manifest.permission.READ_MEDIA_IMAGES)
                }
            }
            if (permissions.isNotEmpty()) {
                requestPermissions(permissions.toTypedArray(), 100)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        refreshRunnable?.let { handler.removeCallbacks(it) }
    }
}