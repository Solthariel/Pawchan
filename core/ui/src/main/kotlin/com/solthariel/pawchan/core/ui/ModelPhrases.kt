package com.solthariel.pawchan.core.ui

import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes

/** Фразы с числом, которые код собирает без доступа к ресурсам: «5 мин назад», «3 ответа». Только для показа. */
internal fun Resources.modelPhrase(text: String): String? =
    phraseRules.firstNotNullOfOrNull { rule ->
        rule.render(this, text)
    }

private class PhraseRule(
    pattern: String,
    @param:StringRes private val string: Int = 0,
    @param:PluralsRes private val plural: Int = 0,
) {
    val regex = Regex(pattern)

    fun render(
        resources: Resources,
        text: String,
    ): String? = regex.matchEntire(text)?.let { match -> format(resources, match.groupValues.drop(1)) }

    private fun format(
        resources: Resources,
        groups: List<String>,
    ): String? =
        if (plural == 0) {
            formatted(resources, groups)
        } else {
            groups.first().toIntOrNull()?.let { count -> resources.getQuantityString(plural, count, count) }
        }

    /** A phrase captures up to three values; each is passed on separately, without copying an array. */
    private fun formatted(
        resources: Resources,
        groups: List<String>,
    ): String? =
        when (groups.size) {
            0 -> null
            1 -> resources.getString(string, groups[0])
            2 -> resources.getString(string, groups[0], groups[1])
            else -> resources.getString(string, groups[0], groups[1], groups[2])
        }
}

private val phraseRules =
    listOf(
        PhraseRule("""(\d+) мин назад""", string = R.string.model_age_minutes),
        PhraseRule("""(\d+) ч назад""", string = R.string.model_age_hours),
        PhraseRule("""(\d+) дн назад""", string = R.string.model_age_days),
        PhraseRule("""(\d+) нед назад""", string = R.string.model_age_weeks),
        PhraseRule("""(\d+) мес назад""", string = R.string.model_age_months),
        PhraseRule("""(\d+) (?:год|года|лет) назад""", plural = R.plurals.model_age_years),
        PhraseRule("""(\d+) мин""", string = R.string.model_duration_minutes),
        PhraseRule("""(\d+) ч (\d+) мин""", string = R.string.model_duration_hours_minutes),
        PhraseRule("""(\d+) (?:ответ|ответа|ответов)""", plural = R.plurals.model_replies),
        PhraseRule("""(\d+) (?:новое|новых)""", plural = R.plurals.model_new_posts),
        PhraseRule(
            """(\d+) (?:новое сообщение|новых сообщения|новых сообщений)""",
            plural = R.plurals.model_new_messages,
        ),
        PhraseRule("""(\d+) (?:удалён|удалено)""", plural = R.plurals.model_deleted_posts),
        PhraseRule("""Пост #(\d+)""", string = R.string.model_hidden_post),
        PhraseRule("""Пост #(\d+) и ответы на него""", string = R.string.model_hidden_post_and_replies),
        PhraseRule("""Имя: (.+)""", string = R.string.model_hidden_name),
        PhraseRule("""Похожие на «(.+)»""", string = R.string.model_hidden_similar),
        PhraseRule("""Отсутствует поле (.+)""", string = R.string.model_missing_field),
        PhraseRule("""Ошибка (\d+): (.+)""", string = R.string.model_error_code),
        PhraseRule("""Ответов: (\d+) из (\d+)""", string = R.string.model_mirror_replies),
        PhraseRule("""Доступны (\d+) из (\d+) — проверено в (.+)""", string = R.string.model_mirror_available),
        PhraseRule("""файлы (\d+)/(\d+)""", string = R.string.model_copy_files),
        PhraseRule("""Ответов: (\d+)""", string = R.string.model_replies_label),
        PhraseRule("""([\d.,]+) кГц""", string = R.string.model_unit_khz),
        PhraseRule("""([\d.,]+) Мбит/с""", string = R.string.model_unit_mbps),
        PhraseRule("""(\d+) кбит/с""", string = R.string.model_unit_kbps),
        PhraseRule("""(\d+) бит""", string = R.string.model_unit_bits),
        PhraseRule("""(\d+) мс""", string = R.string.model_unit_ms),
    )
