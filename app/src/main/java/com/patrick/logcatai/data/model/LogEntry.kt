package com.patrick.logcatai.data.model

enum class LogPriority(
    val char: Char,
    val label: String,
    val severity: Int,
) {
    VERBOSE('V', "Verbose", 2),
    DEBUG('D', "Debug", 3),
    INFO('I', "Info", 4),
    WARNING('W', "Warning", 5),
    ERROR('E', "Error", 6),
    FATAL('F', "Fatal", 7),
    SILENT('S', "Silent", -1),
    UNKNOWN('U', "Unknown", Int.MAX_VALUE),
    ;

    companion object {
        fun fromChar(c: Char): LogPriority = entries.find { it.char == c } ?: UNKNOWN
    }
}

data class LogEntry(
    val id: Long,
    val priority: LogPriority,
    val tag: String,
    val pid: Int,
    val tid: Int,
    val packageName: String,
    val message: String,
    val timestamp: String,
    val originalLine: String,
)
