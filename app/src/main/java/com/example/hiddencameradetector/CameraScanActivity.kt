package com.example.hiddencameradetector

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat

/**
 * Two modes in one viewer:
 *  - IR mode (flash off, dark room): IR LEDs show as purple/white dots on the preview.
 *  - Lens mode (flash on): hold the phone at eye level and sweep slowly; a lens
 *    returns a small, sharp, bright glint that stays put as you move.
 */
class CameraScanActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var btnTorch: Button
    private lateinit var btnFlip: Button
    private lateinit var tvHint: TextView
    private lateinit var seekExposure: SeekBar

    private var camera: Camera? = null
    private var useFront = false
    private var torchOn = false

    private val requestPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera()
            else {
                Toast.makeText(this, "Camera permission is needed for this tool.", Toast.LENGTH_LONG).show()
                finish()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_camera_scan)

        previewView = findViewById(R.id.previewView)
        btnTorch = findViewById(R.id.btnTorch)
        btnFlip = findViewById(R.id.btnFlip)
        tvHint = findViewById(R.id.tvHint)
        seekExposure = findViewById(R.id.seekExposure)

        btnTorch.setOnClickListener { setTorch(!torchOn) }
        btnFlip.setOnClickListener {
            useFront = !useFront
            btnFlip.text = if (useFront) "Use back camera" else "Use front camera"
            startCamera()
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) startCamera()
        else requestPermission.launch(Manifest.permission.CAMERA)
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            val provider = providerFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            var selector = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA
                           else CameraSelector.DEFAULT_BACK_CAMERA
            if (!provider.hasCamera(selector)) {
                Toast.makeText(this, "That camera isn't available.", Toast.LENGTH_SHORT).show()
                useFront = !useFront
                selector = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA
                           else CameraSelector.DEFAULT_BACK_CAMERA
            }

            try {
                provider.unbindAll()
                camera = provider.bindToLifecycle(this, selector, preview)
                torchOn = false
                updateTorchUi()
                setupExposure()
            } catch (e: Exception) {
                Toast.makeText(this, "Could not start camera: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun setTorch(on: Boolean) {
        val cam = camera ?: return
        if (!cam.cameraInfo.hasFlashUnit()) {
            Toast.makeText(this, "This camera has no flash. Switch to the back camera.", Toast.LENGTH_SHORT).show()
            return
        }
        cam.cameraControl.enableTorch(on)
        torchOn = on
        updateTorchUi()
    }

    private fun updateTorchUi() {
        btnTorch.text = if (torchOn) "Flash: ON" else "Flash: OFF"
        tvHint.text = if (torchOn)
            "Lens mode: hold the phone at eye level and sweep slowly. A camera lens shows as a tiny, sharp, bright glint that stays in the same spot as you move. Check mirrors, vents, smoke detectors, chargers."
        else
            "IR mode: turn the room lights off. Look for small purple or white dots that don't show to your eye. Tip: the FRONT camera often sees IR better."
    }

    private fun setupExposure() {
        val cam = camera ?: return
        val state = cam.cameraInfo.exposureState
        if (!state.isExposureCompensationSupported) {
            seekExposure.isEnabled = false
            return
        }
        val range = state.exposureCompensationRange
        seekExposure.isEnabled = true
        seekExposure.max = range.upper - range.lower
        seekExposure.progress = state.exposureCompensationIndex - range.lower
        seekExposure.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) cam.cameraControl.setExposureCompensationIndex(range.lower + progress)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
    }
}
