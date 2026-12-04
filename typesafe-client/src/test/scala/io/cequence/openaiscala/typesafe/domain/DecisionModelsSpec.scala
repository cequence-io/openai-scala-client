package io.cequence.openaiscala.typesafe.domain

import io.cequence.openaiscala.domain.{ModelKind, Models}
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

/**
 * Every decision model of the deprecated `DecisionModelId` (read reflectively - no
 * compile-time reference) is a decision model of [[Models]] (since 2.1.0).
 */
class DecisionModelsSpec extends AnyWordSpec with Matchers {

  "Models" should {

    "know every id of DecisionModelId as a decision model" in {
      val cls = Class.forName("io.cequence.openaiscala.typesafe.domain.DecisionModelId$")
      val module = cls.getField("MODULE$").get(null)
      val ids = cls.getMethods.toSeq
        .filter(m => m.getParameterCount == 0 && m.getReturnType == classOf[String])
        .filterNot(_.getName == "toString")
        .map(m => m.getName -> m.invoke(module).asInstanceOf[String])

      ids.size should be > 80
      ids.foreach { case (name, id) =>
        withClue(name)(
          Models.spec(id).map(_.kinds.contains(ModelKind.Decision)) shouldBe Some(true)
        )
      }
    }

    "list every decision model by provider" in {
      Models.decision.jev.jev_latest shouldBe "jev-latest"
      Models.decision.liquid.d1_1 shouldBe "d1.1"
      Models.decision.perplexity.pplx_decider_v1_3 shouldBe "pplx-decider-v1.3"
      Models.decision.vercel.jev shouldBe "typesafe-ai/jev"
      Models.decision.subq.subq_snap_1_2 shouldBe "subq-snap-1.2"
    }
  }
}
