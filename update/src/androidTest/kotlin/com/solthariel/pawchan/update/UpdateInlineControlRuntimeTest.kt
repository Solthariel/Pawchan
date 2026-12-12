package com.solthariel.pawchan.update

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class UpdateInlineControlRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun discoveryDownloadProgressAndInstallRemainSeparate() {
        val client = InlineFakeOperations()
        val model = UpdateViewModel(client)
        val controller = UpdatePanelController(model, UpdateConfiguration("https://example.org/feed", 1, "1"))
        compose.setContent { MaterialTheme { UpdateInlineControl(controller) { _, _ -> } } }
        val directNotice = "APK загружается напрямую с GitHub в обход проверок каталога приложений."
        compose.onNodeWithText(directNotice).assertDoesNotExist()
        compose.onNodeWithText("Проверить обновления").performClick()
        compose.onNodeWithText("Проверить обновления").assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithText("Проверить обновления").assert(hasStateDescription("Проверяем обновления…"))
        assertSideSlotStandsBesideTheLabel("Проверить обновления")
        compose.runOnIdle { client.check.complete(client.release to null) }
        compose.onNodeWithText("Скачать обновление").assertIsDisplayed()
        compose.onNodeWithText(directNotice).assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, client.downloadCount) }
        compose.onNodeWithText("Скачать обновление").performClick()
        compose.onNodeWithText("Скачать обновление").assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithText("Скачать обновление").assert(hasStateDescription("Загрузка: 50%"))
        compose.onNodeWithText(directNotice).assertDoesNotExist()
        compose.runOnIdle { client.download.complete(File("verified.apk")) }
        compose.onNodeWithText("Установить обновление").assertIsDisplayed()
    }

    @Test fun theLabelStaysWhereItIsWhileTheCheckRuns() {
        val client = InlineFakeOperations()
        val controller = UpdatePanelController(UpdateViewModel(client), UpdateConfiguration("https://example.org/feed", 1, "1"))
        compose.setContent { MaterialTheme { UpdateInlineControl(controller) { _, _ -> } } }
        val idle = compose.onNodeWithText("Проверить обновления", useUnmergedTree = true).getBoundsInRoot()
        compose.onNodeWithText("Проверить обновления").performClick()
        assertSideSlotStandsBesideTheLabel("Проверить обновления")
        val checking = compose.onNodeWithText("Проверить обновления", useUnmergedTree = true).getBoundsInRoot()
        assertEquals(idle, checking)
        compose.runOnIdle { client.check.complete(client.release to null) }
        compose.onNodeWithText("Скачать обновление").assertIsDisplayed()
    }

    /**
     * Ячейка справа от подписи держит свою ширину и целиком лежит внутри кнопки. Проверяется геометрия в дереве
     * без слияния: ячейка гасит семантику вложенного текста, поэтому проверка видимости ничего бы не показала.
     */
    private fun assertSideSlotStandsBesideTheLabel(label: String) {
        val slot = compose.onNodeWithTag(UPDATE_SIDE_TAG, useUnmergedTree = true).getBoundsInRoot()
        val button = compose.onNodeWithText(label).getBoundsInRoot()
        val text = compose.onNodeWithText(label, useUnmergedTree = true).getBoundsInRoot()
        val where = "slot=$slot button=$button label=$text"
        assertEquals(where, UPDATE_SIDE_SLOT.value, slot.width.value, TOLERANCE)
        assertTrue("the slot has no height: $where", slot.height.value > 0f)
        val inside = slot.left.value >= button.left.value && slot.right.value <= button.right.value + TOLERANCE
        assertTrue("the slot sticks out of the button: $where", inside)
        assertTrue("the slot overlaps the label: $where", slot.left.value >= text.right.value - TOLERANCE)
    }

    @Test fun missingFeedShowsNoticeAndAllowsRetryWithoutDialog() {
        val controller = UpdatePanelController(UpdateViewModel(InlineFakeOperations()), UpdateConfiguration("", 1, "1"))
        compose.setContent {
            MaterialTheme {
                UpdateInlineControl(controller) { message, _ -> if (message != null) Text(message) }
            }
        }
        compose.onNodeWithText("Проверить обновления").performClick()
        compose.onNodeWithText("Адрес сервера обновлений ещё не настроен.").assertIsDisplayed()
        compose.onNodeWithText("Проверить обновления").assertIsDisplayed()
        compose.onNodeWithText("Проверка обновлений").assertDoesNotExist()
    }
}

private const val TOLERANCE = 0.5f

private fun hasStateDescription(expected: String): SemanticsMatcher =
    SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, expected)

private class InlineFakeOperations : UpdateOperations {
    val release =
        UpdatePackage().apply {
            versionCode = 2
            versionName = "2"
        }
    val check = CompletableDeferred<Pair<UpdatePackage, String?>?>()
    val download = CompletableDeferred<File>()
    var downloadCount = 0

    override suspend fun check(): Pair<UpdatePackage, String?>? = check.await()

    override suspend fun download(
        release: UpdatePackage,
        onProgress: (Int) -> Unit,
    ): File {
        downloadCount++
        onProgress(50)
        return download.await()
    }

    override fun close() = Unit
}
