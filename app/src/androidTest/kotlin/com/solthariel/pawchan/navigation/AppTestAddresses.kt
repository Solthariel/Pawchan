package com.solthariel.pawchan.navigation

import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId

internal fun defaultThreadAddress(threadId: Long): ThreadAddress =
    ThreadAddress(
        board = defaultBoardAddress(),
        thread = requireNotNull(ThreadId.parse(threadId)),
    )
