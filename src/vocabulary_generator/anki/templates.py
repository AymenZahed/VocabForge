"""Anki note model: field list, card templates and CSS."""

MODEL_NAME = "Vocabulary Generator (v1)"

FIELDS = [
    "Word", "Phonetic", "PartOfSpeech", "Definition", "Example", "AudioUK", "AudioUS",
    "AudioTTS", "Image", "ImageCredit", "Synonyms", "Antonyms", "Explanation", "Quiz",
    "ClozeSentence", "ClozeAnswer",
]

CARD1_FRONT = """<div class="word">{{Word}}</div>
{{#Image}}<div class="img">{{Image}}</div>{{/Image}}"""

CARD1_BACK = """{{FrontSide}}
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
{{#ImageCredit}}<div class="credit">{{ImageCredit}}</div>{{/ImageCredit}}"""

# Card 2 is generated only when ClozeSentence is non-empty -> this is the on/off switch.
CARD2_FRONT = """{{#ClozeSentence}}<div class="cloze">{{ClozeSentence}}</div>{{/ClozeSentence}}"""
CARD2_BACK = """{{FrontSide}}
<hr id="answer">
<div class="word">{{ClozeAnswer}}</div>
<div class="definition">{{Definition}}</div>
{{#AudioUK}}{{AudioUK}}{{/AudioUK}}{{#AudioUS}}{{AudioUS}}{{/AudioUS}}{{#AudioTTS}}{{AudioTTS}}{{/AudioTTS}}"""

CSS = """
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
"""
