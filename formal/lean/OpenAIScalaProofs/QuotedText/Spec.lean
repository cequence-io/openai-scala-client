import OpenAIScalaProofs.QuotedText.Model

/-!
# `QuotedText`: the specification

From the scaladoc of `QuotedText` alone: "a tag start is `<`, spaces, an optional `/`, spaces,
then a tag name in any ASCII case that no name character (`A-Z a-z 0-9 _ - . :`) continues";
"tag names are non-empty and made of name characters"; and the claim to prove - "the only tags
of a quote are its own two".
-/

namespace OpenAIScalaProofs.QuotedText

/-- The tags `QuotedText` accepts: non-empty, made of name characters. -/
def ValidTags (tags : List (List Char)) : Prop :=
  ∀ t ∈ tags, t ≠ [] ∧ ∀ c ∈ t, isNameChar c = true

/-- **A tag start** at the head of a text, as the scaladoc defines it. -/
def TagStart (tags : List (List Char)) (s : List Char) : Prop :=
  ∃ sp1 sl sp2 name rest, ∃ t ∈ tags,
    s = '<' :: (sp1 ++ sl ++ sp2 ++ name ++ rest) ∧
    (∀ c ∈ sp1, isSpace c = true) ∧ (sl = [] ∨ sl = ['/']) ∧ (∀ c ∈ sp2, isSpace c = true) ∧
    name.map lower = t.map lower ∧ (∀ c ∈ rest.head?, isNameChar c = false)

/-- The positions of a text where a tag starts. -/
def TagStartAt (tags : List (List Char)) (s : List Char) (i : Nat) : Prop :=
  TagStart tags (s.drop i)

end OpenAIScalaProofs.QuotedText
