package com.vocabforge.data.export

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.vocabforge.data.remote.AnkiExportWord
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Builds a real Anki .apkg archive on the device: a version-11 SQLite
 * collection plus the referenced audio/image files. This mirrors the model
 * shipped by the Python export so re-importing updates notes instead of
 * duplicating them.
 */
@Singleton
class AnkiExporter @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    suspend fun export(
        words: List<AnkiExportWord>,
        deckName: String = "VocabForge",
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            if (words.isEmpty()) throw IllegalArgumentException("No words to export")
            val timestamp = System.currentTimeMillis()
            val dbFile = File.createTempFile("vocabforge-anki-", ".anki2", context.cacheDir)
            try {
                val media = buildDatabase(dbFile, words, deckName, timestamp)
                zipPackage(dbFile, media)
            } finally {
                dbFile.delete()
            }
        }
    }

    private fun buildDatabase(
        dbFile: File,
        words: List<AnkiExportWord>,
        deckName: String,
        timestamp: Long,
    ): Map<String, File> {
        val db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        val media = LinkedHashMap<String, File>()
        try {
            createSchema(db)
            insertCollection(db, deckName, timestamp)

            var nextId = timestamp
            words.forEachIndexed { index, word ->
                val fields = buildFields(word, media)
                val guid = guidFor(word)
                val noteId = nextId++
                db.insertOrThrow(
                    "notes",
                    null,
                    ContentValues().apply {
                        put("id", noteId)
                        put("guid", guid)
                        put("mid", MODEL_ID)
                        put("mod", timestamp / 1000)
                        put("usn", -1)
                        put("tags", " vocabulary-generator ")
                        put("flds", fields.joinToString("\u001f"))
                        put("sfld", fields.first())
                        put("csum", 0)
                        put("flags", 0)
                        put("data", "")
                    },
                )
                val cardOrds = buildList {
                    if (fields.first().isNotBlank()) add(0)
                    if (fields[14].isNotBlank()) add(1)
                }
                cardOrds.forEach { ord ->
                    db.insertOrThrow(
                        "cards",
                        null,
                        ContentValues().apply {
                            put("id", nextId++)
                            put("nid", noteId)
                            put("did", DECK_ID)
                            put("ord", ord)
                            put("mod", timestamp / 1000)
                            put("usn", -1)
                            put("type", 0)
                            put("queue", 0)
                            put("due", index + 1)
                            put("ivl", 0)
                            put("factor", 0)
                            put("reps", 0)
                            put("lapses", 0)
                            put("left", 0)
                            put("odue", 0)
                            put("odid", 0)
                            put("flags", 0)
                            put("data", "")
                        },
                    )
                }
            }
        } finally {
            db.close()
        }
        return media
    }

    private fun createSchema(db: SQLiteDatabase) {
        SCHEMA.forEach { db.execSQL(it) }
    }

    private fun insertCollection(db: SQLiteDatabase, deckName: String, timestamp: Long) {
        val seconds = timestamp / 1000
        val conf = """
            {"activeDecks":[$DECK_ID],"addToCur":true,"collapseTime":1200,"curDeck":$DECK_ID,
             "curModel":"$MODEL_ID","dueCounts":true,"estTimes":true,"newBury":true,
             "newSpread":0,"nextPos":1,"sortBackwards":false,"sortType":"noteFld","timeLim":0}
        """.trimIndent().replace("\n", "")
        val decks = """
            {"1":{"collapsed":false,"conf":1,"desc":"","dyn":0,"extendNew":10,"extendRev":50,
             "id":1,"lrnToday":[0,0],"mod":$seconds,"name":"Default","newToday":[0,0],
             "revToday":[0,0],"timeToday":[0,0],"usn":0},
             "$DECK_ID":{"collapsed":false,"conf":1,"desc":"","dyn":0,"extendNew":0,"extendRev":50,
             "id":$DECK_ID,"lrnToday":[0,0],"mod":$seconds,"name":${jsonString(deckName)},
             "newToday":[0,0],"revToday":[0,0],"timeToday":[0,0],"usn":-1}}
        """.trimIndent().replace("\n", "")
        db.insertOrThrow(
            "col",
            null,
            ContentValues().apply {
                put("id", 1)
                put("crt", seconds)
                put("mod", timestamp)
                put("scm", timestamp)
                put("ver", 11)
                put("dty", 0)
                put("usn", 0)
                put("ls", 0)
                put("conf", conf)
                put("models", modelJson(timestamp))
                put("decks", decks)
                put("dconf", DCONF)
                put("tags", "{}")
            },
        )
    }

    private fun buildFields(word: AnkiExportWord, media: MutableMap<String, File>): List<String> {
        fun localFile(path: String): File? {
            if (path.isBlank()) return null
            val file = File(path)
            return file.takeIf { it.isFile && it.length() > 0 }
        }

        fun sound(path: String): String {
            val file = localFile(path) ?: return ""
            media.putIfAbsent(file.name, file)
            return "[sound:${htmlEscape(file.name)}]"
        }

        val image = localFile(word.imagePath)
        val imageField = image?.let {
            media.putIfAbsent(it.name, it)
            "<img src=\"${htmlEscape(it.name)}\">"
        }.orEmpty()
        val definition = buildString {
            append(word.definition.trim())
            if (word.translation.isNotBlank()) {
                if (isNotEmpty()) append('\n')
                append(word.translation.trim())
            }
            if (word.register.isNotBlank()) {
                if (isNotEmpty()) append(' ')
                append("[${word.register.trim()}]")
            }
        }
        val credit = if (image != null) {
            listOf(word.imageAttribution, word.imageLicense, word.imageSource)
                .filter { it.isNotBlank() }
                .joinToString(" | ")
        } else {
            ""
        }
        return listOf(
            htmlEscape(word.word),
            htmlEscape(word.phonetic),
            htmlEscape(word.partOfSpeech),
            htmlEscape(definition),
            htmlEscape(word.examples.firstOrNull().orEmpty()),
            sound(word.audioUkPath),
            sound(word.audioUsPath),
            sound(word.audioTtsPath),
            imageField,
            htmlEscape(credit),
            htmlEscape(word.synonyms.joinToString(", ")),
            htmlEscape((word.antonyms + word.collocations + word.wordForms).joinToString(", ")),
            "",
            "",
            "",
            "",
        )
    }

    private fun zipPackage(dbFile: File, media: Map<String, File>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("collection.anki2"))
            dbFile.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()

            val entries = media.entries.toList()
            val mediaJson = entries.mapIndexed { index, entry ->
                "${jsonString(index.toString())}:${jsonString(entry.key)}"
            }.joinToString(",", "{", "}")
            zip.putNextEntry(ZipEntry("media"))
            zip.write(mediaJson.toByteArray())
            zip.closeEntry()

            entries.forEachIndexed { index, entry ->
                zip.putNextEntry(ZipEntry(index.toString()))
                entry.value.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }

    private fun modelJson(timestamp: Long): String {
        val fieldsJson = FIELDS.mapIndexed { index, name ->
            """{"name":${jsonString(name)},"ord":$index,"sticky":false,"rtl":false,"font":"Liberation Sans","size":20,"media":[]}"""
        }.joinToString(",")
        val templatesJson = TEMPLATES.mapIndexed { index, template ->
            """{"name":${jsonString(template.name)},"ord":$index,"qfmt":${jsonString(template.front)},
               "afmt":${jsonString(template.back)},"bqfmt":"","bafmt":"","bfont":"","bsize":0,"did":null}"""
                .trimIndent().replace("\n", "")
        }.joinToString(",")
        return """
            {"$MODEL_ID":{
              "css":${jsonString(CSS)},
              "did":$DECK_ID,
              "flds":[$fieldsJson],
              "id":"$MODEL_ID",
              "latexPost":"\\end{document}",
              "latexPre":${jsonString(LATEX_PRE)},
              "latexsvg":false,
              "mod":${timestamp / 1000},
              "name":${jsonString(MODEL_NAME)},
              "req":[[0,"all",[0]],[1,"all",[14]]],
              "sortf":0,
              "tags":[],
              "tmpls":[$templatesJson],
              "type":0,
              "usn":-1,
              "vers":[]
            }}
        """.trimIndent().replace("\n", "")
    }

    private fun guidFor(word: AnkiExportWord): String {
        val raw = "vocab:${word.word.lowercase()}:${word.partOfSpeech.lowercase()}:${word.definition.lowercase()}"
        val digest = MessageDigest.getInstance("SHA-1").digest(raw.toByteArray())
        return digest.take(8).joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    private fun htmlEscape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun jsonString(value: String): String = buildString {
        append('"')
        value.forEach { char ->
            when (char) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (char < ' ') {
                    append("\\u").append(char.code.toString(16).padStart(4, '0'))
                } else {
                    append(char)
                }
            }
        }
        append('"')
    }

    private data class Template(val name: String, val front: String, val back: String)

    private companion object {
        const val MODEL_ID = 1607392319L
        const val DECK_ID = 2059400110L
        const val MODEL_NAME = "Vocabulary Generator (v1)"

        val FIELDS = listOf(
            "Word", "Phonetic", "PartOfSpeech", "Definition", "Example", "AudioUK", "AudioUS",
            "AudioTTS", "Image", "ImageCredit", "Synonyms", "Antonyms", "Explanation", "Quiz",
            "ClozeSentence", "ClozeAnswer",
        )

        val TEMPLATES = listOf(
            Template(
                name = "Word -> Meaning",
                front = """<div class="word">{{Word}}</div>
{{#Image}}<div class="img">{{Image}}</div>{{/Image}}""",
                back = """{{FrontSide}}
<hr id="answer">
<div class="phonetic">{{Phonetic}}</div>
<div class="audio">
  {{#AudioUK}}<span class="tag">UK</span> {{AudioUK}}{{/AudioUK}}
  {{#AudioUS}}<span class="tag">US</span> {{AudioUS}}{{/AudioUS}}
  {{#AudioTTS}}<span class="tag">TTS</span> {{AudioTTS}}{{/AudioTTS}}
</div>
<div class="pos">{{PartOfSpeech}}</div>
<div class="definition">{{Definition}}</div>
{{#Example}}<div class="example">&ldquo;{{Example}}&rdquo;</div>{{/Example}}
{{#Synonyms}}<div class="syn"><b>Synonyms:</b> {{Synonyms}}</div>{{/Synonyms}}
{{#Antonyms}}<div class="syn"><b>Antonyms:</b> {{Antonyms}}</div>{{/Antonyms}}
{{#Explanation}}<div class="expl">{{Explanation}}</div>{{/Explanation}}
{{#Quiz}}<details><summary>Quiz</summary>{{Quiz}}</details>{{/Quiz}}
{{#ImageCredit}}<div class="credit">{{ImageCredit}}</div>{{/ImageCredit}}""",
            ),
            Template(
                name = "Fill in the blank",
                front = """{{#ClozeSentence}}<div class="cloze">{{ClozeSentence}}</div>{{/ClozeSentence}}""",
                back = """{{FrontSide}}
<hr id="answer">
<div class="word">{{ClozeAnswer}}</div>
<div class="definition">{{Definition}}</div>
{{#AudioUK}}{{AudioUK}}{{/AudioUK}}{{#AudioUS}}{{AudioUS}}{{/AudioUS}}{{#AudioTTS}}{{AudioTTS}}{{/AudioTTS}}""",
            ),
        )

        val CSS = """
            .card { font-family: -apple-system, Arial, sans-serif; font-size: 18px; text-align: center;
                    color: #1f2937; background: #ffffff; }
            .word { font-size: 34px; font-weight: 700; margin: 8px 0; }
            .img img { max-width: 90%; max-height: 260px; border-radius: 8px; }
            .phonetic { color: #6b7280; font-size: 20px; }
            .tag { font-size: 12px; color: #6b7280; }
            .pos { font-style: italic; color: #2563eb; margin-top: 6px; }
            .definition { margin: 10px 0; font-size: 20px; }
            .example { color: #374151; font-style: italic; margin: 8px 0; }
            .syn { font-size: 15px; color: #4b5563; }
            .expl { font-size: 15px; color: #6b7280; margin-top: 8px; }
            .cloze { font-size: 24px; margin: 20px 0; }
            .credit { font-size: 10px; color: #9ca3af; margin-top: 12px; }
            details { text-align: left; margin-top: 10px; font-size: 15px; }
            .nightMode .card, .night_mode .card { background: #111827; color: #e5e7eb; }
            .nightMode .example, .night_mode .example { color: #d1d5db; }
        """.trimIndent()

        val LATEX_PRE = "\\documentclass[12pt]{article}\n" +
            "\\special{papersize=3in,5in}\n" +
            "\\usepackage[utf8]{inputenc}\n" +
            "\\usepackage{amssymb,amsmath}\n" +
            "\\pagestyle{empty}\n" +
            "\\setlength{\\parindent}{0in}\n" +
            "\\begin{document}\n"

        val DCONF = """
            {"1":{"autoplay":true,"id":1,"lapse":{"delays":[10],"leechAction":0,"leechFails":8,
             "minInt":1,"mult":0},"maxTaken":60,"mod":0,"name":"Default",
             "new":{"bury":true,"delays":[1,10],"initialFactor":2500,"ints":[1,4,7],"order":1,
             "perDay":20,"separate":true},"replayq":true,
             "rev":{"bury":true,"ease4":1.3,"fuzz":0.05,"ivlFct":1,"maxIvl":36500,"minSpace":1,
             "perDay":100},"timer":0,"usn":0}}
        """.trimIndent().replace("\n", "")

        val SCHEMA = listOf(
            """
                CREATE TABLE col (
                    id integer primary key, crt integer not null, mod integer not null,
                    scm integer not null, ver integer not null, dty integer not null,
                    usn integer not null, ls integer not null, conf text not null,
                    models text not null, decks text not null, dconf text not null,
                    tags text not null)
            """.trimIndent(),
            """
                CREATE TABLE notes (
                    id integer primary key, guid text not null, mid integer not null,
                    mod integer not null, usn integer not null, tags text not null,
                    flds text not null, sfld integer not null, csum integer not null,
                    flags integer not null, data text not null)
            """.trimIndent(),
            """
                CREATE TABLE cards (
                    id integer primary key, nid integer not null, did integer not null,
                    ord integer not null, mod integer not null, usn integer not null,
                    type integer not null, queue integer not null, due integer not null,
                    ivl integer not null, factor integer not null, reps integer not null,
                    lapses integer not null, left integer not null, odue integer not null,
                    odid integer not null, flags integer not null, data text not null)
            """.trimIndent(),
            """
                CREATE TABLE revlog (
                    id integer primary key, cid integer not null, usn integer not null,
                    ease integer not null, ivl integer not null, lastIvl integer not null,
                    factor integer not null, time integer not null, type integer not null)
            """.trimIndent(),
            "CREATE TABLE graves (usn integer not null, oid integer not null, type integer not null)",
            "CREATE INDEX ix_notes_usn on notes (usn)",
            "CREATE INDEX ix_cards_usn on cards (usn)",
            "CREATE INDEX ix_revlog_usn on revlog (usn)",
            "CREATE INDEX ix_cards_nid on cards (nid)",
            "CREATE INDEX ix_cards_sched on cards (did, queue, due)",
            "CREATE INDEX ix_revlog_cid on revlog (cid)",
            "CREATE INDEX ix_notes_csum on notes (csum)",
        )
    }
}
