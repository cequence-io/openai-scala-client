/-!
# `PathSegment`: the model of the code, and the specification

`PathSegment.apply` (openai-core, `service/PathSegment.scala`) encodes a caller-supplied id -
a resource id, a model name - as exactly one URL path segment: null, empty, `.` and `..` are
refused; otherwise every byte of the id's UTF-8 form that is an RFC 3986 unreserved character,
a sub-delim, `:` or `@` stays literal, every other byte becomes `%XX` (upper-case hex).

The model below is that loop over the bytes (the Scala tests `b >= 0 && literal.contains(c)`
on signed bytes: an ASCII byte in the literal set). It is hand-written: the Scala member is
pinned (`pins.txt`) and `sbt leanConformance` compares the shipped `PathSegment(id)` with
`segment` on random ids. The specification it is proved against comes from RFC 3986 alone:
percent-decoding (section 2.1) and the delimiters of a path (`/`), its query (`?`) and
fragment (`#`) (section 3).

Texts are `List Char` (Unicode scalar values: a Java string with an unpaired surrogate is
outside the model); bytes are naturals.
-/

namespace OpenAIScalaProofs.PathSegment

/-- The UTF-8 bytes of a text (Lean's `String.utf8EncodeChar`). -/
def utf8 (s : List Char) : List Nat :=
  s.flatMap fun c => (String.utf8EncodeChar c).map (·.toNat)

/-- `PathSegment.literal`: the bytes of `a-z A-Z 0-9 - . _ ~ ! $ & ' ( ) * + , ; = : @`. -/
def literal (b : Nat) : Bool :=
  (0x61 ≤ b && b ≤ 0x7A) || (0x41 ≤ b && b ≤ 0x5A) || (0x30 ≤ b && b ≤ 0x39) ||
    b == 0x2D || b == 0x2E || b == 0x5F || b == 0x7E ||
    b == 0x21 || b == 0x24 || b == 0x26 || b == 0x27 || b == 0x28 || b == 0x29 ||
    b == 0x2A || b == 0x2B || b == 0x2C || b == 0x3B || b == 0x3D ||
    b == 0x3A || b == 0x40

/-- An upper-case hex digit, for `n < 16` (`"%02X".format`). -/
def hexDigit (n : Nat) : Char :=
  if n < 10 then Char.ofNat (0x30 + n) else Char.ofNat (0x41 + n - 10)

/-- One byte of the id: itself when literal, else `%XX`. -/
def encodeByte (b : Nat) : List Char :=
  if literal b then [Char.ofNat b] else ['%', hexDigit (b / 16), hexDigit (b % 16)]

/-- Refused before any I/O: empty, `.` and `..` (the HTTP stack would resolve the dot
segments). Null is outside the model. -/
def refused (s : List Char) : Bool :=
  s == [] || s == ['.'] || s == ['.', '.']

/-- **The model of `PathSegment.apply`**: `none` for a refused id. -/
def segment (s : List Char) : Option (List Char) :=
  if refused s then none else some ((utf8 s).flatMap encodeByte)

/-- The value of a hex digit, either case. -/
def hexValue? (c : Char) : Option Nat :=
  if '0' ≤ c ∧ c ≤ '9' then some (c.toNat - 0x30)
  else if 'A' ≤ c ∧ c ≤ 'F' then some (c.toNat - 0x41 + 10)
  else if 'a' ≤ c ∧ c ≤ 'f' then some (c.toNat - 0x61 + 10)
  else none

/-- **Percent-decoding** (RFC 3986, 2.1), as a server reads a path segment: `%XX` is the byte
`XX`, any other character its UTF-8 bytes; a `%` without two hex digits is malformed. -/
def percentDecode : List Char → Option (List Nat)
  | [] => some []
  | c :: rest =>
    if c = '%' then
      match rest with
      | h :: l :: rest' => do
        let a ← hexValue? h
        let b ← hexValue? l
        let tail ← percentDecode rest'
        pure ((16 * a + b) :: tail)
      | _ => none
    else do
      let tail ← percentDecode rest
      pure (utf8 [c] ++ tail)

end OpenAIScalaProofs.PathSegment
