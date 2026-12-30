package io.openinterval

import android.app.*
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.*
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val d = resources.displayMetrics.density
        val button =
            Button(this).apply {
                text = "Use Intervalometer"
                textSize = 18f
                isAllCaps = false
                setTextColor(0xff06202c.toInt())
                background =
                    GradientDrawable().apply {
                        setColor(0xff62dbff.toInt())
                        cornerRadius = 28 * d
                    }
                setOnClickListener { openCamera() }
            }
        setContentView(
            FrameLayout(this).apply {
                setBackgroundColor(0xff15171b.toInt())
                addView(
                    button,
                    FrameLayout.LayoutParams((242 * d).toInt(), (58 * d).toInt(), Gravity.CENTER),
                )
            }
        )
    }

    private fun openCamera() {
        val service = ShutterService.live.value
        if (service == null) {
            AlertDialog.Builder(this)
                .setTitle("Enable OpenIntervalometer")
                .setMessage(
                    "Accessibility lets the overlay check the camera window and tap your shutter. Enable the service, then come back and tap Use Intervalometer."
                )
                .setPositiveButton("Open settings") { _, _ ->
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
                .setNegativeButton("Cancel", null)
                .show()
            return
        }
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        val cameras = packageManager.queryIntentActivities(intent, 0)
        val pkg =
            intent.resolveActivity(packageManager)?.packageName?.takeIf { p ->
                cameras.any { it.activityInfo.packageName == p }
            }
                ?: cameras
                    .firstOrNull {
                        it.activityInfo.applicationInfo.flags and
                            android.content.pm.ApplicationInfo.FLAG_SYSTEM != 0
                    }
                    ?.activityInfo
                    ?.packageName
                ?: cameras.firstOrNull()?.activityInfo?.packageName
        if (pkg == null) {
            Toast.makeText(this, "No camera found", Toast.LENGTH_LONG).show()
            return
        }
        service.arm(pkg)
        try {
            startActivity(intent.setPackage(pkg))
        } catch (e: RuntimeException) {
            service.onInterrupt()
            Toast.makeText(this, "Unable to launch camera", Toast.LENGTH_LONG).show()
        }
    }
}
