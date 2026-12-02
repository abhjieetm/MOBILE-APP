package com.example.hiddencameradetector

import android.graphics.Color
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Simple EMF-style meter using the magnetometer.
 * Averages the first CALIBRATION_SAMPLES readings as a baseline, then shows
 * the smoothed change from that baseline.
 */
class MagneticActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var magnetometer: Sensor? = null

    private lateinit var tvDelta: TextView
    private lateinit var tvRaw: TextView
    private lateinit var tvStatus: TextView
    private lateinit var progressBar: ProgressBar

    private val calibration = mutableListOf<Float>()
    private var baseline: Float? = null
    private var smoothed = 0f
    private var lastBuzz = 0L

    companion object {
        private const val CALIBRATION_SAMPLES = 40
        private const val SMOOTHING = 0.25f       // low-pass filter factor
        private const val MODERATE = 20f          // µT above baseline
        private const val HIGH = 50f
        private const val FULL_SCALE = 100f       // µT delta that fills the bar
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_magnetic)

        tvDelta = findViewById(R.id.tvDelta)
        tvRaw = findViewById(R.id.tvRaw)
        tvStatus = findViewById(R.id.tvStatus)
        progressBar = findViewById(R.id.progressBar)
        findViewById<Button>(R.id.btnRecalibrate).setOnClickListener { resetCalibration() }

        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        if (magnetometer == null) {
            tvStatus.text = "This device has no magnetometer, so this tool can't run."
        }
    }

    override fun onResume() {
        super.onResume()
        magnetometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
    }

    private fun resetCalibration() {
        calibration.clear()
        baseline = null
        tvDelta.text = "--"
        progressBar.progress = 0
        tvStatus.setTextColor(tvRaw.currentTextColor)
        tvStatus.text = "Calibrating… hold the phone still, away from electronics."
    }

    override fun onSensorChanged(event: SensorEvent) {
        val (x, y, z) = Triple(event.values[0], event.values[1], event.values[2])
        val magnitude = sqrt(x * x + y * y + z * z)

        val base = baseline
        if (base == null) {
            calibration.add(magnitude)
            tvRaw.text = String.format(Locale.US, "Raw: %.1f µT   Calibrating %d/%d",
                magnitude, calibration.size, CALIBRATION_SAMPLES)
            if (calibration.size >= CALIBRATION_SAMPLES) {
                baseline = calibration.average().toFloat()
                smoothed = 0f
                tvStatus.text = "Ready. Sweep slowly near suspicious objects."
            }
            return
        }

        val delta = abs(magnitude - base)
        smoothed += SMOOTHING * (delta - smoothed)

        tvDelta.text = String.format(Locale.US, "%.0f µT", smoothed)
        tvRaw.text = String.format(Locale.US, "Raw: %.1f µT   Baseline: %.1f µT", magnitude, base)
        progressBar.progress = ((smoothed / FULL_SCALE) * 100).toInt().coerceIn(0, 100)

        when {
            smoothed > HIGH -> {
                tvStatus.text = "⚠️ Strong spike. Electronics or metal right here, inspect it closely."
                tvStatus.setTextColor(Color.parseColor("#C0392B"))
                buzz()
            }
            smoothed > MODERATE -> {
                tvStatus.text = "Moderate spike. Something electronic may be nearby."
                tvStatus.setTextColor(Color.parseColor("#D68910"))
            }
            else -> {
                tvStatus.text = "Normal. Keep sweeping."
                tvStatus.setTextColor(tvRaw.currentTextColor)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun buzz() {
        val now = System.currentTimeMillis()
        if (now - lastBuzz < 800) return
        lastBuzz = now
        val vibrator = getSystemService(VIBRATOR_SERVICE) as? Vibrator ?: return
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            vibrator.vibrate(VibrationEffect.createOneShot(80, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            vibrator.vibrate(80)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
