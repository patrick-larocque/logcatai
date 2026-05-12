package com.patrick.logcatai.data.model

enum class LogPriority(val char: Char, val label: String) {
    VERBOSE('V', "Verbose"),
    DEBUG('D', "Debug"),
    INFO('I', "Info"),
    WARNING('W', "Warning"),
    ERROR('E', "Error"),
    FATAL('F', "Fatal"),
    SILENT('S', "Silent"),
    UNKNOWN('U', "Unknown");

    companion object {
        fun fromChar(c: Char): LogPriority {
            return entries.find { it.char == c } ?: UNKNOWN
        }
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
