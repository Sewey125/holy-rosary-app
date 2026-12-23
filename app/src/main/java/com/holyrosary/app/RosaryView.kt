package com.holyrosary.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Where each prayer is said on a rosary, walking it in order:
 * crucifix, the pendant (Our Father bead, three Hail Mary beads, the bead before the medal),
 * the five decades round the loop, the medal, and back to the crucifix.
 *
 * Positions are numbered along that walk ("path index"); beads before the current
 * position have been said.
 */
object RosaryPath {
    const val CRUCIFIX_START = 0
    const val PENDANT_OUR_FATHER = 1
    // 2, 3, 4: the three pendant Hail Marys
    const val PENDANT_LAST = 5          // Our Father of the first mystery
    private const val LOOP_START = 6     // first Hail Mary of the first decade
    const val MEDAL = LOOP_START + 54   // 50 Hail Marys + 4 large beads
    const val CRUCIFIX_END = MEDAL + 1
    const val SIZE = CRUCIFIX_END + 1

    /** Hail Mary [k] (1..10) of decade [d] (0..4). */
    fun hailMary(d: Int, k: Int) = LOOP_START + d * 11 + (k - 1)

    /** The large bead where mystery [d] (0..4) is announced and its Our Father said. */
    fun ourFather(d: Int) = if (d == 0) PENDANT_LAST else LOOP_START + (d - 1) * 11 + 10

    fun of(step: RosaryStep): Int {
        val d = step.decade
        return when (d) {
            RosarySequence.OPENING -> when (step.kind) {
                PrayerKind.SIGN, PrayerKind.CREED -> CRUCIFIX_START
                PrayerKind.OUR_FATHER -> PENDANT_OUR_FATHER
                PrayerKind.HAIL_MARY -> PENDANT_OUR_FATHER + step.hailMaryNumber
                else -> PENDANT_LAST // Glory Be, said on the way to the next bead
            }
            RosarySequence.CLOSING ->
                if (step.kind == PrayerKind.SIGN) CRUCIFIX_END else MEDAL
            else -> when (step.kind) {
                PrayerKind.HAIL_MARY -> hailMary(d, (step.hailMaryNumber - 1) % 10 + 1)
                PrayerKind.GLORY_BE, PrayerKind.FATIMA -> if (d < 4) ourFather(d + 1) else MEDAL
                else -> ourFather(d) // announcement and Our Father
            }
        }
    }
}

/** Draws a whole rosary and lights it up as the prayers are said. */
class RosaryView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    companion object {
        /** Height of the loop's centre as a fraction of the view (matches the layout guideline). */
        const val LOOP_CENTER = 0.29f
    }

    private enum class Kind { SMALL, LARGE, MEDAL, CRUCIFIX }
    private enum class State { UPCOMING, SAID, CURRENT }

    private class Bead(val kind: Kind) {
        var x = 0f
        var y = 0f
        var r = 0f
    }

    // Bead list: 0 crucifix, 1 pendant Our Father, 2-4 pendant Hail Marys, 5 last pendant bead,
    // 6 medal, then the loop in praying order (same order as RosaryPath from LOOP_START).
    private val beads = mutableListOf<Bead>().apply {
        add(Bead(Kind.CRUCIFIX))
        add(Bead(Kind.LARGE))
        repeat(3) { add(Bead(Kind.SMALL)) }
        add(Bead(Kind.LARGE))
        add(Bead(Kind.MEDAL))
        for (d in 0..4) {
            repeat(10) { add(Bead(Kind.SMALL)) }
            if (d < 4) add(Bead(Kind.LARGE))
        }
    }

    /** Path index -> bead index. */
    private fun beadFor(path: Int): Int = when {
        path == RosaryPath.CRUCIFIX_START || path == RosaryPath.CRUCIFIX_END -> 0
        path <= RosaryPath.PENDANT_LAST -> path
        path == RosaryPath.MEDAL -> 6
        else -> path + 1 // loop beads sit one later in the bead list, after the medal
    }

    private var current = 0
    private var pulse = 0f
    private var animator: ValueAnimator? = null

    private val density = resources.displayMetrics.density
    private val chainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.4f * density
        color = Color.parseColor("#B9A06A")
    }
    private val beadPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val loopOval = RectF()
    private val shaders = HashMap<Int, Shader>()

    private val gold = intArrayOf(Color.parseColor("#FFF4C4"), Color.parseColor("#D4B254"), Color.parseColor("#8A6518"))
    private val blueSmall = intArrayOf(Color.parseColor("#8C4A2B"), Color.parseColor("#562814"), Color.parseColor("#2B1106"))
    private val blueLarge = intArrayOf(Color.parseColor("#A62634"), Color.parseColor("#6D131D"), Color.parseColor("#3B070D"))
    private val bronze = intArrayOf(Color.parseColor("#E5CE85"), Color.parseColor("#B8923A"), Color.parseColor("#6E5218"))

    /** Shows how far the Rosary has got: [step] is the prayer being said now. */
    fun show(step: RosaryStep) {
        val path = RosaryPath.of(step)
        if (path != current) {
            current = path
            invalidate()
        }
    }

    private fun stateOf(beadIndex: Int): State {
        var state = State.UPCOMING
        for (path in 0 until RosaryPath.SIZE) {
            if (beadFor(path) != beadIndex) continue
            when {
                path == current -> return State.CURRENT
                path < current -> state = State.SAID
            }
        }
        return state
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        shaders.clear()
        val pad = 10f * density
        val cx = w / 2f
        val cy = h * LOOP_CENTER
        val ry = h * 0.22f
        val rx = w / 2f - pad - 8f * density

        // Loop: lay beads out by arc length round the ellipse, starting just after the medal.
        val n = 720
        val lengths = FloatArray(n + 1)
        val ts = FloatArray(n + 1)
        var total = 0f
        var px = cx
        var py = cy + ry
        for (i in 0..n) {
            val t = (Math.PI / 2 - 2 * Math.PI * i / n).toFloat()
            val x = cx + rx * cos(t)
            val y = cy + ry * sin(t)
            if (i > 0) total += hypot(x - px, y - py)
            lengths[i] = total
            ts[i] = t
            px = x
            py = y
        }
        val medalGap = 2.4f
        val bigGap = 1.45f
        val weights = mutableListOf<Float>() // distance before each loop bead
        for (d in 0..4) {
            for (k in 1..10) weights += if (k == 1) (if (d == 0) medalGap else bigGap) else 1f
            if (d < 4) weights += bigGap
        }
        val unit = total / (weights.sum() + medalGap)
        val small = min(unit * 0.42f, h * 0.035f)
        var dist = 0f
        var j = 0
        for ((i, wgt) in weights.withIndex()) {
            dist += wgt * unit
            while (j < n && lengths[j + 1] < dist) j++
            val frac = (dist - lengths[j]) / (lengths[j + 1] - lengths[j]).coerceAtLeast(0.0001f)
            val t = ts[j] + (ts[j + 1] - ts[j]) * frac
            val bead = beads[7 + i]
            bead.x = cx + rx * cos(t)
            bead.y = cy + ry * sin(t)
            bead.r = if (bead.kind == Kind.LARGE) small * 1.45f else small
        }
        loopOval.set(cx - rx, cy - ry, cx + rx, cy + ry)

        // Medal at the bottom of the loop, pendant hanging below it.
        val medal = beads[6]
        medal.x = cx
        medal.y = cy + ry
        medal.r = small * 1.7f
        val crossH = (h - pad - (medal.y + medal.r * 1.3f)) * 0.32f
        val crucifix = beads[0]
        crucifix.x = cx
        crucifix.r = crossH / 2f
        crucifix.y = h - pad - crucifix.r
        val top = medal.y + medal.r * 1.3f
        val bottom = crucifix.y - crucifix.r
        // From the medal down: last pendant bead, 3 Hail Marys, Our Father bead.
        val order = listOf(5, 4, 3, 2, 1)
        val gaps = listOf(1.2f, 1.25f, 1f, 1f, 1.25f, 1.1f)
        val step = (bottom - top) / gaps.sum()
        // Keep pendant beads from touching on short screens.
        val pendantSmall = min(small, step * 0.36f)
        var y = top
        for ((i, idx) in order.withIndex()) {
            y += gaps[i] * step
            beads[idx].x = cx
            beads[idx].y = y
            beads[idx].r = if (beads[idx].kind == Kind.LARGE) pendantSmall * 1.4f else pendantSmall
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val enabled = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled()
        if (!enabled) return
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1100
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                pulse = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0) return
        // Chain
        canvas.drawOval(loopOval, chainPaint)
        val medal = beads[6]
        val crucifix = beads[0]
        canvas.drawLine(medal.x, medal.y, crucifix.x, crucifix.y - crucifix.r, chainPaint)

        beads.forEachIndexed { i, bead ->
            val state = stateOf(i)
            if (state == State.CURRENT) drawGlow(canvas, bead)
            when (bead.kind) {
                Kind.SMALL, Kind.LARGE -> drawBead(canvas, i, bead, state)
                Kind.MEDAL -> drawMedal(canvas, i, bead, state)
                Kind.CRUCIFIX -> drawCrucifix(canvas, i, bead, state)
            }
        }
    }

    private fun drawGlow(canvas: Canvas, bead: Bead) {
        val base = if (bead.kind == Kind.CRUCIFIX) bead.r * 0.9f else bead.r * 2.1f
        for (k in 0..3) {
            glowPaint.color = Color.argb((50 + 50 * pulse).toInt() / (k + 1), 255, 214, 102)
            canvas.drawCircle(bead.x, bead.y, base * (1f + 0.25f * k) + pulse * bead.r * 0.4f, glowPaint)
        }
    }

    private fun shader(i: Int, bead: Bead, state: State, colors: IntArray): Shader =
        shaders.getOrPut(i * 3 + state.ordinal) {
            RadialGradient(
                bead.x - bead.r * 0.35f, bead.y - bead.r * 0.4f, bead.r * 1.5f,
                colors, floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP,
            )
        }

    private fun drawBead(canvas: Canvas, i: Int, bead: Bead, state: State) {
        val colors = when {
            state != State.UPCOMING -> gold
            bead.kind == Kind.LARGE -> blueLarge
            else -> blueSmall
        }
        beadPaint.shader = shader(i, bead, state, colors)
        val r = if (state == State.CURRENT) bead.r * 1.25f else bead.r
        canvas.drawCircle(bead.x, bead.y, r, beadPaint)
        beadPaint.shader = null
    }

    private fun drawMedal(canvas: Canvas, i: Int, bead: Bead, state: State) {
        val rim = RectF(bead.x - bead.r, bead.y - bead.r * 1.25f, bead.x + bead.r, bead.y + bead.r * 1.25f)
        beadPaint.shader = shader(i, bead, state, if (state == State.UPCOMING) bronze else gold)
        canvas.drawOval(rim, beadPaint)
        beadPaint.shader = null
        beadPaint.color = Color.parseColor("#6D131D")
        rim.inset(bead.r * 0.25f, bead.r * 0.3f)
        canvas.drawOval(rim, beadPaint)
        linePaint.color = Color.parseColor("#F3E7C0")
        linePaint.strokeWidth = bead.r * 0.18f
        canvas.drawLine(bead.x, bead.y - bead.r * 0.55f, bead.x, bead.y + bead.r * 0.55f, linePaint)
        canvas.drawLine(bead.x - bead.r * 0.35f, bead.y - bead.r * 0.15f, bead.x + bead.r * 0.35f, bead.y - bead.r * 0.15f, linePaint)
    }

    private fun drawCrucifix(canvas: Canvas, i: Int, bead: Bead, state: State) {
        val h = bead.r * 2f
        val top = bead.y - bead.r
        val bar = h * 0.15f
        beadPaint.shader = shader(i, bead, state, if (state == State.UPCOMING) bronze else gold)
        val rr = bar * 0.35f
        canvas.drawRoundRect(RectF(bead.x - bar / 2, top, bead.x + bar / 2, top + h), rr, rr, beadPaint)
        val armY = top + h * 0.26f
        canvas.drawRoundRect(RectF(bead.x - h * 0.32f, armY, bead.x + h * 0.32f, armY + bar), rr, rr, beadPaint)
        // Rounded ends, as on many rosary crucifixes
        for ((x, y) in listOf(bead.x to top, bead.x - h * 0.32f to armY + bar / 2, bead.x + h * 0.32f to armY + bar / 2, bead.x to top + h)) {
            canvas.drawCircle(x, y, bar * 0.75f, beadPaint)
        }
        beadPaint.shader = null
    }
}
