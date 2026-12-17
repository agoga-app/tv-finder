package rs.agoga.tvfinder.ui.focus

import android.view.KeyEvent

/** Smer strelice na daljinskom. */
enum class Direction {
    UP, DOWN, LEFT, RIGHT;

    companion object {
        /** D-pad taster → smer; sve ostalo (OK, Back, brojevi, boje) → null. */
        fun fromKeyCode(keyCode: Int): Direction? = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> UP
            KeyEvent.KEYCODE_DPAD_DOWN -> DOWN
            KeyEvent.KEYCODE_DPAD_LEFT -> LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> RIGHT
            else -> null
        }
    }
}

/**
 * Priča 0.3 (UX-DR4): redosled fokusa jednog ekrana kao mreža redova, čist Kotlin pod JVM testom.
 * Ekran D-pad ne prepušta Compose-u: svaku strelicu šalje u [move] i fokusira ono što ona vrati.
 * Nema prelaska preko ivice: strelica ka ivici vraća isti element (EXPERIENCE.md, Daljinski).
 * Gore/dole ide na element u istoj koloni; ako je red kraći, na njegov poslednji element.
 */
class FocusGrid<K>(private val rows: List<List<K>>) {

    init {
        require(rows.isNotEmpty() && rows.all { it.isNotEmpty() }) { "mreža fokusa ne sme imati prazan red" }
        val all = rows.flatten()
        require(all.size == all.toSet().size) { "svaki element sme biti u mreži samo jednom" }
    }

    /** Prvi element prvog reda: početni fokus ekrana. */
    val first: K get() = rows.first().first()

    operator fun contains(key: K): Boolean = rows.any { key in it }

    fun move(from: K, direction: Direction): K {
        val row = rows.indexOfFirst { from in it }
        require(row >= 0) { "element $from nije u mreži" }
        val col = rows[row].indexOf(from)
        return when (direction) {
            Direction.LEFT -> rows[row].getOrNull(col - 1) ?: from
            Direction.RIGHT -> rows[row].getOrNull(col + 1) ?: from
            Direction.UP -> rows.getOrNull(row - 1)?.let { it[minOf(col, it.lastIndex)] } ?: from
            Direction.DOWN -> rows.getOrNull(row + 1)?.let { it[minOf(col, it.lastIndex)] } ?: from
        }
    }
}

/**
 * Koji element ekran fokusira kad se pojavi (Recenzent, 0.1b: tek posle splasha).
 * Dok splash traje: null, ništa se ne fokusira. Posle: zapamćen element (povratak Back-om, UX-DR5)
 * ako ga ekran još ima, inače podrazumevani početni.
 */
object InitialFocus {
    fun <K> target(splashActive: Boolean, remembered: K?, grid: FocusGrid<K>): K? = when {
        splashActive -> null
        remembered != null && remembered in grid -> remembered
        else -> grid.first
    }
}
