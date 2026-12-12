package com.solthariel.pawchan.catalog

import com.solthariel.pawchan.domain.filter.ContentFilterEngine
import com.solthariel.pawchan.domain.filter.withoutMatches
import com.solthariel.pawchan.domain.model.PostDocument

/**
 * Точечные правила в каталоге только режут показанный текст карточки: тему и начало ОП-поста, тем же аккуратным
 * вырезом, что и в треде. Карточка не скрывается, даже если текста не осталось: картинка и счётчики на месте.
 * Поиск, теги и правила целого треда по-прежнему смотрят на исходный текст.
 */
internal fun CatalogThreadUi.withPointCut(engine: ContentFilterEngine): CatalogThreadUi {
    val cut = { text: String -> engine.pointMatch(address.board, text, true, id)?.let { text.cutOut(it.ranges) } }
    val preview = cut(content.text.preview)
    val shownSubject = content.displaySubject?.let(cut)
    if (preview == null && shownSubject == null) return this
    return copy(
        content =
            content.copy(
                text = content.text.copy(preview = preview ?: content.text.preview),
                displaySubject = (shownSubject ?: content.displaySubject)?.takeIf { it.isNotBlank() },
            ),
    )
}

/** Тот же вырез, что у поста в треде: без осиротевших пробелов, знаков и пустых строк у краёв. */
internal fun String.cutOut(ranges: List<IntRange>): String = PostDocument.plain(this).withoutMatches(ranges).plainText
