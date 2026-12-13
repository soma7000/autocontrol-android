package ru.bakanov.autocontrol

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

class HealthRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val ringRect = RectF()
    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = ContextCompat.getColor(context, R.color.white_20)
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = ContextCompat.getColor(context, R.color.white)
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        color = ContextCompat.getColor(context, R.color.white)
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textSize = sp(8f)
        color = ContextCompat.getColor(context, R.color.white_60)
    }

    private val labelText = context.getString(R.string.health_title).uppercase(Locale.getDefault())
    private var displayedProgress = 0f
    private var animator: ValueAnimator? = null

    init {
        setWillNotDraw(false)
    }

    fun setHealth(value: Int, color: Int, animate: Boolean = true) {
        val target = value.coerceIn(0, 100)
        progressPaint.color = color
        valuePaint.color = color
        contentDescription = context.getString(R.string.health_content_desc, target)

        if (!animate || !isLaidOut) {
            animator?.cancel()
            displayedProgress = target.toFloat()
            invalidate()
            return
        }

        if (displayedProgress == target.toFloat()) {
            animator?.cancel()
            invalidate()
            return
        }

        animator?.cancel()
        animator = ValueAnimator.ofFloat(displayedProgress, target.toFloat()).apply {
            duration = 650L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                displayedProgress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)

        val size = min(w, h).toFloat()
        val strokeWidth = size * 0.085f
        val inset = strokeWidth / 2f + size * 0.035f

        backgroundPaint.strokeWidth = strokeWidth
        progressPaint.strokeWidth = strokeWidth
        ringRect.set(inset, inset, size - inset, size - inset)

        valuePaint.textSize = size * 0.24f
        labelPaint.textSize = size * 0.09f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val centerX = width / 2f
        val centerY = height / 2f

        canvas.drawArc(ringRect, 0f, 360f, false, backgroundPaint)
        if (displayedProgress > 0f) {
            canvas.drawArc(
                ringRect,
                -90f,
                360f * displayedProgress / 100f,
                false,
                progressPaint
            )
        }

        val value = "${displayedProgress.roundToInt()}%"
        canvas.drawText(
            value,
            centerX,
            centerY + valuePaint.textSize * 0.28f,
            valuePaint
        )
        canvas.drawText(
            labelText,
            centerX,
            centerY + valuePaint.textSize * 0.58f + labelPaint.textSize,
            labelPaint
        )
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    private fun sp(value: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP,
        value,
        resources.displayMetrics
    )
}
