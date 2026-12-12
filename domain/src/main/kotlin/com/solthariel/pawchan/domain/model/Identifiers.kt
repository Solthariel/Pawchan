package com.solthariel.pawchan.domain.model

@JvmInline
value class SiteId private constructor(
    val value: String,
) {
    companion object {
        fun parse(raw: String): SiteId? = normalizeSegment(raw)?.let(::SiteId)
    }
}

@JvmInline
value class BoardId private constructor(
    val value: String,
) {
    companion object {
        fun parse(raw: String): BoardId? = normalizeSegment(raw)?.let(::BoardId)
    }
}

@JvmInline
value class ThreadId private constructor(
    val value: Long,
) {
    companion object {
        fun parse(raw: Long): ThreadId? = raw.takeIf { it > 0L }?.let(::ThreadId)
    }
}

@JvmInline
value class PostId private constructor(
    val value: Long,
) {
    companion object {
        fun parse(raw: Long): PostId? = raw.takeIf { it > 0L }?.let(::PostId)
    }
}

@JvmInline
value class AttachmentId private constructor(
    val value: String,
) {
    companion object {
        fun parse(raw: String): AttachmentId? = raw.trim().takeIf(String::isNotEmpty)?.let(::AttachmentId)
    }
}

@JvmInline
value class ByteSize private constructor(
    val value: Long,
) {
    companion object {
        fun parse(raw: Long): ByteSize? = raw.takeIf { it >= 0L }?.let(::ByteSize)
    }
}

@JvmInline
value class RemoteUrl private constructor(
    val value: String,
) {
    companion object {
        fun parse(raw: String): RemoteUrl? {
            val normalized = raw.trim()
            return normalized.takeIf { it.startsWith(HTTPS_PREFIX) }?.let(::RemoteUrl)
        }
    }
}

/**
 * Адрес, который уходит в системный браузер ровно как написан: http или https, без запросов самого приложения.
 * Схема читается без учёта регистра и хранится строчными буквами; `javascript:`, `intent:`, `file:` и подобные
 * не проходят. Приложение само грузит только [RemoteUrl] (https).
 */
@JvmInline
value class WebUrl private constructor(
    val value: String,
) {
    companion object {
        fun parse(raw: String): WebUrl? {
            val text = raw.trim()
            val scheme = WEB_SCHEMES.firstOrNull { text.startsWith(it, ignoreCase = true) } ?: return null
            val rest = text.substring(scheme.length)
            val usable = rest.any(Char::isLetterOrDigit) && rest.none { it.isWhitespace() || it.isISOControl() }
            return if (usable) WebUrl(scheme + rest) else null
        }
    }
}

private fun normalizeSegment(raw: String): String? {
    val normalized = raw.trim().lowercase()
    return normalized.takeIf { value ->
        value.isNotEmpty() &&
            value.all { character ->
                character.isLetterOrDigit() || character == '_' || character == '-'
            }
    }
}

private const val HTTPS_PREFIX = "https://"
private val WEB_SCHEMES = listOf(HTTPS_PREFIX, "http://")
