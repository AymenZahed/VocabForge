# Learning Science Foundation

This document records the learning principles behind VocabForge, the research we use as a starting point, how each principle is intended to be implemented, what outcome we expect, known limitations, and how effectiveness will be measured.

It is **not** a systematic review, and it does not claim that any single study proves a technique is universally optimal. The references in section 9 are the initial foundation supplied with the project brief. Before adding a new learning feature, look for peer-reviewed evidence (preferring systematic reviews, meta-analyses and controlled experiments), check the population, task and retention interval, distinguish immediate performance from delayed retention, and record contradictory findings here.

Guiding rule: **engagement is not learning**. Time in app, streaks and number of reviews are usage metrics. Learning claims must be based on retrieval performance, especially delayed retrieval, and on the skill dimension actually practised.

---

## 1. Spaced repetition (distributed practice)

**Principle.** Spreading study of the same item over increasing intervals produces better long-term retention than massing the same repetitions together (the spacing effect).

**Research.** Distributed practice is well established in verbal recall research; Cepeda et al. (2006) synthesised a large body of experiments and found spacing effects that depend on the retention interval. The brief also lists the 2022 word-card synthesis and the 2021 multidomain study as starting points.

**Intended implementation.**
- A replaceable `Scheduler` interface in the domain layer.
- Primary implementation: FSRS behind the interface, using a maintained implementation validated against reference cases.
- Fallback: documented SM-2 baseline if FSRS integration cannot be verified.
- Ratings Again / Hard / Good / Easy; explicit NEW, LEARNING, REVIEW, RELEARNING states.
- Configurable daily new/review limits and desired retention.
- UTC storage, timezone-aware day boundaries, correct overdue handling.
- No fixed intervals presented as scientifically optimal for all learners.

**Expected outcome.** Better delayed retention per review than fixed, clustered repetition, with the learner able to trade review load against desired retention.

**Limitations.**
- Optimal spacing depends on the material, learner and retention interval; there is no single universal schedule.
- FSRS parameters fitted on one population or deck may not transfer perfectly.
- Desired retention is a user preference, not a claim about the ideal value.
- Scheduling quality cannot be judged from short-term accuracy alone.

**How we measure.**
- Recall accuracy at scheduled reviews, split by interval length.
- Lapse/relearning rate over time.
- Calibration between predicted retrievability (FSRS) and observed correctness.
- Delayed retention checks (e.g. 7/30 days) rather than same-session repeats.

---

## 2. Active retrieval practice

**Principle.** Attempting to recall information before seeing the answer strengthens memory more than passive re-exposure.

**Research.** The brief cites the contextual richness paper (2018), which distinguishes context-supported comprehension from retrieval-supported retention, and the receptive/productive retrieval study (Yanagisawa, 2016). Meta-analytic work on intentional vocabulary learning and technology-assisted vocabulary learning is also listed. The consistent direction is that retrieval attempts, not mere exposure, drive durable learning.

**Intended implementation.**
- Every exercise requires an attempt before the answer is revealed.
- Directions include word → meaning, meaning → word, audio → word, sentence → missing word.
- Feedback follows the attempt: correctness, correct answer, short explanation, example, and another retrieval opportunity.
- No automatic "show answer" before the learner acts.

**Expected outcome.** Stronger recall and better retention than rereading definitions or flipping cards immediately.

**Limitations.**
- Retrieval practice can feel harder and less fluent than rereading; perceived ease is not evidence of learning.
- Effects depend on successful retrieval; repeated failure without feedback may not help.
- Most studies use specific populations and tasks; transfer to everyday use is not automatic.

**How we measure.**
- Accuracy on first attempt vs after feedback.
- Improvement on later scheduled reviews of the same item.
- Comparison of retention after retrieval-based vs exposure-only interactions (within-app experiments, optional).

---

## 3. Corrective feedback

**Principle.** Feedback after an attempt reduces repeated errors and supports correction, especially when it explains the answer.

**Research.** Corrective feedback is a standard component of retrieval-based instruction; the brief requires it for every exercise. Specific wording and timing should be treated as design choices, not settled universal optima.

**Intended implementation.**
- Immediate correctness indication.
- Show the correct answer when wrong.
- Brief meaning explanation and a relevant example.
- For typed answers, distinguish spelling errors from meaning errors.
- Normalise harmless punctuation/capitalisation differences; do not mark them as vocabulary errors.
- Allow a second retrieval attempt.

**Expected outcome.** Fewer repeated errors and better correction of misconceptions than right/wrong feedback alone.

**Limitations.**
- Feedback cannot guarantee learning; it can also produce overconfidence if too easy.
- Automatic explanation/AI feedback may be wrong and must be labelled as assistance, not authority.
- Spelling tolerance thresholds need testing to avoid accepting genuinely wrong answers.

**How we measure.**
- Error recurrence rate for the same item.
- Correction rate on retry.
- Spelling-only vs meaning errors, tracked separately.

---

## 4. Receptive and productive vocabulary

**Principle.** Understanding a word when encountered (receptive) and producing it (productive) are related but separable abilities. Practice should target both, and they should be tracked separately.

**Research.** Yanagisawa (2016) compared receptive and productive retrieval practice; the brief treats this distinction as central. The word-card synthesis and meta-analyses also caution that recognition tasks do not demonstrate productive mastery.

**Intended implementation.**
- Receptive: word → meaning, audio → recognition, sentence → comprehension.
- Productive: definition → word, native-language meaning → word, cloze production, original sentence writing, pronunciation.
- Separate `SkillProgress` rows for RECOGNITION, RECALL, PRODUCTION, LISTENING, PRONUNCIATION.
- Adaptive practice favours whichever skill is weaker for the item.

**Expected outcome.** Balanced vocabulary knowledge rather than recognition-only knowledge, with honest reporting of each dimension.

**Limitations.**
- Productive tasks are harder and slower; low accuracy is not necessarily a failure of the app.
- Writing and pronunciation need reliable evaluation; until then, feedback must not overclaim accuracy.
- A single task type does not measure a whole skill dimension.

**How we measure.**
- Per-skill accuracy and attempt counts.
- Gap between receptive and productive performance for the same meaning.
- Delayed production success, not just recognition success.

---

## 5. Contextual learning

**Principle.** Meaningful context supports comprehension and use; varied, natural contexts help learners see how a word behaves. Context alone, however, does not replace retrieval practice.

**Research.** The 2018 contextual richness study reported that richer context aided comprehension while retrieval practice aided retention. The brief cites it and the technology-assisted vocabulary meta-analysis.

**Intended implementation.**
- Store multiple example types (short, everyday, academic where appropriate).
- Store collocations and common grammatical patterns.
- Use context-based exercises (cloze, contextual meaning choice).
- Validate AI-generated examples for containing the target word and for naturalness; allow manual editing.
- Clearly mark AI-generated vs dictionary-sourced content.

**Expected outcome.** Better understanding of usage and register, plus retrieval practice in context.

**Limitations.**
- AI examples can be unnatural or subtly wrong; they require validation and editing.
- Context can make an answer guessable without knowing the word; distractors and blank design matter.
- More context is not always better; long passages can add extraneous load.

**How we measure.**
- Contextual exercise accuracy vs isolated definition accuracy.
- Learner edits/rejections of generated examples (quality signal).
- Delayed use of the word in original sentences (manual or rubric-based review).

---

## 6. Multidimensional word knowledge

**Principle.** Knowing a word involves form, meaning and use; these dimensions can develop unevenly. The app should model them separately instead of reducing knowledge to "known/unknown".

**Research.** The brief specifies a form/meaning/use model. This aligns with widely used vocabulary frameworks; the references in section 9 provide the empirical starting points for retrieval and spacing, not a complete validation of every sub-dimension.

**Intended implementation.**
- Form: spelling, phonetics, spoken form, pronunciation, word structure.
- Meaning: definitions, concepts, associations, synonyms, antonyms.
- Use: part of speech, patterns, collocations, context, register, restrictions.
- Exercises map to specific dimensions; skill progress updates only the practised dimension.
- A meaning is the learning identity; card types are activities under it.

**Expected outcome.** More accurate learner profiles and better-targeted practice than a single mastery flag.

**Limitations.**
- Not every dimension has a reliable automatic assessment (especially pronunciation and free production).
- Tracked dimensions are a simplification; absence of practice data is not evidence of weakness or strength.
- Avoid claiming "mastered". Use evidence-based states and continue scheduling reviews.

**How we measure.**
- Per-dimension accuracy and attempt counts.
- Difficulty/weakness rankings derived from recent attempts and latency.
- Retention by dimension over time.

---

## 7. Multiple encounters without false mastery

**Principle.** Vocabulary knowledge develops through encounters in different tasks and contexts. Repeated exposure is not the same as successful retrieval, and one correct multiple-choice answer does not prove mastery.

**Research.** The word-card synthesis (2022) and the technology-assisted learning reviews in the brief emphasise varied practice and caution against equating recognition with knowledge. The broader literature distinguishes performance during practice from delayed retention.

**Intended implementation.**
- Multiple exercise types per meaning: flashcards, multiple choice, cloze, matching, listening, contextual use.
- Do not mark a word mastered permanently; maintain review states and reschedule.
- Adaptive engine selects different activity types based on history.
- Mastery-style labels, if shown at all, require repeated delayed success across relevant skills and are described as estimates.

**Expected outcome.** More robust, flexible knowledge and fewer illusions of competence.

**Limitations.**
- Variety can fragment practice if not balanced with sufficient retrieval of the same item.
- Adaptive selection can over-focus on weaknesses and neglect maintenance of strengths.
- Estimating mastery from app data is inherently uncertain.

**How we measure.**
- Repeated delayed performance across different exercise types.
- Consistency of accuracy over time, not within-session streaks.
- Calibration: learner confidence vs actual correctness (if confidence is collected).

---

## 8. Adaptive practice (transparent rules first)

**Principle.** Learners have uneven skill profiles; practice should target weak dimensions while maintaining strong ones. Simple, auditable rules are preferable to unexplained machine learning at this stage.

**Intended implementation.**
- Inputs: recent attempts, accuracy by skill, exercise type, time since review, repeated mistakes, difficulty, scheduler state.
- Rules (examples): if RECOGNITION accuracy is high but PRODUCTION accuracy is low, recommend meaning → word and cloze production; if written recognition is strong but LISTENING is weak, recommend audio → word.
- Recommendations are visible and explainable; the learner can override.
- No claim that the engine has diagnosed a learning disability or guaranteed improvement.

**Expected outcome.** More efficient practice allocation and better balance across skills.

**Limitations.**
- Rule weights are design choices, not scientifically derived constants.
- Small samples per word make accuracy estimates noisy.
- Over-adaptation can reduce variety or avoid difficult but valuable items.

**How we measure.**
- Skill gap before vs after a period of adaptive practice.
- Override rate and learner feedback.
- Whether recommendations actually change the targeted skill, not just engagement.

---

## 9. References (initial foundation)

These are starting points supplied with the brief, not an exhaustive review.

1. Karatas et al. (2021). Improving second language vocabulary learning and retention by leveraging memory enhancement techniques: A multidomain pedagogical approach. https://doi.org/10.1177/13621688211053525
2. How Effective Are Intentional Vocabulary-Learning Activities? A Meta-Analysis (2020). https://doi.org/10.1111/modl.12671
3. Contextual Richness and Word Learning: Context Enhances Comprehension but Retrieval Enhances Retention (2018). https://doi.org/10.1111/lang.12285
4. Yanagisawa (2016). The Effects of Receptive and Productive Word Retrieval Practice on Second Language Vocabulary Learning. https://doi.org/10.20806/KATEJOURNAL.30.0_139
5. Yu & Trainin (2022). A meta-analysis examining technology-assisted L2 vocabulary learning. https://doi.org/10.1017/S0958344021000239
6. Learning English Vocabulary from Word Cards: A Research Synthesis (2022). https://doi.org/10.3389/fpsyg.2022.984211
7. Cepeda et al. (2006). Distributed Practice in Verbal Recall Tasks: A Review and Quantitative Synthesis. https://doi.org/10.1037/0033-2909.132.3.354
8. A Systematic Literature Review of Technology-Assisted Vocabulary Learning (2024). https://doi.org/10.1111/jcal.13096

When citing these in UI copy or marketing, use cautious language: "based on research on spacing and retrieval practice", not "scientifically proven to make you fluent".

---

## 10. Evidence-to-feature checklist

Before adding or changing a learning feature:

- [ ] State the learning principle it targets.
- [ ] Cite peer-reviewed evidence; prefer reviews/meta-analyses/controlled experiments.
- [ ] Record population, task, and retention interval studied.
- [ ] Distinguish immediate performance from delayed retention.
- [ ] Note limitations and contradictory findings.
- [ ] Define the implementation and the skill dimension it updates.
- [ ] Define how effectiveness will be measured in-app.
- [ ] Confirm the feature works offline or degrades gracefully.
- [ ] Label AI-generated content and allow manual correction.
- [ ] Avoid mastery claims from a single correct response.
