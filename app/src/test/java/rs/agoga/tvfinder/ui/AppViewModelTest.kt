package rs.agoga.tvfinder.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Priča 0.3 (AD-11, UX-DR4, UX-DR5): stek u AppViewModel-u pravilno dodaje i skida ekrane i pamti fokus. */
class AppViewModelTest {

    @Test
    fun story03_startsWithRootOnlyAndCannotGoBack() {
        val vm = AppViewModel()
        assertEquals(listOf(BackStackEntry(Screen.Showcase)), vm.stack.value)
        assertFalse(vm.canGoBack)
        assertFalse("Back na korenu pripada sistemu", vm.back())
        assertEquals("koren se nikad ne skida", listOf(BackStackEntry(Screen.Showcase)), vm.stack.value)
    }

    @Test
    fun story03_navigatePushesOneScreenOnTop() {
        val vm = AppViewModel()
        vm.navigate(Screen.ShowcaseDetail("POSTER"), fromFocus = "POSTER")
        assertEquals(2, vm.stack.value.size)
        assertEquals(Screen.ShowcaseDetail("POSTER"), vm.current.screen)
        assertNull("novi ekran počinje bez zapamćenog fokusa", vm.current.focusKey)
        assertEquals(Screen.Showcase, vm.stack.value.first().screen)
        assertTrue(vm.canGoBack)
    }

    @Test
    fun story03_backPopsExactlyOneScreenAndRestoresFocusKey() {
        val vm = AppViewModel()
        vm.rememberFocus("PRIMARY")
        vm.rememberFocus("NO_POSTER")
        vm.navigate(Screen.ShowcaseDetail("NO_POSTER"), fromFocus = "NO_POSTER")
        vm.rememberFocus("BACK")
        assertTrue(vm.back())
        assertEquals(listOf(BackStackEntry(Screen.Showcase, "NO_POSTER")), vm.stack.value)
        assertEquals("Back vraća fokus na element sa kog se otišlo", "NO_POSTER", vm.current.focusKey)
        assertFalse(vm.back())
    }

    @Test
    fun story03_deeperStackUnwindsInReverseOrder() {
        val vm = AppViewModel()
        vm.navigate(Screen.ShowcaseDetail("PRIMARY"), fromFocus = "PRIMARY")
        vm.navigate(Screen.ShowcaseDetail("SECONDARY"), fromFocus = "BACK")
        assertEquals(3, vm.stack.value.size)
        assertTrue(vm.back())
        assertEquals(Screen.ShowcaseDetail("PRIMARY"), vm.current.screen)
        assertEquals("BACK", vm.current.focusKey)
        assertTrue(vm.back())
        assertEquals(Screen.Showcase, vm.current.screen)
        assertEquals("PRIMARY", vm.current.focusKey)
        assertFalse(vm.back())
        assertEquals(1, vm.stack.value.size)
    }

    @Test
    fun story03_rememberFocusChangesOnlyTopEntry() {
        val vm = AppViewModel()
        vm.navigate(Screen.ShowcaseDetail("POSTER"), fromFocus = "POSTER")
        vm.rememberFocus("BACK")
        assertEquals("POSTER", vm.stack.value.first().focusKey)
        assertEquals("BACK", vm.current.focusKey)
    }
}
