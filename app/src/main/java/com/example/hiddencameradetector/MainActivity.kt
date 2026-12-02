package com.example.hiddencameradetector

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        fun open(id: Int, cls: Class<*>) =
            findViewById<View>(id).setOnClickListener { startActivity(Intent(this, cls)) }

        open(R.id.btnChecklist, ChecklistActivity::class.java)
        open(R.id.btnCamera, CameraScanActivity::class.java)
        open(R.id.btnWifi, WifiScanActivity::class.java)
        open(R.id.btnMagnetic, MagneticActivity::class.java)
    }
}
