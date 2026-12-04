import OpenAIScalaProofs.QuotedText.Lemmas

/-!
# `QuotedText`: the results

1. `startsTag_iff`: the check `defuse` makes at a `<` is exactly the scaladoc's tag start.
2. `defuse_no_tag_start`: no tag starts anywhere in a defused text - whatever the text, a
   defused tag never joins the text around it into a new one (the defect `defuse` had until
   2.1.0: `</X a<X>>` became `</X a[X]>`).
3. `defuse_eq_self`: a text without a tag start is left as it is.
4. `quote_tags_exact`: the only tags of a quote are its own two - its opening tag at 0 and its
   closing tag at the end: quoted text can neither close its quote nor open another one.
-/

namespace OpenAIScalaProofs.QuotedText

/-! ## `startsTag` at a glance -/

theorem startsTag_nil (tags : List (List Char)) : startsTag tags [] = false := rfl

theorem startsTag_lt (tags : List (List Char)) (s : List Char) :
    startsTag tags ('<' :: s) = (findTag tags (openTag s).2).isSome := rfl

theorem startsTag_cons_ne (tags : List (List Char)) {c : Char} (hc : c ≠ '<') (x : List Char) :
    startsTag tags (c :: x) = false := by
  unfold startsTag
  split
  · rename_i s h
    simp only [List.cons.injEq] at h
    exact absurd h.1 hc
  · rfl

/-- No tag starts anywhere in `x`. -/
def NoStart (tags : List (List Char)) (x : List Char) : Prop :=
  ∀ i, startsTag tags (x.drop i) = false

theorem noStart_nil (tags : List (List Char)) : NoStart tags [] := by
  intro i
  simp [startsTag_nil]

theorem noStart_cons {tags : List (List Char)} {c : Char} {x : List Char} :
    NoStart tags (c :: x) ↔ startsTag tags (c :: x) = false ∧ NoStart tags x := by
  constructor
  · intro h
    exact ⟨h 0, fun i => h (i + 1)⟩
  · rintro ⟨h0, h⟩ i
    cases i with
    | zero => exact h0
    | succ i => exact h i

theorem noStart_append_noLt {tags : List (List Char)} :
    ∀ {a b : List Char}, (∀ c ∈ a, c ≠ '<') → NoStart tags b → NoStart tags (a ++ b)
  | [], _, _, h => h
  | c :: a, b, ha, h =>
    noStart_cons.2
      ⟨startsTag_cons_ne tags (ha c (by simp)) _,
        noStart_append_noLt (fun d hd => ha d (by simp [hd])) h⟩

theorem findTag_mem : ∀ {tags : List (List Char)} {s t r : List Char},
    findTag tags s = some (t, r) → t ∈ tags
  | [], _, _, _, h => by simp [findTag] at h
  | u :: us, s, t, r, h => by
    simp only [findTag] at h
    split at h
    · simp only [Option.some.injEq, Prod.mk.injEq] at h
      rw [← h.1]
      simp
    · exact List.mem_cons_of_mem u (findTag_mem h)

/-! ## `defuse` keeps the run of tag characters at the head of a text -/

theorem takeWhile_defuse (tags : List (List Char)) :
    ∀ s : List Char, (defuse tags s).takeWhile isTagChar = s.takeWhile isTagChar
  | [] => by rw [defuse]
  | c :: s => by
    rw [defuse]
    by_cases hc : c = '<'
    · subst hc
      rw [if_pos rfl]
      split
      · split <;> simp [List.takeWhile_cons, not_tag_lbracket, not_tag_lt]
      · simp [List.takeWhile_cons, not_tag_lt]
    · rw [if_neg hc]
      simp only [List.takeWhile_cons]
      split
      · rw [takeWhile_defuse tags s]
      · rfl

/-! ## 2. No tag start survives -/

theorem replacement_noLt {tags : List (List Char)} (hv : NamesOk tags) {t : List Char}
    (ht : t ∈ tags) (slash : Bool) (close : List Char) (hclose : ∀ c ∈ close, c ≠ '<') :
    ∀ c ∈ '[' :: ((if slash then ['/'] else []) ++ t ++ close), c ≠ '<' := by
  intro c hc
  simp only [List.mem_cons, List.mem_append] at hc
  rcases hc with rfl | (hs | htc) | hcl
  · decide
  · split at hs
    · simp only [List.mem_singleton] at hs
      subst hs
      decide
    · simp at hs
  · exact name_ne_lt (hv t ht c htc)
  · exact hclose c hcl

theorem defuse_noStart_aux {tags : List (List Char)} (hv : NamesOk tags) :
    ∀ (n : Nat) (s : List Char), s.length ≤ n → NoStart tags (defuse tags s)
  | 0, s, h => by
    have : s = [] := List.eq_nil_of_length_eq_zero (by omega)
    subst this
    rw [defuse]
    exact noStart_nil tags
  | n + 1, [], _ => by
    rw [defuse]
    exact noStart_nil tags
  | n + 1, c :: s, h => by
    simp only [List.length_cons] at h
    rw [defuse]
    by_cases hc : c = '<'
    · subst hc
      rw [if_pos rfl]
      split
      · rename_i t r hfind
        have ht := findTag_mem hfind
        have hr := findTag_length_le tags _ t r hfind
        have ho := openTag_length_le s
        split
        · rename_i r' hend
          have hr' := tagEnd_length_lt hend
          have := noStart_append_noLt (replacement_noLt hv ht (openTag s).1 [']']
            (by intro c hc; simp only [List.mem_singleton] at hc; subst hc; decide))
            (defuse_noStart_aux hv n r' (by omega))
          simpa [List.append_assoc] using this
        · have := noStart_append_noLt (replacement_noLt hv ht (openTag s).1 [] (by simp))
            (defuse_noStart_aux hv n r (by omega))
          simpa [List.append_assoc] using this
      · rename_i hfind
        refine noStart_cons.2 ⟨?_, defuse_noStart_aux hv n s (by omega)⟩
        rw [startsTag_takeWhile hv, takeWhile_defuse, ← startsTag_takeWhile hv, startsTag_lt,
          hfind]
        rfl
    · rw [if_neg hc]
      exact noStart_cons.2 ⟨startsTag_cons_ne tags hc _, defuse_noStart_aux hv n s (by omega)⟩

theorem defuse_noStart {tags : List (List Char)} (hv : NamesOk tags) (s : List Char) :
    NoStart tags (defuse tags s) :=
  defuse_noStart_aux hv s.length s (Nat.le_refl _)

/-! ## 3. A text without a tag start is left as it is -/

theorem defuse_eq_self_of_noStart (tags : List (List Char)) :
    ∀ s : List Char, NoStart tags s → defuse tags s = s
  | [], _ => by rw [defuse]
  | c :: s, h => by
    have ⟨h0, hs⟩ := noStart_cons.1 h
    rw [defuse]
    by_cases hc : c = '<'
    · subst hc
      rw [if_pos rfl]
      rw [startsTag_lt] at h0
      split
      · rename_i t r hfind
        rw [hfind] at h0
        simp at h0
      · rw [defuse_eq_self_of_noStart tags s hs]
    · rw [if_neg hc, defuse_eq_self_of_noStart tags s hs]

/-! ## 1. The check is the scaladoc's tag start -/

theorem findTag_isSome_iff : ∀ {tags : List (List Char)} {x : List Char},
    (findTag tags x).isSome = true ↔ ∃ t ∈ tags, (nameAt t x).isSome = true
  | [], _ => by simp [findTag]
  | t :: ts, x => by
    simp only [findTag]
    cases h : nameAt t x with
    | some r => simp [h]
    | none =>
      simp only [List.mem_cons, exists_eq_or_imp, h, Option.isSome_none, Bool.false_eq_true,
        false_or]
      exact findTag_isSome_iff

theorem stripName_some_iff : ∀ {t x r : List Char},
    stripName t x = some r ↔ ∃ name, x = name ++ r ∧ name.map lower = t.map lower
  | [], x, r => by
    simp only [stripName, Option.some.injEq, List.map_nil, List.map_eq_nil_iff]
    constructor
    · rintro rfl
      exact ⟨[], rfl, rfl⟩
    · rintro ⟨name, rfl, rfl⟩
      rfl
  | n :: ns, [], r => by
    simp only [stripName, reduceCtorEq, false_iff, not_exists, not_and]
    intro name h hm
    have : name = [] := by
      cases name with
      | nil => rfl
      | cons _ _ => simp at h
    subst this
    simp at hm
  | n :: ns, c :: cs, r => by
    simp only [stripName]
    split
    · rename_i hnc
      rw [stripName_some_iff]
      constructor
      · rintro ⟨name, rfl, hm⟩
        refine ⟨c :: name, rfl, ?_⟩
        simp only [ciEq, beq_iff_eq] at hnc
        simp [hm, hnc]
      · rintro ⟨name, h, hm⟩
        cases name with
        | nil =>
          simp at hm
        | cons d name =>
          simp only [List.cons_append, List.cons.injEq] at h
          obtain ⟨rfl, rfl⟩ := h
          simp only [List.map_cons, List.cons.injEq] at hm
          exact ⟨name, rfl, hm.2⟩
    · rename_i hnc
      simp only [reduceCtorEq, false_iff, not_exists, not_and]
      intro name h hm
      cases name with
      | nil => simp at hm
      | cons d name =>
        simp only [List.cons_append, List.cons.injEq] at h
        obtain ⟨rfl, _⟩ := h
        simp only [List.map_cons, List.cons.injEq] at hm
        simp [ciEq, hm.1] at hnc

theorem nameAt_some_iff {t x r : List Char} :
    nameAt t x = some r ↔ stripName t x = some r ∧ ∀ c ∈ r.head?, isNameChar c = false := by
  unfold nameAt
  cases h : stripName t x with
  | none => simp
  | some r' =>
    simp only [Option.some.injEq]
    split
    · rename_i hn
      simp only [reduceCtorEq, false_iff, not_and]
      rintro rfl
      cases r' with
      | nil => simp at hn
      | cons c r' =>
        simp only [List.head?_cons, Option.map_some, Option.getD_some] at hn
        intro h'
        have := h' c (by simp)
        rw [hn] at this
        cases this
    · rename_i hn
      constructor
      · intro hsome
        have hrr : r' = r := Option.some.inj hsome
        subst hrr
        refine ⟨rfl, ?_⟩
        intro c hc
        cases r' with
        | nil => simp at hc
        | cons d r' =>
          simp only [List.head?_cons, Option.mem_def, Option.some.injEq] at hc
          subst hc
          simp only [List.head?_cons, Option.map_some, Option.getD_some] at hn
          simpa using hn
      · rintro ⟨hsr, _⟩
        exact congrArg some hsr

theorem mem_takeWhile {p : Char → Bool} {l : List Char} {c : Char} (h : c ∈ l.takeWhile p) :
    p c = true := by
  induction l with
  | nil => simp at h
  | cons d l ih =>
    rw [List.takeWhile_cons] at h
    split at h
    · rename_i hd
      simp only [List.mem_cons] at h
      rcases h with rfl | h
      · exact hd
      · exact ih h
    · simp at h

/-- What `openTag` skipped: spaces, an optional `/`, spaces. -/
theorem openTag_decomp (u : List Char) :
    ∃ sp1 sl sp2, u = sp1 ++ sl ++ sp2 ++ (openTag u).2 ∧ (∀ c ∈ sp1, isSpace c = true) ∧
      (sl = [] ∨ sl = ['/']) ∧ (∀ c ∈ sp2, isSpace c = true) := by
  have hu := (List.takeWhile_append_dropWhile (p := isSpace) (l := u)).symm
  unfold openTag
  split
  · rename_i r hr
    have hr' := (List.takeWhile_append_dropWhile (p := isSpace) (l := r)).symm
    refine ⟨u.takeWhile isSpace, ['/'], r.takeWhile isSpace, ?_, fun c hc => mem_takeWhile hc,
      Or.inr rfl, fun c hc => mem_takeWhile hc⟩
    conv => lhs; rw [hu, hr, hr']
    simp
  · refine ⟨u.takeWhile isSpace, [], [], ?_, fun c hc => mem_takeWhile hc, Or.inl rfl,
      by simp⟩
    conv => lhs; rw [hu]
    simp

theorem name_head {tags : List (List Char)} (hv : ValidTags tags) {t name : List Char}
    (ht : t ∈ tags) (hm : name.map lower = t.map lower) :
    ∃ c rest, name = c :: rest ∧ isNameChar c = true := by
  obtain ⟨hne, hnames⟩ := hv t ht
  cases t with
  | nil => exact absurd rfl hne
  | cons n ns =>
    cases name with
    | nil => simp at hm
    | cons c rest =>
      simp only [List.map_cons, List.cons.injEq] at hm
      refine ⟨c, rest, rfl, ciEq_name (hnames n (by simp)) ?_⟩
      simp [ciEq, hm.1]

theorem stripName_of_map {t name rest : List Char} (hm : name.map lower = t.map lower) :
    stripName t (name ++ rest) = some rest :=
  stripName_some_iff.2 ⟨name, rfl, hm⟩

theorem openTag_of_slash {u r : List Char} (h : u.dropWhile isSpace = '/' :: r) :
    openTag u = (true, r.dropWhile isSpace) := by
  unfold openTag
  rw [h]
  split
  · rename_i r' hr'
    simp only [List.cons.injEq, true_and] at hr'
    rw [hr']
  · rename_i hne
    exact (hne r rfl).elim

theorem openTag_of_nil {u : List Char} (h : u.dropWhile isSpace = []) :
    openTag u = (false, []) := by
  unfold openTag
  rw [h]

theorem openTag_of_other {u r : List Char} {c : Char} (h : u.dropWhile isSpace = c :: r)
    (hc : c ≠ '/') : openTag u = (false, c :: r) := by
  unfold openTag
  rw [h]
  split
  · rename_i r' hr'
    simp only [List.cons.injEq] at hr'
    exact absurd hr'.1 hc
  · rfl

/-- **1.** The check `defuse` makes at a `<` is the scaladoc's tag start. -/
theorem startsTag_iff {tags : List (List Char)} (hv : ValidTags tags) (s : List Char) :
    startsTag tags s = true ↔ TagStart tags s := by
  constructor
  · intro h
    cases s with
    | nil => simp [startsTag_nil] at h
    | cons c u =>
      by_cases hc : c = '<'
      · subst hc
        rw [startsTag_lt, findTag_isSome_iff] at h
        obtain ⟨t, ht, hsome⟩ := h
        obtain ⟨rest, hrest⟩ := Option.isSome_iff_exists.1 hsome
        obtain ⟨hstrip, hb⟩ := nameAt_some_iff.1 hrest
        obtain ⟨name, hx, hm⟩ := stripName_some_iff.1 hstrip
        obtain ⟨sp1, sl, sp2, hu, h1, h2, h3⟩ := openTag_decomp u
        refine ⟨sp1, sl, sp2, name, rest, t, ht, ?_, h1, h2, h3, hm, hb⟩
        rw [hu, hx]
        simp [List.append_assoc]
      · rw [startsTag_cons_ne tags hc] at h
        cases h
  · rintro ⟨sp1, sl, sp2, name, rest, t, ht, rfl, h1, h2, h3, hm, hb⟩
    obtain ⟨c, nrest, rfl, hc⟩ := name_head hv ht hm
    have hcs : isSpace c = false := name_not_space hc
    have hnr : ∀ d ∈ (c :: nrest ++ rest).head?, isSpace d = false := by
      intro d hd
      simp only [List.cons_append, List.head?_cons, Option.mem_def, Option.some.injEq] at hd
      subst hd
      exact hcs
    have hopen : (openTag (sp1 ++ sl ++ sp2 ++ (c :: nrest) ++ rest)).2 = c :: nrest ++ rest := by
      rcases h2 with rfl | rfl
      · have hd : (sp1 ++ [] ++ sp2 ++ (c :: nrest) ++ rest).dropWhile isSpace =
            c :: (nrest ++ rest) := by
          simp only [List.append_nil, List.append_assoc]
          rw [dropWhile_append_all h1, dropWhile_append_all h3]
          simp [List.dropWhile_cons, hcs]
        rw [openTag_of_other hd (name_ne_slash hc)]
        simp
      · have hsl : isSpace '/' = false := by decide
        have hd : (sp1 ++ ['/'] ++ sp2 ++ (c :: nrest) ++ rest).dropWhile isSpace =
            '/' :: (sp2 ++ (c :: nrest ++ rest)) := by
          simp only [List.append_assoc, List.singleton_append]
          rw [dropWhile_append_all h1]
          simp only [List.cons_append, List.dropWhile_cons, hsl, Bool.false_eq_true, if_false]
        rw [openTag_of_slash hd]
        dsimp only
        rw [dropWhile_append_all h3, dropWhile_of_stop hnr]
    rw [startsTag_lt, hopen, findTag_isSome_iff]
    refine ⟨t, ht, ?_⟩
    rw [Option.isSome_iff_exists]
    exact ⟨rest, nameAt_some_iff.2 ⟨stripName_of_map hm, hb⟩⟩

theorem noStart_iff {tags : List (List Char)} (hv : ValidTags tags) (x : List Char) :
    NoStart tags x ↔ ∀ i, ¬ TagStartAt tags x i := by
  unfold NoStart TagStartAt
  constructor
  · intro h i hs
    rw [← startsTag_iff hv, h i] at hs
    cases hs
  · intro h i
    cases hs : startsTag tags (x.drop i) with
    | false => rfl
    | true => exact absurd ((startsTag_iff hv _).1 hs) (h i)

/-- **2.** No tag starts anywhere in a defused text. -/
theorem defuse_no_tag_start {tags : List (List Char)} (hv : ValidTags tags) (s : List Char)
    (i : Nat) : ¬ TagStartAt tags (defuse tags s) i :=
  (noStart_iff hv _).1 (defuse_noStart (NamesOk.of_valid hv) s) i

/-- **3.** A text without a tag start is left as it is. -/
theorem defuse_eq_self {tags : List (List Char)} (hv : ValidTags tags) {s : List Char}
    (h : ∀ i, ¬ TagStartAt tags s i) : defuse tags s = s :=
  defuse_eq_self_of_noStart tags s ((noStart_iff hv s).2 h)

/-! ## 4. The tags of a quote -/

/-- A `<` in a text that ends before the run of tag characters after it does: a space added
there changes nothing. -/
theorem startsTag_append_newline {tags : List (List Char)} (hv : NamesOk tags) (w : List Char) :
    startsTag tags ('<' :: (w ++ ['\n'])) = startsTag tags ('<' :: w) := by
  have hnl : ∀ c ∈ (['\n'] : List Char).head?, isNameChar c = false := by
    intro c hc
    simp only [List.head?_cons, Option.mem_def, Option.some.injEq] at hc
    subst hc
    decide
  have hnls : ['\n'].dropWhile isSpace = [] := by decide
  simp only [startsTag_lt]
  cases hw : w.dropWhile isSpace with
  | nil =>
    have h1 : (w ++ ['\n']).dropWhile isSpace = [] := by
      rw [List.dropWhile_append, hw]
      simp [hnls]
    rw [openTag_of_nil h1, openTag_of_nil hw]
  | cons c r =>
    have h1 : (w ++ ['\n']).dropWhile isSpace = c :: (r ++ ['\n']) := by
      rw [List.dropWhile_append, hw]
      simp
    by_cases hc : c = '/'
    · subst hc
      rw [openTag_of_slash h1, openTag_of_slash hw]
      cases hr : r.dropWhile isSpace with
      | nil =>
        have h2 : (r ++ ['\n']).dropWhile isSpace = [] := by
          rw [List.dropWhile_append, hr]
          simp [hnls]
        rw [h2]
      | cons d r' =>
        have h2 : (r ++ ['\n']).dropWhile isSpace = (d :: r') ++ ['\n'] := by
          rw [List.dropWhile_append, hr]
          simp
        rw [h2, findTag_append hv hnl]
        simp
    · rw [openTag_of_other h1 hc, openTag_of_other hw hc]
      rw [show c :: (r ++ ['\n']) = (c :: r) ++ ['\n'] from rfl, findTag_append hv hnl]
      simp

/-- What follows a quoted text - `\n</tag>` - cannot complete a tag started in it. -/
theorem startsTag_before_close {tags : List (List Char)} (hv : NamesOk tags)
    (x v : List Char) :
    startsTag tags ('<' :: (x ++ '\n' :: '<' :: v)) = startsTag tags ('<' :: x) := by
  have hstop : Stops ('<' :: v) := by
    intro c hc
    simp only [List.head?_cons, Option.mem_def, Option.some.injEq] at hc
    subst hc
    decide
  cases hz : x.dropWhile isTagChar with
  | nil =>
    -- the whole text is the run: `\n` joins it, `<` ends it
    have hx : x = x.takeWhile isTagChar := by
      conv => lhs; rw [← List.takeWhile_append_dropWhile (p := isTagChar) (l := x), hz]
      simp
    have := startsTag_append (w := x ++ ['\n']) hv hstop
    simp only [List.append_assoc, List.singleton_append] at this
    rw [this, startsTag_append_newline hv]
  | cons d z =>
    have hd : Stops (d :: z) := by
      have := stops_dropWhile x
      rw [hz] at this
      exact this
    have hdz : Stops (d :: z ++ '\n' :: '<' :: v) := by
      intro c hc
      apply hd c
      simpa using hc
    have hx := (List.takeWhile_append_dropWhile (p := isTagChar) (l := x)).symm
    rw [hz] at hx
    conv => lhs; rw [hx]
    conv => rhs; rw [hx]
    rw [List.append_assoc, startsTag_append hv hdz, startsTag_append hv hd]

theorem startsTag_drop_noLt {tags : List (List Char)} :
    ∀ {a : List Char} (y : List Char) (i : Nat), (∀ c ∈ a, c ≠ '<') →
      startsTag tags ((a ++ y).drop i) =
        if a.length ≤ i then startsTag tags (y.drop (i - a.length)) else false
  | [], y, i, _ => by simp
  | c :: a, y, 0, ha => by
    simp only [List.cons_append, List.drop_zero, List.length_cons]
    rw [startsTag_cons_ne tags (ha c (by simp))]
    simp
  | c :: a, y, i + 1, ha => by
    simp only [List.cons_append, List.drop_succ_cons, List.length_cons]
    rw [startsTag_drop_noLt y i (fun d hd => ha d (by simp [hd]))]
    by_cases h : a.length ≤ i
    · rw [if_pos h, if_pos (by omega)]
      congr 2
      omega
    · rw [if_neg h, if_neg (by omega)]

theorem startsTag_own {tags : List (List Char)} (hv : ValidTags tags) {tag : List Char}
    (ht : tag ∈ tags) (closing : Bool) (v : List Char) :
    startsTag tags ('<' :: ((if closing then ['/'] else []) ++ tag ++ '>' :: v)) = true := by
  rw [startsTag_iff hv]
  refine ⟨[], (if closing then ['/'] else []), [], tag, '>' :: v, tag, ht, ?_, by simp, ?_,
    by simp, rfl, ?_⟩
  · simp
  · cases closing <;> simp
  · intro c hc
    simp only [List.head?_cons, Option.mem_def, Option.some.injEq] at hc
    subst hc
    decide

/-- **4.** The only tags of a quote are its own two: its opening tag at `0`, its closing tag
at the end. -/
theorem quote_tags_exact {tags : List (List Char)} (hv : ValidTags tags) {tag : List Char}
    (ht : tag ∈ tags) (text : List Char) (i : Nat) :
    TagStartAt tags (quote tags tag text) i ↔
      i = 0 ∨ i = (quote tags tag text).length - (tag.length + 3) := by
  have hn := NamesOk.of_valid hv
  have htag : ∀ c ∈ tag, c ≠ '<' := fun c hc => name_ne_lt (hn tag ht c hc)
  unfold TagStartAt
  rw [← startsTag_iff hv]
  have hq : quote tags tag text =
      '<' :: ((tag ++ ['>', '\n']) ++ (defuse tags text ++ ('\n' :: '<' :: ('/' :: tag ++ ['>'])))) := by
    simp [quote, List.append_assoc]
  have hlen : (quote tags tag text).length - (tag.length + 3) =
      1 + (tag.length + 2) + (defuse tags text).length + 1 := by
    rw [hq]
    simp only [List.length_cons, List.length_append, List.length_nil]
    omega
  rw [hlen, hq]
  cases i with
  | zero =>
    simp only [List.drop_zero, true_or, iff_true]
    have := startsTag_own hv ht false ('\n' :: (defuse tags text ++
      ('\n' :: '<' :: ('/' :: tag ++ ['>']))))
    simpa [List.append_assoc] using this
  | succ j =>
    simp only [List.drop_succ_cons, Nat.add_one_ne_zero, false_or]
    have hA : ∀ c ∈ tag ++ ['>', '\n'], c ≠ '<' := by
      intro c hc
      simp only [List.mem_append, List.mem_cons, List.not_mem_nil, or_false] at hc
      rcases hc with hc | rfl | rfl
      · exact htag c hc
      · decide
      · decide
    rw [startsTag_drop_noLt _ j hA]
    simp only [List.length_append, List.length_cons, List.length_nil]
    split
    · rename_i hj
      -- positions in the defused text and the closing tag
      generalize hk : j - (tag.length + (0 + 1 + 1)) = k
      have hD := defuse_noStart hn text
      by_cases hkD : k < (defuse tags text).length
      · -- inside the defused text: a `<` there starts no tag, also before `\n</tag>`
        rw [List.drop_append_of_le_length (by omega)]
        have hd := hD k
        cases hx : (defuse tags text).drop k with
        | nil => simp at hx; omega
        | cons c x =>
          rw [hx] at hd
          simp only [List.cons_append]
          by_cases hc : c = '<'
          · subst hc
            rw [startsTag_before_close hn x ('/' :: (tag ++ ['>'])), hd]
            simp only [Bool.false_eq_true, false_iff]
            omega
          · rw [startsTag_cons_ne tags hc]
            simp only [Bool.false_eq_true, false_iff]
            omega
      · rw [List.drop_append, List.drop_eq_nil_of_le (by omega), List.nil_append]
        generalize hm : k - (defuse tags text).length = m
        cases m with
        | zero =>
          rw [List.drop_zero, startsTag_cons_ne tags (by decide)]
          simp only [Bool.false_eq_true, false_iff]
          omega
        | succ m =>
          cases m with
          | zero =>
            simp only [List.drop_succ_cons, List.drop_zero]
            have hown := startsTag_own hv ht true []
            exact ⟨fun _ => by omega, fun _ => by simpa [List.append_assoc] using hown⟩
          | succ m =>
            simp only [List.drop_succ_cons]
            have hB : ∀ c ∈ '/' :: (tag ++ ['>']), c ≠ '<' := by
              intro c hc
              simp only [List.mem_cons, List.mem_append, List.mem_singleton, List.not_mem_nil,
                or_false] at hc
              rcases hc with rfl | hc | rfl
              · decide
              · exact htag c hc
              · decide
            have := startsTag_drop_noLt (tags := tags) [] m hB
            simp only [List.append_nil] at this
            simp only [List.cons_append]
            rw [this]
            split
            · simp only [List.drop_nil, startsTag_nil, Bool.false_eq_true, false_iff]
              omega
            · simp only [Bool.false_eq_true, false_iff]
              omega
    · rename_i hj
      simp only [Bool.false_eq_true, false_iff]
      omega

end OpenAIScalaProofs.QuotedText
