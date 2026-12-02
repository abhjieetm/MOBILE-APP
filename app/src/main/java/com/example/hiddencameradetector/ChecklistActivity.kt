package com.example.hiddencameradetector

import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/**
 * Guided physical inspection: the most reliable "detector" there is.
 * Checkbox state is kept per app session (cleared when the app is closed).
 */
class ChecklistActivity : AppCompatActivity() {

    private val sections = linkedMapOf(
        "Start here" to listOf(
            "Close curtains and turn off the lights for the IR check",
            "Unplug anything you didn't expect to be plugged in"
        ),
        "Facing the bed / shower / toilet" to listOf(
            "Smoke & CO detectors: look for a tiny black hole or lens",
            "Wall clocks and alarm clocks",
            "TV, set-top box, speakers",
            "Picture frames, wall art, decorations",
            "Plants, tissue boxes, stuffed toys on shelves"
        ),
        "Power & outlets" to listOf(
            "USB chargers and adapters (fake chargers are a common hiding spot)",
            "Power strips and extension cords",
            "Light switches and outlet covers with odd holes"
        ),
        "Walls & ceiling" to listOf(
            "Air vents and air-conditioner grilles",
            "Ceiling light fittings and sprinkler heads",
            "Small holes or fresh filler in walls"
        ),
        "Mirrors" to listOf(
            "Fingernail test: touch the mirror. No gap between nail and reflection can mean a two-way mirror",
            "Cup your hands against the mirror and look for light or a lens behind it",
            "Mirror fixed flat into the wall rather than hung on it"
        ),
        "Use the app's tools" to listOf(
            "IR viewer in the dark (front camera)",
            "Flash/lens sweep at eye level from several angles",
            "Wi-Fi scan on the property's network",
            "Magnetic sweep of anything you flagged above"
        )
    )

    private val ifFound = """
        If you find something:
        • Don't touch or unplug it yet. Take photos and a short video first.
        • Note the time, location and what it is pointed at.
        • Leave the room and contact the host/platform (e.g. booking site) and local police.
        • Ask for a different room or a refund, and keep all messages.
    """.trimIndent()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        sections.forEach { (title, items) ->
            root.addView(header(this, title, pad))
            items.forEach { item ->
                root.addView(CheckBox(this).apply {
                    text = item
                    textSize = 15f
                    isChecked = item in checked
                    setOnCheckedChangeListener { _, on ->
                        if (on) checked.add(item) else checked.remove(item)
                    }
                })
            }
        }

        root.addView(TextView(this).apply {
            text = ifFound
            textSize = 14f
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(0x22E0533D)
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = pad })

        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun header(ctx: Context, title: String, pad: Int) = TextView(ctx).apply {
        text = title
        textSize = 17f
        setTypeface(typeface, Typeface.BOLD)
        setPadding(0, pad, 0, pad / 3)
    }

    companion object {
        private val checked = mutableSetOf<String>()
    }
}
