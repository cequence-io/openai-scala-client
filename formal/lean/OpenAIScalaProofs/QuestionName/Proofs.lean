import OpenAIScalaProofs.QuestionName.Model

/-!
# `questionName`: the results

1. `parse_questionName`: reading a name back - a `\` takes the next character literally, an
   unescaped `.` ends a part - gives the path, for every non-empty path.
2. `questionName_injective`: so distinct non-empty paths never share a name, whatever their
   parts contain (dots, backslashes, empty parts). The empty path is the one exception
   (`questionName_nil`: it shares `""` with the path of one empty part); the planner never
   names a question after it - every question is a field of the root object.
-/

namespace OpenAIScalaProofs.QuestionName

/-- Adds a character to the first part. -/
def consFirst (c : Char) : List (List Char) → List (List Char)
  | [] => [[c]]
  | f :: fs => (c :: f) :: fs

/-- **Reading a name back**: `\` takes the next character literally, an unescaped `.` ends a
part. -/
def parse : List Char → List (List Char)
  | [] => [[]]
  | '\\' :: c :: rest => consFirst c (parse rest)
  | '.' :: rest => [] :: parse rest
  | c :: rest => consFirst c (parse rest)

theorem foldr_consFirst (s f : List Char) (fs : List (List Char)) :
    s.foldr consFirst (f :: fs) = (s ++ f) :: fs := by
  induction s with
  | nil => rfl
  | cons c s ih => simp [ih, consFirst]

theorem parse_escape_append (s rest : List Char) :
    parse (escape s ++ rest) = s.foldr consFirst (parse rest) := by
  induction s with
  | nil => rfl
  | cons c s ih =>
    simp only [escape, List.flatMap_cons] at ih ⊢
    by_cases h1 : c = '\\'
    · subst h1
      simp only [if_true, List.cons_append, List.nil_append, List.foldr_cons]
      rw [parse, ih]
    · by_cases h2 : c = '.'
      · subst h2
        rw [if_neg h1, if_pos rfl]
        simp only [List.cons_append, List.nil_append, List.foldr_cons]
        rw [parse, ih]
      · rw [if_neg h1, if_neg h2]
        simp only [List.cons_append, List.nil_append, List.foldr_cons]
        rw [← ih]
        conv => lhs; unfold parse
        split
        · rename_i heq
          simp at heq
        · rename_i c' r heq
          simp only [List.cons.injEq] at heq
          exact absurd heq.1 h1
        · rename_i r heq
          simp only [List.cons.injEq] at heq
          exact absurd heq.1 h2
        · rename_i c' r _ _ heq
          simp only [List.cons.injEq] at heq
          obtain ⟨rfl, rfl⟩ := heq
          rfl

theorem parse_escape (s : List Char) : parse (escape s) = [s] := by
  have := parse_escape_append s []
  simp only [List.append_nil] at this
  rw [this, show parse [] = [[]] by rfl, foldr_consFirst, List.append_nil]

theorem parse_escape_dot (s rest : List Char) :
    parse (escape s ++ '.' :: rest) = s :: parse rest := by
  rw [parse_escape_append, show parse ('.' :: rest) = [] :: parse rest by rw [parse],
    foldr_consFirst, List.append_nil]

/-- **1.** Reading a name back gives its path, for every non-empty path. -/
theorem parse_questionName : ∀ {path : List (List Char)}, path ≠ [] →
    parse (questionName path) = path
  | [], h => absurd rfl h
  | [f], _ => by simp [questionName, join, parse_escape]
  | f :: g :: fs, _ => by
    simp only [questionName, List.map_cons, join]
    rw [parse_escape_dot]
    have := parse_questionName (path := g :: fs) (by simp)
    simp only [questionName, List.map_cons] at this
    rw [this]

/-- **2.** Distinct non-empty paths never share a question name. -/
theorem questionName_injective {p q : List (List Char)} (hp : p ≠ []) (hq : q ≠ [])
    (h : questionName p = questionName q) : p = q := by
  rw [← parse_questionName hp, ← parse_questionName hq, h]

/-- The one collision: the empty path and the path of one empty part are both `""`. -/
theorem questionName_nil : questionName [] = questionName [[]] := rfl

end OpenAIScalaProofs.QuestionName
