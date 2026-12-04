import OpenAIScalaProofs.PathSegment.Model

/-!
# `PathSegment`: the results

1. `percentDecode_segment`: a server's percent-decoding of the segment gives back exactly the
   id's UTF-8 bytes - the encoding loses and adds nothing, whatever the id.
2. `segment_confined`: the segment contains no `/`, `?`, `#` or `\` - an id can never leave its
   segment into another path segment, the query or the fragment (the security fix of
   2026-10-24: raw, `../../x` reached another resource with the integrator's key).
3. `segment_not_dot`: an id that is encoded is never a dot segment - neither as written nor
   after percent-decoding (`.` and `..` are refused, and `.` is never written as `%2E`).

The character and byte lemmas follow ws-client's proof of its query encoding
(`formal/lean/WsClientProofs/WireFormat/Proofs.lean` there).
-/

namespace OpenAIScalaProofs.PathSegment

/-! ## Characters and bytes -/

theorem toNat_ofNat_of_lt {n : Nat} (h : n < 0xD800) : (Char.ofNat n).toNat = n := by
  simp [Char.ofNat, Nat.isValidChar, Char.ofNatAux, Char.toNat]
  split
  · simp [UInt32.toNat_ofNatLT]
  · omega

theorem hex_facts : ∀ n, n < 16 →
    hexValue? (hexDigit n) = some n ∧ hexDigit n ≠ '%' ∧ hexDigit n ≠ '/' ∧
      hexDigit n ≠ '?' ∧ hexDigit n ≠ '#' ∧ hexDigit n ≠ '\\' ∧ hexDigit n ≠ '.' := by
  decide

theorem toNat_uint8_ofNat (n : Nat) : (UInt8.ofNat n).toNat = n % 256 := by
  simp [UInt8.ofNat, UInt8.toNat, BitVec.toNat_ofNat]

theorem utf8_singleton (c : Char) : utf8 [c] = (String.utf8EncodeChar c).map (·.toNat) := by
  simp [utf8]

theorem utf8_ascii {c : Char} (h : c.toNat < 128) : utf8 [c] = [c.toNat] := by
  have h' : c.val.toNat < 128 := h
  rw [utf8_singleton]
  simp only [String.utf8EncodeChar]
  rw [if_pos (by omega)]
  simp only [List.map_cons, List.map_nil, toNat_uint8_ofNat, List.cons.injEq, and_true]
  simp only [Char.toNat]; omega

theorem utf8_high {c : Char} (h : 128 ≤ c.toNat) :
    ∃ b rest, utf8 [c] = b :: rest ∧ 128 ≤ b := by
  rw [utf8_singleton]
  simp only [String.utf8EncodeChar]
  simp only [Char.toNat] at h
  split
  · omega
  · split
    · simp only [List.map_cons, List.map_nil, toNat_uint8_ofNat]
      exact ⟨_, _, rfl, by omega⟩
    · split
      · simp only [List.map_cons, List.map_nil, toNat_uint8_ofNat]
        exact ⟨_, _, rfl, by omega⟩
      · simp only [List.map_cons, List.map_nil, toNat_uint8_ofNat]
        exact ⟨_, _, rfl, by omega⟩

theorem utf8_lt {s : List Char} : ∀ b ∈ utf8 s, b < 256 := by
  intro b hb
  simp only [utf8, List.mem_flatMap, List.mem_map] at hb
  obtain ⟨_, _, u, _, rfl⟩ := hb
  exact UInt8.toNat_lt u

theorem utf8_cons (c : Char) (s : List Char) : utf8 (c :: s) = utf8 [c] ++ utf8 s := by
  simp [utf8]

theorem literal_lt {b : Nat} (h : literal b = true) : b < 128 := by
  simp only [literal, Bool.or_eq_true, Bool.and_eq_true, decide_eq_true_eq, beq_iff_eq] at h
  omega

/-! ## 1. Percent-decoding gives back the bytes -/

theorem percentDecode_cons_of_ne {c : Char} (hc : c ≠ '%') (rest : List Char) :
    percentDecode (c :: rest) = (percentDecode rest).bind fun tail => some (utf8 [c] ++ tail) := by
  conv => lhs; unfold percentDecode
  simp [hc]

theorem percentDecode_pct (h l : Char) (rest : List Char) :
    percentDecode ('%' :: h :: l :: rest) =
      (hexValue? h).bind fun a => (hexValue? l).bind fun b =>
        (percentDecode rest).bind fun tail => some ((16 * a + b) :: tail) := by
  conv => lhs; unfold percentDecode
  simp

theorem percentDecode_bytes {bs : List Nat} (hbs : ∀ b ∈ bs, b < 256) :
    percentDecode (bs.flatMap encodeByte) = some bs := by
  induction bs with
  | nil => rfl
  | cons b bs ih =>
    have hb := hbs b (by simp)
    have ih := ih (fun b' hb' => hbs b' (by simp [hb']))
    simp only [List.flatMap_cons, encodeByte]
    by_cases hu : literal b = true
    · have hlt := literal_lt hu
      have hc : (Char.ofNat b).toNat = b := toNat_ofNat_of_lt (by omega)
      have hne : Char.ofNat b ≠ '%' := by
        intro e
        have := congrArg Char.toNat e
        rw [hc] at this
        subst this
        simp [literal] at hu
      rw [if_pos hu, List.singleton_append, percentDecode_cons_of_ne hne, ih,
        utf8_ascii (by omega), hc]
      rfl
    · have h1 := hex_facts (b / 16) (by omega)
      have h2 := hex_facts (b % 16) (by omega)
      rw [if_neg hu]
      simp only [List.cons_append, List.nil_append]
      rw [percentDecode_pct, h1.1, h2.1, ih]
      simp only [Option.bind_some, Option.some.injEq, List.cons.injEq, and_true]
      omega

/-- **1.** A server's percent-decoding of the segment gives back the id's UTF-8 bytes. -/
theorem percentDecode_segment {s out : List Char} (h : segment s = some out) :
    percentDecode out = some (utf8 s) := by
  unfold segment at h
  split at h
  · cases h
  · simp only [Option.some.injEq] at h
    subst h
    exact percentDecode_bytes utf8_lt

/-! ## 2. The segment stays a segment -/

/-- **2.** The segment contains no `/`, `?`, `#` or `\`. -/
theorem segment_confined {s out : List Char} (h : segment s = some out) {c : Char}
    (hc : c ∈ out) : c ≠ '/' ∧ c ≠ '?' ∧ c ≠ '#' ∧ c ≠ '\\' := by
  unfold segment at h
  split at h
  · cases h
  · simp only [Option.some.injEq] at h
    subst h
    simp only [List.mem_flatMap] at hc
    obtain ⟨b, hb, hcb⟩ := hc
    have hlt := utf8_lt b hb
    unfold encodeByte at hcb
    split at hcb
    · rename_i hu
      simp only [List.mem_singleton] at hcb
      subst hcb
      have hlt' := literal_lt hu
      have hc := toNat_ofNat_of_lt (n := b) (by omega)
      have hb' : b ≠ 0x2F ∧ b ≠ 0x3F ∧ b ≠ 0x23 ∧ b ≠ 0x5C := by
        simp only [literal, Bool.or_eq_true, Bool.and_eq_true, decide_eq_true_eq,
          beq_iff_eq] at hu
        omega
      refine ⟨fun e => ?_, fun e => ?_, fun e => ?_, fun e => ?_⟩ <;>
        · have := congrArg Char.toNat e; rw [hc] at this; simp at this; omega
    · simp only [List.mem_cons, List.not_mem_nil, or_false] at hcb
      have h1 := hex_facts (b / 16) (by omega)
      have h2 := hex_facts (b % 16) (by omega)
      rcases hcb with rfl | rfl | rfl
      · decide
      · exact ⟨h1.2.2.1, h1.2.2.2.1, h1.2.2.2.2.1, h1.2.2.2.2.2.1⟩
      · exact ⟨h2.2.2.1, h2.2.2.2.1, h2.2.2.2.2.1, h2.2.2.2.2.2.1⟩

/-! ## 3. Never a dot segment -/

theorem utf8_ne_nil_of_cons (c : Char) (s : List Char) : utf8 (c :: s) ≠ [] := by
  rw [utf8_cons]
  by_cases h : c.toNat < 128
  · rw [utf8_ascii h]
    simp
  · obtain ⟨b, rest, hb, _⟩ := utf8_high (c := c) (by omega)
    rw [hb]
    simp

theorem char_of_toNat {c : Char} {n : Nat} (h : c.toNat = n) : c = Char.ofNat n := by
  rw [← h, Char.ofNat_toNat]

/-- A text whose UTF-8 form is a run of `0x2E` bytes is that many dots. -/
theorem utf8_dots : ∀ {s : List Char} {k : Nat}, utf8 s = List.replicate k 0x2E →
    s = List.replicate k '.'
  | [], k, h => by
    cases k with
    | zero => rfl
    | succ k => simp [utf8] at h
  | c :: s, k, h => by
    rw [utf8_cons] at h
    by_cases hc : c.toNat < 128
    · rw [utf8_ascii hc] at h
      cases k with
      | zero => simp at h
      | succ k =>
        simp only [List.replicate_succ, List.singleton_append, List.cons.injEq] at h
        have := utf8_dots h.2
        rw [char_of_toNat h.1, this]
        rfl
    · obtain ⟨b, rest, hb, hb128⟩ := utf8_high (c := c) (by omega)
      rw [hb] at h
      cases k with
      | zero => simp at h
      | succ k =>
        simp only [List.replicate_succ, List.cons_append, List.cons.injEq] at h
        omega

theorem percentDecode_dot : percentDecode ['.'] = some [0x2E] := by decide
theorem percentDecode_dotdot : percentDecode ['.', '.'] = some [0x2E, 0x2E] := by decide

/-- **3.** An encoded id is never a dot segment, as written or percent-decoded. -/
theorem segment_not_dot {s out : List Char} (h : segment s = some out) :
    percentDecode out ≠ some [0x2E] ∧ percentDecode out ≠ some [0x2E, 0x2E] ∧
      out ≠ ['.'] ∧ out ≠ ['.', '.'] := by
  have hd := percentDecode_segment h
  have hr : refused s = false := by
    unfold segment at h
    split at h
    · cases h
    · rename_i hr
      simpa using hr
  have hs1 : s ≠ ['.'] := by
    intro e
    subst e
    simp [refused] at hr
  have hs2 : s ≠ ['.', '.'] := by
    intro e
    subst e
    simp [refused] at hr
  have h1 : percentDecode out ≠ some [0x2E] := by
    rw [hd]
    intro e
    simp only [Option.some.injEq] at e
    exact hs1 (utf8_dots (k := 1) e)
  have h2 : percentDecode out ≠ some [0x2E, 0x2E] := by
    rw [hd]
    intro e
    simp only [Option.some.injEq] at e
    exact hs2 (utf8_dots (k := 2) e)
  refine ⟨h1, h2, ?_, ?_⟩
  · intro e
    subst e
    exact h1 percentDecode_dot
  · intro e
    subst e
    exact h2 percentDecode_dotdot

end OpenAIScalaProofs.PathSegment
