package rs.agoga.tvfinder.ui.theme

/**
 * Priča 0.3 (UX-DR1, UX-DR2), premium v2 (Aleksandar #239, Sally #240): tokeni iz docs/02-ux/DESIGN.md kao čist
 * Kotlin, bez Compose-a, da ih JVM test poredi sa DESIGN.md i proverava da nijedan tekst nije ispod 14 sp.
 * Compose tema (Theme.kt) ih samo pretvara u Color/TextStyle/Dp; nigde drugde u ui/ nema boja ni veličina.
 */
object DesignTokens {

    /** Boje kao ARGB (DESIGN.md `colors`). RGBA iz DESIGN.md (`#0C0E11E6`) je ovde 0xE60C0E11. */
    object Colors {
        const val BG = 0xFF0C0E11
        const val SURFACE = 0xFF16191D
        const val SURFACE_RAISED = 0xFF1F2328
        const val SURFACE_FOCUS = 0xFF2A2F36
        const val INK_PRIMARY = 0xFFF3F1EC
        const val INK_SECONDARY = 0xFFB8BBBF
        const val INK_MUTED = 0xFF8C9096
        const val ACCENT = 0xFFE3C27A
        const val ON_ACCENT = 0xFF0C0E11
        const val OK = 0xFF7BD88F
        const val WARN = 0xFFFFB86B
        const val ERROR = 0xFFFF8A80
        const val SCRIM = 0xE60C0E11
        const val GLASS = 0x1FFFFFFFL
        const val GLASS_EDGE = 0x2EFFFFFFL
        const val ACCENT_GLOW = 0x59E3C27AL
        const val LOGO_TILE = 0xFF000000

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
            "glass" to GLASS,
            "glass-edge" to GLASS_EDGE,
            "accent-glow" to ACCENT_GLOW,
            "logo-tile" to LOGO_TILE,
        )
    }

    /** Uloga u tipografiji (DESIGN.md `typography`): sp, debljina, visina reda kao faktor, razmak slova u em. */
    data class TypeRole(val name: String, val sizeSp: Int, val weight: Int, val lineHeight: Float, val letterSpacingEm: Float = 0f)

    object Type {
        val HERO = TypeRole("hero", 64, 700, 1.0f, -0.01f)
        val DISPLAY = TypeRole("display", 44, 700, 1.1f)
        val HEADLINE = TypeRole("headline", 26, 600, 1.2f)
        val TITLE = TypeRole("title", 22, 600, 1.25f)
        val BODY = TypeRole("body", 19, 400, 1.45f)
        val LABEL = TypeRole("label", 16, 600, 1.3f)
        val CHIP = TypeRole("chip", 15, 600, 1.2f, 0.01f)
        val CAPTION = TypeRole("caption", 14, 400, 1.3f)

        val all: List<TypeRole> = listOf(HERO, DISPLAY, HEADLINE, TITLE, BODY, LABEL, CHIP, CAPTION)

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
        const val S7 = 48
        const val S8 = 64
        const val CARD_GAP = 20
        const val SAFE_X = 48
        const val SAFE_Y = 27
    }

    /** Zaobljenja u dp (DESIGN.md `rounded`). */
    object Rounded {
        const val SM = 6
        const val MD = 10
        const val LG = 16
        const val XL = 24
        const val FULL = 9999
    }

    /** Pokret (DESIGN.md `motion`), u ms osim pomaka u dp. */
    object Motion {
        const val FOCUS_MS = 200
        const val SETTLE_MS = 150
        const val BACKDROP_FADE_MS = 350
        const val PANEL_FADE_MS = 200
        const val POSTER_FADE_MS = 250
        const val SCREEN_FADE_MS = 220
        const val SCREEN_OFFSET_DP = 16
        const val SKELETON_PULSE_MS = 1200
    }

    /** Fokus (DESIGN.md `components.focus-ring`, UX-DR2, v2). */
    object FocusRing {
        const val WIDTH_DP = 2.5f
        const val SCALE = 1.08f
        const val DURATION_MS = Motion.FOCUS_MS
        const val LIFT_DP = 3
        const val GLOW_DP = 16
        const val UNFOCUSED_BRIGHTNESS = 0.82f
    }

    object ButtonPrimary {
        const val HEIGHT_DP = 60
        const val MIN_WIDTH_DP = 200
    }

    object ButtonSecondary {
        const val HEIGHT_DP = 56
    }

    object PosterCard {
        const val WIDTH_DP = 136
        /** Plakat 2:3 (širina : visina). */
        const val ASPECT = 2f / 3f
        /** Značka usluge na plakatu: logo TMDB w92 prikazan u ovoj veličini. */
        const val LOGO_DP = 32
        /** Donji gradijent plakata: crna 0 → 92 %. */
        const val LOGO_SCRIM = 0.92f
        const val INSTALLED_DOT_DP = 5
        const val NOT_INSTALLED_ALPHA = 0.62f
    }

    /** `query-bar` iz DESIGN.md: staklo 56 dp. */
    object QueryBar {
        const val HEIGHT_DP = 56
        /** Polje na ekranu Keys (izbor prototipa, Amelia-UI): širina polja, nije u DESIGN.md. */
        const val FIELD_WIDTH_DP = 520
    }

    /** `title-panel` (E1, v2). */
    object TitlePanel {
        const val OVERVIEW_LINES = 2
        const val BADGE_DP = 22
    }

    /** `hero` (E2, v2). */
    object Hero {
        const val BACKDROP_SIZE = "w1280"
        const val OVERVIEW_LINES = 3
        const val OVERVIEW_WIDTH_DP = 440
        const val FALLBACK_POSTER_DP = 200
        /** Leva kolona hero ekrana (izbor Amelia-UI, malo šira od opisa zbog dugmadi). */
        const val COLUMN_WIDTH_DP = 520
        /** Logo usluge u dugmetu Watch (izbor Amelia-UI). */
        const val BUTTON_LOGO_DP = 32
        /** Ista širina za sva Watch dugmad (DESIGN.md: „ista širina“; vrednost izbor Amelia-UI prema skici). */
        const val BUTTON_WIDTH_DP = 330
    }

    /** `search-backdrop` (E1, v2). */
    object SearchBackdrop {
        const val IMAGE_SIZE = "w780"
        const val HEIGHT_FRACTION = 0.62f
        const val LEFT_FADE_END = 0.40f
        const val TOP_BAND_DP = 115
    }

    /** `chip` (v2). */
    object Chip {
        const val HEIGHT_DP = 32
    }

    /** `settings-row` (v2). */
    object SettingsRow {
        const val HEIGHT_DP = 64
        /** Širina kartice grupe na Settings/Keys (izbor Amelia-UI). */
        const val CARD_WIDTH_DP = 760
        /** Agoga logo u podnožju Settings (BRAND.md 3): 20 dp visine. */
        const val LOGO_HEIGHT_DP = 20
        const val STATUS_DOT_DP = 10
    }

    /** QR za „Type on phone“ (0.8-pilot, v2): bela kartica 360 dp; QR u njoj najmanje 320 dp (427 px već na tvdpi). */
    object PhoneQr {
        const val CARD_DP = 360
        const val SIZE_DP = 320
        const val QUIET_ZONE_MODULES = 4
        const val COUNTDOWN_BAR_DP = 4
    }

    /** Ikonice nacrtane u kodu (bez fajlova i biblioteka): veličina u dp. */
    object Icon {
        const val SIZE_DP = 24
        const val PLAY_DP = 18
    }

    object ShowcasePoster {
        const val TOP = 0xFF2B5876
        const val BOTTOM = 0xFF4E4376
    }
}
