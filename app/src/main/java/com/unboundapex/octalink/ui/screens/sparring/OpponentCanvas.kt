package com.unboundapex.octalink.ui.screens.sparring

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import com.unboundapex.octalink.data.sparring.motion.Hand
import com.unboundapex.octalink.data.sparring.motion.Joint
import com.unboundapex.octalink.data.sparring.motion.Pose
import com.unboundapex.octalink.data.sparring.motion.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private val Limb = Color(0xFF3A3E4B)
private val Leg = Color(0xFF2D303A)
private val Outline = Color(0xFF111217)
private val GloveHi = Color(0xFFEE8591)
private val Headgear = Color(0xFF3B3F4B)
private val Face = Color(0xFF1B1D23)
private val Belt = Color(0xFF555B6B)

/** 링과 상대(관절 좌표를 원근 투영한 캡슐 실루엣), 타격 효과를 그린다. 픽셀 값은 높이 360 기준 비율(k). */
@Composable
fun OpponentCanvas(
    pose: Pose,
    glow: Float,
    glowHand: Hand?,
    effects: List<ActiveEffect>,
    nowMs: Long,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val k = size.height / 360f
        val cam = SparringCamera.forSize(size.width, size.height)
        val shake = effects.firstOrNull { it.visual == Visual.HURT }?.let { 1f - it.progress(nowMs) } ?: 0f
        translate(left = -7f * k * shake * sin(nowMs / 18f), top = 4f * k * shake) {
            drawArena(cam, k)
            drawFighter(cam, pose, glow, glowHand, k)
        }
        effects.forEach { drawEffect(it, cam, pose, nowMs, k) }
    }
}

private fun DrawScope.drawArena(cam: SparringCamera, k: Float) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF2A2D37), SpInk)))
    val f = listOf(Vec3(-3.2f, 0f, -1.8f), Vec3(3.2f, 0f, -1.8f), Vec3(3.2f, 0f, 1.6f), Vec3(-3.2f, 0f, 1.6f)).map { cam.project(it) }
    val floor = Path().apply {
        moveTo(f[0].x, f[0].y)
        f.drop(1).forEach { lineTo(it.x, it.y) }
        close()
    }
    drawPath(floor, Color(0xFF22252D))
    for (y in listOf(0.45f, 0.85f, 1.25f)) {
        val a = cam.project(Vec3(-3.2f, y, -1.8f))
        val b = cam.project(Vec3(3.2f, y, -1.8f))
        drawLine(SpRope.copy(alpha = 0.5f), Offset(a.x, a.y), Offset(b.x, b.y), strokeWidth = 2.2f * k)
    }
    drawRect(
        Brush.radialGradient(
            listOf(SpBone.copy(alpha = 0.10f), Color.Transparent),
            center = Offset(cam.cx, cam.cy - 40f * k),
            radius = size.width * 0.55f,
        ),
    )
}

private fun DrawScope.drawFighter(cam: SparringCamera, pose: Pose, glow: Float, glowHand: Hand?, k: Float) {
    val j = Joint.entries.associateWith { cam.project(pose[it]) }
    fun pt(x: Joint) = Offset(j.getValue(x).x, j.getValue(x).y)

    // 발 그림자
    val la = j.getValue(Joint.L_AN)
    val ra = j.getValue(Joint.R_AN)
    val half = abs(la.x - ra.x) * 0.9f + 24f * k
    drawOval(Color(0x8C000000), Offset((la.x + ra.x) / 2 - half, (la.y + ra.y) / 2 - 6f * k), Size(half * 2, 20f * k))

    val items = mutableListOf<Pair<Float, () -> Unit>>()
    fun seg(a: Joint, b: Joint, th: Float, col: Color) {
        items += (pose[a].z + pose[b].z) / 2 to {
            val w = th * (j.getValue(a).scale + j.getValue(b).scale) / 2
            drawLine(Outline, pt(a), pt(b), w + 3f * k, StrokeCap.Round)
            drawLine(col, pt(a), pt(b), w, StrokeCap.Round)
        }
    }
    seg(Joint.L_HIP, Joint.L_KN, 0.15f, Leg); seg(Joint.L_KN, Joint.L_AN, 0.11f, Leg)
    seg(Joint.R_HIP, Joint.R_KN, 0.15f, Leg); seg(Joint.R_KN, Joint.R_AN, 0.11f, Leg)
    items += 0f to {
        val a = pt(Joint.L_SH); val b = pt(Joint.R_SH); val c = pt(Joint.R_HIP); val d = pt(Joint.L_HIP)
        val torso = Path().apply {
            moveTo(a.x + 6f * k, a.y); lineTo(b.x - 6f * k, b.y); lineTo(c.x - 2f * k, c.y); lineTo(d.x + 2f * k, d.y); close()
        }
        drawPath(torso, Outline, style = Stroke(3f * k, join = StrokeJoin.Round))
        drawPath(torso, Brush.linearGradient(listOf(Color(0xFF3E4252), Color(0xFF2C2F39)), b, d))
        drawLine(Belt, c, d, 5f * k)
    }
    seg(Joint.NECK, Joint.HEAD, 0.09f, Limb)
    seg(Joint.R_SH, Joint.R_EL, 0.095f, Limb); seg(Joint.R_EL, Joint.R_GL, 0.085f, Limb)
    seg(Joint.L_SH, Joint.L_EL, 0.095f, Limb); seg(Joint.L_EL, Joint.L_GL, 0.085f, Limb)
    items += pose[Joint.HEAD].z to {
        val h = j.getValue(Joint.HEAD)
        val r = 0.118f * h.scale
        val c = Offset(h.x, h.y)
        drawCircle(Outline, r + 1.5f * k, c)
        drawCircle(Headgear, r, c)
        drawOval(Face, Offset(h.x - r * 0.55f, h.y - r * 0.44f), Size(r * 1.1f, r * 1.24f))
        drawRect(SpBone.copy(alpha = 0.55f), Offset(h.x - r * 0.34f, h.y + r * 0.02f), Size(r * 0.2f, r * 0.07f))
        drawRect(SpBone.copy(alpha = 0.55f), Offset(h.x + r * 0.14f, h.y + r * 0.02f), Size(r * 0.2f, r * 0.07f))
    }
    fun glove(x: Joint, tell: Boolean) {
        items += pose[x].z + 0.01f to {
            val g = j.getValue(x)
            val r = 0.088f * g.scale
            val c = Offset(g.x, g.y)
            if (tell && glow > 0f) {
                drawCircle(Brush.radialGradient(listOf(SpTell.copy(alpha = 0.55f * glow), Color.Transparent), c, r * 2.6f), r * 2.6f, c)
            }
            drawCircle(SpGlove, r, c)
            drawCircle(if (tell && glow > 0.3f) SpTell.copy(alpha = glow) else Outline, r, c, style = Stroke(3f * k))
            drawArc(
                GloveHi, 189f, 90f, false, Offset(c.x - r * 0.7f, c.y - r * 0.7f), Size(r * 1.1f, r * 1.1f),
                style = Stroke(max(1.5f * k, r * 0.18f), cap = StrokeCap.Round),
            )
        }
    }
    glove(Joint.R_GL, glowHand == Hand.RIGHT)
    glove(Joint.L_GL, glowHand == Hand.LEFT)
    items.sortedBy { it.first }.forEach { it.second() }
}

private fun DrawScope.drawEffect(e: ActiveEffect, cam: SparringCamera, pose: Pose, now: Long, k: Float) {
    val p = e.progress(now)
    if (p >= 1f) return
    val a = 1f - p
    when (e.visual) {
        Visual.HURT -> drawRect(
            Brush.radialGradient(
                listOf(Color.Transparent, SpGlove.copy(alpha = 0.4f * a)),
                center = center,
                radius = size.maxDimension * 0.62f,
            ),
        )
        Visual.PASS -> {
            val g = cam.project(pose[Joint.L_GL])
            drawCircle(SpBone.copy(alpha = 0.35f * a), 0.1f * g.scale, Offset(g.x + size.width * 0.25f * p, g.y))
        }
        Visual.SPARK, Visual.SPARK_BIG -> {
            val big = e.visual == Visual.SPARK_BIG
            val h = cam.project(pose[Joint.HEAD])
            val c = Offset(h.x - 16f * k, h.y + 4f * k)
            val r = (if (big) 70f else 52f) * k * (0.6f + 0.4f * p)
            drawCircle(
                Brush.radialGradient(listOf(Color.White.copy(alpha = 0.95f * a), Color(0xFFFFE7A8).copy(alpha = 0.7f * a), Color.Transparent), c, r),
                r, c,
            )
            val rays = if (big) 16 else 12
            repeat(rays) { i ->
                val ang = i / rays.toFloat() * 2f * PI.toFloat() + 0.2f
                val r1 = (18f + (i % 2) * 5f) * k
                val r2 = (40f + (i % 3) * 9f) * k * (if (big) 1.4f else 1f) * (0.7f + 0.3f * p)
                drawLine(
                    Color(0xFFFFF6DC).copy(alpha = a),
                    Offset(c.x + cos(ang) * r1, c.y + sin(ang) * r1),
                    Offset(c.x + cos(ang) * r2, c.y + sin(ang) * r2),
                    (if (i % 2 == 0) 3.5f else 2f) * k,
                    StrokeCap.Round,
                )
            }
        }
        Visual.BOUNCE -> {
            val l = cam.project(pose[Joint.L_GL])
            val r = cam.project(pose[Joint.R_GL])
            drawCircle(SpBone.copy(alpha = 0.35f * a), (30f + 30f * p) * k, Offset((l.x + r.x) / 2, (l.y + r.y) / 2), style = Stroke(3f * k))
        }
    }
}
