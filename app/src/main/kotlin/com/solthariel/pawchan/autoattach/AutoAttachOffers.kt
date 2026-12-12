package com.solthariel.pawchan.autoattach

/**
 * Предложенный файл: курсор папки двигается, только когда пост с этим файлом ушёл. Файл узнаётся по имени:
 * адрес у картинки из восстановленного черновика другой, имя то же.
 */
internal data class AutoOffer(
    val folder: String,
    val pick: AutoPick,
    val name: String,
) {
    /** Имя файла в черновике совпадает с предложенным; форма дописывает расширение файлу, у которого его не было. */
    fun matches(fileName: String): Boolean = fileName == name || fileName.substringBeforeLast('.') == name
}

/** Предложения по тредам: у каждого треда своё, другой тред его не затирает. */
internal class AutoAttachOffers {
    private val offers = mutableMapOf<String, AutoOffer>()

    /** Треды, где файл уже предлагали и его убрали из формы: до отправки поста второй раз не предлагаем. */
    private val spent = mutableSetOf<String>()

    @Synchronized
    fun put(
        thread: String,
        offer: AutoOffer?,
    ) {
        if (offer == null) offers.remove(thread) else offers[thread] = offer
    }

    /**
     * Новое предложение для треда или `null`, если файл уже предлагали, его убрали из формы и пост не ушёл.
     * Так «Удалить все» и крестик не возвращают ту же картинку, даже когда форма закрывалась и открывалась:
     * отметка живёт здесь, а не в черновике, который её не хранит.
     */
    @Synchronized
    fun offer(
        thread: String,
        folder: String,
        pick: AutoPick,
    ): AutoOffer? {
        if (thread in spent) {
            offers.remove(thread)
            return null
        }
        return AutoOffer(folder, pick, pick.file.name).also { offers[thread] = it }
    }

    /** Файла уже нет в черновике (крестик, замена, сбой чтения): предложение снимается и возвращается. */
    @Synchronized
    fun attached(
        thread: String,
        names: Set<String>,
    ): AutoOffer? {
        val offer = offers[thread]
        if (offer == null || names.any(offer::matches)) return null
        spent += thread
        return offers.remove(thread)
    }

    /** Пост ушёл: предложенный файл возвращается для курсора, отметка «убрали» снимается. */
    @Synchronized
    fun take(thread: String): AutoOffer? {
        spent -= thread
        return offers.remove(thread)
    }
}
