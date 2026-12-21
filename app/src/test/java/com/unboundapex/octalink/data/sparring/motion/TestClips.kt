package com.unboundapex.octalink.data.sparring.motion

import java.io.File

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

    /** 저장소의 실제 좌표 파일(app/src/main/assets/sparring/motions). 단위 시험 작업 폴더는 보통 app/ 이다. */
    fun realLibrary(): MotionLibrary {
        val dir = listOf(File("src/main/assets/sparring/motions"), File("app/src/main/assets/sparring/motions"))
            .first { it.isDirectory }
        val files = dir.listFiles { f -> f.extension == "json" }!!.sortedBy { it.name }
        return MotionLibrary.fromTexts(files.map { it.name to it.readText() })
    }
}
