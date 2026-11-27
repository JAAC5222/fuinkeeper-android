package com.example.finance.domain.model

enum class ExpenseMode(val storageTag: String?) {
    PERSONAL(null),
    PERCENTAGES("PERCENTAGES"),
    FIFTY_FIFTY("50_50"),
    ZERO_PERCENT("0_PERCENT");

    fun applyTo(note: String): String {
        val cleanNote = note.trim()
        val tag = storageTag ?: return cleanNote
        return if (cleanNote.isBlank()) {
            "[MODE:$tag]"
        } else {
            "[MODE:$tag] $cleanNote"
        }
    }

    companion object {
        private val modePrefix = Regex("^\\[MODE:([A-Z0-9_]+)]\\s*")

        fun parseFromStoredNote(note: String): Pair<ExpenseMode, String> {
            val match = modePrefix.find(note)
            if (match == null) return PERSONAL to note

            val tag = match.groupValues.getOrNull(1)
            val mode = entries.firstOrNull { it.storageTag == tag } ?: PERSONAL
            val cleanNote = note.removeRange(match.range).trimStart()
            return mode to cleanNote
        }

        fun stripPrefix(note: String): String = parseFromStoredNote(SettlementTag.strip(note)).second
    }
}

