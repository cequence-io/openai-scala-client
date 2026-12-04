package io.cequence.openaiscala.domain

import io.cequence.wsclient.domain.EnumValue

sealed trait Content

case class TextContent(
  text: String
) extends Content

/**
 * An image part of a user message - a URL or a base64 data URL.
 *
 * @param detail
 *   How closely the model looks at it (since 2.1.0): OpenAI's chat completions
 *   (`image_url.detail`) and Responses API (`detail`) take it; the other providers ignore it.
 */
case class ImageURLContent(
  url: String,
  detail: Option[ImageDetail] = None
) extends Content

/** The detail level of an image input (OpenAI's `auto` / `low` / `high`). */
sealed trait ImageDetail extends EnumValue

object ImageDetail {
  case object auto extends ImageDetail
  case object low extends ImageDetail
  case object high extends ImageDetail

  def values: Seq[ImageDetail] = Seq(auto, low, high)
}

/**
 * A file input part of a user message (e.g. a PDF).
 *
 * Exactly one of `fileId` or `fileData` should be set. `fileId` references a file already
 * uploaded via the Files API; `fileData` carries inline base64-encoded bytes (a data URL or
 * raw base64 depending on the provider — for OpenAI a data URL like
 * `data:application/pdf;base64,...` is expected). `filename` is required when sending
 * `fileData`.
 */
case class FileContent(
  fileId: Option[String] = None,
  fileData: Option[String] = None,
  filename: Option[String] = None
) extends Content
