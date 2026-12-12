package com.solthariel.pawchan.thread

import com.solthariel.pawchan.core.ui.RefreshFailure
import com.solthariel.pawchan.domain.filter.ContentFilterHit
import com.solthariel.pawchan.domain.filter.ContentFilterSample
import com.solthariel.pawchan.media.MediaAttachmentUi
import com.solthariel.pawchan.media.MediaGalleryContent

internal data class ThreadContentPresentation(
    val isFavorite: Boolean,
    val isRefreshing: Boolean = false,
    val refreshFailure: RefreshFailure? = null,
    val missingThreadNotice: Long = 0,
    val gallery: MediaGalleryContent = MediaGalleryContent(),
    val navigation: ThreadPostNavigation = ThreadPostNavigation(),
    val contentFilters: ThreadContentFilterState = ThreadContentFilterState(),
) {
    val postPositions: Map<Long, Int>
        get() = navigation.postPositions
    val replyIndex: Map<Long, ThreadReplyGroup>
        get() = navigation.replyIndex
    val mediaGroups: Map<Long, List<MediaAttachmentUi>>
        get() = navigation.mediaGroups
    val contentFilterNotice: String?
        get() = contentFilters.notice
    val filteredComments: Int
        get() = contentFilters.filteredComments
    val filterSamples: List<ContentFilterSample>
        get() = contentFilters.samples
}

/** Positions index actual list rows; auto-hidden posts without a row remain available to explicit previews. */
internal data class ThreadPostNavigation(
    val postPositions: Map<Long, Int> = emptyMap(),
    val replyIndex: Map<Long, ThreadReplyGroup> = emptyMap(),
    val mediaGroups: Map<Long, List<MediaAttachmentUi>> = emptyMap(),
    val scrollMarkers: com.solthariel.pawchan.core.ui.FastScrollMarkers =
        com.solthariel.pawchan.core.ui
            .FastScrollMarkers(),
)

/** Explanations and loaded-data samples belong to this filtered snapshot, not persistent settings. */
internal data class ThreadContentFilterState(
    val notice: String? = null,
    val filteredComments: Int = 0,
    val samples: List<ContentFilterSample> = emptyList(),
    val hits: List<ContentFilterHit> = emptyList(),
    val omittedPosts: Map<Long, ThreadPostUi> = emptyMap(),
    /** Posts shown with a piece cut out by a point rule. */
    val pointCutPosts: Int = 0,
)
