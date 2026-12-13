package com.vocabforge.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CambridgeProviderTest {
    private val provider = CambridgeProvider()

    @Test
    fun parsesHeadwordSensesExamplesAndAudio() {
        val entry = provider.parseHtml("coach", HTML)

        assertNotNull(entry)
        assertEquals("coach", entry!!.word)
        assertEquals("kəʊtʃ", entry.phonetic)
        assertEquals("Cambridge Learner's Dictionary", entry.sourceName)
        assertEquals(
            "https://dictionary.cambridge.org/dictionary/learner-english/coach",
            entry.sourceUrl,
        )
        assertEquals(3, entry.senses.size)
        assertEquals("noun", entry.senses[0].partOfSpeech)
        assertEquals("a comfortable bus used to take groups on long journeys", entry.senses[0].definition)
        assertEquals("a coach trip", entry.senses[0].example)
        assertEquals(listOf("a coach trip", "a coach station", "a coach tour"), entry.senses[0].examples)
        assertEquals("noun", entry.senses[1].partOfSpeech)
        assertEquals("someone whose job is to teach people to improve at a sport", entry.senses[1].definition)
        assertEquals("verb", entry.senses[2].partOfSpeech)
        assertEquals("to train someone", entry.senses[2].definition)
        assertEquals("A2", entry.senses[0].cefrLevel)
        assertEquals("B1", entry.senses[1].cefrLevel)
        assertEquals("B2", entry.senses[2].cefrLevel)
        assertEquals(listOf("instructor", "trainer"), entry.senses[0].synonyms)
        assertEquals(listOf("pupil"), entry.senses[0].antonyms)
        assertTrue(entry.senses[1].synonyms.isEmpty())
        assertTrue(entry.senses[2].antonyms.isEmpty())
        assertEquals(
            "https://dictionary.cambridge.org/media/learner-english/uk.mp3",
            entry.audioUkUrl,
        )
        assertEquals(
            "https://dictionary.cambridge.org/media/learner-english/us.mp3",
            entry.audioUsUrl,
        )
        assertEquals("© Cambridge University Press", entry.audioLicense)
    }

    @Test
    fun usesOnlyThePrimaryCambridgeDictionarySection() {
        val html = """
            <html><body>
            <div class="dictionary" data-id="cald4">
              <div class="entry-body__el">
                <div class="pos-header dpos-h">
                  <span class="headword hdb"><span class="hw">coach</span></span>
                  <div class="posgram"><span class="pos dpos">noun</span></div>
                </div>
                <div class="def-block">
                  <div class="def ddef_d">a bus used for long journeys</div>
                </div>
              </div>
            </div>
            <div class="dictionary" data-id="cacd">
              <div class="entry-body__el">
                <div class="pos-header dpos-h">
                  <span class="headword hdb"><span class="hw">coach</span></span>
                  <div class="posgram"><span class="pos dpos">noun</span></div>
                </div>
                <div class="def-block">
                  <div class="def ddef_d">an American bus used for long journeys</div>
                </div>
              </div>
            </div>
            </body></html>
        """.trimIndent()

        val entry = provider.parseHtml("coach", html, "english")

        assertNotNull(entry)
        assertEquals(1, entry!!.senses.size)
        assertEquals("a bus used for long journeys", entry.senses.single().definition)
    }

    @Test
    fun returnsNullWhenNoEntryBlocksExist() {
        assertNull(provider.parseHtml("coach", "<html><body>not found</body></html>"))
    }

    @Test
    fun multiwordLookupMustMatchHeadword() {
        assertNull(provider.parseHtml("coach station", HTML))
    }

    @Test
    fun parsesEnglishDictionaryFallbackWithEnglishSource() {
        val entry = provider.parseHtml("wintertime", ENGLISH_HTML, "english")

        assertNotNull(entry)
        assertEquals("wintertime", entry!!.word)
        assertEquals("Cambridge Dictionary", entry.sourceName)
        assertEquals(
            "https://dictionary.cambridge.org/dictionary/english/wintertime",
            entry.sourceUrl,
        )
        assertEquals("the season of winter", entry.senses.single().definition)
    }

    @Test
    fun parsesCambridgeSpellingSuggestionsAndSkipsTheTypedWord() {
        val html = """
            <html><body>
              <ul><li><a href="/dictionary/english/">Learner's Dictionary</a></li></ul>
              <div class="hfl-s">
                <p>accomodation is a common misspelling of:</p>
                <ul class="hul-u">
                  <li><a href="https://dictionary.cambridge.org/search/english/direct/?q=accommodation">accommodation</a></li>
                </ul>
                <p>We have these words with similar spellings or pronunciations:</p>
                <ul class="hul-u">
                  <li><a href="/search/english/direct/?q=accomodation">accomodation</a></li>
                  <li><a href="/search/english/direct/?q=accommodations">accommodations</a></li>
                  <li><a href="/search/english/direct/?q=accommodating">accommodating</a></li>
                </ul>
              </div>
            </body></html>
        """.trimIndent()

        assertEquals(
            listOf("accommodation", "accommodations", "accommodating"),
            provider.parseSuggestions("accomodation", html),
        )
    }

    @Test
    fun parsesEnglishSpellcheckSuggestionsForWintertim() {
        val html = """
            <html><body>
              <div class="hfl-s">
                <p>wintertim is a common misspelling of:</p>
                <ul class="hul-u">
                  <li><a href="/search/english/direct/?q=wintertime">wintertime</a></li>
                </ul>
                <ul class="hul-u">
                  <li><a href="/search/english/direct/?q=wintertim">wintertim</a></li>
                  <li><a href="/search/english/direct/?q=wintertimes">wintertimes</a></li>
                  <li><a href="/search/english/direct/?q=interim">interim</a></li>
                </ul>
              </div>
            </body></html>
        """.trimIndent()

        assertEquals(
            listOf("wintertime", "wintertimes", "interim"),
            provider.parseSuggestions("wintertim", html),
        )
    }

    @Test
    fun attachesSenseBodySynonymsOnlyToFirstDefinition() {
        val html = """
            <html><body>
            <div class="entry-body__el">
              <div class="pos-header dpos-h">
                <span class="headword hdb"><span class="hw">choose</span></span>
                <div class="posgram"><span class="pos dpos">verb</span></div>
              </div>
              <div class="sense-body">
                <div class="def-block">
                  <div class="def-info"><span class="epp-xref">A2</span></div>
                  <div class="def ddef_d">to decide what you want</div>
                </div>
                <div class="def-block">
                  <div class="def-info"><span class="epp-xref">B1</span></div>
                  <div class="def ddef_d">to decide to do something</div>
                </div>
                <div class="xref synonyms">
                  <strong class="xref-title">Synonyms</strong>
                  <div class="item"><a href="/dictionary/english/pick"><span class="x-h">pick</span></a></div>
                  <div class="item"><a href="/dictionary/english/select"><span class="x-h">select</span></a></div>
                </div>
              </div>
            </div>
            </body></html>
        """.trimIndent()

        val entry = provider.parseHtml("choose", html)

        assertNotNull(entry)
        assertEquals("A2", entry!!.senses[0].cefrLevel)
        assertEquals("B1", entry.senses[1].cefrLevel)
        assertEquals(listOf("pick", "select"), entry.senses[0].synonyms)
        assertTrue(entry.senses[1].synonyms.isEmpty())
    }

    private companion object {
        val ENGLISH_HTML = """
            <html><body>
            <div class="pr entry-body__el">
              <div class="pos-header dpos-h">
                <span class="headword hdb"><span class="hw">wintertime</span></span>
                <div class="posgram"><span class="pos dpos">noun</span></div>
              </div>
              <div class="def-block">
                <div class="def ddef_d">the season of winter</div>
              </div>
            </div>
            </body></html>
        """.trimIndent()

        val HTML = """
            <html><body>
            <div class="entry-body">
              <div class="pr entry-body__el">
                <div class="pos-header dpos-h">
                  <span class="headword hdb"><span class="hw">coach</span></span>
                  <div class="posgram"><span class="pos dpos">noun</span></div>
                </div>
                <span class="uk dpron-i">
                  <span class="pron dpron">/<span class="ipa">kəʊtʃ</span>/</span>
                  <audio><source type="audio/mpeg" src="/media/learner-english/uk.mp3"/></audio>
                </span>
                <span class="us dpron-i">
                  <span class="region dreg">us</span>
                  <audio><source type="audio/mpeg" src="/media/learner-english/us.mp3"/></audio>
                </span>
                <div class="def-block">
                  <span class="def-info ddef-info"><span class="epp-xref dxref A2">A2</span></span>
                  <div class="def ddef_d">a comfortable bus used to take groups on long journeys</div>
                  <div class="def-body">
                    <div class="examp"><span class="eg">a coach trip</span></div>
                    <div class="examp"><span class="eg">a coach station</span></div>
                  </div>
                  <div class="daccord"><ul><li class="eg">a coach tour</li></ul></div>
                  <div class="xref synonyms">
                    <strong class="xref-title">Synonyms</strong>
                    <div class="item"><a href="/dictionary/english/instructor"><span class="x-h">instructor</span></a></div>
                    <div class="item"><a href="/dictionary/english/trainer"><span class="x-h">trainer</span></a></div>
                  </div>
                  <div class="xref opposite">
                    <strong class="xref-title">Opposite</strong>
                    <div class="item"><a href="/dictionary/english/pupil"><span class="x-h">pupil</span></a></div>
                  </div>
                </div>
                <div class="def-block">
                  <span class="def-info ddef-info"><span class="epp-xref dxref B1">B1</span></span>
                  <div class="def ddef_d">someone whose job is to teach people to improve at a sport</div>
                </div>
              </div>
              <div class="pr entry-body__el">
                <div class="pos-header dpos-h">
                  <span class="headword hdb"><span class="hw">coach</span></span>
                  <div class="posgram"><span class="pos dpos">verb</span></div>
                </div>
                <div class="def-block">
                  <span class="def-info ddef-info"><span class="epp-xref dxref B2">B2</span></span>
                  <div class="def ddef_d">to train someone</div>
                </div>
              </div>
            </div>
            </body></html>
        """.trimIndent()
    }
}
