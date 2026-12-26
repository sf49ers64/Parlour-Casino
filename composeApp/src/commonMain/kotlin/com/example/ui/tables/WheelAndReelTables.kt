package com.example.ui.tables

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.*
import com.example.model.TableStakes
import com.example.ui.components.SuitPip
import com.example.ui.components.WagerChipSelectorRow
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Compact circular European (blue with 12 gold stars) or American (stars & stripes) flag toggle
 * placed in the top app bar when playing Roulette.
 */
@Composable
fun RouletteVariantFlagButton(
    variant: RouletteVariant,
    enabled: Boolean,
    onToggleVariant: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = if (variant == RouletteVariant.EUROPEAN) {
        "European Roulette (0). Tap to switch to American Roulette"
    } else {
        "American Roulette (0 and 00). Tap to switch to European Roulette"
    }

    IconButton(
        onClick = onToggleVariant,
        enabled = enabled,
        modifier = modifier
            .semantics { contentDescription = label }
            .testTag("roulette_variant_flag_button")
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .border(
                    width = 1.5.dp,
                    color = if (enabled) BrassGoldBright else BrassGold.copy(alpha = 0.45f),
                    shape = CircleShape
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val cx = w / 2f
                val cy = h / 2f
                val r = size.minDimension / 2f

                if (variant == RouletteVariant.EUROPEAN) {
                    // European Union deep royal blue circle with 12 gold stars
                    drawCircle(color = Color(0xFF003399), radius = r, center = Offset(cx, cy))
                    val starRingR = r * 0.64f
                    val starOuterR = r * 0.145f
                    val starInnerR = starOuterR * 0.44f
                    val starColor = Color(0xFFFFCC00)
                    for (i in 0 until 12) {
                        val angleRad = (i * 30.0 - 90.0) * (PI / 180.0)
                        val sx = cx + starRingR * cos(angleRad).toFloat()
                        val sy = cy + starRingR * sin(angleRad).toFloat()
                        val starPath = Path().apply {
                            for (p in 0 until 10) {
                                val pr = if (p % 2 == 0) starOuterR else starInnerR
                                val pa = (p * 36.0 - 90.0) * (PI / 180.0)
                                val px = sx + pr * cos(pa).toFloat()
                                val py = sy + pr * sin(pa).toFloat()
                                if (p == 0) moveTo(px, py) else lineTo(px, py)
                            }
                            close()
                        }
                        drawPath(starPath, color = starColor)
                    }
                } else {
                    // American Flag (13 alternating red/white stripes + blue canton with stars)
                    val stripeCount = 13
                    val stripeH = h / stripeCount
                    for (s in 0 until stripeCount) {
                        drawRect(
                            color = if (s % 2 == 0) Color(0xFFB22234) else Color.White,
                            topLeft = Offset(0f, s * stripeH),
                            size = Size(w, stripeH + 0.5f)
                        )
                    }
                    val cantonW = w * 0.54f
                    val cantonH = stripeH * 7f
                    drawRect(
                        color = Color(0xFF1E3A7A),
                        topLeft = Offset.Zero,
                        size = Size(cantonW, cantonH)
                    )
                    // Crisp staggered star grid inside canton
                    val rows = 3
                    val cols = 4
                    val dotR = (r * 0.068f).coerceAtLeast(1.1f)
                    for (row in 0 until rows) {
                        for (col in 0 until cols) {
                            val x = cantonW * (0.18f + col * 0.22f + if (row % 2 == 1) 0.06f else 0f)
                            val y = cantonH * (0.24f + row * 0.26f)
                            if (x < cantonW - dotR) {
                                drawCircle(Color.White, radius = dotR, center = Offset(x, y))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RouletteTableView(
    state: RouletteState,
    bankroll: Int,
    stakes: TableStakes,
    onSelectChip: (Int) -> Unit,
    onPlaceBet: (RouletteBetSpot) -> Unit,
    onClearBets: () -> Unit,
    onRebet: () -> Unit,
    onSpin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val finish = LocalTableFinish.current
    // 0 = Outside, 1 = 1..12, 2 = 13..24, 3 = 25..36 (constant 2-row height across all tabs -> zero scrolling!)
    var selectedFeltTab by rememberSaveable { mutableIntStateOf(0) }

    val animatedWheelRotation by animateFloatAsState(
        targetValue = state.wheelRotationDeg,
        animationSpec = tween(durationMillis = 1550, easing = FastOutSlowInEasing),
        label = "roulette_wheel_spin"
    )
    val animatedBallRotation by animateFloatAsState(
        targetValue = state.ballRotationDeg,
        animationSpec = tween(durationMillis = 1550, easing = FastOutSlowInEasing),
        label = "roulette_ball_orbit"
    )
    val animatedBallRadiusFactor by animateFloatAsState(
        targetValue = if (state.isSpinning) 0.88f else 0.56f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "roulette_ball_drop"
    )

    val dozen1Bets = state.bets.filterKeys { it is RouletteBetSpot.Straight && it.number in 1..12 }.values.sum()
    val dozen2Bets = state.bets.filterKeys { it is RouletteBetSpot.Straight && it.number in 13..24 }.values.sum()
    val dozen3Bets = state.bets.filterKeys { it is RouletteBetSpot.Straight && it.number in 25..36 }.values.sum()
    val zeroBets = (state.bets[RouletteBetSpot.Straight(0)] ?: 0) +
        (state.bets[RouletteBetSpot.Straight(RouletteEngine.DOUBLE_ZERO)] ?: 0)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Compact Side-by-Side Numbered Wheel + Result & Recent History Plinth
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = ParlorEspresso.copy(alpha = 0.42f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.2.dp, finish.brassTrim.copy(alpha = 0.52f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RouletteWheelCanvas(
                    variant = state.variant,
                    rotationDeg = animatedWheelRotation,
                    ballRotationDeg = animatedBallRotation,
                    ballRadiusFactor = animatedBallRadiusFactor,
                    showBall = state.lastWinningNumber != null || state.isSpinning,
                    modifier = Modifier
                        .size(146.dp)
                        .testTag("roulette_wheel_canvas")
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val lastNum = state.lastWinningNumber
                    if (lastNum != null && !state.isSpinning) {
                        val pocketColor = RouletteEngine.pocketColor(lastNum)
                        val badgeColor = when (pocketColor) {
                            RoulettePocketColor.GREEN -> EmeraldBaize
                            RoulettePocketColor.RED -> PieceCrimson
                            RoulettePocketColor.BLACK -> PieceObsidian
                        }
                        val detailLine = when {
                            lastNum == 0 -> "Single Zero"
                            lastNum == RouletteEngine.DOUBLE_ZERO -> "Double Zero"
                            else -> {
                                val parity = if (lastNum % 2 == 0) "Even" else "Odd"
                                val half = if (lastNum <= 18) "1–18" else "19–36"
                                "$parity · $half"
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor)
                                    .border(1.8.dp, BrassGoldBright, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = RouletteEngine.pocketLabel(lastNum),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = WarmIvory
                                )
                            }
                            Column {
                                Text(
                                    text = when (pocketColor) {
                                        RoulettePocketColor.GREEN -> "Green"
                                        RoulettePocketColor.RED -> "Red"
                                        RoulettePocketColor.BLACK -> "Black"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = WarmIvory
                                )
                                Text(
                                    text = detailLine,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmSand
                                )
                            }
                        }

                        if (state.lastPayout > 0 && state.totalBet == 0) {
                            Text(
                                text = if (state.lastNetDelta > 0) {
                                    "Won +${state.lastNetDelta} chips (Paid ${state.lastPayout})"
                                } else {
                                    "Broke even (${state.lastPayout} returned)"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = LegalMoveGlow,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Text(
                            text = if (state.isSpinning) {
                                "Ivory ball in motion..."
                            } else {
                                "Tap felt to stack chips, then Spin."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmSand
                        )
                    }

                    if (state.history.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            state.history.take(6).forEachIndexed { idx, num ->
                                val c = when (RouletteEngine.pocketColor(num)) {
                                    RoulettePocketColor.GREEN -> EmeraldBaize
                                    RoulettePocketColor.RED -> PieceCrimson
                                    RoulettePocketColor.BLACK -> PieceObsidian
                                }
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(c)
                                        .border(
                                            width = if (idx == 0) 1.6.dp else 1.dp,
                                            color = if (idx == 0) BrassGoldBright else BrassGold.copy(alpha = 0.45f),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = RouletteEngine.pocketLabel(num),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = WarmIvory
                                    )
                                }
                            }
                        }
                    }

                    if (state.totalBet > 0) {
                        Surface(
                            color = BrassGoldContainer.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = "Staked: ${state.totalBet} (${state.bets.size} spot${if (state.bets.size == 1) "" else "s"})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = BrassGoldBright,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }

        state.hintText?.let { HintPillBanner(it) }

        // 2. Constant-Height 4-Tab Betting Felt (Outside | 1–12 | 13–24 | 25–36 with green 0/00)
        Surface(
            color = ParlorEspresso.copy(alpha = 0.48f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.2.dp, finish.brassTrim.copy(alpha = 0.52f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(9.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ParlorMahogany.copy(alpha = 0.78f))
                        .border(1.dp, BrassGold.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    RouletteFeltTabPill(
                        title = "Outside",
                        staked = state.outsideBetTotal,
                        selected = selectedFeltTab == 0,
                        onClick = { selectedFeltTab = 0 },
                        modifier = Modifier
                            .weight(1.25f)
                            .testTag("roulette_tab_outside")
                    )
                    RouletteFeltTabPill(
                        title = "1–12",
                        staked = dozen1Bets + zeroBets,
                        selected = selectedFeltTab == 1,
                        onClick = { selectedFeltTab = 1 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("roulette_tab_numbers")
                    )
                    RouletteFeltTabPill(
                        title = "13–24",
                        staked = dozen2Bets,
                        selected = selectedFeltTab == 2,
                        onClick = { selectedFeltTab = 2 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("roulette_tab_numbers_2")
                    )
                    RouletteFeltTabPill(
                        title = "25–36",
                        staked = dozen3Bets,
                        selected = selectedFeltTab == 3,
                        onClick = { selectedFeltTab = 3 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("roulette_tab_numbers_3")
                    )
                }

                if (selectedFeltTab == 0) {
                    // Clean 2-row Outside Bets grid
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RouletteSpotCell(
                                spot = RouletteBetSpot.Red,
                                amount = state.bets[RouletteBetSpot.Red] ?: 0,
                                bgColor = PieceCrimsonDark,
                                enabled = !state.isSpinning,
                                onClick = { onPlaceBet(RouletteBetSpot.Red) },
                                modifier = Modifier.weight(1f),
                                subLabel = "1:1"
                            )
                            RouletteSpotCell(
                                spot = RouletteBetSpot.Black,
                                amount = state.bets[RouletteBetSpot.Black] ?: 0,
                                bgColor = PieceObsidian,
                                enabled = !state.isSpinning,
                                onClick = { onPlaceBet(RouletteBetSpot.Black) },
                                modifier = Modifier.weight(1f),
                                subLabel = "1:1"
                            )
                            RouletteSpotCell(
                                spot = RouletteBetSpot.Even,
                                amount = state.bets[RouletteBetSpot.Even] ?: 0,
                                bgColor = ParlorMahogany,
                                enabled = !state.isSpinning,
                                onClick = { onPlaceBet(RouletteBetSpot.Even) },
                                modifier = Modifier.weight(1f),
                                subLabel = "1:1"
                            )
                            RouletteSpotCell(
                                spot = RouletteBetSpot.Odd,
                                amount = state.bets[RouletteBetSpot.Odd] ?: 0,
                                bgColor = ParlorMahogany,
                                enabled = !state.isSpinning,
                                onClick = { onPlaceBet(RouletteBetSpot.Odd) },
                                modifier = Modifier.weight(1f),
                                subLabel = "1:1"
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            RouletteSpotCell(
                                spot = RouletteBetSpot.Low,
                                amount = state.bets[RouletteBetSpot.Low] ?: 0,
                                bgColor = ParlorMahogany,
                                enabled = !state.isSpinning,
                                onClick = { onPlaceBet(RouletteBetSpot.Low) },
                                modifier = Modifier.weight(1f),
                                subLabel = "1:1"
                            )
                            RouletteSpotCell(
                                spot = RouletteBetSpot.Dozen1,
                                amount = state.bets[RouletteBetSpot.Dozen1] ?: 0,
                                bgColor = BrassGoldContainer,
                                enabled = !state.isSpinning,
                                onClick = { onPlaceBet(RouletteBetSpot.Dozen1) },
                                modifier = Modifier.weight(1f),
                                subLabel = "2:1"
                            )
                            RouletteSpotCell(
                                spot = RouletteBetSpot.Dozen2,
                                amount = state.bets[RouletteBetSpot.Dozen2] ?: 0,
                                bgColor = BrassGoldContainer,
                                enabled = !state.isSpinning,
                                onClick = { onPlaceBet(RouletteBetSpot.Dozen2) },
                                modifier = Modifier.weight(1f),
                                subLabel = "2:1"
                            )
                            RouletteSpotCell(
                                spot = RouletteBetSpot.Dozen3,
                                amount = state.bets[RouletteBetSpot.Dozen3] ?: 0,
                                bgColor = BrassGoldContainer,
                                enabled = !state.isSpinning,
                                onClick = { onPlaceBet(RouletteBetSpot.Dozen3) },
                                modifier = Modifier.weight(1f),
                                subLabel = "2:1"
                            )
                            RouletteSpotCell(
                                spot = RouletteBetSpot.High,
                                amount = state.bets[RouletteBetSpot.High] ?: 0,
                                bgColor = ParlorMahogany,
                                enabled = !state.isSpinning,
                                onClick = { onPlaceBet(RouletteBetSpot.High) },
                                modifier = Modifier.weight(1f),
                                subLabel = "1:1"
                            )
                        }
                    }
                } else {
                    // Authentic 2-row Straight-Up Felt: green 0 (or 0 over 00) on left + 2x6 numbers (35:1)
                    val startNum = when (selectedFeltTab) {
                        1 -> 1
                        2 -> 13
                        else -> 25
                    }
                    val zeroSpot = RouletteBetSpot.Straight(0)
                    val doubleZeroSpot = RouletteBetSpot.Straight(RouletteEngine.DOUBLE_ZERO)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left green zero column (exact 102.dp height matching the 2 rows of numbers)
                        if (state.variant == RouletteVariant.EUROPEAN) {
                            RouletteSpotCell(
                                spot = zeroSpot,
                                amount = state.bets[zeroSpot] ?: 0,
                                bgColor = EmeraldBaize,
                                enabled = !state.isSpinning,
                                onClick = { onPlaceBet(zeroSpot) },
                                modifier = Modifier
                                    .weight(1.05f)
                                    .height(102.dp),
                                compact = true,
                                subLabel = "35:1"
                            )
                        } else {
                            Column(
                                modifier = Modifier.weight(1.05f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                RouletteSpotCell(
                                    spot = zeroSpot,
                                    amount = state.bets[zeroSpot] ?: 0,
                                    bgColor = EmeraldBaize,
                                    enabled = !state.isSpinning,
                                    onClick = { onPlaceBet(zeroSpot) },
                                    modifier = Modifier.fillMaxWidth(),
                                    compact = true
                                )
                                RouletteSpotCell(
                                    spot = doubleZeroSpot,
                                    amount = state.bets[doubleZeroSpot] ?: 0,
                                    bgColor = EmeraldBaize,
                                    enabled = !state.isSpinning,
                                    onClick = { onPlaceBet(doubleZeroSpot) },
                                    modifier = Modifier.fillMaxWidth(),
                                    compact = true
                                )
                            }
                        }

                        // Right 2 rows of 6 numbers for the active dozen
                        Column(
                            modifier = Modifier.weight(6f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (row in 0 until 2) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    for (col in 0 until 6) {
                                        val num = startNum + row * 6 + col
                                        val spot = RouletteBetSpot.Straight(num)
                                        val color = if (num in RouletteEngine.RED_NUMBERS) PieceCrimsonDark else PieceObsidian
                                        RouletteSpotCell(
                                            spot = spot,
                                            amount = state.bets[spot] ?: 0,
                                            bgColor = color,
                                            enabled = !state.isSpinning,
                                            onClick = { onPlaceBet(spot) },
                                            modifier = Modifier.weight(1f),
                                            compact = true
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Unpinned Chip Selector & Spin Card (matching rounded border style)
        Surface(
            color = ParlorMahogany.copy(alpha = 0.88f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.2.dp, finish.brassTrim.copy(alpha = 0.52f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WagerChipSelectorRow(
                    chipValues = stakes.chipValues,
                    selectedValue = state.selectedChip,
                    bankroll = bankroll,
                    onSelectChip = onSelectChip
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onClearBets,
                        enabled = !state.isSpinning && state.totalBet > 0,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("roulette_clear_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear bets", modifier = Modifier.size(18.dp))
                    }
                    OutlinedButton(
                        onClick = onRebet,
                        enabled = !state.isSpinning && state.previousBets.isNotEmpty() && state.totalBet == 0,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("roulette_rebet_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rebet")
                    }
                    Button(
                        onClick = onSpin,
                        enabled = !state.isSpinning && state.totalBet > 0,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("roulette_spin_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = ParlorEspresso),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.isSpinning) "Spinning..." else "Spin (${state.totalBet})")
                    }
                }
            }
        }
    }
}

@Composable
private fun RouletteFeltTabPill(
    title: String,
    staked: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) BrassGoldDeep else Color.Transparent)
            .border(
                width = if (selected) 1.2.dp else 0.dp,
                color = if (selected) BrassGoldBright.copy(alpha = 0.85f) else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = if (selected) WarmIvory else WarmSand,
                maxLines = 1
            )
            if (staked > 0) {
                Text(
                    text = "$staked",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = BrassGoldBright,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun RouletteSpotCell(
    spot: RouletteBetSpot,
    amount: Int,
    bgColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    customLabel: String? = null,
    subLabel: String? = null
) {
    val hasBet = amount > 0
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(bgColor)
            .border(
                width = if (hasBet) 2.2.dp else 1.dp,
                color = if (hasBet) BrassGoldBright else BrassGold.copy(alpha = 0.34f),
                shape = RoundedCornerShape(11.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("roulette_spot_${spot.label.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
        ) {
            Text(
                text = customLabel ?: spot.label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (compact) 13.sp else 12.sp
                ),
                color = WarmIvory,
                maxLines = 1
            )
            if (hasBet) {
                Surface(
                    color = ParlorEspresso.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, BrassGoldBright)
                ) {
                    Text(
                        text = "$amount",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                        color = BrassGoldBright,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            } else if (subLabel != null) {
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = WarmSand.copy(alpha = 0.78f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun RouletteWheelCanvas(
    variant: RouletteVariant,
    rotationDeg: Float,
    ballRotationDeg: Float,
    ballRadiusFactor: Float,
    showBall: Boolean,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier) {
        val r = size.minDimension / 2f
        val cx = size.width / 2f
        val cy = size.height / 2f

        // Mahogany outer bowl & rim
        drawCircle(
            brush = Brush.radialGradient(listOf(WoodFrameInner, WoodFrameOuter, ParlorEspresso)),
            radius = r,
            center = Offset(cx, cy)
        )
        drawCircle(BrassGold, r - 2.dp.toPx(), Offset(cx, cy), style = Stroke(2.5.dp.toPx()))
        drawCircle(ParlorEspresso.copy(alpha = 0.6f), r * 0.90f, Offset(cx, cy), style = Stroke(4.dp.toPx()))

        // 8 static brass diamond ball deflectors along outer mahogany bowl
        for (d in 0 until 8) {
            val angleRad = (d * 45.0) * (PI / 180.0)
            val dx = cx + r * 0.93f * cos(angleRad).toFloat()
            val dy = cy + r * 0.93f * sin(angleRad).toFloat()
            drawCircle(BrassGoldBright.copy(alpha = 0.85f), 2.2.dp.toPx(), Offset(dx, dy))
        }

        // Rotating 37-pocket (European) or 38-pocket (American) numbered rotor
        val pockets = RouletteEngine.wheelOrder(variant)
        val sliceDeg = 360f / pockets.size
        val outerRotorR = r * 0.86f
        val numberRingR = r * 0.755f
        val pocketDividerInnerR = r * 0.44f

        val numberFontSp = (r * 0.088f).coerceAtLeast(10f).toSp()
        val numberTextStyle = TextStyle(
            color = Color(0xFFFFF8E8),
            fontSize = numberFontSp,
            fontWeight = FontWeight.Bold
        )

        rotate(degrees = rotationDeg, pivot = Offset(cx, cy)) {
            pockets.forEachIndexed { idx, num ->
                val color = when (RouletteEngine.pocketColor(num)) {
                    RoulettePocketColor.GREEN -> EmeraldBaize
                    RoulettePocketColor.RED -> PieceCrimson
                    RoulettePocketColor.BLACK -> PieceObsidian
                }
                val startAngle = idx * sliceDeg - 90f - sliceDeg / 2f
                drawArc(
                    color = color,
                    startAngle = startAngle,
                    sweepAngle = sliceDeg,
                    useCenter = true,
                    topLeft = Offset(cx - outerRotorR, cy - outerRotorR),
                    size = Size(outerRotorR * 2f, outerRotorR * 2f)
                )
            }

            // Darker inner pocket canoe ring where the ivory ball settles
            drawCircle(
                color = Color.Black.copy(alpha = 0.24f),
                radius = r * 0.64f,
                center = Offset(cx, cy)
            )

            // Crisp brass pocket frets + radially oriented pocket numbers
            pockets.forEachIndexed { idx, num ->
                val dividerAngleRad = ((idx * sliceDeg - 90f - sliceDeg / 2f).toDouble()) * (PI / 180.0)
                val cosA = cos(dividerAngleRad).toFloat()
                val sinA = sin(dividerAngleRad).toFloat()
                drawLine(
                    color = BrassGold.copy(alpha = 0.72f),
                    start = Offset(cx + pocketDividerInnerR * cosA, cy + pocketDividerInnerR * sinA),
                    end = Offset(cx + outerRotorR * cosA, cy + outerRotorR * sinA),
                    strokeWidth = 0.9.dp.toPx()
                )

                // Draw radial pocket number centered inside its wedge
                rotate(degrees = idx * sliceDeg, pivot = Offset(cx, cy)) {
                    val measured = textMeasurer.measure(
                        text = RouletteEngine.pocketLabel(num),
                        style = numberTextStyle
                    )
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(
                            cx - measured.size.width / 2f,
                            cy - numberRingR - measured.size.height / 2f
                        )
                    )
                }
            }

            // Concentric gold separator rings
            drawCircle(BrassGold.copy(alpha = 0.85f), outerRotorR, Offset(cx, cy), style = Stroke(1.6.dp.toPx()))
            drawCircle(BrassGold.copy(alpha = 0.65f), r * 0.64f, Offset(cx, cy), style = Stroke(1.1.dp.toPx()))

            // Central mahogany turret + spun brass cross handle
            drawCircle(
                brush = Brush.radialGradient(listOf(WoodFrameInner, WoodFrameOuter)),
                radius = pocketDividerInnerR,
                center = Offset(cx, cy)
            )
            drawCircle(BrassGoldBright, pocketDividerInnerR, Offset(cx, cy), style = Stroke(2.dp.toPx()))
            drawLine(BrassGoldBright, Offset(cx - r * 0.24f, cy), Offset(cx + r * 0.24f, cy), 3.dp.toPx())
            drawLine(BrassGoldBright, Offset(cx, cy - r * 0.24f), Offset(cx, cy + r * 0.24f), 3.dp.toPx())
            drawCircle(BrassGold, r * 0.14f, Offset(cx, cy))
            drawCircle(BrassGoldBright, r * 0.06f, Offset(cx, cy))
        }

        // Orbiting ivory ball (counter-clockwise spin, settles into the winning pocket at 12 o'clock)
        if (showBall) {
            rotate(degrees = ballRotationDeg, pivot = Offset(cx, cy)) {
                val ballCenter = Offset(cx, cy - r * ballRadiusFactor)
                drawCircle(
                    color = Color.Black.copy(alpha = 0.45f),
                    radius = 5.2.dp.toPx(),
                    center = ballCenter + Offset(1.dp.toPx(), 1.5.dp.toPx())
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, PieceIvory, Color(0xFFCBBBA0)),
                        center = ballCenter - Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
                        radius = 6.dp.toPx()
                    ),
                    radius = 4.6.dp.toPx(),
                    center = ballCenter
                )
            }
        }

        // Top 12 o'clock brass indicator arrow
        val marker = Path().apply {
            moveTo(cx, cy - outerRotorR + 1.dp.toPx())
            lineTo(cx - 6.5.dp.toPx(), cy - r * 1.01f)
            lineTo(cx + 6.5.dp.toPx(), cy - r * 1.01f)
            close()
        }
        drawPath(marker, color = BrassGoldBright)
    }
}

@Composable
fun SlotsTableView(
    state: SlotsState,
    bankroll: Int,
    stakes: TableStakes,
    onSelectWager: (Int) -> Unit,
    onPullLever: () -> Unit,
    modifier: Modifier = Modifier
) {
    val finish = LocalTableFinish.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Vintage Mahogany & Brass 3-Reel Slot Machine Cabinet
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = WoodFrameOuter,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(2.5.dp, finish.brassTrim)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(WoodFrameInner, WoodFrameOuter, ParlorEspresso))
                    )
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Illuminated vintage marquee
                Surface(
                    color = CrimsonContainer,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.5.dp, BrassGoldBright)
                ) {
                    Text(
                        text = if (state.lastWinLabel.isNotBlank() && state.lastPayout > 0 && !state.isSpinning) {
                            "* ${state.lastWinLabel.uppercase()} *"
                        } else {
                            "PARLOR BRASS BANDIT · 50× JACKPOT"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = BrassGoldBright,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }

                // Three brass-framed rotating drum reels
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(ParlorEspresso)
                        .border(2.dp, BrassGold, RoundedCornerShape(18.dp))
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (idx in 0 until 3) {
                            val stopIndex = state.reelStopIndices.getOrElse(idx) {
                                SlotsEngine.visualIndexFor(state.reels.getOrElse(idx) { SlotSymbol.SEVEN }, idx)
                            }
                            SlotReelWindow(
                                reelIndex = idx,
                                spinId = state.spinId,
                                targetStopIndex = stopIndex,
                                isWinning = state.lastPayout > 0 && !state.isSpinning,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(132.dp)
                                    .testTag("slot_reel_$idx")
                            )
                        }
                    }

                    // Center brass payline indicator
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(BrassGoldBright.copy(alpha = 0.62f))
                    )
                }

                // Compact Paytable Strip
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ParlorEspresso.copy(alpha = 0.65f))
                        .border(1.dp, BrassGold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PayMiniSymbolCell(SlotSymbol.SEVEN, "×3", "50×", PieceCrimson)
                        PayMiniSymbolCell(SlotSymbol.DIAMOND, "×3", "25×", Color(0xFF4F9CE8))
                        PayMiniSymbolCell(SlotSymbol.BELL, "×3", "15×", BrassGoldBright)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PayMiniSymbolCell(SlotSymbol.BAR, "×3", "10×", BrassGold)
                        PayMiniSymbolCell(SlotSymbol.CLOVER, "×3", "7×", EmeraldBaizeLight)
                        PayMiniSymbolCell(SlotSymbol.CHERRY, "1/2/3", "1/2/5×", CrimsonVelvet)
                    }
                }
            }
        }

        state.hintText?.let { HintPillBanner(it) }

        // Wager Selector & Pull Lever
        Surface(
            color = ParlorMahogany.copy(alpha = 0.88f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Spin Wager: ${state.wager} Chips",
                    style = MaterialTheme.typography.titleSmall,
                    color = BrassGoldBright
                )
                WagerChipSelectorRow(
                    chipValues = stakes.chipValues,
                    selectedValue = state.wager,
                    bankroll = bankroll,
                    onSelectChip = onSelectWager
                )
                Button(
                    onClick = onPullLever,
                    enabled = !state.isSpinning && bankroll >= state.wager,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("slots_spin_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = ParlorEspresso),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (state.isSpinning) "Reels Rotating..." else "Pull Brass Lever (${state.wager} Chips)",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
        }
    }
}

/**
 * Mechanical cylindrical rotating slot drum that smoothly scrolls along [SlotsEngine.VISUAL_REEL_STRIP]
 * with staggered stops, 3D curved drum foreshortening, and shaded brass bezel depth.
 */
@Composable
private fun SlotReelWindow(
    reelIndex: Int,
    spinId: Int,
    targetStopIndex: Int,
    isWinning: Boolean,
    modifier: Modifier = Modifier
) {
    val strip = SlotsEngine.VISUAL_REEL_STRIP
    val stripSize = strip.size
    val density = LocalDensity.current
    val drumPos = remember { Animatable(targetStopIndex.toFloat()) }

    LaunchedEffect(spinId, targetStopIndex) {
        if (spinId == 0) {
            drumPos.snapTo(targetStopIndex.toFloat())
        } else {
            val currentMod = ((drumPos.value % stripSize) + stripSize) % stripSize
            val forwardDelta = ((targetStopIndex - currentMod) + stripSize) % stripSize
            val extraFullTurns = (2 + reelIndex) * stripSize
            val finalTarget = drumPos.value + extraFullTurns + forwardDelta
            drumPos.animateTo(
                targetValue = finalTarget,
                animationSpec = tween(
                    durationMillis = 920 + reelIndex * 360,
                    easing = CubicBezierEasing(0.16f, 0.86f, 0.28f, 1.03f)
                )
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFFC7B595), Color(0xFFFFFCF3), Color(0xFFFFFCF3), Color(0xFFC7B595))
                )
            )
            .border(
                width = if (isWinning) 2.5.dp else 1.4.dp,
                color = if (isWinning) BrassGoldBright else BrassOutline,
                shape = RoundedCornerShape(12.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        val windowHeightPx = with(density) { maxHeight.toPx() }
        val pos = drumPos.value
        val baseIndex = floor(pos).toInt()
        val frac = pos - baseIndex

        // Render adjacent strip symbols wrapped around a virtual rotating cylinder
        for (delta in -1..2) {
            val symbolIdx = ((baseIndex + delta) % stripSize + stripSize) % stripSize
            val symbol = strip[symbolIdx]
            val rel = frac - delta // 0 = dead center, -1 = above, +1 = below
            if (rel in -1.55f..1.55f) {
                val angleRad = (rel * 0.82f).coerceIn(-1.45f, 1.45f)
                val yOffsetPx = sin(angleRad) * (windowHeightPx * 0.56f)
                val foreshorten = cos(angleRad).coerceAtLeast(0.22f)
                val accent = slotSymbolAccent(symbol)

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.graphicsLayer {
                        translationY = yOffsetPx
                        scaleY = foreshorten
                        scaleX = 0.88f + 0.12f * foreshorten
                        rotationX = -rel * 44f
                        alpha = (foreshorten * 1.15f).coerceIn(0f, 1f)
                        cameraDistance = 10f * density.density
                    }
                ) {
                    SlotSymbolGlyph(
                        symbol = symbol,
                        accent = accent,
                        sizeDp = 38.dp
                    )
                    Text(
                        text = symbol.displayName.substringAfter(" "),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = StudyMutedInk,
                        maxLines = 1
                    )
                }
            }
        }

        // Top & bottom cylindrical shading vignette for physical drum depth
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ParlorEspresso.copy(alpha = 0.52f),
                        0.22f to Color.Transparent,
                        0.78f to Color.Transparent,
                        1.0f to ParlorEspresso.copy(alpha = 0.52f)
                    )
                )
        )
    }
}

private fun slotSymbolAccent(symbol: SlotSymbol): Color = when (symbol) {
    SlotSymbol.SEVEN -> PieceCrimson
    SlotSymbol.DIAMOND -> Color(0xFF1F66B5)
    SlotSymbol.BELL -> Color(0xFFB57C14)
    SlotSymbol.BAR -> PieceObsidian
    SlotSymbol.CLOVER -> EmeraldBaize
    SlotSymbol.CHERRY -> PieceCrimsonDark
}

@Composable
private fun PayMiniSymbolCell(symbol: SlotSymbol, label: String, mult: String, accent: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        SlotSymbolGlyph(symbol = symbol, accent = accent, sizeDp = 15.dp)
        if (symbol != SlotSymbol.SEVEN) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
        } else {
            Text(label, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
        }
        Text(mult, style = MaterialTheme.typography.labelSmall, color = WarmIvory)
    }
}

@Composable
private fun SlotSymbolGlyph(
    symbol: SlotSymbol,
    accent: Color,
    sizeDp: androidx.compose.ui.unit.Dp
) {
    when (symbol) {
        SlotSymbol.SEVEN -> Text(
            text = "7",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Black,
                fontSize = (sizeDp.value * 0.88f).sp,
                lineHeight = sizeDp.value.sp
            ),
            color = accent,
            textAlign = TextAlign.Center
        )
        SlotSymbol.BAR -> Box(
            modifier = Modifier
                .width(sizeDp * 1.45f)
                .height(sizeDp * 0.72f)
                .clip(RoundedCornerShape(4.dp))
                .background(Brush.verticalGradient(listOf(BrassGoldBright, BrassGold)))
                .border(1.dp, ParlorEspresso, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "BAR",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = (sizeDp.value * 0.42f).sp
                ),
                color = ParlorEspresso
            )
        }
        SlotSymbol.DIAMOND -> SuitPip(
            suit = Suit.DIAMONDS,
            color = accent,
            modifier = Modifier.size(sizeDp * 0.85f)
        )
        SlotSymbol.CLOVER -> SuitPip(
            suit = Suit.CLUBS,
            color = accent,
            modifier = Modifier.size(sizeDp * 0.85f)
        )
        SlotSymbol.BELL -> Canvas(modifier = Modifier.size(sizeDp * 0.9f)) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            drawCircle(color = BrassGoldBright, radius = w * 0.09f, center = Offset(cx, h * 0.14f))
            val bell = Path().apply {
                moveTo(cx, h * 0.16f)
                cubicTo(w * 0.82f, h * 0.18f, w * 0.80f, h * 0.56f, w * 0.92f, h * 0.78f)
                lineTo(w * 0.08f, h * 0.78f)
                cubicTo(w * 0.20f, h * 0.56f, w * 0.18f, h * 0.18f, cx, h * 0.16f)
                close()
            }
            drawPath(bell, brush = Brush.horizontalGradient(listOf(BrassGoldDeep, BrassGoldBright, BrassGold)))
            drawPath(bell, color = ParlorEspresso.copy(alpha = 0.45f), style = Stroke(width = (w * 0.04f).coerceAtLeast(1f)))
            drawCircle(color = BrassGoldDeep, radius = w * 0.12f, center = Offset(cx, h * 0.84f))
        }
        SlotSymbol.CHERRY -> Canvas(modifier = Modifier.size(sizeDp * 0.9f)) {
            val w = size.width
            val h = size.height
            val stemStroke = Stroke(width = (w * 0.08f).coerceAtLeast(1.4f))
            val stemPath = Path().apply {
                moveTo(w * 0.30f, h * 0.62f)
                quadraticTo(w * 0.42f, h * 0.26f, w * 0.54f, h * 0.14f)
                moveTo(w * 0.72f, h * 0.66f)
                quadraticTo(w * 0.68f, h * 0.32f, w * 0.54f, h * 0.14f)
            }
            drawPath(stemPath, color = EmeraldBaize, style = stemStroke)
            val leaf = Path().apply {
                moveTo(w * 0.54f, h * 0.16f)
                quadraticTo(w * 0.78f, h * 0.08f, w * 0.84f, h * 0.26f)
                quadraticTo(w * 0.66f, h * 0.30f, w * 0.54f, h * 0.16f)
                close()
            }
            drawPath(leaf, color = EmeraldBaize)
            val r = w * 0.22f
            drawCircle(color = PieceCrimson, radius = r, center = Offset(w * 0.30f, h * 0.72f))
            drawCircle(color = PieceCrimsonDark, radius = r, center = Offset(w * 0.70f, h * 0.74f))
            drawCircle(color = Color.White.copy(alpha = 0.55f), radius = r * 0.28f, center = Offset(w * 0.23f, h * 0.65f))
            drawCircle(color = Color.White.copy(alpha = 0.55f), radius = r * 0.28f, center = Offset(w * 0.63f, h * 0.67f))
        }
    }
}
