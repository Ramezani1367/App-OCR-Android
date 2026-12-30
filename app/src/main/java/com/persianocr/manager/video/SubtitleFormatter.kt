package com.persianocr.manager.video

import java.util.Locale

/** ساخت خروجی‌های متنی از زیرنویس‌ها: SRT، VTT، متن ساده و CSV */
object SubtitleFormatter {

    private fun clock(timeMs: Long, separator: Char): String {
        val ms = timeMs.coerceAtLeast(0)
        val totalSeconds = ms / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        val millis = ms % 1000
        return String.format(
            Locale.US,
            "%02d:%02d:%02d%c%03d",
            hours, minutes, seconds, separator, millis
        )
    }

    /** SRT استاندارد؛ جداکنندهٔ میلی‌ثانیه کاما است */
    fun toSrt(segments: List<SubtitleSegment>): String {
        val builder = StringBuilder()
        segments.forEachIndexed { index, segment ->
            val end = if (segment.endMs > segment.startMs) segment.endMs else segment.startMs + 500
            builder.append(index + 1).append('\n')
            builder.append(clock(segment.startMs, ',')).append(" --> ").append(clock(end, ',')).append('\n')
            builder.append(segment.text).append('\n').append('\n')
        }
        return builder.toString().trimEnd() + "\n"
    }

    /** WebVTT؛ جداکنندهٔ میلی‌ثانیه نقطه است */
    fun toVtt(segments: List<SubtitleSegment>): String {
        val builder = StringBuilder("WEBVTT\n\n")
        segments.forEach { segment ->
            val end = if (segment.endMs > segment.startMs) segment.endMs else segment.startMs + 500
            builder.append(clock(segment.startMs, '.')).append(" --> ").append(clock(end, '.')).append('\n')
            builder.append(segment.text).append('\n').append('\n')
        }
        return builder.toString().trimEnd() + "\n"
    }

    /** متن ساده؛ هر زیرنویس یک خط، با زمان شروع */
    fun toText(segments: List<SubtitleSegment>): String {
        val builder = StringBuilder()
        segments.forEach { segment ->
            builder.append('[').append(clock(segment.startMs, '.')).append("] ")
                .append(segment.text.replace('\n', ' ')).append('\n')
        }
        return builder.toString().trimEnd() + "\n"
    }

    /** CSV با پنج ستون: شماره، شروع، پایان، مدت، متن */
    fun toCsv(segments: List<SubtitleSegment>): String {
        val builder = StringBuilder("index,start,end,duration_ms,text\n")
        segments.forEachIndexed { index, segment ->
            val escaped = segment.text.replace("\"", "\"\"").replace("\n", " ")
            builder.append(index + 1).append(',')
                .append(clock(segment.startMs, '.')).append(',')
                .append(clock(segment.endMs, '.')).append(',')
                .append((segment.endMs - segment.startMs).coerceAtLeast(0)).append(',')
                .append('"').append(escaped).append('"').append('\n')
        }
        return builder.toString()
    }
}
