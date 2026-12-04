package io.cequence.openaiscala.verification

import io.cequence.openaiscala.service.{PathSegment, QuotedText}
import io.cequence.openaiscala.typesafe.service.impl.QuestionNames

import java.io.{BufferedReader, File, InputStreamReader, PrintWriter}
import java.nio.charset.StandardCharsets
import scala.util.Random

/**
 * The conformance run between the shipped Scala and its Lean models (`formal/lean`): every
 * case goes through the Scala code and through the Lean model (the `conformance` executable,
 * built by `formal/lean/check.sh`), and the outputs must be identical.
 *
 * {{{
 * sbt "leanConformance [cases <n per piece>] [seed <n>] [only <piece,...>] [exe <path>]"
 * }}}
 *
 * The models are hand-written (each Scala member pinned, `formal/pins.txt`); this run is what
 * ties them to the code. Exit code 1 on any difference.
 */
object LeanConformance {

  private val defaultExecutable = "formal/lean/.lake/build/bin/conformance"

  def main(args: Array[String]): Unit = {
    val options = args.grouped(2).collect { case Array(k, v) => k -> v }.toMap
    val cases = options.get("cases").map(_.toInt).getOrElse(20000)
    val seed = options.get("seed").map(_.toLong).getOrElse(System.nanoTime())
    val only = options.get("only").map(_.split(",").toSet)
    val executable = new File(options.getOrElse("exe", defaultExecutable))

    require(
      executable.canExecute,
      s"No Lean executable at $executable - run formal/lean/check.sh first."
    )

    val pieces =
      Seq[Piece](QuotedTextPiece, PathSegmentPiece, QuestionNamePiece).filter(piece =>
        only.forall(_.contains(piece.name))
      )

    println(s"Lean conformance: $cases cases per piece, seed $seed")

    val failures = pieces.map { piece =>
      val random = new Random(seed ^ piece.name.hashCode.toLong)
      val differences = run(executable, piece, cases, random)
      println(
        f"${if (differences == 0) "PASS" else "FAIL"}%-5s ${piece.name}%-14s $cases cases, $differences different"
      )
      differences
    }.sum

    if (failures > 0) sys.exit(1)
  }

  private def run(
    executable: File,
    piece: Piece,
    cases: Int,
    random: Random
  ): Int = {
    val process = new ProcessBuilder(executable.getPath).start()
    val in = new PrintWriter(process.getOutputStream, false, StandardCharsets.UTF_8)
    val out = new BufferedReader(
      new InputStreamReader(process.getInputStream, StandardCharsets.UTF_8)
    )

    var differences = 0
    try {
      (1 to cases).foreach { _ =>
        val c = piece.generate(random)
        in.println(c.line)
        in.flush()
        val lean = out.readLine()
        if (lean != c.expected) {
          differences += 1
          if (differences <= 5)
            println(
              s"  ${piece.name}: ${c.describe}\n    Scala: ${c.expected}\n    Lean:  $lean"
            )
        }
      }
    } finally {
      in.close()
      process.waitFor()
    }

    differences
  }

  final case class Case(
    line: String,
    expected: String,
    describe: String
  )

  trait Piece {
    def name: String
    def generate(random: Random): Case
  }

  // ---------------------------------------------------------------------------- encoding

  def hex(text: String): String =
    if (text.isEmpty)
      "."
    else
      text.getBytes(StandardCharsets.UTF_8).map(b => f"${b & 0xff}%02x").mkString

  def show(text: String): String =
    text.flatMap { c =>
      if (c >= 0x20 && c < 0x7f)
        c.toString
      else
        f"\\u${c.toInt}%04X"
    }

  def pick[T](
    random: Random,
    values: Seq[T]
  ): T = values(random.nextInt(values.size))

  // a name in a random ASCII case - and now and then one character spelled with a look-alike
  // that ASCII case-insensitivity must not match (the Kelvin sign, the long s)
  def randomCase(
    random: Random,
    name: String
  ): String =
    name.map { c =>
      val r = random.nextInt(20)
      if (r == 0 && (c == 'k' || c == 'K'))
        'K'
      else if (r == 0 && (c == 's' || c == 'S'))
        'ſ'
      else if (random.nextBoolean())
        c.toUpper
      else
        c.toLower
    }

  // ------------------------------------------------------------------------------- pieces

  object QuotedTextPiece extends Piece {
    val name = "defuse"

    private val tagPool =
      Seq("USER_MESSAGE", "ASSISTANT_REPLY", "document", "a.b", "x", "ab", "A:B-1", "K")

    private val spaces = Seq(
      " ",
      "\t",
      "\n",
      "\r",
      "\u000B",
      "\f",
      "\u0085",
      "\u00A0",
      "\u1680",
      "\u2000",
      "\u2007",
      "\u200A",
      "\u200B",
      "\u200D",
      "\u2028",
      "\u2029",
      "\u202F",
      "\u205F",
      "\u2060",
      "\u3000",
      "\uFEFF",
      "\u200E",
      "\u180E"
    )

    private val others = Seq(
      "<",
      "<",
      "<",
      "</",
      ">",
      ">",
      "/",
      "[",
      "]",
      "=",
      "\"",
      "'",
      "x",
      "Z",
      "_",
      "-",
      ".",
      ":",
      "1",
      "é",
      "😀",
      "&lt;",
      "<<",
      ">>",
      "a b"
    )

    def generate(random: Random): Case = {
      val tags = random.shuffle(tagPool).take(1 + random.nextInt(3))
      def someSpaces = (0 until random.nextInt(3)).map(_ => pick(random, spaces)).mkString

      def name = {
        val tag = pick(random, tags ++ tagPool)
        val cut = random.nextInt(tag.length + 3) // now and then a prefix of a name
        randomCase(random, tag.take(cut))
      }

      val text = (1 to random.nextInt(14)).map { _ =>
        random.nextInt(10) match {
          // a tag-like sequence: `<`, spaces, an optional `/`, spaces, a name
          case 0 | 1 | 2 =>
            "<" + someSpaces + (if (random.nextBoolean()) "/" else "") + someSpaces + name
          case 3 | 4 => pick(random, spaces)
          case 5     => name
          case _     => pick(random, others)
        }
      }.mkString

      val expected = hex(QuotedText(tags: _*).defuse(text))
      Case(
        s"defuse ${tags.size} ${tags.map(hex).mkString(" ")} ${hex(text)}",
        expected,
        s"tags ${tags.mkString(",")}, text '${show(text)}'"
      )
    }
  }

  // random text: ASCII (every literal and reserved character, controls), Latin-1, BMP,
  // supplementary characters - and the dot segments now and then
  private val textAlphabet: Seq[String] =
    (0x20 until 0x7f).map(_.toChar.toString) ++
      Seq(
        "\u0000",
        "\t",
        "\n",
        "\u007f",
        "é",
        "ß",
        "\u00A0",
        "€",
        "中",
        "\uFFFD",
        "\uD83D\uDE00",
        "\uD800\uDC00",
        "\\",
        ".",
        ".",
        ".",
        "%",
        "%2E",
        "%2F"
      )

  private def randomText(
    random: Random,
    maxLength: Int
  ): String =
    random.nextInt(8) match {
      case 0 => pick(random, Seq("", ".", "..", "...", "./", "%2E", "%2e%2e"))
      case _ =>
        (0 until random.nextInt(maxLength + 1)).map(_ => pick(random, textAlphabet)).mkString
    }

  object PathSegmentPiece extends Piece {
    val name = "segment"

    def generate(random: Random): Case = {
      val id = randomText(random, 12)
      val expected =
        try hex(PathSegment(id))
        catch {
          case _: IllegalArgumentException => "refused"
        }
      Case(s"segment ${hex(id)}", expected, s"id '${show(id)}'")
    }
  }

  object QuestionNamePiece extends Piece {
    val name = "question"

    def generate(random: Random): Case = {
      val path = (0 until random.nextInt(5)).map { _ =>
        (0 until random.nextInt(5))
          .map(_ => pick(random, Seq("a", "b", ".", ".", "\\", "\\", "[", "]", "x y", "é")))
          .mkString
      }
      Case(
        s"question ${path.size} ${path.map(hex).mkString(" ")}".trim,
        hex(QuestionNames(path)),
        s"path ${path.map(p => s"'${show(p)}'").mkString(", ")}"
      )
    }
  }
}
