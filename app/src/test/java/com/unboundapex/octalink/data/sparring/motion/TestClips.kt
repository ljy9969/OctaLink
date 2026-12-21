package com.unboundapex.octalink.data.sparring.motion

/** 시험용 좌표 파일 문자열. */
object TestClips {
    private val joints = Joint.entries.joinToString(",") { "\"${it.key}\"" }

    fun poseJson(x: Double) = (1..14).joinToString(",", "[", "]") { "[$x,1.0,0.0]" }

    fun json(
        id: String = "jab",
        hits: String = """[{"tell":0,"impact":100,"hand":"l"}]""",
        extraMarks: String = "",
        end: Int = 200,
    ) = """{"id":"$id","joints":[$joints],
        "keys":[{"t":0,"pose":${poseJson(0.0)}},{"t":200,"pose":${poseJson(2.0)}}],
        "marks":{"hits":$hits$extraMarks,"end":$end}}"""
}
