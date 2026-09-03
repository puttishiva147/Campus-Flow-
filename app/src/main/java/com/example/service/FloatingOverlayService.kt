package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity

class FloatingOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private val handler = Handler(Looper.getMainLooper())
    private var autoDismissRunnable: Runnable? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "Urgent Campus Update"
        val message = intent?.getStringExtra(EXTRA_MESSAGE) ?: "You have a new time-sensitive notification."
        val category = intent?.getStringExtra(EXTRA_CATEGORY) ?: "REMINDER"
        val route = intent?.getStringExtra(EXTRA_ACTION_ROUTE) ?: "dashboard"

        showOverlayCard(title, message, category, route)

        return START_NOT_STICKY
    }

    private fun showOverlayCard(title: String, message: String, category: String, route: String) {
        removeExistingOverlay()

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val displayMetrics = resources.displayMetrics
        val density = displayMetrics.density
        val screenWidth = displayMetrics.widthPixels

        // Category configurations
        val (badgeTitle, badgeColor, categoryIconStr) = when (category.uppercase()) {
            "EXAM" -> Triple("URGENT EXAM REMINDER", Color.parseColor("#FF3B30"), "EXAM")
            "TIMETABLE" -> Triple("SCHEDULE CHANGE", Color.parseColor("#FF9500"), "SCHEDULE")
            "BROADCAST" -> Triple("CAMPUS BROADCAST", Color.parseColor("#AF52DE"), "BROADCAST")
            "EVENT" -> Triple("EVENT ANNOUNCEMENT", Color.parseColor("#FF9500"), "EVENT")
            else -> Triple("IMPORTANT NOTICE", Color.parseColor("#34C759"), "NOTICE")
        }

        // Root FrameLayout
        val rootLayout = FrameLayout(this).apply {
            val paddingHorizontal = (16 * density).toInt()
            val paddingTop = (8 * density).toInt()
            setPadding(paddingHorizontal, paddingTop, paddingHorizontal, paddingTop)
        }

        // Card Container
        val cardView = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val pHorizontal = (14 * density).toInt()
            val pVertical = (12 * density).toInt()
            setPadding(pHorizontal, pVertical, pHorizontal, pVertical)

            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1C1C1E"))
                cornerRadius = 18 * density
                setStroke((1.5 * density).toInt(), Color.parseColor("#3A3A3C"))
            }
            elevation = 16 * density
        }

        // Left Icon Circle
        val iconCircle = TextView(this).apply {
            text = categoryIconStr
            textSize = 18f
            gravity = Gravity.CENTER
            val iconSize = (38 * density).toInt()
            layoutParams = LinearLayout.LayoutParams(iconSize, iconSize).apply {
                marginEnd = (12 * density).toInt()
            }
            background = GradientDrawable().apply {
                setColor(badgeColor)
                shape = GradientDrawable.OVAL
            }
        }
        cardView.addView(iconCircle)

        // Text Content Layout
        val textLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f)
        }

        // Category Badge Label
        val badgeTv = TextView(this).apply {
            text = badgeTitle
            textSize = 9f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(badgeColor)
            setPadding(0, 0, 0, (2 * density).toInt())
        }
        textLayout.addView(badgeTv)

        // Title TextView
        val titleTv = TextView(this).apply {
            text = title
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            maxLines = 1
        }
        textLayout.addView(titleTv)

        // Message TextView
        val messageTv = TextView(this).apply {
            text = message
            textSize = 12f
            setTextColor(Color.parseColor("#EBEBF5"))
            maxLines = 2
        }
        textLayout.addView(messageTv)

        cardView.addView(textLayout)

        // Action / Close Buttons Container
        val buttonLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = (8 * density).toInt()
            }
        }

        // "View" Button
        val viewBtn = TextView(this).apply {
            text = "VIEW"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            val btnPaddingH = (10 * density).toInt()
            val btnPaddingV = (6 * density).toInt()
            setPadding(btnPaddingH, btnPaddingV, btnPaddingH, btnPaddingV)
            background = GradientDrawable().apply {
                setColor(badgeColor)
                cornerRadius = 10 * density
            }
        }
        buttonLayout.addView(viewBtn)

        // Close "✕" Button
        val closeBtn = TextView(this).apply {
            text = "✕"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#8E8E93"))
            gravity = Gravity.CENTER
            val cPadding = (8 * density).toInt()
            setPadding(cPadding, cPadding, cPadding, cPadding)
        }
        buttonLayout.addView(closeBtn)

        cardView.addView(buttonLayout)

        rootLayout.addView(
            cardView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )

        // WindowManager LayoutParams
        val layoutParams = WindowManager.LayoutParams().apply {
            width = Math.min((screenWidth * 0.94).toInt(), (420 * density).toInt())
            height = WindowManager.LayoutParams.WRAP_CONTENT
            type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_INSET_DECOR
            format = PixelFormat.TRANSLUCENT
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (48 * density).toInt()
        }

        // Tap Handlers
        val openAppAction = {
            handler.removeCallbacksAndMessages(null)
            val openIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("navigate_to", route)
            }
            startActivity(openIntent)
            dismissWithAnimation()
        }

        cardView.setOnClickListener { openAppAction() }
        viewBtn.setOnClickListener { openAppAction() }
        closeBtn.setOnClickListener {
            handler.removeCallbacksAndMessages(null)
            dismissWithAnimation()
        }

        // Add view to WindowManager
        overlayView = rootLayout
        try {
            windowManager?.addView(rootLayout, layoutParams)

            // Entrance animation (slide down + fade in)
            rootLayout.translationY = -180f * density
            rootLayout.alpha = 0f
            rootLayout.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(350)
                .start()

            // Auto-dismiss timer after 6 seconds
            autoDismissRunnable = Runnable { dismissWithAnimation() }
            handler.postDelayed(autoDismissRunnable!!, 6000L)
        } catch (e: Exception) {
            e.printStackTrace()
            stopSelf()
        }
    }

    private fun dismissWithAnimation() {
        val view = overlayView ?: run {
            stopSelf()
            return
        }

        try {
            val density = resources.displayMetrics.density
            view.animate()
                .translationY(-180f * density)
                .alpha(0f)
                .setDuration(300)
                .withEndAction {
                    removeExistingOverlay()
                    stopSelf()
                }
                .start()
        } catch (e: Exception) {
            removeExistingOverlay()
            stopSelf()
        }
    }

    private fun removeExistingOverlay() {
        autoDismissRunnable?.let { handler.removeCallbacks(it) }
        autoDismissRunnable = null
        overlayView?.let {
            try {
                windowManager?.removeView(it)
            } catch (e: Exception) {
                // Ignore if already removed
            }
        }
        overlayView = null
    }

    override fun onDestroy() {
        super.onDestroy()
        removeExistingOverlay()
    }

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_MESSAGE = "extra_message"
        const val EXTRA_CATEGORY = "extra_category"
        const val EXTRA_ACTION_ROUTE = "extra_action_route"

        fun triggerOverlay(
            context: Context,
            title: String,
            message: String,
            category: String = "REMINDER",
            route: String = "dashboard"
        ) {
            if (Settings.canDrawOverlays(context)) {
                val intent = Intent(context, FloatingOverlayService::class.java).apply {
                    putExtra(EXTRA_TITLE, title)
                    putExtra(EXTRA_MESSAGE, message)
                    putExtra(EXTRA_CATEGORY, category)
                    putExtra(EXTRA_ACTION_ROUTE, route)
                }
                context.startService(intent)
            }
        }
    }
}
