package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.GameMode
import com.example.data.ThemeConfig
import com.example.ui.theme.parseHexColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ThemeArenaBackground(
    config: ThemeConfig,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val top = parseHexColor(config.bgTopHex)
    val bottom = parseHexColor(config.bgBottomHex)
    val primary = parseHexColor(config.primaryHex)
    val secondary = parseHexColor(config.secondaryHex)
    val inf = rememberInfiniteTransition(label = "bgEffect")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )

    Box(
        modifier = modifier.background(Brush.verticalGradient(listOf(top, bottom)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            when (config.backgroundEffect) {
                "grid" -> {
                    val step = size.width / 8f
                    val alpha = 0.09f + 0.04f * sin(phase * 2f * PI).toFloat()
                    var x = 0f
                    while (x <= size.width) {
                        drawLine(primary.copy(alpha = alpha), Offset(x, 0f), Offset(x, size.height), 1f)
                        x += step
                    }
                    var y = (phase * step) % step
                    while (y <= size.height) {
                        drawLine(primary.copy(alpha = alpha), Offset(0f, y), Offset(size.width, y), 1f)
                        y += step
                    }
                }
                "stars" -> {
                    for (i in 0 until 26) {
                        val sx = ((i * 73.1f) % 100f) / 100f * size.width
                        val sy = ((i * 41.7f + phase * 18f) % 100f) / 100f * size.height
                        val twinkle = 0.25f + 0.55f * (0.5f + 0.5f * sin((phase * 4f + i) * PI).toFloat())
                        drawCircle(
                            color = (if (i % 2 == 0) primary else secondary).copy(alpha = twinkle),
                            radius = (1.8f + (i % 3) * 1.4f).dp.toPx(),
                            center = Offset(sx, sy)
                        )
                    }
                }
                "matrix" -> {
                    val cols = 12
                    val colW = size.width / cols
                    for (c in 0 until cols) {
                        val headY = (((phase * (1.2f + (c % 4) * 0.25f)) + c * 0.19f) % 1f) * size.height
                        drawRect(
                            brush = Brush.verticalGradient(
                                listOf(Color.Transparent, primary.copy(alpha = 0.22f)),
                                startY = (headY - 140f).coerceAtLeast(0f),
                                endY = headY
                            ),
                            topLeft = Offset(c * colW + colW * 0.4f, (headY - 140f).coerceAtLeast(0f)),
                            size = Size(3.dp.toPx(), 140f)
                        )
                    }
                }
                "aura", "glass" -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(primary.copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(size.width * 0.18f, size.height * (0.2f + 0.06f * sin(phase * 2f * PI).toFloat())),
                            radius = size.width * 0.7f
                        )
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(secondary.copy(alpha = 0.18f), Color.Transparent),
                            center = Offset(size.width * 0.85f, size.height * (0.78f - 0.05f * sin(phase * 2f * PI).toFloat())),
                            radius = size.width * 0.65f
                        )
                    )
                }
                else -> Unit
            }
        }
        content()
    }
}

@Composable
fun RoyaleGameBoard(
    mode: GameMode,
    board: List<String>,
    macroBoard: List<String>,
    activeSubBoard: Int,
    winningLine: List<Int>,
    winner: String,
    themeConfig: ThemeConfig,
    enabled: Boolean,
    onCellClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val boardBg = parseHexColor(themeConfig.boardBgHex)
    val gridColor = parseHexColor(themeConfig.gridLineHex)
    val xColor = parseHexColor(themeConfig.xHex)
    val oColor = parseHexColor(themeConfig.oHex)
    val winColor = parseHexColor(themeConfig.winLineHex)
    val primaryColor = parseHexColor(themeConfig.primaryHex)
    val glowFactor = themeConfig.glowIntensity / 100f

    val winLineProgress = remember(winningLine, winner) { Animatable(0f) }
    LaunchedEffect(winningLine, winner) {
        if (winningLine.isNotEmpty() && (winner == "X" || winner == "O")) {
            winLineProgress.snapTo(0f)
            winLineProgress.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        } else {
            winLineProgress.snapTo(0f)
        }
    }

    val burstProgress = remember(winner) { Animatable(0f) }
    LaunchedEffect(winner) {
        if (winner == "X" || winner == "O") {
            burstProgress.snapTo(0f)
            burstProgress.animateTo(1f, tween(950, easing = FastOutSlowInEasing))
        } else {
            burstProgress.snapTo(0f)
        }
    }

    val shapeRadius = if (themeConfig.boardStyle == "matrix" || themeConfig.buttonStyle == "sharp") 12.dp else 22.dp
    val borderWidth = if (themeConfig.boardStyle == "outlined" || themeConfig.boardStyle == "hologram") 2.dp else 1.dp

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(shapeRadius))
            .background(
                when (themeConfig.boardStyle) {
                    "glass" -> boardBg.copy(alpha = 0.86f)
                    "hologram" -> boardBg.copy(alpha = 0.78f)
                    else -> boardBg
                }
            )
            .border(
                width = borderWidth,
                brush = Brush.linearGradient(
                    listOf(gridColor.copy(alpha = 0.7f), primaryColor.copy(alpha = 0.35f))
                ),
                shape = RoundedCornerShape(shapeRadius)
            )
            .padding(if (mode == GameMode.ULTIMATE) 8.dp else 12.dp)
    ) {
        if (mode == GameMode.ULTIMATE) {
            UltimateBoardGrid(
                board = board,
                macroBoard = macroBoard,
                activeSubBoard = activeSubBoard,
                winningLine = winningLine,
                xColor = xColor,
                oColor = oColor,
                gridColor = gridColor,
                winColor = winColor,
                primaryColor = primaryColor,
                glowFactor = glowFactor,
                symbolStyle = themeConfig.symbolStyle,
                enabled = enabled && winner.isEmpty(),
                onCellClick = onCellClick
            )
        } else {
            val dim = mode.boardSize
            StandardBoardGrid(
                dim = dim,
                board = board,
                winningLine = winningLine,
                winLineProgress = winLineProgress.value,
                xColor = xColor,
                oColor = oColor,
                gridColor = gridColor,
                winColor = winColor,
                glowFactor = glowFactor,
                symbolStyle = themeConfig.symbolStyle,
                animationStyle = themeConfig.animationStyle,
                enabled = enabled && winner.isEmpty(),
                onCellClick = onCellClick
            )
        }

        // Animated victory burst overlay
        if ((winner == "X" || winner == "O") && burstProgress.value in 0.01f..0.99f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = burstProgress.value
                val cx = size.width / 2f
                val cy = size.height / 2f
                val count = if (themeConfig.winEffect == "confetti") 28 else 18
                for (i in 0 until count) {
                    val angle = (2.0 * PI * i / count) + p * 0.4
                    val dist = size.minDimension * 0.48f * p
                    val px = cx + (cos(angle) * dist).toFloat()
                    val py = cy + (sin(angle) * dist).toFloat()
                    val color = when {
                        i % 3 == 0 -> winColor
                        i % 3 == 1 -> xColor
                        else -> oColor
                    }.copy(alpha = (1f - p).coerceIn(0f, 1f))
                    drawCircle(color, radius = (6f * (1f - p * 0.5f)).dp.toPx(), center = Offset(px, py))
                }
                if (themeConfig.winEffect == "shockwave" || themeConfig.winEffect == "glow") {
                    drawCircle(
                        color = winColor.copy(alpha = (1f - p) * 0.65f),
                        radius = size.minDimension * 0.52f * p,
                        center = Offset(cx, cy),
                        style = Stroke(width = 4.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun StandardBoardGrid(
    dim: Int,
    board: List<String>,
    winningLine: List<Int>,
    winLineProgress: Float,
    xColor: Color,
    oColor: Color,
    gridColor: Color,
    winColor: Color,
    glowFactor: Float,
    symbolStyle: String,
    animationStyle: String,
    enabled: Boolean,
    onCellClick: (Int) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Grid lines
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cellW = size.width / dim
            val cellH = size.height / dim
            val strokePx = if (dim == 3) 3.dp.toPx() else 2.2.dp.toPx()
            for (i in 1 until dim) {
                if (glowFactor > 0.25f) {
                    drawLine(gridColor.copy(alpha = 0.22f * glowFactor), Offset(i * cellW, 10f), Offset(i * cellW, size.height - 10f), strokePx * 3.2f, StrokeCap.Round)
                    drawLine(gridColor.copy(alpha = 0.22f * glowFactor), Offset(10f, i * cellH), Offset(size.width - 10f, i * cellH), strokePx * 3.2f, StrokeCap.Round)
                }
                drawLine(gridColor.copy(alpha = 0.85f), Offset(i * cellW, 10f), Offset(i * cellW, size.height - 10f), strokePx, StrokeCap.Round)
                drawLine(gridColor.copy(alpha = 0.85f), Offset(10f, i * cellH), Offset(size.width - 10f, i * cellH), strokePx, StrokeCap.Round)
            }
        }

        // Clickable cells
        Column(modifier = Modifier.fillMaxSize()) {
            for (r in 0 until dim) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    for (c in 0 until dim) {
                        val idx = r * dim + c
                        val mark = board.getOrElse(idx) { "" }
                        val isWinningCell = idx in winningLine
                        val canTap = enabled && mark.isEmpty()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .testTag("cell_$idx")
                                .semantics {
                                    contentDescription = if (mark.isEmpty()) "Row ${r + 1}, Column ${c + 1}, Empty"
                                    else "Row ${r + 1}, Column ${c + 1}, $mark"
                                }
                                .clickable(enabled = canTap) { onCellClick(idx) }
                                .padding(if (dim == 3) 14.dp else 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (mark.isNotEmpty()) {
                                AnimatedSymbol(
                                    symbol = mark,
                                    color = if (isWinningCell) winColor else if (mark == "X") xColor else oColor,
                                    glowFactor = if (isWinningCell) 1f else glowFactor,
                                    symbolStyle = symbolStyle,
                                    animationStyle = animationStyle,
                                    strokeDp = if (dim == 3) 9.dp else 6.5.dp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Winning strike line
        if (winningLine.size >= 2 && winLineProgress > 0f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val first = winningLine.first()
                val last = winningLine.last()
                val cellW = size.width / dim
                val cellH = size.height / dim
                val start = Offset((first % dim + 0.5f) * cellW, (first / dim + 0.5f) * cellH)
                val end = Offset((last % dim + 0.5f) * cellW, (last / dim + 0.5f) * cellH)
                val currentEnd = Offset(
                    start.x + (end.x - start.x) * winLineProgress,
                    start.y + (end.y - start.y) * winLineProgress
                )
                drawLine(winColor.copy(alpha = 0.35f), start, currentEnd, 18.dp.toPx(), StrokeCap.Round)
                drawLine(winColor, start, currentEnd, 6.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun UltimateBoardGrid(
    board: List<String>,
    macroBoard: List<String>,
    activeSubBoard: Int,
    winningLine: List<Int>,
    xColor: Color,
    oColor: Color,
    gridColor: Color,
    winColor: Color,
    primaryColor: Color,
    glowFactor: Float,
    symbolStyle: String,
    enabled: Boolean,
    onCellClick: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        for (mr in 0 until 3) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (mc in 0 until 3) {
                    val subIdx = mr * 3 + mc
                    val subWinner = macroBoard.getOrElse(subIdx) { "" }
                    val isSubActive = enabled && subWinner.isEmpty() && (activeSubBoard == -1 || activeSubBoard == subIdx)
                    val isMacroWin = subIdx in winningLine

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                when {
                                    isMacroWin -> winColor.copy(alpha = 0.2f)
                                    isSubActive -> primaryColor.copy(alpha = 0.14f)
                                    else -> Color.Transparent
                                }
                            )
                            .border(
                                width = if (isSubActive) 1.5.dp else 1.dp,
                                color = if (isSubActive) primaryColor else gridColor.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .padding(3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (subWinner == "X" || subWinner == "O") {
                            AnimatedSymbol(
                                symbol = subWinner,
                                color = if (isMacroWin) winColor else if (subWinner == "X") xColor else oColor,
                                glowFactor = glowFactor,
                                symbolStyle = symbolStyle,
                                strokeDp = 6.dp,
                                animationStyle = "spring",
                                modifier = Modifier.padding(10.dp)
                            )
                        } else {
                            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                for (r in 0 until 3) {
                                    Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        for (c in 0 until 3) {
                                            val globalIdx = subIdx * 9 + r * 3 + c
                                            val mark = board.getOrElse(globalIdx) { "" }
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxSize()
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(gridColor.copy(alpha = if (mark.isEmpty() && isSubActive) 0.1f else 0.04f))
                                                    .testTag("ucell_$globalIdx")
                                                    .clickable(enabled = isSubActive && mark.isEmpty()) { onCellClick(globalIdx) }
                                                    .padding(3.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (mark.isNotEmpty()) {
                                                    AnimatedSymbol(
                                                        symbol = mark,
                                                        color = if (mark == "X") xColor else oColor,
                                                        glowFactor = glowFactor * 0.6f,
                                                        symbolStyle = symbolStyle,
                                                        animationStyle = "snappy",
                                                        strokeDp = 2.6.dp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AnimatedSymbol(
    symbol: String,
    color: Color,
    glowFactor: Float,
    symbolStyle: String,
    animationStyle: String,
    strokeDp: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val progress = remember(symbol) { Animatable(0f) }
    LaunchedEffect(symbol) {
        progress.snapTo(0f)
        when (animationStyle) {
            "spring" -> progress.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow))
            "snappy" -> progress.animateTo(1f, tween(150, easing = FastOutSlowInEasing))
            else -> progress.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val p = progress.value.coerceIn(0f, 1.15f)
        val strokePx = strokeDp.toPx()
        val inset = strokePx * 0.9f
        if (symbol == "X") {
            drawStyledX(color, glowFactor, symbolStyle, strokePx, inset, p)
        } else {
            drawStyledO(color, glowFactor, symbolStyle, strokePx, inset, p)
        }
    }
}

private fun DrawScope.drawStyledX(
    color: Color,
    glow: Float,
    style: String,
    stroke: Float,
    inset: Float,
    progress: Float
) {
    val p1 = (progress * 2f).coerceIn(0f, 1f)
    val p2 = ((progress - 0.35f) * 2f).coerceIn(0f, 1f)
    val cap = if (style == "sharp" || style == "pixel") StrokeCap.Square else StrokeCap.Round
    val dash = if (style == "pixel") PathEffect.dashPathEffect(floatArrayOf(stroke * 1.1f, stroke * 0.55f)) else null

    val a1 = Offset(inset, inset)
    val b1 = Offset(a1.x + (size.width - 2 * inset) * p1, a1.y + (size.height - 2 * inset) * p1)
    if (glow > 0.15f && (style == "neon" || style == "royal" || style == "double")) {
        drawLine(color.copy(alpha = 0.25f * glow), a1, b1, stroke * 2.5f, cap)
    }
    drawLine(color, a1, b1, stroke, cap, pathEffect = dash)
    if (style == "double" || style == "hollow") {
        drawLine(Color.White.copy(alpha = 0.65f), a1, b1, stroke * 0.28f, cap)
    }

    if (p2 > 0f) {
        val a2 = Offset(size.width - inset, inset)
        val b2 = Offset(a2.x - (size.width - 2 * inset) * p2, a2.y + (size.height - 2 * inset) * p2)
        if (glow > 0.15f && (style == "neon" || style == "royal" || style == "double")) {
            drawLine(color.copy(alpha = 0.25f * glow), a2, b2, stroke * 2.5f, cap)
        }
        drawLine(color, a2, b2, stroke, cap, pathEffect = dash)
        if (style == "double" || style == "hollow") {
            drawLine(Color.White.copy(alpha = 0.65f), a2, b2, stroke * 0.28f, cap)
        }
    }
}

private fun DrawScope.drawStyledO(
    color: Color,
    glow: Float,
    style: String,
    stroke: Float,
    inset: Float,
    progress: Float
) {
    val sweep = (360f * progress).coerceIn(0f, 360f)
    val topLeft = Offset(inset, inset)
    val arcSize = Size(size.width - 2 * inset, size.height - 2 * inset)
    val dash = if (style == "pixel") PathEffect.dashPathEffect(floatArrayOf(stroke * 1.2f, stroke * 0.5f)) else null

    if (style == "sharp") {
        drawRoundRect(
            color = color,
            topLeft = topLeft,
            size = arcSize,
            cornerRadius = CornerRadius(stroke * 0.6f, stroke * 0.6f),
            style = Stroke(width = stroke)
        )
        return
    }
    if (glow > 0.15f && (style == "neon" || style == "royal" || style == "double")) {
        drawArc(color.copy(alpha = 0.25f * glow), -90f, sweep, false, topLeft, arcSize, style = Stroke(stroke * 2.5f, cap = StrokeCap.Round))
    }
    drawArc(color, -90f, sweep, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round, pathEffect = dash))
    if (style == "double" || style == "hollow") {
        drawArc(Color.White.copy(alpha = 0.6f), -90f, sweep, false, topLeft, arcSize, style = Stroke(stroke * 0.28f, cap = StrokeCap.Round))
    }
}

@Composable
fun ThemePreviewMiniBoard(
    config: ThemeConfig,
    modifier: Modifier = Modifier
) {
    val previewBoard = remember { listOf("X", "O", "X", "", "X", "O", "O", "", "X") }
    RoyaleGameBoard(
        mode = GameMode.CLASSIC_3X3,
        board = previewBoard,
        macroBoard = emptyList(),
        activeSubBoard = -1,
        winningLine = listOf(0, 4, 8),
        winner = "",
        themeConfig = config,
        enabled = false,
        onCellClick = {},
        modifier = modifier
    )
}
