import OpenAIScalaProofs.QuotedText.Spec

/-!
# `QuotedText`: lemmas about the model

The functional tag-start check `startsTag` (what `defuse` looks for at a `<`) and its
locality: whether a tag starts at a `<` depends only on the run of tag characters after it -
spaces, `/` and name characters - so text after that run cannot change it.
-/

namespace OpenAIScalaProofs.QuotedText

/-- A tag starts at the head of `s`: the check `defuse` makes at a `<`. -/
def startsTag (tags : List (List Char)) : List Char → Bool
  | '<' :: s => (findTag tags (openTag s).2).isSome
  | _ => false

/-- A character a tag's start may consist of before its name ends. -/
def isTagChar (c : Char) : Bool := isSpace c || c == '/' || isNameChar c

/-- No tag character at the head: nothing there can continue a tag. -/
def Stops (z : List Char) : Prop := ∀ c ∈ z.head?, isTagChar c = false

/-! ## Characters -/

theorem isTagChar_of_space {c : Char} (h : isSpace c = true) : isTagChar c = true := by
  simp [isTagChar, h]

theorem isTagChar_of_name {c : Char} (h : isNameChar c = true) : isTagChar c = true := by
  simp [isTagChar, h]

theorem space_of_not_tag {c : Char} (h : isTagChar c = false) : isSpace c = false := by
  cases hs : isSpace c
  · rfl
  · simp [isTagChar, hs] at h

theorem name_of_not_tag {c : Char} (h : isTagChar c = false) : isNameChar c = false := by
  cases hs : isNameChar c
  · rfl
  · simp [isTagChar, hs] at h

theorem slash_of_not_tag {c : Char} (h : isTagChar c = false) : c ≠ '/' := by
  intro hc
  subst hc
  simp [isTagChar] at h

theorem name_not_space {c : Char} (h : isNameChar c = true) : isSpace c = false := by
  simp only [isNameChar, Bool.or_eq_true, Bool.and_eq_true, decide_eq_true_eq, beq_iff_eq] at h
  simp only [isSpace, Bool.or_eq_false_iff, Bool.and_eq_false_iff, decide_eq_false_iff_not,
    beq_eq_false_iff_ne, ne_eq]
  omega

theorem name_ne_slash {c : Char} (h : isNameChar c = true) : c ≠ '/' := by
  intro hc
  subst hc
  simp [isNameChar] at h

theorem name_ne_lt {c : Char} (h : isNameChar c = true) : c ≠ '<' := by
  intro hc
  subst hc
  simp [isNameChar] at h

theorem not_tag_lt : isTagChar '<' = false := by decide
theorem not_tag_lbracket : isTagChar '[' = false := by decide
theorem tag_newline : isSpace '\n' = true := by decide
theorem not_name_newline : isNameChar '\n' = false := by decide
theorem not_name_gt : isNameChar '>' = false := by decide

/-- A character equal to a name character ignoring ASCII case is a name character. -/
theorem ciEq_name {n c : Char} (hn : isNameChar n = true) (h : ciEq n c = true) :
    isNameChar c = true := by
  simp only [ciEq, lower, beq_iff_eq] at h
  simp only [isNameChar, Bool.or_eq_true, Bool.and_eq_true, decide_eq_true_eq, beq_iff_eq]
    at hn ⊢
  split at h <;> split at h <;> omega

/-! ## Lists -/

theorem dropWhile_of_stop {p : Char → Bool} {z : List Char}
    (hz : ∀ c ∈ z.head?, p c = false) : z.dropWhile p = z := by
  cases z with
  | nil => rfl
  | cons c z =>
    have := hz c (by simp)
    simp [List.dropWhile_cons, this]

theorem dropWhile_append_stop {p : Char → Bool} {w z : List Char}
    (hz : ∀ c ∈ z.head?, p c = false) : (w ++ z).dropWhile p = w.dropWhile p ++ z := by
  rw [List.dropWhile_append]
  split
  · rename_i h
    rw [List.isEmpty_iff] at h
    rw [h, dropWhile_of_stop hz, List.nil_append]
  · rfl

theorem dropWhile_all {p : Char → Bool} {w : List Char} (h : ∀ c ∈ w, p c = true) :
    w.dropWhile p = [] := by
  induction w with
  | nil => rfl
  | cons c w ih =>
    rw [List.dropWhile_cons, h c (by simp)]
    exact ih (fun d hd => h d (by simp [hd]))

theorem dropWhile_append_all {p : Char → Bool} {w z : List Char} (h : ∀ c ∈ w, p c = true) :
    (w ++ z).dropWhile p = z.dropWhile p := by
  rw [List.dropWhile_append, dropWhile_all h]
  simp

/-! ## The steps of the check, over a text and what follows it -/

theorem openTag_append {w z : List Char} (hz : Stops z) :
    openTag (w ++ z) = ((openTag w).1, (openTag w).2 ++ z) := by
  have hzs : ∀ c ∈ z.head?, isSpace c = false := fun c hc => space_of_not_tag (hz c hc)
  unfold openTag
  rw [dropWhile_append_stop hzs]
  cases hw : w.dropWhile isSpace with
  | nil =>
    simp only [List.nil_append]
    cases z with
    | nil => rfl
    | cons c z =>
      have hc : c ≠ '/' := slash_of_not_tag (hz c (by simp))
      simp [hc]
  | cons c r =>
    by_cases hc : c = '/'
    · subst hc
      simp only [List.cons_append]
      rw [dropWhile_append_stop hzs]
    · simp [hc]

theorem stripName_append_some : ∀ {t u r : List Char} (z : List Char),
    stripName t u = some r → stripName t (u ++ z) = some (r ++ z)
  | [], u, r, z, h => by simp [stripName] at h; subst h; simp [stripName]
  | _ :: _, [], r, z, h => by simp [stripName] at h
  | n :: ns, c :: cs, r, z, h => by
    simp only [stripName] at h ⊢
    split at h
    · rename_i hnc
      simp only [List.cons_append, stripName, hnc, if_true]
      exact stripName_append_some z h
    · simp at h

theorem stripName_append_none : ∀ {t u z : List Char}, (∀ c ∈ t, isNameChar c = true) →
    (∀ c ∈ z.head?, isNameChar c = false) →
    stripName t u = none → stripName t (u ++ z) = none
  | [], u, z, _, _, h => by simp [stripName] at h
  | n :: ns, [], z, ht, hz, _ => by
    cases z with
    | nil => simp [stripName]
    | cons c z =>
      have hc := hz c (by simp)
      simp only [List.nil_append, stripName]
      split
      · rename_i hnc
        have := ciEq_name (ht n (by simp)) hnc
        rw [hc] at this
        cases this
      · rfl
  | n :: ns, c :: cs, z, ht, hz, h => by
    simp only [stripName] at h
    simp only [List.cons_append, stripName]
    split
    · rename_i hnc
      rw [if_pos hnc] at h
      exact stripName_append_none (fun d hd => ht d (by simp [hd])) hz h
    · rfl

theorem nameAt_append {t u z : List Char} (ht : ∀ c ∈ t, isNameChar c = true)
    (hz : ∀ c ∈ z.head?, isNameChar c = false) :
    nameAt t (u ++ z) = (nameAt t u).map (· ++ z) := by
  unfold nameAt
  cases h : stripName t u with
  | none =>
    rw [stripName_append_none ht hz h]
    rfl
  | some r =>
    rw [stripName_append_some z h]
    cases r with
    | nil =>
      simp only [List.nil_append, List.head?_nil, Option.map_none, Option.getD_none,
        Bool.false_eq_true, if_false, Option.map_some]
      cases z with
      | nil => rfl
      | cons c z =>
        have hc := hz c (by simp)
        simp [hc]
    | cons c r =>
      simp only [List.cons_append, List.head?_cons, Option.map_some, Option.getD_some]
      split <;> rfl

/-- The names of valid tags are made of name characters. -/
def NamesOk (tags : List (List Char)) : Prop := ∀ t ∈ tags, ∀ c ∈ t, isNameChar c = true

theorem NamesOk.of_valid {tags : List (List Char)} (h : ValidTags tags) : NamesOk tags :=
  fun t ht => (h t ht).2

theorem findTag_append : ∀ {tags : List (List Char)} {u z : List Char}, NamesOk tags →
    (∀ c ∈ z.head?, isNameChar c = false) →
    findTag tags (u ++ z) = (findTag tags u).map (fun p => (p.1, p.2 ++ z))
  | [], _, _, _, _ => rfl
  | t :: ts, u, z, hv, hz => by
    simp only [findTag]
    rw [nameAt_append (hv t (by simp)) hz]
    cases nameAt t u with
    | none =>
      simp only [Option.map_none]
      exact findTag_append (fun t' ht' => hv t' (by simp [ht'])) hz
    | some r => rfl

/-- **Locality**: text after the run of tag characters after a `<` does not change whether a
tag starts there. -/
theorem startsTag_append {tags : List (List Char)} {w z : List Char} (hv : NamesOk tags)
    (hz : Stops z) : startsTag tags ('<' :: (w ++ z)) = startsTag tags ('<' :: w) := by
  simp only [startsTag]
  rw [openTag_append hz, findTag_append hv (fun c hc => name_of_not_tag (hz c hc))]
  simp

theorem stops_dropWhile (u : List Char) : Stops (u.dropWhile isTagChar) := by
  intro c hc
  have := List.head?_dropWhile_not isTagChar u
  rw [hc] at this
  exact this

theorem startsTag_takeWhile {tags : List (List Char)} (hv : NamesOk tags) (u : List Char) :
    startsTag tags ('<' :: u) = startsTag tags ('<' :: u.takeWhile isTagChar) := by
  conv => lhs; rw [← List.takeWhile_append_dropWhile (p := isTagChar) (l := u)]
  exact startsTag_append hv (stops_dropWhile u)

end OpenAIScalaProofs.QuotedText
