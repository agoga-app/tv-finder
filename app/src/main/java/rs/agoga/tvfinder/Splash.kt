package rs.agoga.tvfinder

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

/** Čista crna samo uz Agoga znak (BRAND.md), kao `splash_background` sistemskog splasha. */
private val SplashBlack = Color(0xFF000000)

/** Zlato iz Agoga DNA (#BFA36D) i svetlije (#D5BF8A), samo za jedan odsjaj preko slova (BRAND.md 4.6). */
private val AgogaGold = Color(0xFFBFA36D)
private val AgogaGoldLight = Color(0xFFD5BF8A)

/**
 * Priča 4.6: prvi ekran se crta odmah ispod, a preko njega stoji animirani splash (kaciga se crta perom,
 * AGOGA se otkriva, zlatni odsjaj, nestajanje). [restored] je `savedInstanceState != null`.
 * [skipRequested] postaje true kad se pritisne OK (SplashKeyGate). [onSplashActive] javlja Activity-ju
 * kad splash počne i kad nestane (gutanje D-pada i OK, početni fokus). [onFirstFrame] javlja prvi kadar
 * (početak zvuka splasha, BRAND.md „Zvuk splasha (4.6)“).
 */
@Composable
fun SplashHost(
    restored: Boolean,
    skipRequested: () -> Boolean,
    onSplashActive: (Boolean) -> Unit,
    onFirstFrame: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    // Odluka se donosi jednom; posle promene konfiguracije restored je true, pa splasha nema.
    val show = remember { SplashTiming.shouldShow(restored = restored) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var finished by remember { mutableStateOf(!show) }

    if (show) {
        LaunchedEffect(Unit) {
            // Vreme se meri od prvog kadra posle prvog iscrtavanja splasha (ne od onCreate), kao u 0.1b.
            runSplash(
                nextFrameMs = { withFrameMillis { it } },
                setElapsed = { elapsedMs = it },
                setActive = { active ->
                    if (!active) finished = true
                    onSplashActive(active)
                },
                skipRequested = skipRequested,
                onFirstFrame = onFirstFrame,
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        content()
        if (!finished) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = SplashTiming.alpha(elapsedMs) }
                    .background(SplashBlack),
                contentAlignment = Alignment.Center,
            ) {
                // Vreme se čita samo u fazi crtanja (lambda), pa se po kadru ne ponavlja kompozicija.
                AnimatedSplash(elapsedMs = { elapsedMs })
            }
        }
    }
}

/** Kaciga (oko 40 % visine ekrana) iznad znaka AGOGA, ceo par centriran i sporo približen. */
@Composable
private fun AnimatedSplash(elapsedMs: () -> Long) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val scale = SplashTiming.cameraScale(elapsedMs())
                scaleX = scale
                scaleY = scale
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        HelmetDrawing(
            elapsedMs = elapsedMs,
            modifier = Modifier
                .fillMaxHeight(0.4f)
                .aspectRatio(SplashHelmet.VIEW_WIDTH / SplashHelmet.VIEW_HEIGHT),
        )
        Spacer(modifier = Modifier.height(28.dp))
        Wordmark(elapsedMs = elapsedMs)
    }
}

/** Jedan potez kacige, već u pikselima, sa merom dužine za crtanje perom. */
private class DrawnStroke(val path: Path, val group: SplashHelmet.Group, val measure: PathMeasure, val length: Float)

/** Korintska kaciga iz SplashHelmet, crtana perom: PathMeasure.getSegment do trenutnog napretka. */
@Composable
private fun HelmetDrawing(elapsedMs: () -> Long, modifier: Modifier) {
    Canvas(
        modifier = modifier.drawWithCache {
            val scale = size.height / SplashHelmet.VIEW_HEIGHT
            fun px(x: Float) = (x - SplashHelmet.VIEW_LEFT) * scale
            fun py(y: Float) = (y - SplashHelmet.VIEW_TOP) * scale

            val strokes = SplashHelmet.strokes.map { stroke ->
                val path = Path()
                for (seg in stroke.segs) {
                    when (seg) {
                        is SplashHelmet.Seg.Move -> path.moveTo(px(seg.x), py(seg.y))
                        is SplashHelmet.Seg.Line -> path.lineTo(px(seg.x), py(seg.y))
                        is SplashHelmet.Seg.Cubic ->
                            path.cubicTo(px(seg.x1), py(seg.y1), px(seg.x2), py(seg.y2), px(seg.x), py(seg.y))
                    }
                }
                val measure = PathMeasure().apply { setPath(path, false) }
                DrawnStroke(path, stroke.group, measure, measure.length)
            }

            // Vlasi perjanice: od unutrašnjeg do spoljnog luka, na jednakim razmacima po dužini luka.
            val inner = strokes[SplashHelmet.strokes.indexOf(SplashHelmet.crestInner)]
            val outer = strokes[SplashHelmet.strokes.indexOf(SplashHelmet.crestOuter)]
            val hairs = (0 until SplashHelmet.HAIR_COUNT).map { i ->
                val f = (i + 0.5f) / SplashHelmet.HAIR_COUNT
                inner.measure.getPosition(inner.length * f) to outer.measure.getPosition(outer.length * f)
            }

            val shellWidth = 2.dp.toPx()
            val detailWidth = 1.25.dp.toPx()
            val hairWidth = 1.dp.toPx()
            val tipRadius = 6.dp.toPx()
            val segment = Path()

            onDrawBehind {
                val t = elapsedMs()
                for (s in strokes) {
                    val p = SplashTiming.strokeProgress(s.group, t)
                    if (p <= 0f) continue
                    val width = if (s.group == SplashHelmet.Group.SHELL) shellWidth else detailWidth
                    val style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    if (p >= 1f) {
                        drawPath(s.path, Color.White, style = style)
                    } else {
                        segment.reset()
                        s.measure.getSegment(0f, s.length * p, segment, true)
                        drawPath(segment, Color.White, style = style)
                        // Vrh pera: mala meka bela tačka dok se linija crta.
                        val tip = s.measure.getPosition(s.length * p)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.6f), Color.Transparent),
                                center = tip,
                                radius = tipRadius,
                            ),
                            radius = tipRadius,
                            center = tip,
                        )
                    }
                }
                hairs.forEachIndexed { i, (from, to) ->
                    val p = SplashTiming.hairProgress(i, SplashHelmet.HAIR_COUNT, t)
                    if (p > 0f) {
                        drawLine(
                            color = Color.White.copy(alpha = 0.55f),
                            start = from,
                            end = Offset(lerp(from.x, to.x, p), lerp(from.y, to.y, p)),
                            strokeWidth = hairWidth,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }
        },
    ) {}
}

/**
 * Znak AGOGA: postojeći splash_icon (beli znak 150 dp u platnu 288 dp), otkriven maskom sa mekom ivicom
 * sleva nadesno, uz jedan zlatni odsjaj samo preko slova. Slova se ne crtaju ponovo.
 */
@Composable
private fun Wordmark(elapsedMs: () -> Long) {
    Box(
        modifier = Modifier
            .size(width = 160.dp, height = 48.dp)
            // Poseban sloj: odsjaj (SrcAtop) i maska (DstIn) deluju samo na slova, ne na crnu ispod.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                val t = elapsedMs()
                val reveal = SplashTiming.wordmarkReveal(t)
                if (reveal <= 0f) return@drawWithContent
                drawContent()
                SplashTiming.glint(t)?.let { g ->
                    val band = size.width * 0.18f
                    val cx = lerp(-band * 2f, size.width + band * 2f, g)
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, AgogaGold.copy(alpha = 0.85f), AgogaGoldLight, AgogaGold.copy(alpha = 0.85f), Color.Transparent),
                            start = Offset(cx - band, 0f),
                            end = Offset(cx + band, size.height),
                        ),
                        blendMode = BlendMode.SrcAtop,
                    )
                }
                if (reveal < 1f) {
                    val edge = size.width * 0.25f
                    val front = lerp(-edge, size.width, reveal)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Black, Color.Transparent),
                            startX = front,
                            endX = front + edge,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Ista slika kao sistemski splash (288 dp platno, znak 150 dp); izlazi van kutije, a sloj ga seče.
        // Ukras: TalkBack ime aplikacije već čita (BRAND.md, Pristupačnost).
        Image(
            painter = painterResource(R.drawable.splash_icon),
            contentDescription = null,
            modifier = Modifier.requiredSize(288.dp),
        )
    }
}
