package io.github.cclvi256.mcrailpids

fun Snapshot.actionBar(): String = when (screen) {
    Screen.DEPARTURE -> "${line!!.short} · Next ${station.name}"
    else -> "${station.name} · P${station.platform}" + if (terminus) " · Terminus" else ""
}

fun Snapshot.recap(): String = buildList {
    add(actionBar())
    if (line != null) add("${line.name} → ${destination!!.name}")
    if (transfers.isNotEmpty()) add("Change for " + transfers.joinToString { it.short })
    if (screen == Screen.ARRIVAL && !terminus) add("Next ${remaining.first().name}")
    if (screen == Screen.DEPARTURE) {
        add(window.mapIndexed { i, stop ->
            if (i == highlight) "[${stop.name}]" else stop.name
        }.joinToString(" → "))
    }
}.joinToString("\n")

fun Snapshot.routeText(): String = when {
    terminus -> "Terminus"
    remaining.isEmpty() -> "No confirmed route"
    else -> remaining.joinToString(" → ") { it.name }
}
