package com.jarvis.assistant.voice

/** Splits a reply into speakable pieces so the first sentence starts playing while the rest is generated. */
object TextChunker {
    fun split(raw: String, min: Int = 60, max: Int = 280): List<String> {
        val sentences = Regex("(?<=[.!?…])\\s+|\\n+")
            .split(raw.replace(Regex("[*_`#>]+"), ""))
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { s -> s.any { it.isLetterOrDigit() } }
        val out = mutableListOf<String>()
        var buf = ""
        fun flush() { if (buf.isNotEmpty()) { out += buf; buf = "" } }
        for (s in sentences) {
            var rest = s
            while (rest.length > max) {
                val at = rest.lastIndexOfAny(charArrayOf(',', ';', ' '), max)
                val cut = if (at < max / 2) max else at + 1
                flush()
                out += rest.substring(0, cut).trim()
                rest = rest.substring(cut).trim()
            }
            if (rest.isEmpty()) continue
            if (buf.isNotEmpty() && buf.length + rest.length + 1 > max) flush()
            buf = if (buf.isEmpty()) rest else "$buf $rest"
            if (buf.length >= min) flush()
        }
        flush()
        return out
    }
}
