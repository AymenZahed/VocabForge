import pytest

from vocabulary_generator.dictionary import CambridgeProvider, ProviderError
from vocabulary_generator.dictionary.alternative import parse_payload
from vocabulary_generator.dictionary.cambridge import parse_html, slugify

PAYLOAD = [{
    "word": "behave", "phonetic": "/bɪˈheɪv/",
    "phonetics": [
        {"text": "/bɪˈheɪv/", "audio": "https://x/behave-uk.mp3", "license": {"name": "BY-SA 4.0"}},
        {"audio": "https://x/behave-us.mp3"},
    ],
    "meanings": [{"partOfSpeech": "verb", "definitions": [
        {"definition": "To act in a particular way.", "example": "Behave!"},
        {"definition": "To act politely."}]}],
}]

CAMBRIDGE_HTML = """
<div class="entry-body__el">
  <div class="pos-header dpos-h">
    <span class="headword"><span class="hw dhw">behave</span></span>
    <span class="posgram"><span class="pos dpos">verb</span></span>
    <span class="uk dpron-i">
      <span class="daud"><audio><source type="audio/mpeg" src="/media/uk/behave.mp3"/></audio></span>
      <span class="pron dpron">/<span class="ipa dipa">bɪˈheɪv</span>/</span>
    </span>
    <span class="us dpron-i">
      <span class="daud"><audio><source type="audio/mpeg" src="/media/us/behave.mp3"/></audio></span>
    </span>
  </div>
  <div class="pos-body">
    <div class="sense-body">
      <div class="def-block ddef_block">
        <div class="def-info"><span class="epp-xref">B1</span></div>
        <div class="ddef_h"><div class="def ddef_d">to act in a particular way :</div></div>
        <div class="def-body ddef_b">
          <div class="examp"><span class="eg deg">She behaved badly.</span></div>
          <div class="examp"><span class="eg deg">The children behaved well.</span></div>
        </div>
        <div class="daccord"><ul><li class="eg deg">They behaved politely.</li></ul></div>
        <div class="xref synonyms">
          <strong class="xref-title">Synonyms</strong>
          <div class="item"><a href="/dictionary/english/act"><span class="x-h">act</span></a></div>
        </div>
        <div class="xref opposite">
          <strong class="xref-title">Opposite</strong>
          <div class="item"><a href="/dictionary/english/misbehave"><span class="x-h">misbehave</span></a></div>
        </div>
      </div>
      <div class="def-block ddef_block">
        <div class="def-info"><span class="epp-xref">A2</span></div>
        <div class="ddef_h"><div class="def ddef_d">to act politely</div></div>
      </div>
    </div>
  </div>
</div>
"""


def test_parse():
    e = parse_payload("behave", PAYLOAD)
    assert e.phonetic == "/bɪˈheɪv/" and e.audio_uk_url.endswith("uk.mp3") and e.audio_us_url.endswith("us.mp3")
    assert len(e.senses) == 2 and e.senses[0].part_of_speech == "verb"


def test_empty():
    assert parse_payload("zzz", []) is None


def test_slugify():
    assert slugify("give up") == "give-up"
    assert slugify("can't") == "can-t"


def test_parse_cambridge():
    e = parse_html("behave", CAMBRIDGE_HTML)
    assert e is not None
    assert e.phonetic == "bɪˈheɪv"
    assert e.audio_uk_url == "https://dictionary.cambridge.org/media/uk/behave.mp3"
    assert e.audio_us_url == "https://dictionary.cambridge.org/media/us/behave.mp3"
    assert len(e.senses) == 2
    assert e.senses[0].part_of_speech == "verb"
    assert e.senses[0].definition == "to act in a particular way"
    assert e.senses[0].example == "She behaved badly."
    assert e.senses[0].examples == [
        "She behaved badly.",
        "The children behaved well.",
        "They behaved politely.",
    ]
    assert e.senses[0].cefr_level == "B1"
    assert e.senses[0].synonyms == ["act"]
    assert e.senses[0].antonyms == ["misbehave"]
    assert e.senses[1].definition == "to act politely"
    assert e.senses[1].cefr_level == "A2"
    assert e.source_name == "Cambridge Learner's Dictionary"


def test_parse_cambridge_uses_only_primary_dictionary():
    html = """
    <div class="dictionary" data-id="cald4">
      <div class="entry-body__el">
        <span class="headword"><span class="hw">coach</span></span>
        <span class="posgram"><span class="pos dpos">noun</span></span>
        <div class="def-block"><div class="def ddef_d">a bus used for long journeys</div></div>
      </div>
    </div>
    <div class="dictionary" data-id="cacd">
      <div class="entry-body__el">
        <span class="headword"><span class="hw">coach</span></span>
        <span class="posgram"><span class="pos dpos">noun</span></span>
        <div class="def-block"><div class="def ddef_d">an American bus used for long journeys</div></div>
      </div>
    </div>
    """
    e = parse_html("coach", html, "english")
    assert e is not None
    assert [s.definition for s in e.senses] == ["a bus used for long journeys"]


def test_parse_cambridge_no_match():
    assert parse_html("zzz", "<html><body>no entry</body></html>") is None


def test_cambridge_network_error():
    class BrokenClient:
        def get(self, *args, **kwargs):
            import httpx
            raise httpx.ConnectError("boom")

    provider = CambridgeProvider(BrokenClient(), cache=type("C", (), {"get": lambda s, k: None})())
    with pytest.raises(ProviderError):
        provider.lookup("behave")
