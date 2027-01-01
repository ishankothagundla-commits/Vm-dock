package com.example.data.logcat

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

enum class LogLevel(val code: String, val label: String, val priority: Int) {
    VERBOSE("V", "Verbose", 0),
    DEBUG("D", "Debug", 1),
    INFO("I", "Info", 2),
    WARN("W", "Warn", 3),
    ERROR("E", "Error", 4),
    ASSERT("F", "Fatal", 5);

    companion object {
        fun fromCode(code: String): LogLevel = when (code.uppercase(Locale.US)) {
            "V" -> VERBOSE
            "D" -> DEBUG
            "I" -> INFO
            "W" -> WARN
            "E" -> ERROR
            "F", "A" -> ASSERT
            else -> INFO
        }
    }
}

data class LogEntry(
    val id: Long,
    val timestamp: String,
    val pid: String,
    val tid: String,
    val level: LogLevel,
    val tag: String,
    val message: String,
    val raw: String
)

object LogcatEngine {
    private val nextId = AtomicLong(1L)
    private val timeFormat = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    // Matches `logcat -v threadtime`:
    // 12-30 03:51:15.123  4512  4512 I DroidDock.Core: Message text
    private val threadTimeRegex = Regex(
        """^(\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\.\d{3})\s+(\d+)\s+(\d+)\s+([VDIWEFA])\s+([^:]+):\s?(.*)$"""
    )

    fun streamProcessLogs(): Flow<LogEntry> = callbackFlow {
        val process = try {
            ProcessBuilder("logcat", "-v", "threadtime", "-T", "250")
                .redirectErrorStream(true)
                .start()
        } catch (e: Exception) {
            trySend(
                LogEntry(
                    id = nextId.getAndIncrement(),
                    timestamp = timeFormat.format(Date()),
                    pid = android.os.Process.myPid().toString(),
                    tid = "main",
                    level = LogLevel.WARN,
                    tag = "DroidDock.Logcat",
                    message = "Native logcat stream unavailable (${e.message}). Live emitted events will still appear here.",
                    raw = "Logcat unavailable: ${e.message}"
                )
            )
            awaitClose { }
            return@callbackFlow
        }

        val reader = BufferedReader(InputStreamReader(process.inputStream))
        val readThread = Thread {
            try {
                var line: String? = null
                while (isActive && reader.readLine().also { line = it } != null) {
                    val rawLine = line ?: continue
                    if (rawLine.isBlank() || rawLine.startsWith("---------")) continue
                    trySend(parseLine(rawLine))
                }
            } catch (_: Exception) {
                // Process closed or interrupted on cancellation
            }
        }.apply {
            name = "DroidDock-LogcatReader"
            isDaemon = true
            start()
        }

        awaitClose {
            runCatching { process.destroy() }
            runCatching { reader.close() }
            runCatching { readThread.interrupt() }
        }
    }.flowOn(Dispatchers.IO)

    fun clearBuffer() {
        runCatching {
            ProcessBuilder("logcat", "-c").start().waitFor()
        }
    }

    fun emitTestLog(level: LogLevel, tag: String, message: String) {
        val safeTag = tag.trim().ifBlank { "DroidDock.Dev" }.take(23)
        val safeMsg = message.trim().ifBlank { "Diagnostic ping" }
        when (level) {
            LogLevel.VERBOSE -> Log.v(safeTag, safeMsg)
            LogLevel.DEBUG -> Log.d(safeTag, safeMsg)
            LogLevel.INFO -> Log.i(safeTag, safeMsg)
            LogLevel.WARN -> Log.w(safeTag, safeMsg)
            LogLevel.ERROR -> Log.e(safeTag, safeMsg)
            LogLevel.ASSERT -> Log.wtf(safeTag, safeMsg)
        }
    }

    fun parseLine(rawLine: String): LogEntry {
        val match = threadTimeRegex.matchEntire(rawLine)
        return if (match != null) {
            val (ts, pid, tid, lvl, tag, msg) = match.destructured
            LogEntry(
                id = nextId.getAndIncrement(),
                timestamp = ts,
                pid = pid,
                tid = tid,
                level = LogLevel.fromCode(lvl),
                tag = tag.trim(),
                message = msg,
                raw = rawLine
            )
        } else {
            LogEntry(
                id = nextId.getAndIncrement(),
                timestamp = timeFormat.format(Date()),
                pid = android.os.Process.myPid().toString(),
                tid = "-",
                level = LogLevel.INFO,
                tag = "System",
                message = rawLine,
                raw = rawLine
            )
        }
    }
}
