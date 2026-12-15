package cc.asylum.iridium.conventions

import java.io.File

internal object CoverageBadge {

    fun of(reports: List<File>): String {
        var covered = 0
        var missed = 0
        val line = Regex("""<counter type="LINE" missed="(\d+)" covered="(\d+)"/>""")
        reports.filter { it.isFile }.forEach { report ->
            val match = line.findAll(report.readText()).lastOrNull() ?: return@forEach
            missed += match.groupValues[1].toInt()
            covered += match.groupValues[2].toInt()
        }
        val total = covered + missed
        val ratio = if (total == 0) 0 else (covered * 100) / total
        val color = when {
            ratio >= 80 -> "green"
            ratio >= 60 -> "yellow"
            else -> "red"
        }
        return """
            {"schemaVersion":1,"label":"test coverage","message":"$ratio%","color":"$color"}
        """.trimIndent() + "\n"
    }
}
