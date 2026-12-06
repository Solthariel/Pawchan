package com.solthariel.pawchan

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.solthariel.pawchan.core.ui.modelLabel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.util.Locale

/** Фразы с числом переводятся по правилам языка; в русском тексте ничего не меняется. */
class ModelPhraseRuntimeTest {
    @get:Rule val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private var source by mutableStateOf("")
    private var language by mutableStateOf(Locale.ENGLISH)
    private var shown = ""

    @Test fun russianPhrasesStayExactlyAsTheCodeBuiltThem() {
        val phrases =
            listOf(
                "5 мин назад",
                "3 ч назад",
                "2 дн назад",
                "1 нед назад",
                "4 мес назад",
                "1 год назад",
                "2 года назад",
                "11 лет назад",
                "21 ответ",
                "3 ответа",
                "7 ответов",
                "1 новое",
                "3 новых",
                "1 новое сообщение",
                "5 новых сообщений",
                "1 удалён",
                "3 удалено",
                "3 новых, 2 ответа, 1 удалён",
                "5 мин",
                "3 ч 5 мин",
                "Пост #123",
                "Имя: Аноним",
                "Ошибка 404: не найдено",
                "Все посты",
                "Неверная капча",
                "файлы 3/5 · в очереди",
                "44.1 кГц",
                "RGB, 8 бит",
                "Ответов: 3 из 5",
            )
        start()
        assertEquals(phrases, phrases.map { translate(it, Locale.forLanguageTag("ru")) })
    }

    @Test fun englishUsesSingularAndPluralForms() {
        start()
        val expected =
            mapOf(
                "5 мин назад" to "5 min ago",
                "2 года назад" to "2 yr ago",
                "1 ответ" to "1 reply",
                "21 ответ" to "21 replies",
                "3 ответа" to "3 replies",
                "3 новых, 2 ответа, 1 удалён" to "3 new, 2 replies, 1 deleted",
                "1 новое сообщение" to "1 new message",
                "3 ч 5 мин" to "3 h 5 min",
            )
        for ((text, english) in expected) assertEquals(english, translate(text, Locale.ENGLISH))
    }

    @Test fun hiddenRuleTitlesAndErrorsAreTranslatedAroundTheirArguments() {
        start()
        val expected =
            mapOf(
                "Пост #123" to "Post #123",
                "Пост #123 и ответы на него" to "Post #123 and replies to it",
                "Имя: Аноним, ещё" to "Name: Аноним, ещё",
                "Похожие на «привет мир»" to "Similar to “привет мир”",
                "Отсутствует поле text" to "Missing field text",
                "Ошибка 429: слишком часто" to "Error 429: слишком часто",
                "Неверная капча" to "Wrong captcha",
                "Все посты" to "All posts",
                "файлы 3/5 · в очереди" to "files 3/5 · queued",
                "Ответов: 3 из 5" to "Replies: 3 of 5",
                "Среднее: 120 мс, Ответов: 3 из 5" to "Average: 120 ms, Replies: 3 of 5",
                "Доступны 4 из 6 — проверено в 12:00:00" to "Available: 4 of 6 — checked at 12:00:00",
                "44.1 кГц" to "44.1 kHz",
                "1.2 Мбит/с" to "1.2 Mbit/s",
                "RGB, 8 бит" to "RGB, 8-bit",
            )
        for ((text, english) in expected) assertEquals(english, translate(text, Locale.ENGLISH))
    }

    @Test fun polishUsesItsFourPluralForms() {
        start()
        val expected = mapOf("1 ответ" to "1 odpowiedź", "3 ответа" to "3 odpowiedzi", "7 ответов" to "7 odpowiedzi")
        for ((text, polish) in expected) assertEquals(polish, translate(text, Locale.forLanguageTag("pl")))
    }

    @Test fun otherTextIsReturnedUnchanged() {
        start()
        for (text in listOf("Ответ получен", "5 мин назад и ещё", "3 ответа,", "")) {
            assertEquals(text, translate(text, Locale.ENGLISH))
        }
    }

    private fun start() {
        compose.setContent {
            val resources =
                remember(language) {
                    val configuration = android.content.res.Configuration(context.resources.configuration)
                    configuration.setLocale(language)
                    context.createConfigurationContext(configuration).resources
                }
            CompositionLocalProvider(LocalResources provides resources) { shown = modelLabel(source) }
        }
    }

    private fun translate(
        text: String,
        locale: Locale,
    ): String {
        compose.runOnIdle {
            source = text
            language = locale
        }
        compose.waitForIdle()
        return shown
    }
}
