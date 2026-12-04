import sbt._

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.security.MessageDigest
import scala.meta._

/**
 * The pins of the formal models (formal/pins.txt): the Scala members a hand-written model
 *   - a Lean model of the code, a TLA+ spec of a design - is about, each with the SHA-256 of
 *     its tokens (white space and comments left out, so a reformatted or re-documented member
 *     keeps its pin).
 *
 * {{{
 * sbt formalPins          # fails when a pinned member changed (or cannot be found)
 * sbt "formalPins --pin"  # renews the hashes - after re-reading the model and its proofs
 * }}}
 *
 * A member is `Owner` (every class, trait and object of that name in the file - a class and
 * its companion) or `Owner.member` (its `def`s and `val`s of that name).
 */
object FormalPins {

  private val pinsFile = "formal/pins.txt"

  final case class Pin(
    member: String,
    hash: String,
    source: String,
    model: String
  )

  val command: Command = Command.args("formalPins", "[--pin]") {
    (
      state,
      args
    ) =>
      val base = Project.extract(state).get(ThisBuild / Keys.baseDirectory)
      val file = base / pinsFile
      val lines = IO.readLines(file)
      val pins =
        lines.filterNot(line => line.trim.isEmpty || line.trim.startsWith("#")).map { line =>
          line.trim.split("\\s+") match {
            case Array(member, hash, source, model) => Pin(member, hash, source, model)
            case _ => sys.error(s"$pinsFile: malformed line '$line'")
          }
        }

      val actual = pins.map(pin => pin -> hashOf(base / pin.source, pin.member))

      if (args.contains("--pin")) {
        val renewed = lines.map { line =>
          actual.collectFirst {
            case (pin, hash) if line.trim.startsWith(pin.member + " ") =>
              f"${pin.member}%-30s $hash  ${pin.source}  ${pin.model}"
          }.getOrElse(line)
        }
        IO.writeLines(file, renewed)
        actual.foreach { case (pin, hash) =>
          state.log.info(s"pinned ${pin.member}${if (hash != pin.hash) " (renewed)" else ""}")
        }
        state
      } else {
        val changed = actual.collect { case (pin, hash) if hash != pin.hash => pin }
        changed.foreach { pin =>
          state.log.error(
            s"${pin.member} (${pin.source}) changed since it was pinned - re-read ${pin.model} " +
              "and its proofs / checks, change them if the behaviour changed, then run " +
              "sbt \"formalPins --pin\""
          )
        }
        if (changed.nonEmpty)
          state.fail
        else {
          state.log.info(s"${pins.size} pinned members unchanged")
          state
        }
      }
  }

  private def hashOf(
    source: File,
    member: String
  ): String = {
    val text = new String(Files.readAllBytes(source.toPath), StandardCharsets.UTF_8)
    val tree = dialects.Scala213(text).parse[Source] match {
      case Parsed.Success(tree) => tree
      case error: Parsed.Error  => sys.error(s"$source: ${error.message}")
    }

    val (owner, name) = member.split('.') match {
      case Array(owner)       => (owner, None)
      case Array(owner, name) => (owner, Some(name))
      case _                  => sys.error(s"$pinsFile: bad member '$member'")
    }

    val owners: Seq[(String, Seq[Stat])] = tree.collect {
      case o: Defn.Object => o.name.value -> o.templ.stats
      case c: Defn.Class  => c.name.value -> c.templ.stats
      case t: Defn.Trait  => t.name.value -> t.templ.stats
    }
    val ownerTrees: Seq[Tree] = tree.collect {
      case o: Defn.Object if o.name.value == owner => o
      case c: Defn.Class if c.name.value == owner  => c
      case t: Defn.Trait if t.name.value == owner  => t
    }

    val trees: Seq[Tree] = name match {
      case None => ownerTrees
      case Some(n) =>
        owners.filter(_._1 == owner).flatMap(_._2).collect {
          case d: Defn.Def if d.name.value == n => d
          case v: Defn.Val if v.pats.exists {
                case Pat.Var(Term.Name(`n`)) => true
                case _                       => false
              } =>
            v
        }
    }

    if (trees.isEmpty) sys.error(s"$pinsFile: $member not found in $source")

    val tokens = trees
      .flatMap(_.tokens)
      .filterNot(t => t.is[Token.Comment] || t.syntax.trim.isEmpty)
      .map(_.syntax)
    MessageDigest
      .getInstance("SHA-256")
      .digest(tokens.mkString(" ").getBytes(StandardCharsets.UTF_8))
      .map(b => f"${b & 0xff}%02x")
      .mkString
  }
}
