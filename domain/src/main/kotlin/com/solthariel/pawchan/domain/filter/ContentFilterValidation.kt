package com.solthariel.pawchan.domain.filter

import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

/**
 * A record is judged by its text alone. An expression that ran away is a state of this launch, so it is
 * reported here and never by [contentFilterRecordValidationError].
 */
fun contentFilterValidationError(rule: ContentFilterRule): String? =
    contentFilterRecordValidationError(rule) ?: runawayRegexFilterError(rule)

/** No migration and no execution of previous phrase/regex records. */
fun contentFilterRecordValidationError(rule: ContentFilterRule): String? =
    when {
        !rule.mode.isCurrentFilterMode -> {
            "Старый формат правил больше не поддерживается"
        }

        oversizedFilterCondition(rule) -> {
            "До $MAX_FILTER_VALUES значений/исключений и " +
                "$MAX_FILTER_CONDITION_CHARACTERS символов в условии"
        }

        (!rule.threads && !rule.comments) || rule.fields != ContentFilterFields.EITHER ||
            !rule.targets.catalog || !rule.targets.thread -> {
            "Выберите ОП-посты, комментарии или все посты; проверяются заголовок и текст"
        }

        rule.options.textMatch.boundary == FilterBoundary.PREFIX -> {
            "Выберите совпадение слова целиком или по части"
        }

        rule.options.pointHiding && rule.mode == ContentFilterMode.ALL_TERMS -> {
            "Точечное скрытие не работает в режиме «Все условия»: вырезать нечего, пока совпали не все"
        }

        else -> {
            conditionTextError(rule)
        }
    }

private fun conditionTextError(rule: ContentFilterRule): String? =
    when {
        rule.mode == ContentFilterMode.JAVA_REGEX -> {
            regexFilterError(rule)
        }

        rule.mode == ContentFilterMode.PHRASE && rule.values.size != 1 -> {
            "Введите одну фразу"
        }

        rule.values.isEmpty() || rule.conditionGroups().any { it.isEmpty() || it.any(String::isBlank) } -> {
            "Условие пустое"
        }

        else -> {
            null
        }
    }

private fun regexFilterError(rule: ContentFilterRule): String? {
    val expressions = rule.regexExpressions()
    return when {
        expressions.isEmpty() -> "Условие пустое"
        expressions.any(::brokenRegex) -> "Ошибка в регулярном выражении"
        else -> null
    }
}

private fun brokenRegex(expression: String): Boolean =
    try {
        Pattern.compile(expression, REGEX_FILTER_FLAGS)
        false
    } catch (_: PatternSyntaxException) {
        true
    }

/** Skipped until restart; the editor says why, so the rule does not just silently stop working. */
private fun runawayRegexFilterError(rule: ContentFilterRule): String? =
    if (rule.mode == ContentFilterMode.JAVA_REGEX && RegexFilterWatchdog.isRunaway(rule.regexKey())) {
        "Выражение искало слишком долго и отключено до перезапуска. Упростите его"
    } else {
        null
    }
