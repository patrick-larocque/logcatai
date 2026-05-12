package com.patrick.logcatai.data.repository

import com.patrick.logcatai.data.model.LogEntry
import com.patrick.logcatai.data.model.LogPriority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.atomic.AtomicLong

class LogcatRepository {
    private val idGenerator = AtomicLong(0)
    private val myPid = android.os.Process.myPid()

    fun streamLogs(): Flow<LogEntry> = flow {
        // Use -v threadtime for better parsing (standard format with timestamp, pid, tid, priority, tag)
        val process = ProcessBuilder("logcat", "-v", "threadtime").start()
        val reader = BufferedReader(InputStreamReader(process.inputStream))
        
        try {
            while (currentCoroutineContext().isActive) {
                val line = reader.readLine() ?: break
                if (line.isBlank() || line.startsWith("---------")) continue

                val entry = parseThreadTimeLine(line)
                entry?.let { emit(it) }
            }
        } finally {
            process.destroy()
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Parses logcat -v threadtime format.
     * Example: 05-22 11:00:00.123  1234  5678 V Tag: Message
     */
    private val logRegex = Regex("""^(\d{2}-\d{2}\s\d{2}:\d{2}:\d{2}\.\d{3})\s+(\d+)\s+(\d+)\s+([VDIWEFS])\s+(.*?):\s?(.*)$""")

    private fun parseThreadTimeLine(line: String): LogEntry? {
        return try {
            val matchResult = logRegex.find(line) ?: return null
            val groups = matchResult.groupValues
            
            val timestamp = groups[1]
            val pid = groups[2].toIntOrNull() ?: 0
            val tid = groups[3].toIntOrNull() ?: 0
            val priorityChar = groups[4][0]
            val tag = groups[5].trim()
            val message = groups[6]

            LogEntry(
                id = idGenerator.incrementAndGet(),
                priority = LogPriority.fromChar(priorityChar),
                tag = tag,
                pid = pid,
                tid = tid,
                packageName = if (pid == myPid) "com.patrick.logcatai" else "Unknown",
                message = message,
                timestamp = timestamp,
                originalLine = line,
            )
        } catch (_: Exception) {
            null
        }
    }
    
    fun clearLogs() {
        try {
            ProcessBuilder("logcat", "-c").start().waitFor()
        } catch (_: Exception) {
            // Error clearing logs
        }
    }
}
