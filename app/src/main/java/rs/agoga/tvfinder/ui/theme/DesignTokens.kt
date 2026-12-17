package rs.agoga.tvfinder.ui.theme

/**
 * Priča 0.3 (UX-DR1, UX-DR2): tokeni iz docs/02-ux/DESIGN.md kao čist Kotlin, bez Compose-a,
 * da ih JVM test poredi sa DESIGN.md i proverava da nijedan tekst nije ispod 14 sp.
 * Compose tema (Theme.kt) ih samo pretvara u Color/TextStyle/Dp; nigde drugde u ui/ nema boja ni veličina.
 */
object DesignTokens {

    /** Boje kao ARGB (DESIGN.md `colors`). `scrim` je `#0E1116E6` u DESIGN.md (RGBA), ovde 0xE60E1116. */
    object Colors {
        const val BG = 0xFF0E1116
        const val SURFACE = 0xFF1A1F27
        const val SURFACE_RAISED = 0xFF242B35
        const val SURFACE_FOCUS = 0xFF2E3744
        const val INK_PRIMARY = 0xFFF2F4F7
        const val INK_SECONDARY = 0xFFB4BCC8
        const val INK_MUTED = 0xFF8A94A3
        const val ACCENT = 0xFFFFC94D
        const val ON_ACCENT = 0xFF0E1116
        const val OK = 0xFF7BD88F
        const val WARN = 0xFFFFB86B
        const val ERROR = 0xFFFF8A80
        const val SCRIM = 0xE60E1116

        /** Imena kao u DESIGN.md, za test koji ih poredi sa dokumentom. */
        val byName: Map<String, Long> = mapOf(
            "bg" to BG,
            "surface" to SURFACE,
            "surface-raised" to SURFACE_RAISED,
            "surface-focus" to SURFACE_FOCUS,
            "ink-primary" to INK_PRIMARY,
            "ink-secondary" to INK_SECONDARY,
            "ink-muted" to INK_MUTED,
            "accent" to ACCENT,
            "on-accent" to ON_ACCENT,
            "ok" to OK,
            "warn" to WARN,
            "error" to ERROR,
            "scrim" to SCRIM,
        )
    }

    /** Uloga u tipografiji (DESIGN.md `typography`): veličina u sp, debljina, visina reda kao faktor. */
    data class TypeRole(val name: String, val sizeSp: Int, val weight: Int, val lineHeight: Float)

    object Type {
        val DISPLAY = TypeRole("display", 34, 700, 1.15f)
        val HEADLINE = TypeRole("headline", 26, 600, 1.2f)
        val TITLE = TypeRole("title", 20, 600, 1.25f)
        val BODY = TypeRole("body", 18, 400, 1.4f)
        val LABEL = TypeRole("label", 16, 500, 1.3f)
        val CAPTION = TypeRole("caption", 14, 400, 1.3f)

        val all: List<TypeRole> = listOf(DISPLAY, HEADLINE, TITLE, BODY, LABEL, CAPTION)

        /** DESIGN.md, Typography: „Ništa ispod 14sp.“ */
        const val MIN_SP = 14
    }

    /** Razmaci u dp (DESIGN.md `spacing`). */
    object Spacing {
        const val S1 = 4
        const val S2 = 8
        const val S3 = 12
        const val S4 = 16
        const val S5 = 24
        const val S6 = 32
        const val SAFE_X = 48
        const val SAFE_Y = 27
    }

    /** Zaobljenja u dp (DESIGN.md `rounded`). */
    object Rounded {
        const val SM = 6
        const val MD = 10
        const val FULL = 9999
    }

    /** Fokus (DESIGN.md `components.focus-ring`, UX-DR2). */
    object FocusRing {
        const val WIDTH_DP = 3
        const val SCALE = 1.06f
        const val DURATION_MS = 150
    }

    object ButtonPrimary {
        const val HEIGHT_DP = 56
        const val MIN_WIDTH_DP = 200
    }

    object ButtonSecondary {
        const val HEIGHT_DP = 48
    }

    object PosterCard {
        const val WIDTH_DP = 130
        /** Plakat 2:3 (širina : visina). */
        const val ASPECT = 2f / 3f
        /** Značka usluge na plakatu (prototip #200): logo TMDB w92 prikazan u ovoj veličini. */
        const val LOGO_DP = 28
    }

    /** `query-bar` iz DESIGN.md: visina 64 dp. Širina polja je izbor prototipa (Amelia-UI), nije u DESIGN.md. */
    object QueryBar {
        const val HEIGHT_DP = 64
        const val FIELD_WIDTH_DP = 520
    }

    /** Samo ekran za probu iz 0.3: lažni plakat (prelaz dve boje). Nije deo DESIGN.md; „plakat nosi boju“. */
    /** QR za „Type on phone“ (0.8-pilot): na TV-u najmanje 400 px (320 dp je 427 px već na tvdpi). */
    object PhoneQr {
        const val SIZE_DP = 320
        const val QUIET_ZONE_MODULES = 4
    }

    object ShowcasePoster {
        const val TOP = 0xFF2B5876
        const val BOTTOM = 0xFF4E4376
    }
}
