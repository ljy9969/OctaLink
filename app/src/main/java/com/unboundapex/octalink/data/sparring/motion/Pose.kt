package com.unboundapex.octalink.data.sparring.motion

/** 3D 점(미터). 원점 = 상대 골반 가운데, y 위, x 화면 오른쪽(상대의 왼쪽), z 나를 향하는 쪽. */
data class Vec3(val x: Float, val y: Float, val z: Float) {
    fun lerp(o: Vec3, t: Float) = Vec3(x + (o.x - x) * t, y + (o.y - y) * t, z + (o.z - z) * t)
}

/** 상대 관절 14개. L/R 은 **상대 기준**(정파 상대의 잽 손 = [L_GL]). [key] 는 좌표 파일 속 이름. */
enum class Joint(val key: String) {
    HEAD("head"), NECK("neck"),
    L_SH("lSh"), R_SH("rSh"), L_EL("lEl"), R_EL("rEl"), L_GL("lGl"), R_GL("rGl"),
    L_HIP("lHip"), R_HIP("rHip"), L_KN("lKn"), R_KN("rKn"), L_AN("lAn"), R_AN("rAn"),
}

/** 한 순간의 자세 — [Joint] 순서대로 점 14개. */
class Pose(val points: List<Vec3>) {
    init {
        require(points.size == Joint.entries.size) { "관절 ${Joint.entries.size}개가 필요합니다(받은 수 ${points.size})" }
    }

    operator fun get(j: Joint): Vec3 = points[j.ordinal]

    fun blend(o: Pose, t: Float): Pose = Pose(points.indices.map { points[it].lerp(o.points[it], t) })

    override fun equals(other: Any?) = other is Pose && other.points == points
    override fun hashCode() = points.hashCode()
    override fun toString() = "Pose($points)"
}
