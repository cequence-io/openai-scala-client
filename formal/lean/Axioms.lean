import OpenAIScalaProofs

/-! The axioms every headline theorem rests on - `check.sh` fails on anything beyond Lean's
three standard ones (`propext`, `Classical.choice`, `Quot.sound`), `sorryAx` above all. -/

open OpenAIScalaProofs.QuotedText in
#print axioms startsTag_iff
open OpenAIScalaProofs.QuotedText in
#print axioms defuse_no_tag_start
open OpenAIScalaProofs.QuotedText in
#print axioms defuse_eq_self
open OpenAIScalaProofs.QuotedText in
#print axioms quote_tags_exact
open OpenAIScalaProofs.PathSegment in
#print axioms percentDecode_segment
open OpenAIScalaProofs.PathSegment in
#print axioms segment_confined
open OpenAIScalaProofs.PathSegment in
#print axioms segment_not_dot
open OpenAIScalaProofs.QuestionName in
#print axioms parse_questionName
open OpenAIScalaProofs.QuestionName in
#print axioms questionName_injective
