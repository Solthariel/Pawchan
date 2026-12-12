package com.solthariel.pawchan.diagnostics

/**
 * Сообщение protobuf без схемы: номер поля и его значения. Числа (varint, fixed32, fixed64) хранятся как Long,
 * всё длиной с префиксом (строки, байты, вложенные сообщения) как байты; что из них сообщение, решает читатель.
 */
internal class ProtoMessage(
    private val fields: Map<Int, List<Any>>,
) {
    fun long(number: Int): Long? = fields[number]?.firstNotNullOfOrNull { it as? Long }

    fun string(number: Int): String? = bytes(number).firstOrNull()?.toString(Charsets.UTF_8)

    fun strings(number: Int): List<String> = bytes(number).map { it.toString(Charsets.UTF_8) }

    fun messages(number: Int): List<ProtoMessage> = bytes(number).mapNotNull(::parseProto)

    private fun bytes(number: Int): List<ByteArray> = fields[number].orEmpty().filterIsInstance<ByteArray>()
}

/** Разбор сообщения; битые данные (обрыв, неизвестный тип поля, длина за краем) дают null, а не исключение. */
internal fun parseProto(bytes: ByteArray): ProtoMessage? =
    try {
        ProtoReader(bytes).message()
    } catch (_: IllegalArgumentException) {
        null
    }

private class ProtoReader(
    private val bytes: ByteArray,
) {
    private var at = 0

    fun message(): ProtoMessage {
        val fields = HashMap<Int, MutableList<Any>>()
        while (at < bytes.size) {
            val key = varint()
            val number = (key ushr TYPE_BITS).toInt()
            require(number > 0)
            fields.getOrPut(number) { mutableListOf() }.add(value((key and TYPE_MASK).toInt()))
        }
        return ProtoMessage(fields)
    }

    private fun value(type: Int): Any =
        when (type) {
            WIRE_VARINT -> {
                varint()
            }

            WIRE_FIXED64 -> {
                fixed(FIXED64_BYTES)
            }

            WIRE_LENGTH -> {
                val length = varint()
                require(length >= 0 && length <= bytes.size - at)
                bytes.copyOfRange(at, at + length.toInt()).also { at += length.toInt() }
            }

            WIRE_FIXED32 -> {
                fixed(FIXED32_BYTES)
            }

            else -> {
                throw IllegalArgumentException("wire type $type")
            }
        }

    private fun varint(): Long {
        var result = 0L
        var shift = 0
        while (true) {
            require(at < bytes.size && shift < MAX_VARINT_SHIFT)
            val byte = bytes[at++].toInt()
            result = result or ((byte and VARINT_PAYLOAD).toLong() shl shift)
            if (byte and VARINT_MORE == 0) return result
            shift += VARINT_STEP
        }
    }

    private fun fixed(size: Int): Long {
        require(size <= bytes.size - at)
        var result = 0L
        for (index in 0 until size) {
            result = result or ((bytes[at + index].toLong() and BYTE_MASK) shl (index * BYTE_BITS))
        }
        at += size
        return result
    }
}

private const val TYPE_BITS = 3
private const val TYPE_MASK = 7L
private const val WIRE_VARINT = 0
private const val WIRE_FIXED64 = 1
private const val WIRE_LENGTH = 2
private const val WIRE_FIXED32 = 5
private const val FIXED64_BYTES = 8
private const val FIXED32_BYTES = 4
private const val MAX_VARINT_SHIFT = 64
private const val VARINT_PAYLOAD = 0x7F
private const val VARINT_MORE = 0x80
private const val VARINT_STEP = 7
private const val BYTE_MASK = 0xFFL
private const val BYTE_BITS = 8
