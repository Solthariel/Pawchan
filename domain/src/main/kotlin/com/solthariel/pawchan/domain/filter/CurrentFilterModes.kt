package com.solthariel.pawchan.domain.filter

/**
 * The literal builder and Java expressions execute.
 * Old wire names are recognized solely to reject them explicitly.
 */
val ContentFilterMode.isCurrentFilterMode: Boolean get() = isBuilderMode || this == ContentFilterMode.JAVA_REGEX
