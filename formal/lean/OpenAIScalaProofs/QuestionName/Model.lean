/-!
# `SchemaQuestions.questionName`: the model of the code

The JSON schema planner of the decision adapters (typesafe-client,
`service/impl/SchemaQuestions.scala`) names each question after the path of its field:

    path.map(_.replace("\\", "\\\\").replace(".", "\\.")).mkString(".")

A `\` or `.` inside a property name or an option is escaped with a backslash, so - its
scaladoc says - "distinct paths never share a name" (issue #128: the property `a.b` and `b`
inside `a` were both asked as `a.b`, and one answer filled both). The two `replace` calls are
one character mapping (the first one's output has no `.`), which is how the model writes it;
`mkString(".")` is `join`. The model is hand-written: the Scala member is pinned (`pins.txt`)
and `sbt leanConformance` compares it with the shipped `questionName` on random paths.
-/

namespace OpenAIScalaProofs.QuestionName

/-- A part of the path with `\` and `.` escaped. -/
def escape (s : List Char) : List Char :=
  s.flatMap fun c => if c = '\\' then ['\\', '\\'] else if c = '.' then ['\\', '.'] else [c]

/-- `mkString(".")`. -/
def join : List (List Char) → List Char
  | [] => []
  | [f] => f
  | f :: g :: fs => f ++ '.' :: join (g :: fs)

/-- **The model of `SchemaQuestions.questionName`.** -/
def questionName (path : List (List Char)) : List Char :=
  join (path.map escape)

end OpenAIScalaProofs.QuestionName
