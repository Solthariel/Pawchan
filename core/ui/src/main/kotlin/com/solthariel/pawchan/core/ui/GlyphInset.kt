package com.solthariel.pawchan.core.ui

/**
 * Пустое поле слева и справа от нарисованного значка внутри клетки 24 dp, в dp. Таблица считается по рисункам
 * значков (`scripts/icon_insets.py`): шеврон занимает 10 dp из 24, «ещё» 4 dp, а домик 16 dp. Край окна выравнивается
 * по нарисованному краю, а не по клетке.
 */
internal data class GlyphInset(
    val start: Float,
    val end: Float,
)

internal fun UiIconKind.glyphInset(): GlyphInset = GLYPH_INSETS.getValue(this)

/** Значок, поле слева, поле справа (dp). */
private val GLYPH_TABLE =
    listOf(
        "SEARCH 3.0 3.4",
        "WRITE 3.0 1.0",
        "BACK 4.4 4.0",
        "UP 6.4 6.4",
        "DOWN 6.4 6.4",
        "REFRESH 4.0 4.0",
        "MORE 10.0 10.0",
        "MENU 3.0 3.0",
        "GRID 3.0 3.0",
        "DOCUMENT 4.0 4.0",
        "BOOKMARK 5.0 5.0",
        "CLOSE 5.4 5.4",
        "SETTINGS 2.5 2.5",
        "PIN 6.0 6.0",
        "LOCK 4.0 4.0",
        "MEDIA_MULTIPLE 2.0 2.0",
        "INFINITY 4.0 4.0",
        "SAVE 4.0 4.0",
        "PLAY 8.0 5.9",
        "VIDEO_PREVIEW_PLAY 8.0 5.9",
        "PAUSE 5.0 5.0",
        "PREVIOUS 5.5 5.5",
        "NEXT 5.5 5.5",
        "ROTATE 0.0 0.0",
        "VOLUME_ON 3.0 3.0",
        "VOLUME_OFF 1.8 3.0",
        "PIP 2.0 2.0",
        "MAIL 2.0 2.0",
        "BANNED 2.0 2.0",
        "WARNING 1.7 1.7",
        "EXPAND 3.0 3.0",
        "LINK 2.0 2.0",
        "STAR 3.4 3.4",
        "CHECK 4.2 4.3",
        "TUNE 3.0 3.0",
        "PALETTE 2.0 2.0",
        "CHAT 2.0 2.0",
        "IMAGE 3.0 3.0",
        "FILTER 4.0 4.0",
        "GLOBE 2.0 2.0",
        "PUBLIC 2.0 2.0",
        "CLEANING 3.0 3.0",
        "INFO 2.0 2.0",
        "ADD 5.0 5.0",
        "VIDEO 2.0 2.0",
        "CHECK_BOX 3.0 3.0",
        "PERSON 4.0 4.0",
        "SAGE 4.4 4.4",
        "BOOKMARK_ADD 5.0 3.0",
        "SEND 3.0 3.6",
        "STORAGE 3.0 3.0",
        "FORUM 2.0 2.0",
        "REPLY 3.4 3.0",
        "QUOTE 4.0 3.0",
        "COPY 3.0 4.0",
        "SHARE 3.0 3.0",
        "DELETE 4.0 4.0",
        "HIDE 1.2 1.2",
        "SHOW 1.3 1.3",
        "SELECT_ALL 3.0 3.0",
        "ARCHIVE 3.0 3.0",
        "HISTORY 3.0 3.0",
        "HOME 4.0 4.0",
        "TAG 3.2 3.2",
        "CLEAR_FORMAT 1.8 3.2",
        "UPLOAD 4.0 4.0",
        "CODE 2.4 2.4",
        "CHART 4.0 4.0",
        "STAR_FILLED 3.4 3.4",
        "BOOKMARK_FILLED 5.0 5.0",
    )

private val GLYPH_INSETS: Map<UiIconKind, GlyphInset> =
    GLYPH_TABLE.associate { line ->
        val (name, start, end) = line.split(' ')
        UiIconKind.valueOf(name) to GlyphInset(start.toFloat(), end.toFloat())
    }
