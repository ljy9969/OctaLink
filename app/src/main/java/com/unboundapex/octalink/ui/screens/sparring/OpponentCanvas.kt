package com.unboundapex.octalink.ui.screens.sparring

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import com.unboundapex.octalink.data.sparring.motion.Hand
import com.unboundapex.octalink.data.sparring.motion.Joint
import com.unboundapex.octalink.data.sparring.motion.Pose
import com.unboundapex.octalink.data.sparring.motion.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private val Limb = Color(0xFF3A3E4B)
private val Leg = Color(0xFF2D303A)
private val Outline = Color(0xFF111217)
private val GloveHi = Color(0xFFEE8591)
private val Headgear = Color(0xFF3B3F4B)
private val Face = Color(0xFF1B1D23)
private val Belt = Color(0xFF555B6B)
private val GloveShade = Color(0xFFAC3A46)   // 엄지·손목 — 장갑보다 한 톤 어둡게
private val Crease = Color(0xFF8A2E39)       // 손가락 접힘 주름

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
    fun glove(x: Joint, elbow: Joint, tell: Boolean) {
        items += pose[x].z + 0.01f to {
            val g = j.getValue(x)
            val e = j.getValue(elbow)
            val r = 0.088f * g.scale
            val c = Offset(g.x, g.y)
            if (tell && glow > 0f) {
                drawCircle(Brush.radialGradient(listOf(SpTell.copy(alpha = 0.55f * glow), Color.Transparent), c, r * 2.6f), r * 2.6f, c)
            }
            val a = pose[x]
            val b = pose[elbow]
            val forearmPx = sqrt((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y) + (a.z - b.z) * (a.z - b.z)) * (g.scale + e.scale) / 2
            val gp = glovePose(c, Offset(e.x, e.y), pt(Joint.NECK), forearmPx)
            val ring = if (tell && glow > 0.3f) SpTell.copy(alpha = glow) else Outline
            rotate(gp.angleDeg, pivot = c) { drawGlove(c, r, gp.thumbSign, gp.cuff, ring, k) }
        }
    }
    glove(Joint.R_GL, Joint.R_EL, glowHand == Hand.RIGHT)
    glove(Joint.L_GL, Joint.L_EL, glowHand == Hand.LEFT)
    items.sortedBy { it.first }.forEach { it.second() }
}

/**
 * 권투 글러브 한 짝 — 중심 [c], 크기 단위 [r](예전 동그라미 반지름). 모양 좌표는 아래(+y)가 손목 쪽,
 * +x 가 엄지 쪽이며 [s] 로 좌우를 뒤집는다. 부른 쪽이 손목이 팔꿈치를 향하도록 회전해 둔다.
 * 손목(커프)은 [cuff] 배율만큼 — 주먹이 나를 향해 뻗으면 짧아진다. 예비 동작 때는 [ring] 이 경고색.
 */
private fun DrawScope.drawGlove(c: Offset, r: Float, s: Float, cuff: Float, ring: Color, k: Float) {
    fun p(x: Float, y: Float) = Offset(c.x + x * s * r, c.y + y * r)
    val edge = Stroke(3f * k, join = StrokeJoin.Round)

    // 손목(커프)과 손목 띠
    val cuffTop = c.y + 0.55f * r
    val cuffBottom = cuffTop + 0.6f * cuff * r
    val cuffPath = Path().apply {
        addRoundRect(RoundRect(c.x - 0.6f * r, cuffTop, c.x + 0.6f * r, cuffBottom, CornerRadius(0.22f * r)))
    }
    drawPath(cuffPath, Outline, style = edge)
    drawPath(cuffPath, GloveShade)
    val bandY = cuffTop + (cuffBottom - cuffTop) * 0.6f
    drawLine(SpBone.copy(alpha = 0.5f), Offset(c.x - 0.5f * r, bandY), Offset(c.x + 0.5f * r, bandY), r * 0.1f, StrokeCap.Round)

    // 주먹 몸통 — 위가 둥근 벙어리장갑꼴
    val body = Path().apply {
        val a = p(0f, -1f); moveTo(a.x, a.y)
        fun cubic(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
            val q1 = p(x1, y1); val q2 = p(x2, y2); val q3 = p(x3, y3)
            cubicTo(q1.x, q1.y, q2.x, q2.y, q3.x, q3.y)
        }
        cubic(-0.55f, -1.02f, -0.92f, -0.8f, -0.92f, -0.25f)
        cubic(-0.92f, 0.3f, -0.8f, 0.72f, -0.35f, 0.8f)
        val w = p(0.35f, 0.8f); lineTo(w.x, w.y)
        cubic(0.75f, 0.72f, 0.88f, 0.35f, 0.88f, -0.2f)
        cubic(0.88f, -0.8f, 0.55f, -1.02f, 0f, -1f)
        close()
    }
    drawPath(body, SpGlove)
    drawPath(body, ring, style = edge)

    // 손가락 접힘 주름과 반짝임
    val crease = Path().apply {
        val a = p(-0.62f, -0.3f); val m = p(0f, -0.12f); val b = p(0.55f, -0.3f)
        moveTo(a.x, a.y); quadraticTo(m.x, m.y, b.x, b.y)
    }
    drawPath(crease, Crease, style = Stroke(r * 0.09f, cap = StrokeCap.Round))
    val shine = Path().apply {
        val a = p(-0.66f, -0.22f); val m = p(-0.68f, -0.78f); val b = p(-0.18f, -0.86f)
        moveTo(a.x, a.y); quadraticTo(m.x, m.y, b.x, b.y)
    }
    drawPath(shine, GloveHi, style = Stroke(max(1.5f * k, r * 0.16f), cap = StrokeCap.Round))

    // 엄지 — 몸 가운데 쪽 옆에 세로로 붙은 길쭉한 덩어리. 바깥 테두리만 진하게, 몸통과 닿는 안쪽은
    // 주름색으로 그려 따로 떨어진 고리가 아니라 붙어 있는 엄지로 보이게 한다.
    val t1 = c.x + s * 0.52f * r
    val t2 = c.x + s * 0.98f * r
    val thumbBox = Rect(min(t1, t2), c.y - 0.42f * r, max(t1, t2), c.y + 0.62f * r)
    val thumb = Path().apply { addRoundRect(RoundRect(thumbBox, CornerRadius(thumbBox.width / 2))) }
    drawPath(thumb, GloveShade)
    drawPath(thumb, Crease, style = Stroke(r * 0.08f))
    clipRect(
        left = if (s > 0f) thumbBox.center.x else thumbBox.left - r,
        top = thumbBox.top - r,
        right = if (s > 0f) thumbBox.right + r else thumbBox.center.x,
        bottom = thumbBox.bottom + r,
    ) {
        drawPath(thumb, ring, style = edge)
    }
    val tHi = Path().apply {
        val a = Offset(thumbBox.center.x - s * 0.05f * r, thumbBox.top + 0.2f * r)
        val b = Offset(thumbBox.center.x - s * 0.05f * r, thumbBox.top + 0.42f * r)
        moveTo(a.x, a.y); lineTo(b.x, b.y)
    }
    drawPath(tHi, GloveHi.copy(alpha = 0.7f), style = Stroke(max(1.2f * k, r * 0.1f), cap = StrokeCap.Round))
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
