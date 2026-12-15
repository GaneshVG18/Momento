package app.memento.core.settings

import app.memento.core.life.Granularity
import app.memento.core.life.LifeConfig
import app.memento.core.schedule.QuietHours
import app.memento.core.schedule.ReminderKind
import app.memento.core.schedule.ReminderSlot
import app.memento.core.story.Chapter
import app.memento.core.story.Frequency
import app.memento.core.story.Person
import app.memento.core.story.Story
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/**
 * Export and restore of settings as a small, human-readable JSON document.
 *
 * Restore is forgiving: unknown fields are ignored and a missing or malformed field falls back
 * to its default, so an export from an older or newer version still restores what it can.
 * Only a document that is not JSON, or not a MEMENTO export, is rejected.
 */
object SettingsCodec {

    const val FORMAT = "memento-settings"
    const val VERSION = 1

    fun encode(s: MementoSettings): String {
        val root = linkedMapOf<String, Any?>(
            "format" to FORMAT,
            "version" to VERSION,
            "life" to s.life?.let {
                linkedMapOf(
                    "birthDate" to it.birthDate.toString(),
                    "lifespanYears" to it.lifespanYears,
                    "customTargetDate" to it.customTargetDate?.toString(),
                )
            },
            "granularity" to s.granularity.name,
            "theme" to s.theme.name,
            "accent" to s.accent.name,
            "notificationsEnabled" to s.notificationsEnabled,
            "reminders" to ReminderKind.entries.map { kind ->
                val slot = s.slot(kind)
                linkedMapOf(
                    "kind" to kind.name,
                    "enabled" to slot.enabled,
                    "time" to slot.time.toString(),
                    "days" to DayOfWeek.entries.filter { it in slot.days }.map { it.name },
                )
            },
            "quietHours" to linkedMapOf(
                "enabled" to s.quietHours.enabled,
                "start" to s.quietHours.start.toString(),
                "end" to s.quietHours.end.toString(),
            ),
            "snoozeMinutes" to s.snoozeMinutes,
            "favourites" to s.favourites.sorted(),
            "widgetFavouritesOnly" to s.widgetFavouritesOnly,
            "installSalt" to s.installSalt.toString(),
            "weekNotes" to s.weekNotes.entries.sortedBy { it.key }.map {
                linkedMapOf("week" to it.key.toString(), "text" to it.value)
            },
            "chapters" to s.chapters.map {
                linkedMapOf("id" to it.id, "name" to it.name, "start" to it.start.toString(), "end" to it.end?.toString())
            },
            "people" to s.people.map {
                linkedMapOf("id" to it.id, "name" to it.name, "frequency" to it.frequency.name, "nudge" to it.nudge)
            },
            "peopleNudge" to linkedMapOf("day" to s.peopleNudgeDay.name, "time" to s.peopleNudgeTime.toString()),
        )
        return Json.write(root)
    }

    sealed interface DecodeResult {
        data class Ok(val settings: MementoSettings, val skippedFields: List<String>) : DecodeResult
        data class Rejected(val reason: String) : DecodeResult
    }

    fun decode(text: String, fallbackSalt: Long): DecodeResult {
        val root = try {
            Json.parse(text)
        } catch (e: IllegalArgumentException) {
            return DecodeResult.Rejected("This file isn't valid JSON.")
        }
        if (root !is Map<*, *> || root["format"] != FORMAT) {
            return DecodeResult.Rejected("This file isn't a MEMENTO settings export.")
        }
        val skipped = mutableListOf<String>()
        val d = MementoSettings()

        fun <T> field(name: String, parse: (Any?) -> T?): T? {
            if (!root.containsKey(name)) return null
            return runCatching { parse(root[name]) }.getOrNull().also { if (it == null && root[name] != null) skipped += name }
        }

        val life = field("life") { v ->
            val m = v as Map<*, *>
            LifeConfig(
                birthDate = LocalDate.parse(m["birthDate"] as String),
                lifespanYears = (m["lifespanYears"] as Number).toInt(),
                customTargetDate = (m["customTargetDate"] as String?)?.let(LocalDate::parse),
            )
        }
        val slots = field("reminders") { v ->
            (v as List<*>).mapNotNull { item ->
                runCatching {
                    val m = item as Map<*, *>
                    val kind = ReminderKind.valueOf(m["kind"] as String)
                    kind to ReminderSlot(
                        kind = kind,
                        enabled = m["enabled"] as Boolean,
                        time = LocalTime.parse(m["time"] as String),
                        days = (m["days"] as List<*>).map { DayOfWeek.valueOf(it as String) }.toSet(),
                    )
                }.getOrNull()
            }.toMap()
        }
        val quiet = field("quietHours") { v ->
            val m = v as Map<*, *>
            QuietHours(m["enabled"] as Boolean, LocalTime.parse(m["start"] as String), LocalTime.parse(m["end"] as String))
        }

        // Lists restore item by item, so one damaged entry does not lose the rest.
        fun <T> items(name: String, parse: (Map<*, *>) -> T): List<T>? = field(name) { v ->
            (v as List<*>).mapNotNull { item -> runCatching { parse(item as Map<*, *>) }.getOrNull() }
        }
        val notes = items("weekNotes") { m ->
            LocalDate.parse(m["week"] as String) to Story.cleanNote(m["text"] as String)!!
        }?.toMap()
        val chapters = items("chapters") { m ->
            Chapter(
                id = m["id"] as String,
                name = Story.cleanName(m["name"] as String)!!,
                start = LocalDate.parse(m["start"] as String),
                end = (m["end"] as String?)?.let(LocalDate::parse),
            )
        }?.distinctBy { it.id }?.take(Story.MAX_CHAPTERS)
        val people = items("people") { m ->
            Person(
                id = m["id"] as String,
                name = Story.cleanName(m["name"] as String)!!,
                frequency = Frequency.valueOf(m["frequency"] as String),
                nudge = m["nudge"] as Boolean? ?: false,
            )
        }?.distinctBy { it.id }?.take(Story.MAX_PEOPLE)
        val nudge = field("peopleNudge") { v ->
            val m = v as Map<*, *>
            DayOfWeek.valueOf(m["day"] as String) to LocalTime.parse(m["time"] as String)
        }

        val settings = MementoSettings(
            life = life,
            granularity = field("granularity") { Granularity.valueOf(it as String) } ?: d.granularity,
            theme = field("theme") { ThemeMode.valueOf(it as String) } ?: d.theme,
            accent = field("accent") { Accent.valueOf(it as String) } ?: d.accent,
            notificationsEnabled = field("notificationsEnabled") { it as Boolean } ?: d.notificationsEnabled,
            slots = d.slots + (slots ?: emptyMap()),
            quietHours = quiet ?: d.quietHours,
            snoozeMinutes = field("snoozeMinutes") { v ->
                (v as Number).toInt().takeIf { it in MementoSettings.SNOOZE_CHOICES }
            } ?: d.snoozeMinutes,
            favourites = field("favourites") { v -> (v as List<*>).map { it as String }.toSet() } ?: emptySet(),
            widgetFavouritesOnly = field("widgetFavouritesOnly") { it as Boolean } ?: d.widgetFavouritesOnly,
            installSalt = field("installSalt") { (it as String).toLong() } ?: fallbackSalt,
            weekNotes = notes ?: emptyMap(),
            chapters = chapters ?: emptyList(),
            people = people ?: emptyList(),
            peopleNudgeDay = nudge?.first ?: d.peopleNudgeDay,
            peopleNudgeTime = nudge?.second ?: d.peopleNudgeTime,
        )
        return DecodeResult.Ok(settings, skipped)
    }
}

/** A deliberately small JSON reader and writer, enough for settings files. */
internal object Json {

    fun write(value: Any?): String = StringBuilder().also { write(value, it, 0) }.toString()

    private fun write(v: Any?, out: StringBuilder, indent: Int) {
        when (v) {
            null -> out.append("null")
            is Boolean, is Int, is Long -> out.append(v.toString())
            is String -> quote(v, out)
            is Map<*, *> -> {
                if (v.isEmpty()) { out.append("{}"); return }
                out.append("{\n")
                v.entries.forEachIndexed { i, (k, value) ->
                    out.append("  ".repeat(indent + 1)); quote(k.toString(), out); out.append(": ")
                    write(value, out, indent + 1)
                    out.append(if (i < v.size - 1) ",\n" else "\n")
                }
                out.append("  ".repeat(indent)).append('}')
            }
            is List<*> -> {
                out.append('[')
                v.forEachIndexed { i, item -> if (i > 0) out.append(", "); write(item, out, indent) }
                out.append(']')
            }
            else -> error("Unsupported JSON value: ${v::class}")
        }
    }

    private fun quote(s: String, out: StringBuilder) {
        out.append('"')
        for (c in s) when {
            c == '"' -> out.append("\\\"")
            c == '\\' -> out.append("\\\\")
            c == '\n' -> out.append("\\n")
            c == '\r' -> out.append("\\r")
            c == '\t' -> out.append("\\t")
            c < ' ' -> out.append(String.format("\\u%04x", c.code))
            else -> out.append(c)
        }
        out.append('"')
    }

    /** Parses JSON. Numbers become Long when integral, otherwise Double. Throws IllegalArgumentException. */
    fun parse(text: String): Any? {
        val p = Parser(text)
        val v = p.value()
        p.skipWs()
        require(p.done()) { "Trailing characters" }
        return v
    }

    private class Parser(val s: String) {
        var i = 0
        fun done() = i >= s.length
        fun skipWs() { while (i < s.length && s[i].isWhitespace()) i++ }
        fun fail(msg: String): Nothing = throw IllegalArgumentException("$msg at $i")

        fun value(): Any? {
            skipWs()
            if (done()) fail("Unexpected end")
            return when (val c = s[i]) {
                '{' -> obj()
                '[' -> arr()
                '"' -> str()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                else -> if (c == '-' || c.isDigit()) num() else fail("Unexpected '$c'")
            }
        }

        fun literal(word: String, v: Any?): Any? {
            if (!s.startsWith(word, i)) fail("Bad literal")
            i += word.length
            return v
        }

        fun obj(): Map<String, Any?> {
            i++
            val m = linkedMapOf<String, Any?>()
            skipWs()
            if (i < s.length && s[i] == '}') { i++; return m }
            while (true) {
                skipWs()
                if (done() || s[i] != '"') fail("Expected key")
                val k = str()
                skipWs()
                if (done() || s[i] != ':') fail("Expected ':'")
                i++
                m[k] = value()
                skipWs()
                if (done()) fail("Unclosed object")
                when (s[i++]) { ',' -> continue; '}' -> return m; else -> fail("Expected ',' or '}'") }
            }
        }

        fun arr(): List<Any?> {
            i++
            val l = mutableListOf<Any?>()
            skipWs()
            if (i < s.length && s[i] == ']') { i++; return l }
            while (true) {
                l += value()
                skipWs()
                if (done()) fail("Unclosed array")
                when (s[i++]) { ',' -> continue; ']' -> return l; else -> fail("Expected ',' or ']'") }
            }
        }

        fun str(): String {
            i++
            val sb = StringBuilder()
            while (true) {
                if (done()) fail("Unclosed string")
                val c = s[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (done()) fail("Bad escape")
                        when (val e = s[i++]) {
                            '"', '\\', '/' -> sb.append(e)
                            'n' -> sb.append('\n'); 't' -> sb.append('\t'); 'r' -> sb.append('\r')
                            'b' -> sb.append('\b'); 'f' -> sb.append('\u000C')
                            'u' -> {
                                if (i + 4 > s.length) fail("Bad unicode escape")
                                sb.append(s.substring(i, i + 4).toIntOrNull(16)?.toChar() ?: fail("Bad unicode escape"))
                                i += 4
                            }
                            else -> fail("Bad escape")
                        }
                    }
                    else -> sb.append(c)
                }
            }
        }

        fun num(): Any {
            val start = i
            if (s[i] == '-') i++
            while (i < s.length && (s[i].isDigit() || s[i] in ".eE+-")) i++
            val t = s.substring(start, i)
            return t.toLongOrNull() ?: t.toDoubleOrNull() ?: fail("Bad number")
        }
    }
}
