package com.example.dominograndprix.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dominograndprix.i18n.DominoStrings
import com.example.dominograndprix.model.Player

/**
 * Piezas de interfaz de la mesa que no dependen del motor ni del estado de la partida:
 * marcador, insignia de jugador y botones flotantes sobre el fieltro.
 *
 * Vivian dentro de DominoTableScreen.kt (1.800 lineas) y se movieron aqui para que el
 * archivo grande se quede con lo que de verdad es suyo: la logica de la partida.
 */

/**
 * Marcador de la partida, con un destello cuando alguien anota.
 *
 * Un cambio de digito pasa desapercibido en una mesa con fichas moviendose; el destello y el
 * latido hacen que el jugador se entere de que acaba de puntuar alguien, y de quien.
 */
@Composable
fun ScoreBoard(teamScore: Int, rivalScore: Int) {
    // Se guarda el valor anterior para saber si la puntuacion ha subido de verdad y quien lo
    // hizo: en la primera composicion no debe haber destello.
    var previousTeam by remember { mutableIntStateOf(teamScore) }
    var previousRival by remember { mutableIntStateOf(rivalScore) }

    val teamFlash = remember { Animatable(0f) }
    val rivalFlash = remember { Animatable(0f) }

    LaunchedEffect(teamScore) {
        if (teamScore > previousTeam) {
            teamFlash.animateTo(1f, tween(120))
            teamFlash.animateTo(0f, tween(420))
        }
        previousTeam = teamScore
    }
    LaunchedEffect(rivalScore) {
        if (rivalScore > previousRival) {
            rivalFlash.animateTo(1f, tween(120))
            rivalFlash.animateTo(0f, tween(420))
        }
        previousRival = rivalScore
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        ScoreValue(teamScore, teamFlash.value)
        Text(
            text = " | ",
            color = GoldAccent.copy(alpha = 0.6f),
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp
        )
        ScoreValue(rivalScore, rivalFlash.value)
    }
}

/** Un lado del marcador: escala y color reaccionan al destello. */
@Composable
internal fun ScoreValue(score: Int, flash: Float) {
    val scale = 1f + 0.35f * flash
    val color = lerp(GoldAccent, Color.White, flash)
    Text(
        text = "$score",
        color = color,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        modifier = Modifier.scale(scale)
    )
}

@Composable
fun PlayerBadge(
    player: Player,
    isCurrentTurn: Boolean,
    isPartner: Boolean = false,
    passedPips: Set<Int> = emptySet(),
    reactionText: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isCurrentTurn) {
            GoldAccent.copy(alpha = 0.28f)
        } else if (isPartner) {
            Color(0xFF064E3B).copy(alpha = 0.75f)
        } else {
            Color.Black.copy(alpha = 0.50f)
        },
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isCurrentTurn) GoldAccent else if (isPartner) Color(0xFF34D399).copy(alpha = 0.6f) else Color.White.copy(alpha = 0.18f)
        ),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (isPartner) {
                Surface(
                    shape = RoundedCornerShape(3.dp),
                    color = Color(0xFF34D399).copy(alpha = 0.25f),
                    border = androidx.compose.foundation.BorderStroke(0.5.dp, Color(0xFF34D399))
                ) {
                    Text(
                        text = "PAR",
                        color = Color(0xFFA7F3D0),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 2.5.dp, vertical = 0.5.dp)
                    )
                }
            }

            Text(
                text = player.name,
                color = if (isCurrentTurn) GoldAccent else Color.White,
                fontSize = 9.sp,
                fontWeight = if (isCurrentTurn) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1
            )

            Text(
                text = "(${player.hand.size})",
                color = GoldAccent,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black
            )

            // Mini-atril 3D de fichas de pie (representacion visual de fichas ocultas de espaldas)
            Row(
                horizontalArrangement = Arrangement.spacedBy(1.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val count = minOf(7, player.hand.size)
                for (i in 0 until count) {
                    Box(
                        modifier = Modifier
                            .size(width = 3.5.dp, height = 8.dp)
                            .clip(RoundedCornerShape(0.8.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xFFFBF8E6), Color(0xFFC7BBA5))
                                )
                            )
                            .border(0.3.dp, Color.Black.copy(alpha = 0.45f), RoundedCornerShape(0.8.dp))
                    )
                }
            }

            // Indicador de Fallas ("Paso al X") en chips rojos
            if (passedPips.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                    modifier = Modifier.padding(start = 1.dp)
                ) {
                    Text(
                        text = DominoStrings.passedChip(),
                        color = Color(0xFFFECACA),
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    passedPips.sorted().forEach { pip ->
                        Surface(
                            shape = RoundedCornerShape(2.dp),
                            color = Color(0xFF7F1D1D),
                            border = androidx.compose.foundation.BorderStroke(0.5.dp, Color(0xFFF87171))
                        ) {
                            Text(
                                text = "$pip",
                                color = Color.White,
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 0.2.dp)
                            )
                        }
                    }
                }
            }

            if (reactionText != null) {
                Surface(
                    shape = RoundedCornerShape(3.dp),
                    color = GoldAccent
                ) {
                    Text(
                        text = reactionText,
                        color = DarkNavy,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Boton redondo flotante sobre el fieltro (pista y deshacer). */
@Composable
internal fun MesaActionButton(symbol: String, description: String, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.62f),
        border = androidx.compose.foundation.BorderStroke(1.dp, GoldAccent.copy(alpha = 0.6f)),
        modifier = Modifier
            .size(42.dp)
            .semantics { contentDescription = description }
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(symbol, fontSize = 18.sp, color = Color.White)
        }
    }
}
