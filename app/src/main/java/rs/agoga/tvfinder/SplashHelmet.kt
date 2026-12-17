package rs.agoga.tvfinder

/**
 * Priča 4.6 (BRAND.md „Animirani splash“): korintska kaciga iz profila, okrenuta udesno, kao čisti
 * vektorski podaci (bez Androida i Compose-a), da se oblik proverava JVM testom. Koordinate su u
 * prostoru [VIEW_WIDTH] x [VIEW_HEIGHT] (y raste nadole); Splash.kt ih skalira na oko 40 % visine ekrana.
 */
object SplashHelmet {

    /** Okvir crteža: obuhvata perjanicu (levo i gore) i bradu (dole desno). */
    const val VIEW_LEFT = 18f
    const val VIEW_TOP = 0f
    const val VIEW_RIGHT = 172f
    const val VIEW_BOTTOM = 177f
    const val VIEW_WIDTH = VIEW_RIGHT - VIEW_LEFT
    const val VIEW_HEIGHT = VIEW_BOTTOM - VIEW_TOP

    /** Broj kosih vlasi između unutrašnjeg i spoljnog luka perjanice. */
    const val HAIR_COUNT = 16

    /** Deo putanje: pomeranje pera, prava linija ili kubna Bezijeova kriva. */
    sealed interface Seg {
        data class Move(val x: Float, val y: Float) : Seg
        data class Line(val x: Float, val y: Float) : Seg
        data class Cubic(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val x: Float, val y: Float) : Seg
    }

    /** Grupa poteza određuje kad se crta (SplashTiming) i debljinu linije (Splash.kt). */
    enum class Group { SHELL, CREST, DETAIL }

    data class Stroke(val name: String, val group: Group, val segs: List<Seg>)

    private fun m(x: Number, y: Number) = Seg.Move(x.toFloat(), y.toFloat())
    private fun l(x: Number, y: Number) = Seg.Line(x.toFloat(), y.toFloat())
    private fun c(x1: Number, y1: Number, x2: Number, y2: Number, x: Number, y: Number) =
        Seg.Cubic(x1.toFloat(), y1.toFloat(), x2.toFloat(), y2.toFloat(), x.toFloat(), y.toFloat())

    /** Obris: štitnik za vrat, potiljak, kupola, čelo, štitnik za nos, obrazni štitnik do brade, urez kod uha. */
    val shell = Stroke(
        "shell", Group.SHELL,
        listOf(
            m(46, 172),
            c(56, 158, 60, 145, 56, 128), // štitnik za vrat se uvlači
            c(50, 95, 62, 58, 100, 50), // potiljak do temena
            c(138, 44, 162, 66, 164, 96), // kupola do čela
            c(166, 100, 170, 102, 171, 108), // ivica obrve
            l(171, 140), // štitnik za nos
            c(171, 144, 168, 146, 165, 146), // vrh štitnika za nos
            c(163, 154, 166, 164, 169, 173), // obrazni štitnik do brade
            c(154, 173, 138, 171, 128, 166), // donja ivica obraza
            c(120, 150, 112, 142, 104, 146), // urez kod uha, gore
            c(98, 152, 96, 165, 94, 174), // urez kod uha, dole
            c(78, 176, 60, 176, 46, 172), // donja ivica štitnika za vrat
        ),
    )

    val crestOuter = Stroke("crestOuter", Group.CREST, listOf(m(160, 62), c(156, 16, 96, -2, 52, 18), c(28, 30, 18, 58, 22, 94)))
    val crestInner = Stroke("crestInner", Group.CREST, listOf(m(150, 62), c(142, 40, 104, 36, 78, 44), c(62, 49, 50, 60, 45, 74)))
    val crestFront = Stroke("crestFront", Group.CREST, listOf(m(150, 62), l(160, 62)))
    val eye = Stroke("eye", Group.DETAIL, listOf(m(169, 104), c(156, 98, 140, 100, 128, 114), c(140, 126, 158, 128, 169, 126)))
    val brow = Stroke("brow", Group.DETAIL, listOf(m(96, 98), c(120, 92, 150, 94, 166, 102)))
    val temple = Stroke("temple", Group.DETAIL, listOf(m(96, 98), c(90, 115, 96, 134, 108, 142)))
    val cheek = Stroke("cheek", Group.DETAIL, listOf(m(128, 114), c(124, 134, 130, 154, 146, 168)))

    /** Redosled crtanja: obris, perjanica, detalji lica. Vlasi se računaju iz dva luka perjanice. */
    val strokes: List<Stroke> = listOf(shell, crestInner, crestOuter, crestFront, eye, brow, temple, cheek)

    /** Krajnje tačke svih delova (bez kontrolnih), za proveru da je crtež u okviru. */
    fun endPoints(): List<Pair<Float, Float>> = strokes.flatMap { s ->
        s.segs.flatMap { seg ->
            when (seg) {
                is Seg.Move -> listOf(seg.x to seg.y)
                is Seg.Line -> listOf(seg.x to seg.y)
                is Seg.Cubic -> listOf(seg.x to seg.y)
            }
        }
    }
}
