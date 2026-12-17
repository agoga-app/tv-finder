package rs.agoga.tvfinder.ui

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import rs.agoga.tvfinder.ui.focus.Direction
import rs.agoga.tvfinder.ui.focus.FocusGrid
import rs.agoga.tvfinder.ui.focus.InitialFocus

/**
 * Priča 0.3, UI-F01…F03 na ekranu za probu kao JVM test nad čistom logikom (bez compose ui-test, Boby):
 * početni fokus na prvom dugmetu i tek posle splasha, nema prelaska preko ivice, Back vraća na zapamćen element.
 * FocusHost u aplikaciji svaku strelicu šalje baš u FocusGrid.move, pa je ovo redosled koji Aleksandar vidi.
 */
/** Raspored ekrana za probu iz 0.3 (ekran je zamenjen sa E1 u prototipu; mreža ostaje kao test FocusGrid-a). */
private enum class ShowcaseFocus { PRIMARY, SECONDARY, POSTER, NO_POSTER }
private enum class ShowcaseDetailFocus { BACK }
private val PRIMARY = ShowcaseFocus.PRIMARY
private val SECONDARY = ShowcaseFocus.SECONDARY
private val POSTER = ShowcaseFocus.POSTER
private val NO_POSTER = ShowcaseFocus.NO_POSTER
private val ShowcaseGrid = FocusGrid(listOf(listOf(PRIMARY, SECONDARY), listOf(POSTER, NO_POSTER)))
private val ShowcaseDetailGrid = FocusGrid(listOf(listOf(ShowcaseDetailFocus.BACK)))

class FocusOrderTest {

    @Test
    fun story03_uiF01_initialFocusIsFirstButtonOnlyAfterSplash() {
        assertEquals(PRIMARY, ShowcaseGrid.first)
        assertNull("tokom splasha se ništa ne fokusira", InitialFocus.target(splashActive = true, remembered = null, grid = ShowcaseGrid))
        assertNull("ni zapamćen element tokom splasha", InitialFocus.target(splashActive = true, remembered = POSTER, grid = ShowcaseGrid))
        assertEquals(PRIMARY, InitialFocus.target(splashActive = false, remembered = null, grid = ShowcaseGrid))
        assertEquals(ShowcaseDetailFocus.BACK, InitialFocus.target(false, null, ShowcaseDetailGrid))
    }

    @Test
    fun story03_uiF02_arrowsNeverCrossTheEdge() {
        val edges = listOf(
            PRIMARY to Direction.LEFT, PRIMARY to Direction.UP,
            SECONDARY to Direction.RIGHT, SECONDARY to Direction.UP,
            POSTER to Direction.LEFT, POSTER to Direction.DOWN,
            NO_POSTER to Direction.RIGHT, NO_POSTER to Direction.DOWN,
        )
        for ((from, dir) in edges) {
            assertEquals("$from + $dir ostaje na mestu", from, ShowcaseGrid.move(from, dir))
        }
        for (dir in Direction.entries) {
            assertEquals(ShowcaseDetailFocus.BACK, ShowcaseDetailGrid.move(ShowcaseDetailFocus.BACK, dir))
        }
    }

    @Test
    fun story03_arrowsMoveInsideTheGrid() {
        assertEquals(SECONDARY, ShowcaseGrid.move(PRIMARY, Direction.RIGHT))
        assertEquals(PRIMARY, ShowcaseGrid.move(SECONDARY, Direction.LEFT))
        assertEquals(POSTER, ShowcaseGrid.move(PRIMARY, Direction.DOWN))
        assertEquals(NO_POSTER, ShowcaseGrid.move(SECONDARY, Direction.DOWN))
        assertEquals(NO_POSTER, ShowcaseGrid.move(POSTER, Direction.RIGHT))
        assertEquals(PRIMARY, ShowcaseGrid.move(POSTER, Direction.UP))
        assertEquals(SECONDARY, ShowcaseGrid.move(NO_POSTER, Direction.UP))
    }

    @Test
    fun story03_shorterRowTakesItsLastElement() {
        val grid = FocusGrid(listOf(listOf("a", "b", "c"), listOf("d")))
        assertEquals("d", grid.move("c", Direction.DOWN))
        assertEquals("a", grid.move("d", Direction.UP))
    }

    @Test
    fun story03_uiF03_backRestoresRememberedElement() {
        val vm = AppViewModel()
        vm.rememberFocus(PRIMARY.name)
        vm.rememberFocus(NO_POSTER.name)
        vm.navigate(Screen.Settings, fromFocus = NO_POSTER.name)
        vm.back()
        val remembered = ShowcaseFocus.entries.first { it.name == vm.current.focusKey }
        assertEquals(NO_POSTER, InitialFocus.target(splashActive = false, remembered = remembered, grid = ShowcaseGrid))
    }

    @Test
    fun story03_onlyDpadKeysAreArrows() {
        assertEquals(Direction.UP, Direction.fromKeyCode(KeyEvent.KEYCODE_DPAD_UP))
        assertEquals(Direction.DOWN, Direction.fromKeyCode(KeyEvent.KEYCODE_DPAD_DOWN))
        assertEquals(Direction.LEFT, Direction.fromKeyCode(KeyEvent.KEYCODE_DPAD_LEFT))
        assertEquals(Direction.RIGHT, Direction.fromKeyCode(KeyEvent.KEYCODE_DPAD_RIGHT))
        for (key in listOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_PROG_RED)) {
            assertNull("taster $key nije strelica", Direction.fromKeyCode(key))
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun story03_gridRejectsDuplicates() {
        FocusGrid(listOf(listOf("a"), listOf("a")))
    }

    // ---- N7 (pregled 5.1): LazyRow redovi ----

    @Test
    fun n7_verticalMoveIntoALazyRailLandsOnAVisibleCard() {
        val rail = (0 until 20).map { "t:$it" }
        assertEquals("kolona 12 nije komponovana: najbliža vidljiva", "t:5", rs.agoga.tvfinder.ui.search.clampToVisible(rail, "t:12", 0..5))
        assertEquals("t:8", rs.agoga.tvfinder.ui.search.clampToVisible(rail, "t:2", 8..13))
        assertEquals("vidljiva ostaje", "t:3", rs.agoga.tvfinder.ui.search.clampToVisible(rail, "t:3", 0..5))
        assertEquals("red još nije izmeren", "t:12", rs.agoga.tvfinder.ui.search.clampToVisible(rail, "t:12", null))
        assertEquals("nije u redu", "query", rs.agoga.tvfinder.ui.search.clampToVisible(rail, "query", 0..5))
    }

    @Test
    fun n7_railStartsAtTheRememberedCardSoBackFromTitleCanFocusIt() {
        val rail = (0 until 20).map { "t:$it" }
        assertEquals(14, rs.agoga.tvfinder.ui.search.initialRailIndex(rail, "t:14"))
        assertEquals(0, rs.agoga.tvfinder.ui.search.initialRailIndex(rail, "query"))
        assertEquals(0, rs.agoga.tvfinder.ui.search.initialRailIndex(rail, null))
    }
}
