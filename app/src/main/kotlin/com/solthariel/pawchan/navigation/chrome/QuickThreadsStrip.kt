package com.solthariel.pawchan.navigation.chrome

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.ui.UiIcon
import com.solthariel.pawchan.core.ui.UiIconKind
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.media.thumbnail.DeferredThumbnail
import com.solthariel.pawchan.media.thumbnail.ThumbnailLoading
import com.solthariel.pawchan.media.visiblePostAttachments
import com.solthariel.pawchan.threads.THREAD_PREVIEW_RADIUS
import com.solthariel.pawchan.threads.ThreadPreviewLoader
import com.solthariel.pawchan.threads.ThreadSourceUi
import kotlinx.coroutines.launch

/** Откуда значки берут картинки: тот же загрузчик превью и тот же кэш, что у списков «Тредов». */
internal class QuickThreadsThumbs(
    val loader: ThreadPreviewLoader,
    val thumbnails: ThumbnailLoading,
)

/** Вид значков: с миниатюрами или, если они выключены в настройках, со значком сайта. */
internal data class QuickThreadsLook(
    val thumbs: QuickThreadsThumbs?,
    val sources: Map<SiteId, ThreadSourceUi>,
)

/**
 * Что полоска делает с тредами: [open] по нажатию, остальное в меню по долгому нажатию. [setFavorite] возвращает
 * false, если не удалось сохранить; ходят они в хранилище, поэтому suspend.
 */
internal class QuickThreadsActions(
    val open: (ThreadAddress) -> Unit,
    val close: (ThreadAddress) -> Unit,
    val copyLink: (ThreadAddress) -> Unit,
    val isFavorite: suspend (ThreadAddress) -> Boolean,
    val setFavorite: suspend (QuickThread, Boolean) -> Boolean,
)

/** Всё, что нужно полоске: кандидаты, тред на экране (если он есть), счётчики новых постов и действия. */
internal data class QuickThreadsInput(
    val pages: List<QuickThread>,
    val favorites: List<QuickThread>,
    val favoritesFirst: Boolean,
    val current: ThreadAddress?,
    val counters: Map<ThreadAddress, Int>,
    val look: QuickThreadsLook,
    val actions: QuickThreadsActions,
)

/** Задаётся один раз над всей навигацией: полоска стоит в нижней панели на каждом экране, где есть панель. */
internal val LocalQuickThreads = compositionLocalOf<QuickThreadsInput?> { null }

/**
 * Полоска внутри нижней панели, её верхний этаж: фон и прозрачность общие, потому что рисует их сама панель, а
 * сама полоска ничего не закрашивает. Значки такого же размера, как превью в списке тредов, идут слева, первый на
 * одной линии с превью списка, зазоры одинаковые. Без прокрутки: сколько целых помещается, столько и стоит.
 * Нажатие открывает тред, долгое нажатие даёт меню; нажимается вся ячейка: значок плюс зазор вокруг него.
 */
@Composable
internal fun QuickThreadsStrip(
    input: QuickThreadsInput,
    modifier: Modifier = Modifier,
) {
    val order = LocalQuickThreadsOrder.current
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf<QuickThreadsMenuTarget?>(null) }
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(QUICK_THREADS_STRIP_HEIGHT)
            .padding(
                start = QUICK_THREADS_START - QUICK_THREAD_GAP / 2,
                end = (QUICK_THREADS_END - QUICK_THREAD_GAP / 2).coerceAtLeast(0.dp),
            ).testTag(QUICK_THREADS_TAG),
    ) {
        val limit = quickThreadsLimit(maxWidth)
        val slots = quickThreadSlots(input.pages, input.favorites, input.favoritesFirst, limit, order)
        Row(Modifier.fillMaxSize()) {
            slots.forEach { item ->
                key(item.address) {
                    val current = item.address == input.current
                    val count = input.counters[item.address] ?: 0
                    val open = { input.actions.open(item.address) }
                    QuickThreadCell(item, QuickThreadState(current, count), input.look, open) {
                        scope.launch { menu = quickThreadsMenuTarget(input, item) }
                    }
                }
            }
        }
    }
    menu?.let { QuickThreadsMenu(it, input.actions, scope) { menu = null } }
}

/** Что про значок известно, кроме самого треда: открыт ли он на экране и сколько в нём новых постов. */
private data class QuickThreadState(
    val current: Boolean,
    val count: Int,
)

/**
 * Ячейка значка: нажимается целиком, а нажатие рисуется только на самом значке. Число стоит по центру нижнего края
 * значка, половина на нём, половина под ним, и лежит вне обрезки значка.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickThreadCell(
    item: QuickThread,
    state: QuickThreadState,
    look: QuickThreadsLook,
    onOpen: () -> Unit,
    onMenu: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        Modifier
            .width(QUICK_THREAD_CELL)
            .fillMaxHeight()
            .semantics {
                contentDescription = item.title
                selected = state.current
            }.combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onLongClick = onMenu,
                onClick = onOpen,
            ),
    ) {
        val top = Modifier.align(Alignment.TopCenter)
        QuickThreadTile(item.address, look, interactionSource, top.padding(top = QUICK_THREADS_VERTICAL_PADDING))
        if (state.count > 0) QuickThreadCount(state.count, top.padding(top = QUICK_COUNT_TOP))
    }
}

/** Квадрат как превью в списке, без рамки и без отметки текущего: картинка прозрачна так же, как панель. */
@Composable
private fun QuickThreadTile(
    address: ThreadAddress,
    look: QuickThreadsLook,
    interactionSource: MutableInteractionSource,
    modifier: Modifier,
) {
    val alpha = bottomBarSurfaceAlpha(LocalBottomBarTransparency.current)
    Box(
        modifier
            .size(QUICK_THREAD_SIZE)
            .alpha(alpha)
            .clip(RoundedCornerShape(THREAD_PREVIEW_RADIUS))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .indication(interactionSource, LocalIndication.current)
            .testTag(QUICK_THREAD_TAG),
    ) {
        QuickThreadMark(address, look)
    }
}

@Composable
private fun QuickThreadMark(
    address: ThreadAddress,
    look: QuickThreadsLook,
) {
    val thumbs = look.thumbs
    if (thumbs != null) {
        QuickThreadThumbnail(address, thumbs)
    } else {
        QuickThreadSiteMark(look.sources[address.board.site] ?: ThreadSourceUi(address.board.site.value))
    }
}

@Composable
private fun QuickThreadThumbnail(
    address: ThreadAddress,
    thumbs: QuickThreadsThumbs,
) {
    val loaded by produceState(thumbs.loader.peek(address), thumbs.loader, address) {
        value = thumbs.loader.load(address)
    }
    val url = loaded?.let { visiblePostAttachments(it) }?.firstOrNull()?.thumbnailUrl
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (url == null) {
            Icon(
                painterResource(com.solthariel.pawchan.core.media.R.drawable.thumbnail_pending),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = PLACEHOLDER_ALPHA),
            )
        } else {
            DeferredThumbnail(url, thumbs.thumbnails, null, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun QuickThreadSiteMark(source: ThreadSourceUi) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val icon = source.icon
        if (icon != null) {
            Icon(painterResource(icon), null, Modifier.size(24.dp), tint = tint)
        } else {
            UiIcon(UiIconKind.PUBLIC, tint, Modifier.size(24.dp))
        }
    }
}

/**
 * Новые посты: цвет шрифта на полупрозрачной подложке. Прозрачность подложки своя, а не панели: число лежит
 * наполовину на картинке, и при прозрачной панели его не было бы видно.
 */
@Composable
private fun QuickThreadCount(
    count: Int,
    modifier: Modifier,
) {
    val plate = MaterialTheme.colorScheme.surface.copy(alpha = QUICK_COUNT_PLATE_ALPHA)
    Box(
        modifier
            .heightIn(min = QUICK_COUNT_SIZE)
            .widthIn(min = QUICK_COUNT_SIZE)
            .background(plate, CircleShape)
            .padding(horizontal = 4.dp)
            .testTag(QUICK_THREAD_COUNT_TAG),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            quickThreadBadge(count),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
        )
    }
}

internal const val QUICK_THREADS_TAG = "quick-threads"
internal const val QUICK_THREAD_TAG = "quick-thread"
internal const val QUICK_THREAD_COUNT_TAG = "quick-thread-count"

/** Верх подложки числа в ячейке: её середина стоит на нижнем крае значка. */
private val QUICK_COUNT_TOP = QUICK_THREADS_VERTICAL_PADDING + QUICK_THREAD_SIZE - QUICK_COUNT_OVERHANG
private const val QUICK_COUNT_PLATE_ALPHA = 0.7f
private const val PLACEHOLDER_ALPHA = 0.45f
