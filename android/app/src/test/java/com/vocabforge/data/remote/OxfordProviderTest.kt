package com.vocabforge.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OxfordProviderTest {
    private val provider = OxfordProvider()

    @Test
    fun parsesSensesExamplesAudioCefrAndXrefs() {
        val entry = provider.parseHtml("rubbing", HTML)

        assertNotNull(entry)
        assertEquals("rubbing", entry!!.word)
        assertEquals("ˈrʌbɪŋ", entry.phonetic)
        assertEquals("Oxford Advanced Learner's Dictionary", entry.sourceName)
        assertEquals(
            "https://www.oxfordlearnersdictionaries.co.uk/definition/english/rubbing",
            entry.sourceUrl,
        )
        assertEquals(
            "https://www.oxfordlearnersdictionaries.co.uk/media/english/uk_pron/r/rub/rubbi/rubbing__gb_1.mp3",
            entry.audioUkUrl,
        )
        assertEquals(
            "https://www.oxfordlearnersdictionaries.co.uk/media/english/us_pron/r/rub/rubbi/rubbing__us_1.mp3",
            entry.audioUsUrl,
        )
        assertEquals("© Oxford University Press", entry.audioLicense)
        assertEquals(2, entry.senses.size)

        val first = entry.senses[0]
        assertEquals("noun", first.partOfSpeech)
        assertEquals("a copy of writing or a design made by rubbing", first.definition)
        assertEquals("She took a rubbing of the plaque.", first.example)
        assertEquals(
            listOf("She took a rubbing of the plaque.", "He made a brass rubbing."),
            first.examples,
        )
        assertEquals("A2", first.cefrLevel)
        assertEquals(listOf("impression"), first.synonyms)
        assertEquals(listOf("original"), first.antonyms)

        val second = entry.senses[1]
        assertEquals("the act of rubbing something", second.definition)
        assertEquals("B1", second.cefrLevel)
        assertTrue(second.examples.isEmpty())
    }

    @Test
    fun removesHomographNumberAndUsesCanonicalSourceUrl() {
        val html = """
            <html><head>
              <link rel="canonical" href="https://www.oxfordlearnersdictionaries.co.uk/definition/english/close1_1">
            </head><body>
            <div class="entry" id="close1_1">
              <div class="top-container"><div class="top-g"><div class="webtop">
                <h1 class="headword">close<span class="hm">1</span></h1>
                <span class="pos">verb</span>
                <span class="phonetics">
                  <div class="phons_br"><span class="phon">/kləʊz/</span></div>
                  <div class="phons_n_am"><span class="phon">/kloʊz/</span></div>
                </span>
              </div></div></div>
              <ol class="sense_single">
                <li class="sense" cefr="a1">
                  <span class="sensetop"><span class="def">to shut something</span></span>
                </li>
              </ol>
            </div>
            </body></html>
        """.trimIndent()

        val entry = provider.parseHtml("close", html)

        assertNotNull(entry)
        assertEquals("close", entry!!.word)
        assertEquals("kləʊz", entry.phonetic)
        assertEquals("verb", entry.senses.single().partOfSpeech)
        assertEquals(
            "https://www.oxfordlearnersdictionaries.co.uk/definition/english/close1_1",
            entry.sourceUrl,
        )
        assertNull(provider.parseHtml("open", html))
    }

    @Test
    fun parsesPhrasalVerbBlocksAndSkipsIdioms() {
        val html = """
            <html><head>
              <link rel="canonical" href="https://www.oxfordlearnersdictionaries.co.uk/definition/english/look-up">
            </head><body>
            <div class="entry" id="look-up">
              <div class="top-container"><div class="top-g"><div class="webtop">
                <h1 class="headword">look up</h1>
                <span class="pos">phrasal verb</span>
              </div></div></div>
              <span class="pv-g" id="look_pvg_27">
                <div class="webtop"><span class="pv">look up</span></div>
                <ol class="sense_single">
                  <li class="sense" id="look_sng_100">
                    <span class="def">to become better</span>
                    <ul class="examples"><li><span class="x">Things are looking up.</span></li></ul>
                  </li>
                </ol>
              </span>
              <span class="pv-g" id="look_pvg_28">
                <div class="webtop"><span class="pv">look up (from something)</span></div>
                <ol class="sense_single">
                  <li class="sense" id="look_sng_101">
                    <span class="def">to raise your eyes</span>
                  </li>
                </ol>
              </span>
              <div class="idioms" id="look_idmgs_1">
                <span class="idm-g">
                  <ol class="sense_single">
                    <li class="sense" id="look_sng_200">
                      <span class="def">look on the bright side</span>
                    </li>
                  </ol>
                </span>
              </div>
            </div>
            </body></html>
        """.trimIndent()

        val entry = provider.parseHtml("look up", html)

        assertNotNull(entry)
        assertEquals("look up", entry!!.word)
        assertEquals(listOf("to become better", "to raise your eyes"), entry.senses.map { it.definition })
        assertEquals("phrasal verb", entry.senses.first().partOfSpeech)
        assertEquals("Things are looking up.", entry.senses.first().example)
    }

    @Test
    fun parsesSpellingSuggestionsWithoutDuplicatesAndSkipsTypedWord() {
        val html = """
            <html><body>
              <div class="didyoumean">Did you mean:</div>
              <ul class="result-list">
                <li><a class="dym-link" href="https://www.oxfordlearnersdictionaries.co.uk/search/english/?q=rubbing">rubbing</a></li>
                <li><a class="dym-link" href="https://www.oxfordlearnersdictionaries.co.uk/search/english/?q=drubbing">drubbing</a></li>
                <li><a class="dym-link" href="https://www.oxfordlearnersdictionaries.co.uk/search/english/?q=rubbng">rubbng</a></li>
                <li><a class="dym-link" href="https://www.oxfordlearnersdictionaries.co.uk/search/english/?q=grubbing">grubbing</a></li>
              </ul>
              <ul class="result-list">
                <li><a class="dym-link" href="https://www.oxfordlearnersdictionaries.co.uk/search/english/?q=drubbing">drubbing</a></li>
                <li><a class="dym-link" href="https://www.oxfordlearnersdictionaries.co.uk/search/american_english/?q=dubbing">dubbing</a></li>
              </ul>
            </body></html>
        """.trimIndent()

        assertEquals(
            listOf("rubbing", "drubbing", "grubbing"),
            provider.parseSuggestions("rubbng", html),
        )
    }

    private companion object {
        val HTML = """
            <html><head>
              <link rel="canonical" href="https://www.oxfordlearnersdictionaries.co.uk/definition/english/rubbing">
            </head><body>
            <div class="entry" id="rubbing">
              <div class="top-container">
                <div class="top-g" id="rubbing_topg_1">
                  <div class="webtop">
                    <h1 class="headword">rubbing</h1>
                    <span class="pos">noun</span>
                    <span class="phonetics">
                      <div class="phons_br" geo="br">
                        <div class="sound audio_play_button pron-uk icon-audio"
                             data-src-mp3="https://www.oxfordlearnersdictionaries.co.uk/media/english/uk_pron/r/rub/rubbi/rubbing__gb_1.mp3"></div>
                        <span class="phon">/ˈrʌbɪŋ/</span>
                      </div>
                      <div class="phons_n_am" geo="n_am">
                        <div class="sound audio_play_button pron-us icon-audio"
                             data-src-mp3="https://www.oxfordlearnersdictionaries.co.uk/media/english/us_pron/r/rub/rubbi/rubbing__us_1.mp3"></div>
                        <span class="phon">/ˈrʌbɪŋ/</span>
                      </div>
                    </span>
                  </div>
                </div>
              </div>
              <ol class="senses_multiple">
                <span class="shcut-g" id="rubbing_sngs_1">
                  <h2 class="shcut">copy</h2>
                  <li class="sense" id="rubbing_sng_1" cefr="a2">
                    <span class="sensetop">
                      <span class="def">a copy of writing or a design made by rubbing</span>
                    </span>
                    <ul class="examples">
                      <li><span class="x">She took a rubbing of the plaque.</span></li>
                      <li><span class="x">He made a brass rubbing.</span></li>
                    </ul>
                    <div class="collapse">
                      <span class="unbox">
                        <span class="box_title">Extra Examples</span>
                        <ul class="examples"><li><span class="unx">Extra example should be ignored.</span></li></ul>
                      </span>
                    </div>
                    <span class="xrefs" xt="syn">
                      <span class="prefix">synonym</span>
                      <a class="Ref" href="/definition/english/impression"><span class="xh">impression</span></a>
                    </span>
                    <span class="xrefs" xt="opp">
                      <span class="prefix">opposite</span>
                      <a class="Ref" href="/definition/english/original"><span class="xh">original</span></a>
                    </span>
                  </li>
                </span>
                <span class="shcut-g" id="rubbing_sngs_2">
                  <h2 class="shcut">action</h2>
                  <li class="sense" id="rubbing_sng_2" cefr="b1">
                    <span class="sensetop">
                      <span class="def">the act of rubbing something</span>
                    </span>
                  </li>
                </span>
              </ol>
            </div>
            </body></html>
        """.trimIndent()
    }
}
