package com.solthariel.pawchan.settings

/**
 * Поиск в настройках. Совпало название раздела — показываются все его группы; совпало название группы —
 * вся группа; иначе строки, у которых совпало название или серое описание, под заголовком своей группы.
 * Совпадения по названию стоят выше совпадений по описанию. [label] — подпись так, как её видно на экране.
 */
internal fun searchSettings(
    query: String,
    sections: Map<SettingsSection, List<SettingsGroup>>,
    label: (String) -> String = { it },
): List<SettingsGroup> {
    val needle = query.trim()
    if (needle.isEmpty()) return emptyList()
    val hits = mutableListOf<SearchHit>()
    sections.forEach { (section, groups) ->
        val wholeSection = label.has(section.title, needle)
        groups.forEach { group ->
            val heading = group.title.ifBlank { section.title }
            if (wholeSection || label.has(group.title, needle)) {
                hits += SearchHit(SettingsGroup(heading, group.items), HEADING_RANK)
            } else {
                group.found(heading, needle, label)?.let(hits::add)
            }
        }
    }
    return hits.sortedBy { it.rank }.map { it.group }
}

private fun SettingsGroup.found(
    heading: String,
    needle: String,
    label: (String) -> String,
): SearchHit? {
    val byTitle = items.filter { label.has(it.title, needle) }
    val bySummary = items.filter { it !in byTitle && it.searchSummary?.let { text -> label.has(text, needle) } == true }
    val shown = byTitle + bySummary
    if (shown.isEmpty()) return null
    return SearchHit(SettingsGroup(heading, shown), if (byTitle.isNotEmpty()) TITLE_RANK else SUMMARY_RANK)
}

private fun ((String) -> String).has(
    text: String,
    needle: String,
): Boolean = text.contains(needle, ignoreCase = true) || invoke(text).contains(needle, ignoreCase = true)

/** Серое описание строки, если оно есть. */
private val SettingsItem.searchSummary: String?
    get() =
        when (this) {
            is SettingsItem.Toggle -> summary
            is SettingsItem.Action -> summary
            else -> null
        }

private data class SearchHit(
    val group: SettingsGroup,
    val rank: Int,
)

private const val HEADING_RANK = 0
private const val TITLE_RANK = 1
private const val SUMMARY_RANK = 2
