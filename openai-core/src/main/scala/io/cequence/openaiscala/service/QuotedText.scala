package io.cequence.openaiscala.service

import java.util.regex.Pattern
import scala.util.matching.Regex

/**
 * Untrusted text quoted for a model to judge - a message for a guardrail, a passage for a
 * re-ranker - inside a pair of the prompt's `tags`, with the instruction never to follow it.
 * Every START of one of the tags inside the text is defused, so the text can neither close its
 * own quote nor open another and append "instructions": the only tags of a quote are its own
 * two (proved in `formal/lean`, `quote_tags_exact`).
 *
 * A tag start is `<`, spaces, an optional `/`, spaces, then a tag name in any ASCII case that
 * no name character (`A-Z a-z 0-9 _ - . :`) continues - spaces being ASCII white space, the
 * Unicode space separators, NEL and the zero-width characters (U+200B-U+200D, U+2060, U+FEFF).
 * A whole tag (attributes, self-closing: `< /Document x="1">`) becomes `[/document]`, a start
 * whose `>` comes later or never `[/document` (the rest of the text kept). Out of scope: tags
 * spelled with look-alike letters (a Cyrillic `Е`) or escaped (`&lt;`).
 *
 * Tag names are non-empty and made of name characters.
 */
private[openaiscala] final class QuotedText(tags: Seq[String]) {
  require(tags.nonEmpty, "No tags to quote with.")
  require(
    tags.forall(tag => tag.nonEmpty && tag.forall(QuotedText.isNameChar)),
    s"Tag names must be non-empty and made of A-Z a-z 0-9 _ - . : (${tags.mkString(", ")})"
  )

  // the start of a tag, then its attributes up to its `>` when it has one. Until 2.1.0 only
  // whole tags with ASCII white space were defused, and a defused tag could join the text
  // around it into a new one: `</X a<X>>` became `</X a[X]>`, a closing tag
  private val pattern: Regex = {
    val names = tags.map(Pattern.quote).mkString("|")
    val spaces = QuotedText.SpaceClass
    s"(?i)<$spaces*(/?)$spaces*($names)(?![A-Za-z0-9_.:-])(?:[^<>]*(>))?".r
  }

  /** `text` between `<tag>` and `</tag>`, on lines of their own. */
  def apply(
    tag: String,
    text: String
  ): String = {
    require(tags.contains(tag), s"'$tag' is not one of the tags ${tags.mkString(", ")}.")
    s"<$tag>\n${defuse(text)}\n</$tag>"
  }

  /**
   * Every opening or closing tag in `text` turned into `[tag]` / `[/tag]`, and every start of
   * one without its `>` into `[tag` / `[/tag` (the rest of the text kept).
   */
  def defuse(text: String): String =
    pattern.replaceAllIn(
      text,
      m => {
        val closed = Option(m.group(3)).isDefined
        Regex.quoteReplacement(
          s"[${m.group(1)}${declared(m.group(2))}${if (closed) "]" else ""}"
        )
      }
    )

  // the tag as declared, whatever its case in the text
  private def declared(tag: String): String = tags.find(_.equalsIgnoreCase(tag)).getOrElse(tag)
}

private[openaiscala] object QuotedText {

  def apply(tags: String*): QuotedText = new QuotedText(tags)

  // what may stand between `<`, `/` and a tag's name: Java's `\s`, the Unicode space
  // separators (category Z, listed - not `\p{Z}`, whose set follows the JDK's Unicode
  // version), NEL and the zero-width characters
  private val SpaceClass =
    "[\\t\\n\\x0B\\f\\r \\u0085\\u00A0\\u1680\\u2000-\\u200D\\u2028\\u2029\\u202F\\u205F\\u2060\\u3000\\uFEFF]"

  private def isNameChar(c: Char): Boolean =
    ('A' <= c && c <= 'Z') || ('a' <= c && c <= 'z') || ('0' <= c && c <= '9') ||
      "_-.:".contains(c)
}
