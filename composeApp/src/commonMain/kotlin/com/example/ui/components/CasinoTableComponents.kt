package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.PlayingCard
import com.example.engine.Suit
import com.example.model.SHUFFLE_ANIMATION_MS
import com.example.platform.currentUptimeMillis
import com.example.platform.formatWithCommas
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun suitInkColor(suit: Suit, fourColorDeck: Boolean): Color = when (suit) {
    Suit.HEARTS -> Color(0xFFB8242A)
    Suit.DIAMONDS -> if (fourColorDeck) Color(0xFF1A5BA8) else Color(0xFFB8242A)
    Suit.CLUBS -> if (fourColorDeck) Color(0xFF1A6B41) else Color(0xFF1D1A18)
    Suit.SPADES -> Color(0xFF1D1A18)
}

/**
 * Pure vector playing-card suit pip (Spade, Heart, Diamond, Club) so cards render
 * crisply across Android and WebAssembly without depending on OS symbol fonts.
 */
@Composable
fun SuitPip(
    suit: Suit,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawSuitPip(suit, color)
    }
}

fun DrawScope.drawSuitPip(suit: Suit, color: Color) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    when (suit) {
        Suit.DIAMONDS -> {
            val path = Path().apply {
                moveTo(cx, h * 0.04f)
                lineTo(w * 0.90f, h * 0.50f)
                lineTo(cx, h * 0.96f)
                lineTo(w * 0.10f, h * 0.50f)
                close()
            }
            drawPath(path, color = color)
        }
        Suit.HEARTS -> {
            val path = Path().apply {
                moveTo(cx, h * 0.93f)
                cubicTo(w * 0.06f, h * 0.62f, w * 0.02f, h * 0.28f, w * 0.25f, h * 0.14f)
                cubicTo(w * 0.39f, h * 0.06f, cx, h * 0.19f, cx, h * 0.30f)
                cubicTo(cx, h * 0.19f, w * 0.61f, h * 0.06f, w * 0.75f, h * 0.14f)
                cubicTo(w * 0.98f, h * 0.28f, w * 0.94f, h * 0.62f, cx, h * 0.93f)
                close()
            }
            drawPath(path, color = color)
        }
        Suit.SPADES -> {
            val body = Path().apply {
                moveTo(cx, h * 0.05f)
                cubicTo(w * 0.94f, h * 0.36f, w * 0.98f, h * 0.70f, w * 0.74f, h * 0.78f)
                cubicTo(w * 0.62f, h * 0.82f, cx + w * 0.05f, h * 0.72f, cx, h * 0.66f)
                cubicTo(cx - w * 0.05f, h * 0.72f, w * 0.38f, h * 0.82f, w * 0.26f, h * 0.78f)
                cubicTo(w * 0.02f, h * 0.70f, w * 0.06f, h * 0.36f, cx, h * 0.05f)
                close()
            }
            drawPath(body, color = color)
            val stem = Path().apply {
                moveTo(cx, h * 0.62f)
                lineTo(cx + w * 0.16f, h * 0.95f)
                lineTo(cx - w * 0.16f, h * 0.95f)
                close()
            }
            drawPath(stem, color = color)
        }
        Suit.CLUBS -> {
            val r = minOf(w, h) * 0.22f
            drawCircle(color = color, radius = r, center = Offset(cx, h * 0.27f))
            drawCircle(color = color, radius = r, center = Offset(cx - w * 0.23f, h * 0.56f))
            drawCircle(color = color, radius = r, center = Offset(cx + w * 0.23f, h * 0.56f))
            drawCircle(color = color, radius = r * 0.62f, center = Offset(cx, h * 0.50f))
            val stem = Path().apply {
                moveTo(cx, h * 0.56f)
                lineTo(cx + w * 0.16f, h * 0.95f)
                lineTo(cx - w * 0.16f, h * 0.95f)
                close()
            }
            drawPath(stem, color = color)
        }
    }
}

/**
 * Vintage ivory linen playing card styled for the Parlour Casino baize table,
 * with optional staggered shoe deal fly-in and smooth 3D card-flip reveal animations.
 */
@Composable
fun ParlorPlayingCard(
    card: PlayingCard?,
    modifier: Modifier = Modifier,
    faceDown: Boolean = false,
    fourColorDeck: Boolean = false,
    isHighlighted: Boolean = false,
    isHeld: Boolean = false,
    isHinted: Boolean = false,
    cardWidth: Dp = 62.dp,
    cardHeight: Dp = 88.dp,
    dealKey: Any? = null,
    dealDelayMs: Int = 0,
    shuffleEndsAt: Long = 0L,
    onClick: (() -> Unit)? = null
) {
    val stableKey = dealKey ?: "static_card"
    key(stableKey) {
        val density = LocalDensity.current
        val dealProgress = remember(dealKey) {
            Animatable(if (dealKey != null) 0f else 1f)
        }
        // Dealt cards travel face-down and turn over as they land
        val dealTurn = remember(dealKey) {
            Animatable(if (dealKey != null) 180f else 0f)
        }
        LaunchedEffect(dealKey) {
            if (dealKey != null) {
                dealProgress.snapTo(0f)
                dealTurn.snapTo(180f)
                // If a shuffle is running on this table, wait for it before the card leaves the shoe
                val shuffleWait = (shuffleEndsAt - currentUptimeMillis()).coerceAtLeast(0L)
                val totalDelay = shuffleWait + dealDelayMs
                if (totalDelay > 0) delay(totalDelay)
                dealProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
                )
                dealTurn.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                )
            }
        }

        val flipRotation by animateFloatAsState(
            targetValue = if (faceDown || card == null) 180f else 0f,
            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
            label = "card_flip_rotation"
        )
        val cardRotationY = maxOf(flipRotation, dealTurn.value)

        val lift by animateDpAsState(
            targetValue = if (isHeld) (-6).dp else 0.dp,
            animationSpec = spring(stiffness = 500f),
            label = "card_hold_lift"
        )
        val borderColor = when {
            isHeld -> BrassGoldBright
            isHinted -> LegalMoveGlow
            isHighlighted -> BrassGold
            else -> Color(0xFFD5C4A2)
        }
        val borderWidth = if (isHeld || isHinted || isHighlighted) 2.2.dp else 1.dp
        val shape = RoundedCornerShape(10.dp)

        val progress = dealProgress.value
        val inv = 1f - progress
        val shoeOffsetX = with(density) { 150.dp.toPx() }
        val shoeOffsetY = with(density) { 120.dp.toPx() }
        // Slight arc: the card rises a little mid-flight before settling on the felt
        val arcLift = with(density) { 18.dp.toPx() } * 4f * progress * inv
        val showingBack = cardRotationY > 90f || card == null

        Box(
            modifier = modifier
                .graphicsLayer {
                    translationX = inv * shoeOffsetX
                    translationY = -inv * shoeOffsetY - arcLift
                    rotationZ = inv * 35f
                    scaleX = 0.7f + 0.3f * progress
                    scaleY = 0.7f + 0.3f * progress
                    alpha = (progress * 5f).coerceIn(0f, 1f)
                    rotationY = cardRotationY
                    cameraDistance = 12f * density.density
                }
                .offset(y = lift)
                .width(cardWidth)
                .height(cardHeight)
                .shadow(if (isHeld) 8.dp else 4.dp, shape)
                .clip(shape)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        ) {
            if (showingBack) {
                VintageCardBack(
                    modifier = Modifier.fillMaxSize(),
                    borderColor = BrassGold.copy(alpha = 0.7f)
                )
            } else {
                val ink = suitInkColor(card.suit, fourColorDeck)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFFFFFCF5), Color(0xFFF3E8D2))
                            )
                        )
                        .border(borderWidth, borderColor, shape)
                        .padding(horizontal = 5.dp, vertical = 4.dp)
                ) {
                    // Top-left corner pip
                    Column(
                        modifier = Modifier.align(Alignment.TopStart),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = card.rank.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = if (cardWidth >= 60.dp) 14.sp else 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                lineHeight = 14.sp
                            ),
                            color = ink
                        )
                        SuitPip(
                            suit = card.suit,
                            color = ink,
                            modifier = Modifier.size(if (cardWidth >= 60.dp) 11.dp else 9.dp)
                        )
                    }

                    // Center vintage suit pip
                    SuitPip(
                        suit = card.suit,
                        color = ink.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(if (cardWidth >= 60.dp) 24.dp else 19.dp)
                    )

                    // Bottom-right corner rank
                    Text(
                        text = card.rank.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = if (cardWidth >= 60.dp) 11.sp else 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = ink.copy(alpha = 0.85f),
                        modifier = Modifier.align(Alignment.BottomEnd)
                    )

                    if (isHeld) {
                        Surface(
                            color = ParlorEspresso.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, BrassGoldBright),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 2.dp)
                        ) {
                            Text(
                                text = "HOLD",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.ExtraBold),
                                color = BrassGoldBright,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VintageCardBack(
    modifier: Modifier = Modifier,
    borderColor: Color
) {
    val finish = LocalTableFinish.current
    Canvas(
        modifier = modifier
            .background(Color(0xFFF6ECD8))
            .border(1.2.dp, borderColor, RoundedCornerShape(10.dp))
            .padding(4.dp)
    ) {
        drawRoundRect(
            brush = Brush.linearGradient(listOf(CrimsonVelvetDeep, Color(0xFF4A1318))),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )
        drawRoundRect(
            color = finish.brassTrim.copy(alpha = 0.82f),
            topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
            size = Size(size.width - 6.dp.toPx(), size.height - 6.dp.toPx()),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            style = Stroke(width = 1.2.dp.toPx())
        )
        // Central Victorian diamond filigree
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = minOf(size.width, size.height) * 0.22f
        drawCircle(
            color = BrassGoldBright.copy(alpha = 0.72f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 1.2.dp.toPx())
        )
        drawCircle(
            color = BrassGoldBright.copy(alpha = 0.45f),
            radius = r * 0.45f,
            center = Offset(cx, cy)
        )
    }
}

/**
 * Returns the uptime (ms) at which the shuffle for [shuffleKey] finishes. A new key
 * (fresh shoe or fresh deck) starts a new shuffle, and so does opening the table.
 * Pass the result to [ParlorPlayingCard.shuffleEndsAt] so cards wait for it.
 */
@Composable
fun rememberShuffleEndsAt(shuffleKey: Any): Long =
    remember(shuffleKey) { currentUptimeMillis() + SHUFFLE_ANIMATION_MS }

/**
 * Small deck of card backs that performs a riffle shuffle whenever [shuffleKey]
 * changes: the deck splits into two halves, the halves riffle back together
 * card by card, then the deck squares up.
 */
@Composable
fun ShuffleDeckStack(
    shuffleKey: Any,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 24.dp,
    cardHeight: Dp = 34.dp
) {
    val density = LocalDensity.current
    val progress = remember(shuffleKey) { Animatable(0f) }
    LaunchedEffect(shuffleKey) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = SHUFFLE_ANIMATION_MS, easing = LinearEasing))
    }
    val t = progress.value
    val shuffling = t < 1f
    val cardCount = 10
    val splitPx = with(density) { (cardWidth * 0.62f).toPx() }
    val stepPx = with(density) { 1.dp.toPx() }

    fun ease(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    Box(
        modifier = modifier
            .width(cardWidth * 2.5f)
            .height(cardHeight + 14.dp)
            .testTag("shuffle_deck"),
        contentAlignment = Alignment.TopCenter
    ) {
        // Phase 1 (0–0.25): split. Phase 2 (0.25–0.8): riffle. Phase 3 (0.8–1): square up.
        val split = ease(t / 0.25f)
        val square = ease((t - 0.8f) / 0.2f)
        val squash = if (shuffling) 1f - 0.06f * (4f * square * (1f - square)) else 1f
        for (i in 0 until cardCount) {
            val side = if (i % 2 == 0) -1f else 1f
            val releaseAt = 0.25f + 0.55f * (i.toFloat() / cardCount)
            val returned = ease((t - releaseAt) / 0.1f)
            val out = if (shuffling) split * (1f - returned) else 0f
            val half = i / 2
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationX = side * splitPx * out
                        translationY = -(if (out > 0.01f) half else i) * stepPx - out * 4f * stepPx
                        rotationZ = side * 12f * out
                        scaleY = squash
                    }
                    .width(cardWidth)
                    .height(cardHeight)
                    .shadow(2.dp, RoundedCornerShape(5.dp))
                    .clip(RoundedCornerShape(5.dp))
            ) {
                VintageCardBack(
                    modifier = Modifier.fillMaxSize(),
                    borderColor = BrassGold.copy(alpha = 0.7f)
                )
            }
        }
        val labelAlpha = if (shuffling) (minOf(t, 1f - t) * 8f).coerceIn(0f, 1f) else 0f
        Text(
            text = "SHUFFLING",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
            color = BrassGoldBright,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .graphicsLayer { alpha = labelAlpha }
        )
    }
}

@Composable
fun CardPlaceholderSlot(
    cardWidth: Dp = 62.dp,
    cardHeight: Dp = 88.dp,
    label: String = ""
) {
    val finish = LocalTableFinish.current
    Box(
        modifier = Modifier
            .width(cardWidth)
            .height(cardHeight)
            .clip(RoundedCornerShape(10.dp))
            .background(ParlorEspresso.copy(alpha = 0.26f))
            .border(1.2.dp, finish.brassTrim.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = WarmSand.copy(alpha = 0.55f),
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Vintage clay casino chip selector button with inlaid dashed rim & centered denomination.
 */
@Composable
fun CasinoChipButton(
    value: Int,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val chipColor = when {
        value >= 500 -> Color(0xFF4B286D) // Royal Purple
        value >= 100 -> Color(0xFF222022) // Obsidian Black
        value >= 50 -> Color(0xFF1F4D78)  // Admiralty Blue
        value >= 25 -> Color(0xFF1D6B44)  // Emerald Green
        else -> Color(0xFFB33232)         // Parlour Crimson
    }
    val ringColor = if (selected) BrassGoldBright else WarmIvory.copy(alpha = 0.85f)

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("casino_chip_$value"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val rad = size.minDimension / 2f
            drawCircle(
                color = if (enabled) chipColor else chipColor.copy(alpha = 0.45f),
                radius = rad - 2.dp.toPx()
            )
            // Outer rim highlight
            drawCircle(
                color = ringColor,
                radius = rad - 2.dp.toPx(),
                style = Stroke(width = if (selected) 3.dp.toPx() else 1.8.dp.toPx())
            )
            // Inner inlaid parlour ring
            drawCircle(
                color = WarmIvory.copy(alpha = 0.55f),
                radius = rad * 0.68f,
                style = Stroke(width = 1.2.dp.toPx())
            )
            // 6 edge clay stripes
            for (i in 0 until 6) {
                val angle = (i * 60.0) * (PI / 180.0)
                val sx = center.x + (rad * 0.72f) * cos(angle).toFloat()
                val sy = center.y + (rad * 0.72f) * sin(angle).toFloat()
                val ex = center.x + (rad - 3.dp.toPx()) * cos(angle).toFloat()
                val ey = center.y + (rad - 3.dp.toPx()) * sin(angle).toFloat()
                drawLine(WarmIvory.copy(alpha = 0.8f), Offset(sx, sy), Offset(ex, ey), strokeWidth = 3.dp.toPx())
            }
        }
        Text(
            text = if (value >= 1000) "${value / 1000}K" else value.toString(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 11.sp
            ),
            color = if (enabled) WarmIvory else WarmIvory.copy(alpha = 0.5f)
        )
    }
}

@Composable
fun ChipBankrollPill(
    bankrollChips: Int,
    onRequestRebuy: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val lowChips = bankrollChips < 200
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .then(if (onRequestRebuy != null) Modifier.clickable(onClick = onRequestRebuy) else Modifier)
            .testTag("bankroll_chip_pill"),
        color = ParlorEspresso.copy(alpha = 0.90f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(
            width = 1.2.dp,
            color = if (lowChips) CrimsonVelvet else BrassGold.copy(alpha = 0.75f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.MonetizationOn,
                contentDescription = "Parlour Chips",
                tint = BrassGoldBright,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = formatWithCommas(bankrollChips),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = WarmIvory
            )
            if (onRequestRebuy != null && lowChips) {
                Icon(
                    imageVector = Icons.Rounded.AddCircleOutline,
                    contentDescription = "Free parlour chip top-up",
                    tint = LegalMoveGlow,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun WagerChipSelectorRow(
    chipValues: List<Int>,
    selectedValue: Int,
    bankroll: Int,
    onSelectChip: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        chipValues.forEach { value ->
            CasinoChipButton(
                value = value,
                selected = selectedValue == value,
                enabled = bankroll >= value || selectedValue == value,
                onClick = { onSelectChip(value) }
            )
        }
    }
}
