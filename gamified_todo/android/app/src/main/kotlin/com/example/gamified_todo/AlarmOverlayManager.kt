package com.example.gamified_todo

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

object AlarmOverlayManager {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentView: View? = null
    private var autoDismissRunnable: Runnable? = null

    private fun dp(context: Context, value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

    fun show(context: Context, entry: NativeAlarmEntry, isAlarm: Boolean) {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(appContext)) {
            return
        }

        mainHandler.post {
            dismissInternal(appContext)
            try {
                val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }

                @Suppress("DEPRECATION")
                val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON

                val layoutParams = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    overlayType,
                    flags,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    y = dp(appContext, 42)
                }

                val card = buildOverlayView(appContext, entry, isAlarm)
                windowManager.addView(card, layoutParams)
                currentView = card

                if (!isAlarm) {
                    val runnable = Runnable { dismissInternal(appContext) }
                    autoDismissRunnable = runnable
                    mainHandler.postDelayed(runnable, 12_000L)
                }
            } catch (_: Exception) {
                currentView = null
            }
        }
    }

    fun dismiss(context: Context) {
        val appContext = context.applicationContext
        mainHandler.post {
            dismissInternal(appContext)
        }
    }

    private fun dismissInternal(context: Context) {
        autoDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        autoDismissRunnable = null
        val view = currentView ?: return
        currentView = null
        try {
            val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            windowManager.removeViewImmediate(view)
        } catch (_: Exception) {
        }
    }

    private fun buildOverlayView(context: Context, entry: NativeAlarmEntry, isAlarm: Boolean): View {
        val outer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 14), 0, dp(context, 14), 0)
        }

        val cardBg = GradientDrawable().apply {
            setColor(Color.parseColor("#F5171923"))
            cornerRadius = dp(context, 20).toFloat()
            setStroke(
                dp(context, 2),
                Color.parseColor(if (isAlarm) "#FFFF5E57" else "#FF38BDF8")
            )
        }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg
            setPadding(dp(context, 18), dp(context, 16), dp(context, 18), dp(context, 16))
            elevation = dp(context, 12).toFloat()
        }

        val badgeText = when (entry.type) {
            "alarm" -> "⏰ 赏金任务强闹钟"
            "checkin" -> "🎯 每日习惯打卡提醒"
            else -> "📌 待办到期提醒"
        }

        val headerView = TextView(context).apply {
            text = badgeText
            setTextColor(Color.parseColor(if (isAlarm) "#FFFF7B72" else "#FF38BDF8"))
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
        }

        val titleView = TextView(context).apply {
            text = entry.title
            setTextColor(Color.WHITE)
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(context, 6), 0, dp(context, 4))
        }

        val subtitle = when {
            entry.body.isNotEmpty() -> entry.body
            entry.coinReward > 0 -> "时间到啦！完成可获 +${entry.coinReward} 金币奖励"
            else -> "计划时间已到，点击处理任务"
        }
        val bodyView = TextView(context).apply {
            text = subtitle
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 13f
            setPadding(0, 0, 0, dp(context, 12))
        }

        val buttonRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }

        fun makeActionButton(label: String, bgColor: String, textColor: Int, onClick: () -> Unit): Button {
            val btnBg = GradientDrawable().apply {
                setColor(Color.parseColor(bgColor))
                cornerRadius = dp(context, 10).toFloat()
            }
            return Button(context).apply {
                text = label
                setTextColor(textColor)
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                background = btnBg
                isAllCaps = false
                setPadding(dp(context, 12), dp(context, 6), dp(context, 12), dp(context, 6))
                minHeight = 0
                minimumHeight = dp(context, 36)
                setOnClickListener { onClick() }
            }
        }

        val completeLabel = if (entry.type == "checkin") "立即打卡" else "立即完成"
        val completeBtn = makeActionButton(completeLabel, "#FF22C55E", Color.WHITE) {
            dismiss(context)
            AlarmActionReceiver.handleAction(context, AlarmActionReceiver.ACTION_COMPLETE, entry)
        }

        if (isAlarm) {
            val snoozeBtn = makeActionButton("稍后10分钟", "#FF334155", Color.WHITE) {
                dismiss(context)
                AlarmActionReceiver.handleAction(context, AlarmActionReceiver.ACTION_SNOOZE, entry)
            }
            val dismissBtn = makeActionButton("关闭", "#FFEF4444", Color.WHITE) {
                dismiss(context)
                AlarmActionReceiver.handleAction(context, AlarmActionReceiver.ACTION_DISMISS, entry)
            }

            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(context, 8)
            }
            val lpLast = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            buttonRow.addView(snoozeBtn, lp)
            buttonRow.addView(completeBtn, lp)
            buttonRow.addView(dismissBtn, lpLast)
        } else {
            val closeBtn = makeActionButton("知道了", "#FF334155", Color.WHITE) {
                dismiss(context)
                AlarmActionReceiver.handleAction(context, AlarmActionReceiver.ACTION_DISMISS, entry)
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(context, 8)
            }
            buttonRow.addView(closeBtn, lp)
            buttonRow.addView(completeBtn)
        }

        card.addView(headerView)
        card.addView(titleView)
        card.addView(bodyView)
        card.addView(buttonRow)
        outer.addView(card)
        return outer
    }
}
