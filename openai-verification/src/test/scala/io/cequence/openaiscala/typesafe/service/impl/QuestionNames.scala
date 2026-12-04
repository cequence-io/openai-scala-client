package io.cequence.openaiscala.typesafe.service.impl

/** The planner's question naming, for the conformance run (it is package-private). */
object QuestionNames {

  def apply(path: Seq[String]): String = SchemaQuestions.questionName(path)
}
