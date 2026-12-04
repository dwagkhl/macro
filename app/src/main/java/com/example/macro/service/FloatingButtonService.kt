package com.example.macro.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast
import com.example.macro.MacroState
import kotlin.math.abs

class FloatingButtonService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var floatingButton: Button
    private lateinit var floatingControls: LinearLayout
    private lateinit var layoutParams: WindowManager.LayoutParams
    private var controlsAdded = false

    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        floatingButton = Button(this).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            isAllCaps = true
        }
        updateButtonAppearance(MacroState.isRunning)

        floatingButton.setOnClickListener {
            if (!MacroState.isRunning && !MyAccessibilityService.isConnected()) {
                Toast.makeText(this, "접근성 서비스가 켜져 있는지 확인해주세요.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            MacroState.isRunning = !MacroState.isRunning
            updateButtonAppearance(MacroState.isRunning)
            MyAccessibilityService.onRunningChanged()
        }

        val closeButton = Button(this).apply {
            text = "×"
            contentDescription = "플로팅 버튼 닫기"
            setTextColor(Color.WHITE)
            textSize = 20f
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            setPadding(0, 0, 0, 0)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.DKGRAY)
            }
            setOnClickListener { stopSelf() }
        }
        val closeSize = (48 * resources.displayMetrics.density).toInt()
        floatingControls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(floatingButton, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            ))
            addView(closeButton, LinearLayout.LayoutParams(closeSize, closeSize))
        }

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 100
            y = 200
        }

        floatingButton.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = layoutParams.x
                    initialY = layoutParams.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    val metrics = resources.displayMetrics
                    layoutParams.x = (initialX + dx).coerceIn(0, (metrics.widthPixels - floatingControls.width).coerceAtLeast(0))
                    layoutParams.y = (initialY + dy).coerceIn(0, (metrics.heightPixels - floatingControls.height).coerceAtLeast(0))
                    windowManager.updateViewLayout(floatingControls, layoutParams)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val diffX = abs(event.rawX - initialTouchX)
                    val diffY = abs(event.rawY - initialTouchY)
                    if (diffX < 10 && diffY < 10) {
                        v.performClick()
                    }
                    true
                }
                else -> false
            }
        }

        windowManager.addView(floatingControls, layoutParams)
        controlsAdded = true
    }

    private fun updateButtonAppearance(isRunning: Boolean) {
        floatingButton.text = if (isRunning) "ON" else "OFF"
        val color = if (isRunning) Color.parseColor("#4CAF50") else Color.parseColor("#FF5722")
        val drawable = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
            setSize(140, 140)
        }
        floatingButton.background = drawable
    }

    override fun onDestroy() {
        super.onDestroy()
        MacroState.isRunning = false
        MyAccessibilityService.onRunningChanged()
        if (controlsAdded) {
            windowManager.removeView(floatingControls)
            controlsAdded = false
        }
    }
}
