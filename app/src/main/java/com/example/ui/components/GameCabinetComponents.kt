package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CasinoGameType
import com.example.model.RivalId
import com.example.model.SessionTally
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ParlorHeroBanner(
    selectedRival: RivalId,
    bankrollChips: Int,
    totalTally: SessionTally,
    onTopUpChips: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tableFinish = LocalTableFinish.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("parlor_hero_banner"),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.2.dp, tableFinish.brassTrim.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(222.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_parlor_hero_1797222826661),
                contentDescription = stringResource(R.string.cd_hero_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Rich atmospheric vignette for crisp typography contrast
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x66140E0B),
                                Color(0x33140E0B),
                                Color(0xEB150F0C)
                            )
                        )
                    )
            )

            // Bankroll balance stays in the corner (display + free rebuy when low)
            ChipBankrollPill(
                bankrollChips = bankrollChips,
                onRequestRebuy = onTopUpChips,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
            )

            // Title block anchored to the bottom edge of the banner
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = WarmIvory
                )
                val recordSuffix = if (totalTally.played > 0) " · ${totalTally.wins}W-${totalTally.losses}L" else ""
                Text(
                    text = stringResource(R.string.parlor_subtitle) + recordSuffix,
                    style = MaterialTheme.typography.bodyMedium,
                    color = WarmSand,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun GameCabinetCard(
    game: CasinoGameType,
    tally: SessionTally?,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tableFinish = LocalTableFinish.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Play ${game.title}", onClick = onPlay)
            .testTag("game_card_${game.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(tableFinish.feltTop, tableFinish.feltBottom)
                        )
                    )
                    .border(
                        1.5.dp,
                        tableFinish.brassTrim.copy(alpha = 0.55f),
                        RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                MiniCasinoEmblemCanvas(
                    game = game,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                )

                if (tally != null && tally.wins > 0) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                        color = ParlorEspresso.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = "${tally.wins}W",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrassGoldBright,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = game.category.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = game.tagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Always reserve two lines so every card in a row ends at the same height
            Text(
                text = game.tableDescriptor,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MiniCasinoEmblemCanvas(
    game: CasinoGameType,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val trim = LocalTableFinish.current.brassTrim
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Scale so the widest layouts (Baccarat pads, slot cabinet) fit narrow cards too
        val s = minOf(w * 0.6f, h)
        val cx = w / 2f
        val cy = h / 2f
        val red = Color(0xFFB8242A)
        val ink = Color(0xFF1D1A18)

        // ---- Felt detail: spotlight, lattice weave, stitched brass border ----
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                center = Offset(cx, cy * 0.85f),
                radius = maxOf(w, h) * 0.62f
            )
        )
        val lattice = s * 0.16f
        var lx = -h
        while (lx < w + h) {
            drawLine(Color.Black.copy(alpha = 0.07f), Offset(lx, 0f), Offset(lx + h, h), 1f)
            drawLine(Color.Black.copy(alpha = 0.07f), Offset(lx + h, 0f), Offset(lx, h), 1f)
            lx += lattice
        }
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)),
                center = Offset(cx, cy),
                radius = maxOf(w, h) * 0.75f
            )
        )
        val inset = 5.dp.toPx()
        drawRoundRect(
            color = trim.copy(alpha = 0.55f),
            topLeft = Offset(inset, inset),
            size = Size(w - inset * 2, h - inset * 2),
            cornerRadius = CornerRadius(8.dp.toPx()),
            style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)))
        )

        fun label(text: String, color: Color, sizePx: Float, at: Offset, bold: Boolean = true, centered: Boolean = false) {
            val layout = textMeasurer.measure(
                text = text,
                style = TextStyle(
                    color = color,
                    fontSize = sizePx.toSp(),
                    fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Normal,
                    lineHeight = sizePx.toSp()
                )
            )
            val topLeft = if (centered) {
                Offset(at.x - layout.size.width / 2f, at.y - layout.size.height / 2f)
            } else at
            drawText(layout, topLeft = topLeft)
        }

        // Playing card with corner index, centre pip, inner frame and drop shadow
        fun drawCard(x: Float, y: Float, cw: Float, ch: Float, rank: String, suit: String, color: Color, angle: Float = 0f) {
            val r = CornerRadius(cw * 0.12f)
            rotate(angle, pivot = Offset(x + cw / 2f, y + ch)) {
                drawRoundRect(Color.Black.copy(alpha = 0.38f), Offset(x + 2.5f, y + 3.5f), Size(cw, ch), r)
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFFFFFCF5), Color(0xFFEBDDBF)), startY = y, endY = y + ch),
                    topLeft = Offset(x, y), size = Size(cw, ch), cornerRadius = r
                )
                drawRoundRect(Color(0xFFB79A62), Offset(x, y), Size(cw, ch), r, style = Stroke(1.2f))
                val fi = cw * 0.09f
                drawRoundRect(
                    color = color.copy(alpha = 0.22f),
                    topLeft = Offset(x + fi, y + fi), size = Size(cw - fi * 2, ch - fi * 2),
                    cornerRadius = CornerRadius(cw * 0.06f), style = Stroke(0.8f)
                )
                val idx = ch * 0.19f
                label(rank, color, idx, Offset(x + cw * 0.11f, y + ch * 0.05f))
                label(suit, color, idx * 0.85f, Offset(x + cw * 0.12f, y + ch * 0.05f + idx * 0.95f), bold = false)
                label(suit, color, ch * 0.40f, Offset(x + cw / 2f, y + ch * 0.58f), bold = false, centered = true)
            }
        }

        fun drawCardBack(x: Float, y: Float, cw: Float, ch: Float, angle: Float = 0f) {
            val r = CornerRadius(cw * 0.12f)
            rotate(angle, pivot = Offset(x + cw / 2f, y + ch)) {
                drawRoundRect(Color.Black.copy(alpha = 0.38f), Offset(x + 2.5f, y + 3.5f), Size(cw, ch), r)
                drawRoundRect(Color(0xFFF6ECD8), Offset(x, y), Size(cw, ch), r)
                val m = cw * 0.08f
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(CrimsonVelvetDeep, Color(0xFF4A1318)), Offset(x, y), Offset(x + cw, y + ch)),
                    topLeft = Offset(x + m, y + m), size = Size(cw - m * 2, ch - m * 2), cornerRadius = CornerRadius(cw * 0.07f)
                )
                drawRoundRect(BrassGold.copy(alpha = 0.8f), Offset(x + m * 1.8f, y + m * 1.8f), Size(cw - m * 3.6f, ch - m * 3.6f), CornerRadius(cw * 0.05f), style = Stroke(1f))
                drawCircle(BrassGoldBright.copy(alpha = 0.7f), cw * 0.16f, Offset(x + cw / 2f, y + ch / 2f), style = Stroke(1.2f))
                drawCircle(BrassGoldBright.copy(alpha = 0.45f), cw * 0.07f, Offset(x + cw / 2f, y + ch / 2f))
            }
        }

        // Clay chip seen from above, with edge inserts and inner inlay ring
        fun drawChip(center: Offset, radius: Float, base: Color) {
            drawCircle(Color.Black.copy(alpha = 0.35f), radius, center + Offset(2f, 3f))
            drawCircle(base, radius, center)
            for (i in 0 until 6) {
                drawArc(
                    color = PieceIvory,
                    startAngle = i * 60f - 12f, sweepAngle = 24f, useCenter = false,
                    topLeft = center - Offset(radius * 0.84f, radius * 0.84f),
                    size = Size(radius * 1.68f, radius * 1.68f),
                    style = Stroke(width = radius * 0.3f)
                )
            }
            drawCircle(base, radius * 0.58f, center)
            drawCircle(PieceIvory.copy(alpha = 0.85f), radius * 0.58f, center, style = Stroke(1.2f))
            drawCircle(BrassGoldBright.copy(alpha = 0.8f), radius, center, style = Stroke(1.2f))
        }

        // Side view of a chip stack with striped edges
        fun drawChipStack(left: Float, bottom: Float, cw: Float, count: Int, colors: List<Color>) {
            val chipH = cw * 0.2f
            for (i in 0 until count) {
                val top = bottom - (i + 1) * chipH
                val base = colors[i % colors.size]
                drawRoundRect(Color.Black.copy(alpha = 0.3f), Offset(left + 2f, top + 2f), Size(cw, chipH), CornerRadius(chipH / 2f))
                drawRoundRect(base, Offset(left, top), Size(cw, chipH), CornerRadius(chipH / 2f))
                for (k in 0 until 4) {
                    val sx = left + cw * (0.12f + k * 0.24f)
                    drawRect(PieceIvory.copy(alpha = 0.9f), Offset(sx, top + 1.5f), Size(cw * 0.08f, chipH - 3f))
                }
                drawRoundRect(ParlorEspresso.copy(alpha = 0.55f), Offset(left, top), Size(cw, chipH), CornerRadius(chipH / 2f), style = Stroke(1f))
            }
            drawOval(colors[(count - 1) % colors.size], Offset(left, bottom - count * chipH - chipH * 0.45f), Size(cw, chipH * 0.9f))
            drawOval(PieceIvory.copy(alpha = 0.7f), Offset(left + cw * 0.2f, bottom - count * chipH - chipH * 0.3f), Size(cw * 0.6f, chipH * 0.6f), style = Stroke(1f))
        }

        when (game) {
            CasinoGameType.BLACKJACK -> {
                val ch = s * 0.82f
                val cw = ch * 0.7f
                val baseX = cx - cw * 1.05f
                val baseY = cy - ch * 0.5f
                drawCard(baseX, baseY, cw, ch, "A", "♠", ink, angle = -10f)
                drawCard(baseX + cw * 0.55f, baseY, cw, ch, "K", "♥", red, angle = 8f)
                drawChip(Offset(cx + s * 0.62f, cy + s * 0.18f), s * 0.2f, PieceCrimson)
            }
            CasinoGameType.TEXAS_HOLDEM -> {
                val ch = s * 0.8f
                val cw = ch * 0.7f
                val baseX = cx - cw * 1.25f
                val baseY = cy - ch * 0.52f
                drawCard(baseX, baseY, cw, ch, "A", "♥", red, angle = -9f)
                drawCard(baseX + cw * 0.5f, baseY, cw, ch, "A", "♣", ink, angle = 9f)
                drawChipStack(cx + s * 0.3f, cy + s * 0.42f, s * 0.46f, 4, listOf(BrassGold, EmeraldBaize, PieceCrimson))
            }
            CasinoGameType.VIDEO_POKER -> {
                val ch = s * 0.78f
                val cw = ch * 0.68f
                val ranks = listOf("10", "J", "Q", "K", "A")
                val pivotY = cy - ch * 0.5f
                ranks.forEachIndexed { i, rank ->
                    val angle = (i - 2) * 11f
                    drawCard(cx - cw / 2f + (i - 2) * cw * 0.3f, pivotY, cw, ch, rank, "♠", ink, angle = angle)
                }
                val barW = s * 1.3f
                drawRoundRect(ParlorEspresso.copy(alpha = 0.85f), Offset(cx - barW / 2f, cy + ch * 0.47f), Size(barW, s * 0.13f), CornerRadius(4f))
                drawRoundRect(BrassGoldBright, Offset(cx - barW / 2f, cy + ch * 0.47f), Size(barW, s * 0.13f), CornerRadius(4f), style = Stroke(1f))
                label("ROYAL FLUSH", BrassGoldBright, s * 0.09f, Offset(cx, cy + ch * 0.47f + s * 0.065f), centered = true)
            }
            CasinoGameType.ROULETTE -> {
                val r = s * 0.47f
                val c = Offset(cx, cy)
                drawCircle(Color.Black.copy(alpha = 0.4f), r, c + Offset(3f, 4f))
                drawCircle(Brush.radialGradient(listOf(WoodHighlight, WoodFrameOuter), center = c, radius = r), r, c)
                drawCircle(BrassGold, r, c, style = Stroke(2.5f))
                drawCircle(BrassGold.copy(alpha = 0.6f), r * 0.86f, c, style = Stroke(1f))
                val pockets = 18
                val sweep = 360f / pockets
                val pr = r * 0.8f
                for (i in 0 until pockets) {
                    val color = when {
                        i == 0 -> EmeraldBaize
                        i % 2 == 1 -> PieceCrimson
                        else -> PieceObsidian
                    }
                    drawArc(color, i * sweep - 90f - sweep / 2f, sweep, true, c - Offset(pr, pr), Size(pr * 2, pr * 2))
                }
                for (i in 0 until pockets) {
                    val a = Math.toRadians((i * sweep - 90f - sweep / 2f).toDouble())
                    drawLine(BrassGoldBright.copy(alpha = 0.75f), c + Offset((pr * 0.55f * cos(a)).toFloat(), (pr * 0.55f * sin(a)).toFloat()), c + Offset((pr * cos(a)).toFloat(), (pr * sin(a)).toFloat()), 0.8f)
                }
                drawCircle(Brush.radialGradient(listOf(WoodHighlight, WoodFrameInner), center = c, radius = pr * 0.55f), pr * 0.55f, c)
                drawCircle(BrassGold.copy(alpha = 0.8f), pr * 0.55f, c, style = Stroke(1.2f))
                // Brass turret cross
                for (k in 0 until 4) {
                    val a = Math.toRadians(45.0 + k * 90.0)
                    drawLine(BrassGoldBright, c, c + Offset((pr * 0.42f * cos(a)).toFloat(), (pr * 0.42f * sin(a)).toFloat()), 2.2f)
                    drawCircle(BrassGoldBright, 2.4f, c + Offset((pr * 0.42f * cos(a)).toFloat(), (pr * 0.42f * sin(a)).toFloat()))
                }
                drawCircle(BrassGoldBright, pr * 0.12f, c)
                val ballA = Math.toRadians(-62.0)
                val ballC = c + Offset((r * 0.83f * cos(ballA)).toFloat(), (r * 0.83f * sin(ballA)).toFloat())
                drawCircle(Brush.radialGradient(listOf(Color.White, PieceIvoryShade), center = ballC - Offset(1f, 1f), radius = r * 0.08f), r * 0.07f, ballC)
            }
            CasinoGameType.BACCARAT -> {
                val ch = s * 0.72f
                val cw = ch * 0.7f
                val padW = cw * 1.3f
                val padH = ch * 1.28f
                val padY = cy - padH / 2f + s * 0.04f
                val leftPad = cx - padW - s * 0.2f
                val rightPad = cx + s * 0.2f
                drawRoundRect(Color(0xFF1E5C99).copy(alpha = 0.55f), Offset(leftPad, padY), Size(padW, padH), CornerRadius(10f))
                drawRoundRect(Color(0xFF7FB6EE), Offset(leftPad, padY), Size(padW, padH), CornerRadius(10f), style = Stroke(1f))
                drawRoundRect(CrimsonVelvetDeep.copy(alpha = 0.6f), Offset(rightPad, padY), Size(padW, padH), CornerRadius(10f))
                drawRoundRect(CrimsonVelvet, Offset(rightPad, padY), Size(padW, padH), CornerRadius(10f), style = Stroke(1f))
                drawCard(leftPad + (padW - cw) / 2f, padY + padH * 0.06f, cw, ch, "9", "♦", red)
                drawCard(rightPad + (padW - cw) / 2f, padY + padH * 0.06f, cw, ch, "8", "♣", ink)
                label("PLAYER", Color(0xFFBFDBFA), s * 0.085f, Offset(leftPad + padW / 2f, padY + padH - s * 0.065f), centered = true)
                label("BANKER", Color(0xFFFFC9C9), s * 0.085f, Offset(rightPad + padW / 2f, padY + padH - s * 0.065f), centered = true)
                drawCircle(ParlorEspresso, s * 0.15f, Offset(cx, cy))
                drawCircle(BrassGoldBright, s * 0.15f, Offset(cx, cy), style = Stroke(1.8f))
                label("VS", BrassGoldBright, s * 0.11f, Offset(cx, cy), centered = true)
            }
            CasinoGameType.SLOTS -> {
                val bw = s * 1.35f
                val bh = s * 0.82f
                val bx = cx - bw / 2f - s * 0.08f
                val by = cy - bh / 2f + s * 0.06f
                drawRoundRect(Color.Black.copy(alpha = 0.4f), Offset(bx + 3f, by + 4f), Size(bw, bh), CornerRadius(12f))
                drawRoundRect(Brush.verticalGradient(listOf(WoodHighlight, WoodFrameOuter), startY = by, endY = by + bh), Offset(bx, by), Size(bw, bh), CornerRadius(12f))
                drawRoundRect(BrassGoldBright, Offset(bx, by), Size(bw, bh), CornerRadius(12f), style = Stroke(2.2f))
                // Marquee bulbs along the top edge
                for (i in 0 until 7) {
                    val bulb = Offset(bx + bw * (0.12f + i * 0.127f), by + bh * 0.1f)
                    drawCircle(BrassGoldBright.copy(alpha = 0.35f), 4f, bulb)
                    drawCircle(if (i % 2 == 0) BrassGoldBright else PieceIvory, 2f, bulb)
                }
                val reelTop = by + bh * 0.22f
                val reelH = bh * 0.66f
                val gap = bw * 0.035f
                val reelW = (bw - gap * 4) / 3f
                for (i in 0..2) {
                    val rx = bx + gap + i * (reelW + gap)
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(PieceIvoryShade, PieceIvory, PieceIvoryShade), startY = reelTop, endY = reelTop + reelH),
                        topLeft = Offset(rx, reelTop), size = Size(reelW, reelH), cornerRadius = CornerRadius(5f)
                    )
                    drawRoundRect(BrassGold.copy(alpha = 0.7f), Offset(rx, reelTop), Size(reelW, reelH), CornerRadius(5f), style = Stroke(1f))
                    label("7", PieceCrimson, reelH * 0.62f, Offset(rx + reelW / 2f, reelTop + reelH / 2f), centered = true)
                }
                drawLine(PieceCrimson.copy(alpha = 0.85f), Offset(bx + 3f, reelTop + reelH / 2f), Offset(bx + bw - 3f, reelTop + reelH / 2f), 1.4f)
                // Lever with ball knob
                val leverX = bx + bw + s * 0.06f
                drawLine(PieceIvoryShade, Offset(bx + bw, cy + bh * 0.15f), Offset(leverX, cy + bh * 0.15f), 3f)
                drawLine(PieceIvoryShade, Offset(leverX, cy + bh * 0.15f), Offset(leverX, by - s * 0.02f), 3f)
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFF7A7A), PieceCrimsonDark), center = Offset(leverX - 1.5f, by - s * 0.05f), radius = s * 0.09f), s * 0.08f, Offset(leverX, by - s * 0.03f))
            }
        }
    }
}
