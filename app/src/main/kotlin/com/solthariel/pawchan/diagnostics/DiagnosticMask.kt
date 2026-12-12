package com.solthariel.pawchan.diagnostics

/**
 * Маска всего, что попадает в отчёт о сбое и в журнал: класс ошибки и кадры стека остаются, а из текста уходят
 * адреса страниц (остаётся только сайт), cookies и заголовки входа, пароли и ключи, почта, номера тредов, пути к
 * файлам приложения и памяти телефона, IP- и MAC-адреса. Маска второй слой: свои строки журнала и так не пишут
 * адресов, но текст ошибок библиотек и системы мы не выбираем.
 */
internal object DiagnosticMask {
    /** Строка отчёта или журнала целиком. */
    fun text(value: String): String {
        var masked = URL.replace(value) { siteOnly(it) }
        masked = HEADER.replace(masked) { "${it.groupValues[1]}${it.groupValues[2]}$HIDDEN" }
        masked = SECRET.replace(masked) { "${it.groupValues[1]}=$HIDDEN" }
        masked = EMAIL.replace(masked, "$HIDDEN@$HIDDEN")
        masked = THREAD_PATH.replace(masked, "/$CUT")
        masked = THREAD_FIELD.replace(masked) { "${it.groupValues[1]}${it.groupValues[2]}$CUT" }
        masked = APP_DATA.replace(masked, "<app>")
        masked = APK.replace(masked, "<apk>/")
        masked = STORAGE.replace(masked, "<storage>/$CUT")
        masked = IPV4.replace(masked, "x.x.x.x")
        return HEX_GROUPS.replace(masked) { if (hidesDevice(it.value)) "x:x:x:x" else it.value }
    }

    /**
     * Сообщение ошибки: маска и предел длины. Разбор JSON прикладывает к сообщению кусок ответа сервера, а в нём
     * текст постов, поэтому всё после «JSON input:» отрезается.
     */
    fun message(value: String?): String? {
        if (value == null) return null
        val head = value.substringBefore(JSON_INPUT)
        val cut = if (head.length < value.length) "$head[JSON input cut]" else head
        return limit(text(cut), MAX_MESSAGE)
    }

    /** Строка журнала: маска и предел длины, чтобы одна строка не съела весь отчёт. */
    fun line(value: String): String = limit(text(value), MAX_LINE)

    private fun limit(
        value: String,
        max: Int,
    ): String = if (value.length <= max) value else value.take(max) + CUT

    private fun siteOnly(match: MatchResult): String {
        val scheme = match.groupValues[1]
        val host = match.groupValues[2].substringAfterLast('@')
        val rest = match.value.length - scheme.length - SCHEME_MARK.length - match.groupValues[2].length
        return if (rest > 0) "$scheme$SCHEME_MARK$host/$CUT" else "$scheme$SCHEME_MARK$host"
    }

    /** IPv6 и MAC; время «10:47:12» и «Foo::bar» в коде не трогаются. */
    private fun hidesDevice(value: String): Boolean {
        val colons = value.count { it == ':' }
        return colons >= MIN_MAC_COLONS || (colons >= MIN_IPV6_COLONS && "::" in value)
    }

    private val URL =
        Regex("""\b(https?|wss?|ftp|content|file|socks[45]h?)://([^\s/?#"'<>]*)[^\s"'<>]*""", RegexOption.IGNORE_CASE)
    private val HEADER =
        Regex(
            """\b(cookie|set-cookie|authorization|proxy-authorization)(\s*[:=]\s*)[^\r\n]*""",
            RegexOption.IGNORE_CASE,
        )
    private val SECRET =
        Regex(
            """\b(usercode_auth|usercode|passcode_auth|passcode|cf_clearance|__cf_bm|token|password|passwd|""" +
                """pass|pwd|secret|sessionid|session|sid|api_key|key|auth)=([^;&\s"']+)""",
            RegexOption.IGNORE_CASE,
        )
    private val EMAIL = Regex("""[\w.+-]+@[\w-]+(?:\.[\w-]+)+""")
    private val THREAD_PATH = Regex("""/(?:res|thread)/\d+(?:\.html|\.json)?""")
    private val THREAD_FIELD = Regex("""\b(thread|post|num|parent)(\s*[=:]\s*)\d{3,}""", RegexOption.IGNORE_CASE)
    private val APP_DATA = Regex("""/data/(?:user/\d+|data)/[\w.]+""")
    private val APK = Regex("""/data/app/\S*?/(?=lib/|base\.apk|split_)""")

    /** Имя файла может быть с пробелами: путь кончается на двоеточии, кавычке или конце строки. */
    private val STORAGE = Regex("""(?:/storage/[^/\s]+(?:/\d+)?|/sdcard|/mnt/media_rw/[^/\s]+)/[^\r\n:"']*""")
    private val IPV4 = Regex("""(?<![\w.])(?:\d{1,3}\.){3}\d{1,3}(?![\w.])""")
    private val HEX_GROUPS = Regex("""(?<![\w:.])[0-9A-Fa-f]{0,4}(?::[0-9A-Fa-f]{0,4}){2,7}(?![\w:])""")

    private const val HIDDEN = "***"
    private const val CUT = "…"
    private const val SCHEME_MARK = "://"
    private const val JSON_INPUT = "JSON input:"
    private const val MAX_MESSAGE = 300
    private const val MAX_LINE = 500
    private const val MIN_MAC_COLONS = 5
    private const val MIN_IPV6_COLONS = 3
}
