import OpenAIScalaProofs

/-!
# The conformance executable

Runs the Lean models on cases read from stdin, one case per line, and prints one result line
per case - the other half of `LeanConformance` (openai-verification), which runs the shipped
Scala on the same cases and compares. A text is the lower-case hex of its UTF-8 bytes (`.` for
an empty one); several texts are separated by spaces.

* `defuse <n> <tag_1> ... <tag_n> <text>` prints `QuotedText(tags).defuse(text)`.
* `segment <id>` prints `PathSegment(id)`, or `refused`.
* `question <n> <part_1> ... <part_n>` prints `SchemaQuestions.questionName(parts)`.

A malformed line prints `error <reason>`.
-/

def hexValue? (c : Char) : Option Nat :=
  if '0' ≤ c ∧ c ≤ '9' then some (c.toNat - '0'.toNat)
  else if 'a' ≤ c ∧ c ≤ 'f' then some (c.toNat - 'a'.toNat + 10)
  else none

def parseHex (s : String) : Except String (List UInt8) :=
  if s == "." then pure []
  else
    let rec go : List Char → Except String (List UInt8)
      | [] => pure []
      | hi :: lo :: rest => do
        let some h := hexValue? hi | throw s!"bad hex '{s}'"
        let some l := hexValue? lo | throw s!"bad hex '{s}'"
        return (h * 16 + l).toUInt8 :: (← go rest)
      | _ => throw s!"odd hex '{s}'"
    go s.toList

def hexChar (n : Nat) : Char :=
  if n < 10 then Char.ofNat ('0'.toNat + n) else Char.ofNat ('a'.toNat + n - 10)

def toHex (bytes : List UInt8) : String :=
  if bytes.isEmpty then "."
  else String.mk (bytes.flatMap fun b => [hexChar (b.toNat / 16), hexChar (b.toNat % 16)])

def parseText (s : String) : Except String (List Char) := do
  let bytes ← parseHex s
  match String.fromUTF8? (ByteArray.mk bytes.toArray) with
  | some t => pure t.toList
  | none => throw s!"not UTF-8 '{s}'"

def textHex (t : List Char) : String := toHex (String.mk t).toUTF8.toList

def parseNat (s : String) : Except String Nat :=
  match s.toNat? with
  | some n => pure n
  | none => throw s!"bad number '{s}'"

def defuseCase : List String → Except String String
  | nS :: rest => do
    let n ← parseNat nS
    if rest.length != n + 1 then throw "defuse: expected the tags and a text"
    let tags ← (rest.take n).mapM parseText
    let text ← parseText (rest.getD n ".")
    return textHex (OpenAIScalaProofs.QuotedText.defuse tags text)
  | _ => throw "defuse: no tag count"

def segmentCase : List String → Except String String
  | [idHex] => do
    let id ← parseText idHex
    match OpenAIScalaProofs.PathSegment.segment id with
    | some out => return textHex out
    | none => return "refused"
  | _ => throw "segment: expected one id"

def questionCase : List String → Except String String
  | nS :: rest => do
    let n ← parseNat nS
    if rest.length != n then throw "question: expected n parts"
    let parts ← rest.mapM parseText
    return textHex (OpenAIScalaProofs.QuestionName.questionName parts)
  | _ => throw "question: no part count"

def runCase (line : String) : String :=
  let words := (line.splitOn " ").filter (· != "")
  let result :=
    match words with
    | "defuse" :: args => defuseCase args
    | "segment" :: args => segmentCase args
    | "question" :: args => questionCase args
    | w :: _ => throw s!"unknown case '{w}'"
    | [] => throw "empty line"
  match result with
  | .ok out => out
  | .error e => s!"error {e}"

partial def loop (stdin : IO.FS.Stream) (stdout : IO.FS.Stream) : IO Unit := do
  let line ← stdin.getLine
  if line.isEmpty then return
  stdout.putStrLn (runCase line.trimRight)
  stdout.flush
  loop stdin stdout

def main : IO Unit := do
  loop (← IO.getStdin) (← IO.getStdout)
