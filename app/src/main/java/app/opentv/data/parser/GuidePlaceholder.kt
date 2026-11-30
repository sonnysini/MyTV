package app.opentv.data.parser

/**
 * Filler entries that guides publish when they have nothing for a channel.
 *
 * Providers paint whole days with "EPG non disponibile" (06:00–24:00, then 00:00–02:00), and
 * free guides use "No Data" or "Programmazione non disponibile". Stored as programmes they
 * win over the real schedule another guide carries for the same id — Rai 1 showing
 * "EPG non disponibile" at midnight while two guides know it's Speciale Tg1. They are
 * dropped on parse, and an untitled programme (shown as "No information") goes with them.
 */
object GuidePlaceholder {

    /** Lower-case, trimmed titles that mean "no guide here". */
    val TITLES: Set<String> = setOf(
        "epg non disponibile",
        "epg non disponibile.",
        "programmazione non disponibile",
        "programma non disponibile",
        "informazioni non disponibili",
        "nessuna informazione",
        "nessun programma",
        "no data",
        "no information",
        "no epg",
        "no epg available",
        "epg not available",
        "no programme information",
        "no program information",
        "no programme data",
    )

    fun isPlaceholder(title: String?): Boolean =
        title == null || title.trim().lowercase() in TITLES || title.isBlank()
}
