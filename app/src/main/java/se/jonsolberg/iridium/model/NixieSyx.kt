package se.jonsolberg.iridium.model

import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Preset files for Strymon Nixie 2 (File → Presets → Import/Export Preset).
 *
 * One preset per .syx file: a fixed SysEx header, then 7-bit JSON, then F7:
 *   F0 00 01 55 13 03 39 7F 01 06 01 <num hi> <num lo> 00 00 {json} F7
 *   {"5":{"info":{"product":"Iridium", "name":"…", "format":17},
 *   "state":{"Drive":188, "Level":79, …, "Amp":"round", "Cab":"1C", "Reverb":"medium", "Bypass":false}}}
 * Knobs are 0-255 in Nixie and 0-127 over MIDI. Cab is <amp 1-3><A-C>.
 */
object NixieSyx {
    private val HEADER = byteArrayOf(0xF0.toByte(), 0x00, 0x01, 0x55, 0x13, 0x03, 0x39, 0x7F, 0x01, 0x06, 0x01)

    private fun to255(v: Int) = (v * 255f / 127f).roundToInt().coerceIn(0, 255)
    private fun to127(v: Int) = (v * 127f / 255f).roundToInt().coerceIn(0, 127)

    /** Name for an exported file, like Nixie's own "5 American Push.syx". */
    fun fileName(number: Int, name: String): String {
        val safe = name.replace(Regex("[\\\\/:*?\"<>|]"), " ").trim().ifEmpty { "Preset" }
        return "$number $safe.syx"
    }

    /** SysEx must stay 7-bit, so anything outside ASCII is written as a \\uXXXX escape. */
    private fun jsonString(s: String): String {
        val sb = StringBuilder("\"")
        for (ch in s) when {
            ch == '"' -> sb.append("\\\"")
            ch == '\\' -> sb.append("\\\\")
            ch.code < 0x20 || ch.code > 0x7E -> sb.append(String.format("\\u%04x", ch.code))
            else -> sb.append(ch)
        }
        return sb.append('"').toString()
    }

    fun encode(number: Int, name: String, s: PedalSound): ByteArray {
        val n = number.coerceIn(0, 16383)
        val json = "{\"$n\":{\"info\":{\"product\":\"Iridium\", \"name\":${jsonString(name)}, \"format\":17},\n" +
            "\"state\":{\"Drive\":${to255(s.drive)}, \"Level\":${to255(s.level)}, \"Bass\":${to255(s.bass)}, " +
            "\"Middle\":${to255(s.middle)}, \"Treble\":${to255(s.treble)}, \"Room\":${to255(s.room)}, " +
            "\"Amp\":\"${Iridium.AMPS[s.amp - 1]}\", \"Cab\":\"${s.cab / 3 + 1}${"ABC"[s.cab % 3]}\", " +
            "\"Reverb\":\"${Iridium.ROOM_SIZES[s.roomSize - 1]}\", \"Bypass\":false}}\n}"
        return HEADER + byteArrayOf((n shr 7).toByte(), (n and 0x7F).toByte(), 0, 0) +
            json.toByteArray(Charsets.US_ASCII) + byteArrayOf(0xF7.toByte())
    }

    fun looksLikeSyx(bytes: ByteArray) = bytes.isNotEmpty() && bytes[0] == 0xF0.toByte()

    /** Reads every Iridium preset in a .syx file (Nixie writes one, but several in a row also work). */
    fun decode(bytes: ByteArray): List<Pair<Int, Pair<String, PedalSound>>> {
        val out = mutableListOf<Pair<Int, Pair<String, PedalSound>>>()
        var i = 0
        while (i < bytes.size) {
            if (bytes[i] != 0xF0.toByte()) { i++; continue }
            var end = i + 1
            while (end < bytes.size && bytes[end] != 0xF7.toByte()) end++
            val msg = bytes.copyOfRange(i, end)
            val start = msg.indexOf('{'.code.toByte())
            if (start >= 0) runCatching { out += parse(String(msg, start, msg.size - start, Charsets.US_ASCII)) }
            i = end + 1
        }
        if (out.isEmpty()) throw IllegalArgumentException("No Iridium presets found in the .syx file.")
        return out
    }

    private fun parse(text: String): Pair<Int, Pair<String, PedalSound>> {
        val root = JSONObject(text)
        val key = root.keys().next()
        val o = root.getJSONObject(key)
        val info = o.getJSONObject("info")
        require(info.optString("product").equals("Iridium", true)) { "Not an Iridium preset." }
        val st = o.getJSONObject("state")
        fun k(name: String) = to127(st.optInt(name, 128))
        val amp = (Iridium.AMPS.indexOf(st.optString("Amp").lowercase()) + 1).takeIf { it > 0 } ?: 1
        val cabStr = st.optString("Cab").uppercase()
        val cab = if (cabStr.length == 2 && cabStr[0] in '1'..'3' && cabStr[1] in 'A'..'C')
            (cabStr[0] - '1') * 3 + (cabStr[1] - 'A') else (amp - 1) * 3
        val size = (Iridium.ROOM_SIZES.indexOf(st.optString("Reverb").lowercase()) + 1).takeIf { it > 0 } ?: 2
        val sound = PedalSound(
            drive = k("Drive"), level = k("Level"), bass = k("Bass"), middle = k("Middle"),
            treble = k("Treble"), room = k("Room"), roomSize = size, amp = amp, cab = cab,
        )
        return (key.toIntOrNull() ?: 0) to (info.optString("name") to sound)
    }
}
