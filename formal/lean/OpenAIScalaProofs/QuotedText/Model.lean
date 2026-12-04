/-!
# `QuotedText.defuse`: the model of the code

`QuotedText` (openai-core, `service/QuotedText.scala`) quotes untrusted text - a message for a
guardrail, a passage for a re-ranker - between a pair of the prompt's tags. `defuse` is one
`Regex.replaceAllIn` over the text with the pattern

    (?i)<S*(/?)S*(t_1|...|t_n)(?![A-Za-z0-9_.:-])(?:[^<>]*(>))?

(`S` the class `QuotedText.SpaceClass`, `t_i` the tags, each `Pattern.quote`d) and the
replacement `[` + group 1 + the tag as declared + `]` when group 3 matched.

This file is that regex, step by step, as Java runs it. The model is hand-written: the Scala
member is pinned (`pins.txt` - `sbt "formalPins --check"` fails when it changed) and the
conformance run (`sbt leanConformance`) compares the shipped `defuse` with `defuse` below on
random texts. The steps:

* `find` scans left to right for the leftmost match and continues after it - every match
  starts with `<`, so a scan over the characters that tries each `<` is the same;
* `<S*(/?)S*` is greedy, and no backtracking into it can succeed (a name has no space and no
  `/`), so it is `openTag`;
* the alternation tries the tags in their order: the first whose name follows in ASCII case
  (Java's `CASE_INSENSITIVE` without `UNICODE_CASE`) and is not continued by a name character
  wins (`findTag`) - for valid tags (`ValidTags`) at most one can, up to case;
* `(?:[^<>]*(>))?`: greedy - up to the next `<` or `>`; a `>` there closes the tag (`tagEnd`),
  anything else and the group is skipped;
* the declared tag is the first tag equal to the matched name ignoring case: that is the tag
  `findTag` found (an earlier one equal ignoring case would have matched first).

Texts are `List Char` (Unicode scalar values: a Java string with an unpaired surrogate is
outside the model).
-/

namespace OpenAIScalaProofs.QuotedText

/-- What may stand between `<`, `/` and a tag's name (`QuotedText.SpaceClass`): Java's `\s`,
the Unicode space separators, NEL and the zero-width characters. -/
def isSpace (c : Char) : Bool :=
  let n := c.toNat
  n == 0x09 || n == 0x0A || n == 0x0B || n == 0x0C || n == 0x0D || n == 0x20 || n == 0x85 ||
    n == 0xA0 || n == 0x1680 || (0x2000 ≤ n && n ≤ 0x200D) || n == 0x2028 || n == 0x2029 ||
    n == 0x202F || n == 0x205F || n == 0x2060 || n == 0x3000 || n == 0xFEFF

/-- A character that can continue a tag's name: `A-Z a-z 0-9 _ - . :`. -/
def isNameChar (c : Char) : Bool :=
  let n := c.toNat
  (0x41 ≤ n && n ≤ 0x5A) || (0x61 ≤ n && n ≤ 0x7A) || (0x30 ≤ n && n ≤ 0x39) ||
    n == 0x5F || n == 0x2D || n == 0x2E || n == 0x3A

/-- ASCII lower case, as a code point (Java's `ASCII.toLower`: only `A-Z` change). -/
def lower (c : Char) : Nat :=
  let n := c.toNat
  if 0x41 ≤ n ∧ n ≤ 0x5A then n + 32 else n

/-- Equal ignoring ASCII case. -/
def ciEq (a b : Char) : Bool := lower a == lower b

/-- `s` starts with the name `t` in any ASCII case: the rest after it. -/
def stripName : List Char → List Char → Option (List Char)
  | [], s => some s
  | _ :: _, [] => none
  | n :: ns, c :: cs => if ciEq n c then stripName ns cs else none

/-- After a `<`: spaces, an optional `/`, spaces - whether there was a `/`, and the rest. -/
def openTag (s : List Char) : Bool × List Char :=
  match s.dropWhile isSpace with
  | '/' :: r => (true, r.dropWhile isSpace)
  | r => (false, r)

/-- The name `t` at the head of `s`, not continued by a name character: the rest after it. -/
def nameAt (t s : List Char) : Option (List Char) :=
  match stripName t s with
  | some r => if (r.head?.map isNameChar).getD false then none else some r
  | none => none

/-- The first of the tags whose name is at the head of `s` (the regex alternation), and the
rest after it. -/
def findTag : List (List Char) → List Char → Option (List Char × List Char)
  | [], _ => none
  | t :: ts, s =>
    match nameAt t s with
    | some r => some (t, r)
    | none => findTag ts s

/-- `[^<>]*>`: the rest after the tag's `>`, when it is a whole tag. -/
def tagEnd (r : List Char) : Option (List Char) :=
  match r.dropWhile (fun c => c != '<' && c != '>') with
  | '>' :: r' => some r'
  | _ => none

theorem dropWhile_length_le (p : Char → Bool) (s : List Char) :
    (s.dropWhile p).length ≤ s.length := by
  induction s with
  | nil => simp
  | cons c s ih =>
    simp only [List.dropWhile_cons]
    split
    · exact Nat.le_succ_of_le ih
    · exact Nat.le_refl _

theorem openTag_length_le (s : List Char) : (openTag s).2.length ≤ s.length := by
  unfold openTag
  have h := dropWhile_length_le isSpace s
  split
  · rename_i r hr
    rw [hr] at h
    simp only [List.length_cons] at h
    have := dropWhile_length_le isSpace r
    simp only
    omega
  · exact h

theorem stripName_length_le : ∀ (t s r : List Char), stripName t s = some r → r.length ≤ s.length
  | [], s, r, h => by simp [stripName] at h; subst h; exact Nat.le_refl _
  | _ :: _, [], r, h => by simp [stripName] at h
  | n :: ns, c :: cs, r, h => by
    simp only [stripName] at h
    split at h
    · have := stripName_length_le ns cs r h
      simp only [List.length_cons]
      omega
    · simp at h

theorem nameAt_length_le {t s r : List Char} (h : nameAt t s = some r) :
    r.length ≤ s.length := by
  unfold nameAt at h
  split at h
  · rename_i r' hr'
    split at h
    · simp at h
    · simp only [Option.some.injEq] at h
      subst h
      exact stripName_length_le t s r' hr'
  · simp at h

theorem findTag_length_le : ∀ (tags : List (List Char)) (s : List Char) (t r : List Char),
    findTag tags s = some (t, r) → r.length ≤ s.length
  | [], _, _, _, h => by simp [findTag] at h
  | u :: us, s, t, r, h => by
    simp only [findTag] at h
    split at h
    · rename_i r' hr'
      simp only [Option.some.injEq, Prod.mk.injEq] at h
      obtain ⟨_, rfl⟩ := h
      exact nameAt_length_le hr'
    · exact findTag_length_le us s t r h

theorem tagEnd_length_lt {r r' : List Char} (h : tagEnd r = some r') : r'.length < r.length := by
  unfold tagEnd at h
  have hle := dropWhile_length_le (fun c => c != '<' && c != '>') r
  split at h
  · rename_i r'' hr
    simp only [Option.some.injEq] at h
    subst h
    rw [hr] at hle
    simp only [List.length_cons] at hle
    omega
  · simp at h

/-- **The model of `QuotedText.defuse`.** -/
def defuse (tags : List (List Char)) : List Char → List Char
  | [] => []
  | c :: s =>
    if c = '<' then
      match h : findTag tags (openTag s).2 with
      | some (t, r) =>
        match h' : tagEnd r with
        | some r' =>
          '[' :: ((if (openTag s).1 then ['/'] else []) ++ t ++ [']']) ++ defuse tags r'
        | none =>
          '[' :: ((if (openTag s).1 then ['/'] else []) ++ t) ++ defuse tags r
      | none => '<' :: defuse tags s
    else c :: defuse tags s
termination_by s => s.length
decreasing_by
  all_goals simp_wf
  · have h1 := findTag_length_le tags _ t r h
    have h2 := tagEnd_length_lt h'
    have h3 := openTag_length_le s
    omega
  · have h1 := findTag_length_le tags _ t r h
    have h3 := openTag_length_le s
    omega

/-- `QuotedText.apply`: the text between `<tag>` and `</tag>`, on lines of their own. -/
def quote (tags : List (List Char)) (tag text : List Char) : List Char :=
  '<' :: tag ++ ['>', '\n'] ++ defuse tags text ++ ['\n', '<', '/'] ++ tag ++ ['>']

end OpenAIScalaProofs.QuotedText
