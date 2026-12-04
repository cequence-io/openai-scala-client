package io.cequence.openaiscala.domain

import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

import java.lang.reflect.Modifier
import java.nio.file.{Files, Paths}
import java.util.jar.JarFile
import scala.collection.mutable

/**
 * The model catalog ([[Models]], since 2.1.0): plain String ids on every path, one definition
 * per model, and complete - every id of the deprecated `ModelId` / `NonOpenAIModelId` /
 * `DecisionModelId` is in it.
 */
class ModelsSpec extends AnyWordSpec with Matchers {

  // the String vals of a deprecated id object, read reflectively - no compile-time reference
  private def oldIds(objectClass: String): Map[String, String] = {
    val cls = Class.forName(objectClass)
    val module = cls.getField("MODULE$").get(null)
    cls.getMethods.toSeq
      .filter(m => m.getParameterCount == 0 && m.getReturnType == classOf[String])
      .filterNot(m => Set("toString").contains(m.getName))
      .map(m => m.getName -> m.invoke(module).asInstanceOf[String])
      .toMap
  }

  "Models" should {

    "give a model's id as a plain String on every path" in {
      val haiku: String = Models.anthropic.claude_haiku_5_5
      haiku shouldBe "claude-haiku-5-5"
      Models.anthropic.llm.claude_haiku_5_5 shouldBe haiku
      Models.llm.anthropic.claude_haiku_5_5 shouldBe haiku

      // a host's spelling: under the maker, and under the host with every other maker's
      Models.anthropic.bedrock.claude_haiku_5_5 shouldBe "anthropic.claude-haiku-5-5"
      Models.bedrock.claude_haiku_5_5 shouldBe Models.anthropic.bedrock.claude_haiku_5_5
      Models.openai.bedrock.gpt_6_2_sol shouldBe "openai.gpt-6.2-sol"
      Models.meta.openRouter.muse_wonder shouldBe "meta/muse-wonder"

      // kinds
      Models.openai.llm.gpt_5_6_sol shouldBe Models.openai.gpt_5_6_sol
      Models.openai.decision.gpt_6_luna shouldBe Models.openai.gpt_6_luna
      Models.decision.jev.jev_1_14_0 shouldBe "jev-1.14.0"
      Models.decision.typesafe.jev_1_14_0 shouldBe Models.typesafe.jev_1_14_0
      Models.decision.openRouter.jev_1_14 shouldBe "typesafe/jev-1.14"
      Models.typesafe.openRouter.jev_1_14 shouldBe Models.openRouter.jev_1_14

      // as a model String anywhere - equality, pattern matching, collections
      val matched = CreateSettingsLike(haiku).model match {
        case Models.anthropic.claude_haiku_5_5 => true
        case _                                 => false
      }
      matched shouldBe true
      Set("claude-haiku-5-5").contains(Models.anthropic.claude_haiku_5_5) shouldBe true
    }

    "give Fireworks ids complete, with the account prefix its API takes" in {
      Models.fireworks.gpt_oss_120b shouldBe "accounts/fireworks/models/gpt-oss-120b"
      Models.cerebras.gpt_oss_120b shouldBe "gpt-oss-120b"
      Models.fireworks.yi_large shouldBe "accounts/yi-01-ai/models/yi-large"
    }

    "know what an id is and where a maker's model is hosted" in {
      val hosted = Models.spec("anthropic.claude-haiku-5-5").get
      hosted.providers shouldBe Seq("bedrock")
      hosted.kinds shouldBe Seq(ModelKind.Llm)
      hosted.of shouldBe Some("claude-haiku-5-5")
      hosted.deprecated shouldBe false

      Models.spec("gpt-6-luna").get.kinds should contain allOf (
        ModelKind.Llm,
        ModelKind.Decision
      )
      Models.spec("claude-3-haiku-20240307").get.deprecated shouldBe true
      Models.spec("no-such-model") shouldBe None

      Models.hostIds("claude-haiku-5-5") should contain(
        "bedrock" -> Seq("anthropic.claude-haiku-5-5")
      )
      // a host's packaging of the maker's id: profiles, versions, account paths, prefixes
      Models.hostIds("amazon.ergo-1.0") shouldBe Map(
        "bedrock" -> Seq("global.amazon.ergo-1.0", "us.amazon.ergo-1.0"),
        "openRouter" -> Seq("amazon/ergo-1.0")
      )
      Models.hostIds("claude-haiku-4-5-20251001") should contain(
        "bedrock" -> Seq("anthropic.claude-haiku-4-5-20251001-v1:0")
      )
      // a maker's own id that a host serves as it is - retired by its maker, current there
      Models.hostIds("MiniMax-M2.7") should contain("sambanova" -> Seq("MiniMax-M2.7"))

      import Models.syntax._
      Models.anthropic.claude_haiku_5_5.bedrock shouldBe Seq("anthropic.claude-haiku-5-5")
      Models.liquid.d1_2.openRouter shouldBe Seq("liquid/d1.2")
      Models.liquid.d1_2.vercel shouldBe Seq("liquid/d1.2")
      Models.deepseek.deepseek_v4_pro.together shouldBe Seq("deepseek-ai/DeepSeek-V4-Pro")
      Models.deepseek.deepseek_v4_pro.novita shouldBe Seq("deepseek/deepseek-v4-pro")
      Models.meta.muse_wonder_1_0.openRouter shouldBe Nil // OpenRouter's own name: meta/muse-wonder
      Models.typesafe.jev_latest.kinds shouldBe Seq(ModelKind.Decision)
      "custom-model".spec shouldBe None
    }

    "keep the retired models apart, in each provider's graveyard" in {
      @annotation.nowarn("cat=deprecation")
      val retired = Seq(
        Models.openai.graveyard.gpt_3_5_turbo,
        Models.anthropic.graveyard.claude_3_haiku_20240307,
        Models.anthropic.bedrock.graveyard.claude_3_haiku_20240307_v1_0,
        Models.bedrock.graveyard.claude_3_haiku_20240307_v1_0
      )
      retired shouldBe Seq(
        "gpt-3.5-turbo",
        "claude-3-haiku-20240307",
        "anthropic.claude-3-haiku-20240307-v1:0",
        "anthropic.claude-3-haiku-20240307-v1:0"
      )
      retired.foreach(id =>
        withClue(id)(Models.spec(id).map(_.deprecated) shouldBe Some(true))
      )
    }

    "keep a model scheduled for retirement on its current path until it is shut down" in {
      @annotation.nowarn("cat=deprecation")
      val scheduled = Seq(
        Models.anthropic.claude_opus_4_5,
        Models.anthropic.llm.claude_opus_4_5,
        Models.llm.anthropic.claude_opus_4_5,
        Models.bedrock.claude_opus_4_1_20250805_v1_0
      )
      scheduled shouldBe Seq(
        "claude-opus-4-5",
        "claude-opus-4-5",
        "claude-opus-4-5",
        "anthropic.claude-opus-4-1-20250805-v1:0"
      )
      scheduled.foreach(id =>
        withClue(id)(Models.spec(id).map(_.deprecated) shouldBe Some(true))
      )
    }

    "never list a graveyard model on a current path, but where a host still serves it" in {
      val objects = modelObjects()
      val (graveyards, current) = objects.partition { case (path, _) =>
        path.split('.').contains("graveyard")
      }
      graveyards.map(_._1) should contain allOf (
        "Models.openai.graveyard",
        "Models.octoML.graveyard",
        "Models.anthropic.bedrock.graveyard"
      )
      val graveyardIds = graveyards.flatMap { case (_, obj) => stringVals(obj) }.toSet
      val currentIds = current.flatMap { case (_, obj) => stringVals(obj) }.toSet

      // a retired id is current only where a host still serves it as its maker spelled it - a
      // new one is either such a host or a definition that should be retired too
      val hostServed = Set("MiniMax-M2", "MiniMax-M2.5", "MiniMax-M2.7")
      graveyardIds.intersect(currentIds) shouldBe hostServed

      // every other graveyard id is deprecated (a model still served may be too, when it is
      // scheduled for retirement)
      graveyardIds.filterNot(id => Models.spec(id).exists(_.deprecated)) shouldBe hostServed
    }

    "load every object that defines models before telling what is known" in {
      val loaded = Models.loadedObjects.map(_.getClass).toSet
      modelObjects().collect {
        case (path, obj) if stringVals(obj).nonEmpty && !loaded.contains(obj.getClass) => path
      } shouldBe empty
    }

    "link every Bedrock spelling of a model the catalog has to its maker's id" in {
      val makerIds =
        Models.all.filterNot(_.providers.exists(Models.hostNames.contains)).map(_.id).toSet
      def bare(id: String) =
        id.replaceFirst("^(global|us|eu|apac)\\.", "")
          .replaceFirst("^[a-z]+\\.", "")
          .replaceFirst("-v\\d+(:\\d+)?$", "")
      Models.all.filter(_.providers == Seq("bedrock")).foreach { spec =>
        if (makerIds.contains(bare(spec.id)))
          withClue(spec.id)(spec.of shouldBe Some(bare(spec.id)))
      }
    }

    "hold every id of ModelId, NonOpenAIModelId and DecisionModelId" in {
      val registered = Models.all.map(_.id).toSet

      val old =
        oldIds("io.cequence.openaiscala.domain.ModelId$") ++
          oldIds("io.cequence.openaiscala.domain.NonOpenAIModelId$")
      old.size should be > 900

      // a Fireworks-only id is now complete
      def inCatalog(id: String) =
        registered.contains(id) || registered.contains("accounts/fireworks/models/" + id) ||
          id == "yi-large" && registered.contains("accounts/yi-01-ai/models/yi-large")

      old.filterNot { case (_, id) => inCatalog(id) } shouldBe empty

      Models.all.foreach { spec =>
        withClue(spec.id)(spec.providers should not be empty)
      }
    }
  }

  // the String vals of an object - its model ids
  private def stringVals(obj: AnyRef): Seq[String] =
    obj.getClass.getMethods.toSeq
      .filter(m =>
        m.getParameterCount == 0 && m.getReturnType == classOf[String] &&
          !Modifier.isStatic(m.getModifiers) && !m.getName.contains("$")
      )
      .filterNot(_.getName == "toString")
      .map(_.invoke(obj).asInstanceOf[String])

  // every object under Models (`Models$openai$graveyard$` is Models.openai.graveyard), read
  // from Models' class directory or jar - a nested object has no accessor to walk on Scala 2
  private def modelObjects(): Seq[(String, AnyRef)] = {
    val prefix = "io/cequence/openaiscala/domain/Models$"
    val location =
      Paths.get(Models.getClass.getProtectionDomain.getCodeSource.getLocation.toURI)

    val entries = mutable.ListBuffer.empty[String]
    if (Files.isDirectory(location)) {
      val walked = Files.walk(location)
      try {
        val paths = walked.iterator
        while (paths.hasNext)
          entries += location.relativize(paths.next()).toString.replace('\\', '/')
      } finally walked.close()
    } else {
      val jar = new JarFile(location.toFile)
      try {
        val jarEntries = jar.entries
        while (jarEntries.hasMoreElements)
          entries += jarEntries.nextElement().getName
      } finally jar.close()
    }

    entries.toList
      .filter(name => name.startsWith(prefix) && name.endsWith("$.class"))
      .map(_.stripSuffix(".class").replace('/', '.'))
      .filter(_.drop("io.cequence.openaiscala.domain.".length).matches("Models(\\$\\w+)*\\$"))
      .sorted
      .flatMap { className =>
        val cls = Class.forName(className)
        cls.getFields.find(_.getName == "MODULE$").map { module =>
          val path = className
            .drop("io.cequence.openaiscala.domain.".length)
            .stripSuffix("$")
            .replace('$', '.')
          path -> module.get(null)
        }
      }
  }

  private case class CreateSettingsLike(model: String)
}
