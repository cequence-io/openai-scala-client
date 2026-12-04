# Lean proofs

Proofs in [Lean 4](https://lean-lang.org) (toolchain pinned in `lean-toolchain`, core only - no Mathlib) about the
parts of the library that guard against untrusted input. What is proved and why:
[docs/verification.md](../../docs/verification.md).

| Piece | Scala | Model | Results |
|---|---|---|---|
| Quoting untrusted text | `QuotedText` (openai-core) | `OpenAIScalaProofs/QuotedText/Model.lean` (the regex, step by step), `Spec.lean` (the scaladoc's tag start) | `startsTag_iff`, `defuse_no_tag_start`, `defuse_eq_self`, `quote_tags_exact` |
| Ids in URL paths | `PathSegment` (openai-core) | `OpenAIScalaProofs/PathSegment/Model.lean` (with RFC 3986's percent-decoding) | `percentDecode_segment`, `segment_confined`, `segment_not_dot` |
| Question names | `SchemaQuestions.questionName` (typesafe-client) | `OpenAIScalaProofs/QuestionName/Model.lean` | `parse_questionName`, `questionName_injective` |

- `./check.sh` builds every module and the `conformance` executable, fails on any `sorry`, and fails when a headline
  theorem (`Axioms.lean`) rests on an axiom beyond `propext`, `Classical.choice` and `Quot.sound`.
- `sbt leanConformance` (from the repository root, after `check.sh`) runs the shipped Scala and the models on the same
  random cases (`Conformance.lean` is the Lean half).
- `sbt formalPins` fails when a modelled Scala member changed (`../pins.txt`): re-read the model and its proofs, then
  `sbt "formalPins --pin"`.
