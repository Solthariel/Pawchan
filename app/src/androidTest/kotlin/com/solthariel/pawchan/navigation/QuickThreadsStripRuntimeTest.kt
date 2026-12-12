package com.solthariel.pawchan.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.navigation.chrome.AppBottomActions
import com.solthariel.pawchan.navigation.chrome.AppBottomBar
import com.solthariel.pawchan.navigation.chrome.AppBottomDestination
import com.solthariel.pawchan.navigation.chrome.LocalBottomBarTransparency
import com.solthariel.pawchan.navigation.chrome.LocalQuickThreads
import com.solthariel.pawchan.navigation.chrome.LocalQuickThreadsOrder
import com.solthariel.pawchan.navigation.chrome.QUICK_COUNT_SIZE
import com.solthariel.pawchan.navigation.chrome.QUICK_THREADS_EXTRA_INSET
import com.solthariel.pawchan.navigation.chrome.QUICK_THREADS_STRIP_HEIGHT
import com.solthariel.pawchan.navigation.chrome.QUICK_THREADS_TAG
import com.solthariel.pawchan.navigation.chrome.QUICK_THREAD_CELL
import com.solthariel.pawchan.navigation.chrome.QUICK_THREAD_COUNT_TAG
import com.solthariel.pawchan.navigation.chrome.QUICK_THREAD_GAP
import com.solthariel.pawchan.navigation.chrome.QUICK_THREAD_SIZE
import com.solthariel.pawchan.navigation.chrome.QUICK_THREAD_TAG
import com.solthariel.pawchan.navigation.chrome.QuickThread
import com.solthariel.pawchan.navigation.chrome.QuickThreadsActions
import com.solthariel.pawchan.navigation.chrome.QuickThreadsInput
import com.solthariel.pawchan.navigation.chrome.QuickThreadsLook
import com.solthariel.pawchan.navigation.chrome.QuickThreadsOrder
import com.solthariel.pawchan.threads.THREADS_ROW_START
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

/** Полоска быстрых вкладок как верхний этаж нижней панели: края, зазоры, высота, число, фон, нажатие и меню. */
class QuickThreadsStripRuntimeTest {
    @get:Rule
    val compose = createComposeRule()

    private var density = Density(1f)
    private val bottomActions = AppBottomActions({}, {}, {}, {}, {})

    private val opened = mutableListOf<ThreadAddress>()
    private val closed = mutableListOf<ThreadAddress>()
    private val favoriteChanges = mutableListOf<Pair<ThreadAddress, Boolean>>()
    private var favorite = false

    private val actions =
        QuickThreadsActions(
            open = { opened += it },
            close = { closed += it },
            copyLink = {},
            isFavorite = { favorite },
            setFavorite = { thread, value ->
                favoriteChanges += thread.address to value
                true
            },
        )

    private fun thread(id: Long) = QuickThread(defaultThreadAddress(id), "Тред $id")

    private fun input(
        count: Int,
        counters: Map<ThreadAddress, Int> = emptyMap(),
        current: ThreadAddress? = null,
    ) = QuickThreadsInput(
        pages = (1L..count).map(::thread).reversed(),
        favorites = emptyList(),
        favoritesFirst = false,
        current = current,
        counters = counters,
        look = QuickThreadsLook(null, emptyMap()),
        actions = actions,
    )

    private fun show(
        quick: MutableState<QuickThreadsInput?>,
        transparency: MutableIntState = mutableIntStateOf(20),
    ) {
        compose.setContent {
            density = LocalDensity.current
            MaterialTheme(colorScheme = lightColorScheme(surface = Color.Black, surfaceVariant = Color.Black)) {
                CompositionLocalProvider(
                    LocalBottomBarTransparency provides transparency.intValue,
                    LocalQuickThreads provides quick.value,
                    LocalQuickThreadsOrder provides QuickThreadsOrder(),
                ) {
                    Box(Modifier.width(HOST_WIDTH.dp).background(Color.White).testTag(HOST)) {
                        AppBottomBar(bottomActions, AppBottomDestination.CATALOG)
                    }
                }
            }
        }
    }

    private fun px(value: Dp): Float = with(density) { value.toPx() }

    private fun bounds(tag: String): Rect = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun tiles(): List<Rect> =
        compose
            .onAllNodesWithTag(QUICK_THREAD_TAG, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .map { it.boundsInRoot }
            .sortedBy { it.left }

    @Test
    fun iconsStandFromTheListPreviewEdgeToTheRightWithOneEqualGapAndNeverPastTheListEdge() {
        show(mutableStateOf(input(10)))
        val host = bounds(HOST)
        val tiles = tiles()
        assertTrue(tiles.size >= 3)
        assertEquals(host.left + px(THREADS_ROW_START), tiles.first().left, TOLERANCE)
        val gaps = tiles.zipWithNext { first, second -> second.left - first.right }
        gaps.forEach { assertEquals(px(QUICK_THREAD_GAP), it, TOLERANCE) }
        // Ряд не растянут до края: правее последнего значка остаётся пустое место, но не дальше края списка.
        assertTrue(tiles.last().right <= host.right - px(THREADS_ROW_START) + TOLERANCE)
        assertTrue(host.right - px(THREADS_ROW_START) - tiles.last().right < px(QUICK_THREAD_CELL) + TOLERANCE)
    }

    @Test
    fun iconsHaveThePreviewSizeAndStandAtTheTopOfTheStripWithASmallPadding() {
        show(mutableStateOf(input(5)))
        val strip = bounds(QUICK_THREADS_TAG)
        assertEquals(px(QUICK_THREADS_STRIP_HEIGHT), strip.height, TOLERANCE)
        tiles().forEach {
            assertEquals(px(QUICK_THREAD_SIZE), it.height, TOLERANCE)
            assertEquals(px(QUICK_THREAD_SIZE), it.width, TOLERANCE)
            assertEquals(strip.top + px(4.dp), it.top, TOLERANCE)
        }
    }

    @Test
    fun theWholeCellOfIconAndGapIsTheTouchTargetAndTapOpensTheThread() {
        show(mutableStateOf(input(3)))
        val cell = compose.onNodeWithContentDescription("Тред 2").fetchSemanticsNode().boundsInRoot
        assertEquals(px(QUICK_THREAD_CELL), cell.width, TOLERANCE)
        assertEquals(px(QUICK_THREADS_STRIP_HEIGHT), cell.height, TOLERANCE)
        compose.onNodeWithContentDescription("Тред 2").performClick()
        compose.runOnIdle { assertEquals(listOf(defaultThreadAddress(2)), opened) }
    }

    @Test
    fun thePanelGrowsByTheStripAndGoesBackWhenItIsSwitchedOff() {
        val quick = mutableStateOf<QuickThreadsInput?>(null)
        show(quick)
        val plain = bounds(HOST).height
        compose.onNodeWithTag(QUICK_THREADS_TAG).assertDoesNotExist()
        compose.runOnIdle { quick.value = input(4) }
        compose.onNodeWithTag(QUICK_THREADS_TAG).assertExists()
        compose.onNodeWithContentDescription("Каталог").assertExists()
        assertEquals(plain + px(QUICK_THREADS_EXTRA_INSET), bounds(HOST).height, TOLERANCE)
        compose.runOnIdle { quick.value = null }
        compose.onNodeWithTag(QUICK_THREADS_TAG).assertDoesNotExist()
        assertEquals(plain, bounds(HOST).height, TOLERANCE)
    }

    @Test
    fun theNumberStraddlesTheIconEdgeAndTheOpenThreadKeepsItsNumberUntilRead() {
        val first = defaultThreadAddress(1)
        val second = defaultThreadAddress(2)
        show(mutableStateOf(input(3, mapOf(first to 7, second to 5), current = second)))
        compose.onAllNodesWithTag(QUICK_THREAD_COUNT_TAG, useUnmergedTree = true).assertCountEquals(2)
        compose.onNodeWithText("7", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("5", useUnmergedTree = true).assertExists()
        val cell = compose.onNodeWithContentDescription("Тред 1").fetchSemanticsNode().boundsInRoot
        val tile = tiles().first { abs(it.center.x - cell.center.x) < TOLERANCE }
        val count =
            compose
                .onAllNodesWithTag(QUICK_THREAD_COUNT_TAG, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .map { it.boundsInRoot }
                .first { abs(it.center.x - tile.center.x) < TOLERANCE }
        assertEquals(tile.center.x, count.center.x, TOLERANCE)
        assertEquals(tile.bottom, count.center.y, TOLERANCE)
        assertEquals(px(QUICK_COUNT_SIZE), count.height, TOLERANCE)
        assertTrue(count.top < tile.bottom && count.bottom > tile.bottom)
    }

    @Test
    fun theNumberPlateIsSemiTransparentAndStaysSoWhenTheBarIsFullyTransparent() {
        val transparency = mutableIntStateOf(100)
        val first = defaultThreadAddress(1)
        show(mutableStateOf(input(3, mapOf(first to 7))), transparency)
        val host = bounds(HOST)
        val count =
            compose
                .onNodeWithTag(QUICK_THREAD_COUNT_TAG, useUnmergedTree = true)
                .fetchSemanticsNode()
                .boundsInRoot
        val pixels = compose.onNodeWithTag(HOST).captureToImage().toPixelMap()
        // Край подложки без цифры: слева внутри её границ, у самого края, на белом фоне хоста.
        val x = (count.left - host.left + 1).roundToInt()
        val y = (count.center.y - host.top).roundToInt()
        val red = pixels[x, y].red
        assertTrue("plate must show up over the bar: $red", red < 1f - PLATE_MIN_COVER)
        assertTrue("plate must stay see-through: $red", red > PLATE_MIN_SEE_THROUGH)
    }

    @Test
    fun longPressOpensTheMenuWithCloseFavoritesAndLinkForAnOpenPage() {
        favorite = false
        show(mutableStateOf(input(3)))
        compose.onNodeWithContentDescription("Тред 2").performTouchInput { longClick() }
        compose.onNodeWithText("Тред 2").assertExists()
        compose.onNodeWithText("Закрыть").assertExists()
        compose.onNodeWithText("В избранное").assertExists()
        compose.onNodeWithText("Копировать ссылку").assertExists()
        compose.runOnIdle { assertTrue(opened.isEmpty()) }
        compose.onNodeWithText("Закрыть").performClick()
        compose.runOnIdle { assertEquals(listOf(defaultThreadAddress(2)), closed) }
    }

    @Test
    fun theMenuOfAFavoriteOffersToRemoveItAndTheThreadOnTheScreenCannotBeClosed() {
        favorite = true
        val current = defaultThreadAddress(2)
        show(mutableStateOf(input(3, current = current)))
        compose.onNodeWithContentDescription("Тред 2").performTouchInput { longClick() }
        compose.onNodeWithText("Закрыть").assertDoesNotExist()
        compose.onNodeWithText("В избранное").assertDoesNotExist()
        compose.onNodeWithText("Убрать из избранного").assertExists()
        compose.onNodeWithText("Убрать из избранного").performClick()
        compose.runOnIdle { assertEquals(listOf(current to false), favoriteChanges) }
    }

    @Test
    fun theStripPaintsNothingOfItsOwnAndSharesTheBarSurfaceWithoutASeam() {
        val transparency = mutableIntStateOf(0)
        show(mutableStateOf(input(5)), transparency)
        listOf(0, 40, 100).forEach { percent ->
            compose.runOnIdle { transparency.intValue = percent }
            val host = bounds(HOST)
            val strip = bounds(QUICK_THREADS_TAG)
            val tiles = tiles()
            val pixels = compose.onNodeWithTag(HOST).captureToImage().toPixelMap()
            val gapX = ((tiles[0].right + tiles[1].left) / 2 - host.left).roundToInt()
            val middle = ((strip.top + strip.bottom) / 2 - host.top).roundToInt()
            assertEquals(percent / 100f, pixels[gapX, middle].red, PIXEL_TOLERANCE)
            val seam = (strip.bottom - host.top).roundToInt()
            val above = pixels[EDGE_PIXEL, seam - 1].red
            val below = pixels[EDGE_PIXEL, seam + 1].red
            assertEquals(above, below, PIXEL_TOLERANCE)
        }
    }

    private companion object {
        const val HOST = "quick-host"
        const val HOST_WIDTH = 360
        const val TOLERANCE = 1.5f
        const val PIXEL_TOLERANCE = 0.03f
        const val PLATE_MIN_COVER = 0.2f
        const val PLATE_MIN_SEE_THROUGH = 0.05f
        const val EDGE_PIXEL = 1
    }
}
