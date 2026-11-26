package com.example.gamified_todo

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.lang.ref.WeakReference
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlarmAlertActivity : Activity() {

    companion object {
        private const val EXTRA_ID = "extra_id"
        private const val EXTRA_INT_ID = "extra_int_id"
        private const val EXTRA_TYPE = "extra_type"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_BODY = "extra_body"
        private const val EXTRA_COIN_REWARD = "extra_coin_reward"

        private var activeRef: WeakReference<AlarmAlertActivity>? = null

        fun createIntent(context: Context, entry: NativeAlarmEntry): Intent {
            return Intent(context, AlarmAlertActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_ID, entry.id)
                putExtra(EXTRA_INT_ID, entry.intId)
                putExtra(EXTRA_TYPE, entry.type)
                putExtra(EXTRA_TITLE, entry.title)
                putExtra(EXTRA_BODY, entry.body)
                putExtra(EXTRA_COIN_REWARD, entry.coinReward)
            }
        }

        fun finishIfActive() {
            activeRef?.get()?.let { activity ->
                if (!activity.isFinishing && !activity.isDestroyed) {
                    activity.finish()
                }
            }
            activeRef = null
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activeRef = WeakReference(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON
        )

        // Avoid duplicate UI if overlay is also showing
        AlarmOverlayManager.dismiss(this)

        val entry = extractEntry(intent)
        buildContentView(entry)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent != null) {
            setIntent(intent)
            AlarmOverlayManager.dismiss(this)
            buildContentView(extractEntry(intent))
        }
    }

    override fun onDestroy() {
        if (activeRef?.get() === this) {
            activeRef = null
        }
        super.onDestroy()
    }

    private fun extractEntry(intent: Intent): NativeAlarmEntry {
        val id = intent.getStringExtra(EXTRA_ID) ?: "alarm"
        val type = intent.getStringExtra(EXTRA_TYPE) ?: "alarm"
        return NativeAlarmEntry(
            id = id,
            intId = intent.getIntExtra(EXTRA_INT_ID, NativeAlarmEntry.computeIntId(id, type)),
            type = type,
            title = intent.getStringExtra(EXTRA_TITLE) ?: "任务闹钟",
            body = intent.getStringExtra(EXTRA_BODY) ?: "",
            triggerAtMillis = System.currentTimeMillis(),
            coinReward = intent.getIntExtra(EXTRA_COIN_REWARD, 0),
            ringtonePath = null,
            isDaily = false,
            hour = 0,
            minute = 0
        )
    }

    private fun buildContentView(entry: NativeAlarmEntry) {
        val rootBg = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#FF0F172A"), Color.parseColor("#FF1E1B4B"))
        )

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = rootBg
            setPadding(dp(28), dp(48), dp(28), dp(48))
        }

        val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val clockText = TextView(this).apply {
            text = timeStr
            setTextColor(Color.WHITE)
            textSize = 56f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }

        val badge = TextView(this).apply {
            text = "⏰ 任务截止强闹钟"
            setTextColor(Color.parseColor("#FFFBBF24"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(28))
        }

        val cardBg = GradientDrawable().apply {
            setColor(Color.parseColor("#26FFFFFF"))
            cornerRadius = dp(24).toFloat()
            setStroke(dp(1), Color.parseColor("#4DFFFFFF"))
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = cardBg
            setPadding(dp(22), dp(24), dp(22), dp(24))
        }

        val titleView = TextView(this).apply {
            text = entry.title
            setTextColor(Color.WHITE)
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }

        val descText = when {
            entry.body.isNotEmpty() -> entry.body
            entry.coinReward > 0 -> "立即完成任务可获得 +${entry.coinReward} 金币奖励！"
            else -> "已到任务设定时间，请及时处理！"
        }
        val bodyView = TextView(this).apply {
            text = descText
            setTextColor(Color.parseColor("#FFE2E8F0"))
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        }

        card.addView(titleView)
        card.addView(bodyView)

        fun makeFullButton(label: String, colorHex: String, onClick: () -> Unit): Button {
            val bg = GradientDrawable().apply {
                setColor(Color.parseColor(colorHex))
                cornerRadius = dp(16).toFloat()
            }
            return Button(this).apply {
                text = label
                setTextColor(Color.WHITE)
                textSize = 16f
                setTypeface(null, Typeface.BOLD)
                isAllCaps = false
                background = bg
                setPadding(dp(16), dp(14), dp(16), dp(14))
                setOnClickListener { onClick() }
            }
        }

        val completeText = if (entry.coinReward > 0) {
            "✅ 立即完成 (+${entry.coinReward} 金币)"
        } else {
            "✅ 立即完成"
        }
        val completeBtn = makeFullButton(completeText, "#FF22C55E") {
            AlarmActionReceiver.handleAction(this, AlarmActionReceiver.ACTION_COMPLETE, entry)
            finish()
        }

        val snoozeBtn = makeFullButton("💤 稍后 10 分钟再提醒", "#FF334155") {
            AlarmActionReceiver.handleAction(this, AlarmActionReceiver.ACTION_SNOOZE, entry)
            finish()
        }

        val dismissBtn = makeFullButton("🔕 仅关闭闹钟", "#FFEF4444") {
            AlarmActionReceiver.handleAction(this, AlarmActionReceiver.ACTION_DISMISS, entry)
            finish()
        }

        root.addView(clockText)
        root.addView(badge)
        root.addView(
            card,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(32)
            }
        )
        root.addView(
            completeBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(12)
            }
        )
        root.addView(
            snoozeBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(12)
            }
        )
        root.addView(
            dismissBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        setContentView(root)
    }
}
