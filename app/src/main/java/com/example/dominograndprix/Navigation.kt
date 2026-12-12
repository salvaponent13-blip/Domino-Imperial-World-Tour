package com.example.dominograndprix

import android.app.Activity
import com.example.dominograndprix.ads.AdManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import com.example.dominograndprix.audio.DominoSoundManager
import com.example.dominograndprix.data.AchievementCatalog
import com.example.dominograndprix.data.CareerFlow
import com.example.dominograndprix.data.CareerProgressStore
import com.example.dominograndprix.data.CareerReporter
import com.example.dominograndprix.data.DailyChallenge
import com.example.dominograndprix.data.DailyChallengeManager
import com.example.dominograndprix.data.DailyChallengeResult
import com.example.dominograndprix.data.DailyChallengeStore
import com.example.dominograndprix.data.JourneyProgress
import com.example.dominograndprix.data.MatchSnapshotStore
import com.example.dominograndprix.data.TournamentCampaign
import com.example.dominograndprix.data.WorldTourRepository
import com.example.dominograndprix.i18n.DominoStrings
import com.example.dominograndprix.model.Difficulty
import com.example.dominograndprix.model.GameMode
import com.example.dominograndprix.ui.achievements.AchievementUnlockedBanner
import com.example.dominograndprix.ui.achievements.AchievementsScreen
import com.example.dominograndprix.ui.game.DarkNavy
import com.example.dominograndprix.ui.game.DominoTableScreen
import com.example.dominograndprix.ui.game.GoldAccent
import com.example.dominograndprix.ui.main.MainTitleScreen
import com.example.dominograndprix.ui.rules.RulesGuideScreen
import com.example.dominograndprix.ui.settings.SettingsDialog
import com.example.dominograndprix.ui.tour.VenueStageScreen
import com.example.dominograndprix.ui.vault.TrophyRoomScreen

enum class AppScreen {
    TITLE,
    VENUE_STAGE,
    MATCH_TABLE,
    RULES,
    TROPHIES,
    ACHIEVEMENTS
}

@Composable
fun MainNavigation() {
    var currentScreen by remember { mutableStateOf(AppScreen.TITLE) }

    val context = LocalContext.current
    var careerProgress by remember { mutableStateOf(CareerProgressStore.load(context)) }

    var pendingAchievement by remember { mutableStateOf<String?>(null) }
    var pendingMission by remember { mutableStateOf<String?>(null) }
    val hapticAnchor = LocalView.current

    var venues by remember {
        mutableStateOf(
            CareerProgressStore.applyToVenues(
                WorldTourRepository.getInitialVenues(),
                careerProgress
            )
        )
    }
    // Los trofeos son una coleccion de recuerdos: no se venden ni generan dinero.
    val trophies = remember { WorldTourRepository.getLuxuryPrizes() }

    // El primer guardado automatico solo ocurriria para reescribir lo que se acaba de leer:
    // se salta y a partir de ahi cada cambio de progreso o de sedes se persiste.
    val firstAutoSaveSkipped = remember { booleanArrayOf(false) }
    LaunchedEffect(careerProgress, venues) {
        if (!firstAutoSaveSkipped[0]) {
            firstAutoSaveSkipped[0] = true
            return@LaunchedEffect
        }
        CareerProgressStore.save(
            context,
            CareerProgressStore.snapshot(
                progress = careerProgress,
                venues = venues
            )
        )
    }

    // Reto actual activo del torneo (7 sedes x 5 retos = 35 retos)
    val currentChallenge = remember(careerProgress.currentVenueIndex, careerProgress.currentChallengeIndex) {
        TournamentCampaign.getChallenge(careerProgress.currentVenueIndex, careerProgress.currentChallengeIndex)
    }

    // Parámetros de la partida activa
    var activeMode by remember { mutableStateOf(GameMode.BLOCK) }
    var activeCityName by remember { mutableStateOf("Ciudad de México") }
    var activeTargetScore by remember { mutableStateOf(20) }
    var activeVenueId by remember { mutableStateOf<String?>("mexico") }
    var activeChallengeNumber by remember { mutableStateOf<Int?>(null) }
    var activePlayerCount by remember { mutableIntStateOf(4) }
    var activeIsTeamGame by remember { mutableStateOf(false) }
    var activeDifficulty by remember { mutableStateOf(Difficulty.STANDARD) }
    var activeRivalName by remember { mutableStateOf("Carlos 'El Rayo'") }
    /** Cuantos asientos ocupa una persona en este movil (1 = contra la IA, 2 = pass-and-play). */
    var activeHumanCount by remember { mutableIntStateOf(1) }

    // --- Desafío diario ---
    // Se recalcula al volver al titulo: antes se congelaba al arrancar y, si la app cruzaba la
    // medianoche en memoria, seguia ofreciendo el reto del dia anterior.
    var dailyChallenge by remember { mutableStateOf(DailyChallengeManager.today()) }
    LaunchedEffect(currentScreen) {
        if (currentScreen == AppScreen.TITLE) {
            dailyChallenge = DailyChallengeManager.today()
        }
    }
    var dailyResult by remember { mutableStateOf(DailyChallengeStore.load(context)) }
    var activeDaily by remember { mutableStateOf<DailyChallenge?>(null) }
    var pendingDailySummary by remember { mutableStateOf<DailyChallengeResult?>(null) }
    val dailyAlreadyPlayed = dailyResult?.dayNumber == dailyChallenge.dayNumber
    val dailyStreak = dailyResult?.streak ?: 0

    // --- Ajustes ---
    var showSettings by remember { mutableStateOf(false) }

    // Confirmacion antes de abandonar una partida en curso con el boton Atras del sistema.
    var showExitConfirm by remember { mutableStateOf(false) }

    // Intersticial a pantalla completa: el banner de logros espera a que se cierre.
    var adOnTop by remember { mutableStateOf(false) }

    // Botón atrás de Android: retrocede con suavidad
    BackHandler(enabled = currentScreen != AppScreen.TITLE) {
        DominoSoundManager.playTileTap()
        if (currentScreen == AppScreen.MATCH_TABLE) {
            // Salir de una partida a medias ya no se hace de un roce involuntario.
            showExitConfirm = true
        } else {
            currentScreen = when (currentScreen) {
                AppScreen.VENUE_STAGE,
                AppScreen.RULES,
                AppScreen.TROPHIES,
                AppScreen.ACHIEVEMENTS -> AppScreen.TITLE
                AppScreen.MATCH_TABLE -> if (activeVenueId == null) AppScreen.TITLE else AppScreen.VENUE_STAGE
                AppScreen.TITLE -> AppScreen.TITLE
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF0F1722)
    ) {
        // En moviles con notch o camara perforada el recorte se come los bordes: se respeta
        // el area segura sin renunciar al borde a borde.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
        ) {
            when (currentScreen) {
                AppScreen.TITLE -> {
                    LaunchedEffect(Unit) {
                        DominoSoundManager.playTitleMusic()
                    }
                    val hasProgress = CareerProgressStore.hasSavedProgress(context) &&
                        (careerProgress.currentVenueIndex > 0 || careerProgress.currentChallengeIndex > 0 || careerProgress.completedVenueIds.isNotEmpty())

                    MainTitleScreen(
                        hasSavedProgress = hasProgress,
                        currentVenueName = currentChallenge.venueName,
                        currentChallengeNumber = currentChallenge.challengeNumber,
                        tournamentFinished = careerProgress.tournamentFinished,
                        onResumeTournament = {
                            DominoSoundManager.playTileClack(isDouble = true)
                            // Gira terminada: el boton dice "volver a jugar el torneo" y reinicia
                            // el recorrido conservando trofeos, logros y estadisticas.
                            if (careerProgress.tournamentFinished) {
                                careerProgress = CareerFlow.replayTour(careerProgress)
                                CareerProgressStore.save(context, careerProgress)
                            }
                            currentScreen = AppScreen.VENUE_STAGE
                        },
                        onStartNewTournament = {
                            DominoSoundManager.playTileClack(isDouble = true)
                            careerProgress = JourneyProgress()
                            venues = WorldTourRepository.getInitialVenues()
                            CareerProgressStore.save(context, careerProgress)
                            currentScreen = AppScreen.VENUE_STAGE
                        },
                        onOpenQuickPlay = { config ->
                            DominoSoundManager.playTileClack(isDouble = true)
                            activeMode = config.gameMode
                            activeCityName = DominoStrings.modeName(config.gameMode)
                            activeTargetScore = config.targetScore
                            activeVenueId = null
                            activeChallengeNumber = null
                            activeDaily = null
                            activePlayerCount = config.playerCount
                            activeIsTeamGame = config.isTeamGame
                            activeDifficulty = config.difficulty
                            activeHumanCount = config.humanPlayerCount.coerceIn(1, 2)
                            activeRivalName = when (config.difficulty) {
                                Difficulty.RELAXED -> DominoStrings.rivalAiRelaxed()
                                Difficulty.TOUGH -> DominoStrings.rivalAiMaster()
                                else -> DominoStrings.rivalAiExpert()
                            }
                            // No se toca el guardado de la carrera: una partida libre no debe
                            // destruir el progreso de un reto a medias.
                            currentScreen = AppScreen.MATCH_TABLE
                        },
                        dailyChallenge = dailyChallenge,
                        dailyStreak = dailyStreak,
                        dailyAlreadyPlayed = dailyAlreadyPlayed,
                        dailySummary = pendingDailySummary,
                        onOpenDaily = {
                            DominoSoundManager.playTileClack(isDouble = true)
                            activeDaily = dailyChallenge
                            activeMode = dailyChallenge.mode
                            activeCityName = DominoStrings.modeName(dailyChallenge.mode)
                            activeTargetScore = dailyChallenge.targetScore
                            activeVenueId = null
                            activeChallengeNumber = null
                            activePlayerCount = 2
                            activeIsTeamGame = false
                            activeDifficulty = dailyChallenge.difficulty
                            activeHumanCount = 1
                            activeRivalName = DominoStrings.dailyRivalName()
                            currentScreen = AppScreen.MATCH_TABLE
                        },
                        onOpenSettings = { showSettings = true },
                        onDismissDailySummary = { pendingDailySummary = null },
                        onShowRules = {
                            DominoSoundManager.playTileTap()
                            currentScreen = AppScreen.RULES
                        },
                        onShowTrophies = {
                            DominoSoundManager.playTileTap()
                            currentScreen = AppScreen.TROPHIES
                        },
                        onShowAchievements = {
                            DominoSoundManager.playTileTap()
                            currentScreen = AppScreen.ACHIEVEMENTS
                        }
                    )
                }

                AppScreen.VENUE_STAGE -> {
                    LaunchedEffect(currentChallenge.musicResId) {
                        DominoSoundManager.playVenueMusic(currentChallenge.venueId)
                    }
                    VenueStageScreen(
                        challenge = currentChallenge,
                        venueIndex = careerProgress.currentVenueIndex,
                        challengeIndex = careerProgress.currentChallengeIndex,
                        tournamentFinished = careerProgress.tournamentFinished,
                        onReplayTournament = {
                            DominoSoundManager.playTileClack(isDouble = true)
                            careerProgress = CareerFlow.replayTour(careerProgress)
                            CareerProgressStore.save(context, careerProgress)
                        },
                        onStartChallenge = {
                            DominoSoundManager.playTileClack(isDouble = true)
                            activeMode = currentChallenge.gameMode
                            activeCityName = currentChallenge.venueName
                            activeTargetScore = currentChallenge.targetScore
                            activeVenueId = currentChallenge.venueId
                            activeChallengeNumber = currentChallenge.challengeNumber
                            activePlayerCount = currentChallenge.playerCount
                            activeIsTeamGame = currentChallenge.isTeamGame
                            activeRivalName = currentChallenge.rivalName
                            // Cada sede tiene su nivel: el torneo empieza suave y acaba en TOUGH.
                            activeDifficulty = currentChallenge.difficulty
                            activeDaily = null
                            activeHumanCount = 1
                            currentScreen = AppScreen.MATCH_TABLE
                        },
                        onBack = {
                            DominoSoundManager.playTileTap()
                            currentScreen = AppScreen.TITLE
                        }
                    )
                }

                AppScreen.MATCH_TABLE -> {
                    LaunchedEffect(activeVenueId) {
                        DominoSoundManager.playVenueMusic(activeVenueId)
                    }

                    val playerNames = if (activePlayerCount == 2) {
                        listOf(DominoStrings.playerYou(), activeRivalName)
                    } else if (activeIsTeamGame) {
                        listOf(
                            DominoStrings.playerYou(),
                            activeRivalName,
                            DominoStrings.teammateMateo(),
                            "Rodrigo"
                        )
                    } else {
                        listOf(DominoStrings.playerYou(), activeRivalName, "Mateo", "Rodrigo")
                    }

                    // Solo la carrera se reanuda desde un guardado: las partidas libres y el
                    // desafio diario empiezan siempre de cero (antes, un guardado viejo con
                    // venueId nulo resucitaba una partida distinta con otro modo y objetivo).
                    val savedSnapshot = remember(activeVenueId, activeChallengeNumber) {
                        if (activeVenueId == null) {
                            null
                        } else {
                            val loaded = MatchSnapshotStore.load(context)
                            if (loaded != null &&
                                loaded.venueId == activeVenueId &&
                                loaded.challengeNumber == activeChallengeNumber
                            ) {
                                loaded
                            } else {
                                if (loaded != null) {
                                    MatchSnapshotStore.clear(context)
                                }
                                null
                            }
                        }
                    }

                    DominoTableScreen(
                        gameMode = activeMode,
                        cityName = activeCityName,
                        venueId = activeVenueId,
                        targetScore = activeTargetScore,
                        playerCount = activePlayerCount,
                        isTeamGame = activeIsTeamGame,
                        difficulty = activeDifficulty,
                        humanPlayerIndices = if (activeHumanCount > 1) {
                            (0 until activeHumanCount.coerceAtMost(activePlayerCount)).toSet()
                        } else {
                            setOf(0)
                        },
                        playerNames = playerNames,
                        challengeNumber = activeChallengeNumber,
                        resumeFrom = savedSnapshot,
                        dailySeed = activeDaily?.seed,
                        onMatchFinished = { won, _, finishedEngine ->
                            // El intersticial se dispara ahora, pero el banner de logros no se
                            // pinta hasta que el jugador lo cierra: antes el aviso caducaba
                            // detras del anuncio a pantalla completa.
                            val adActivity = context as? Activity
                            if (adActivity != null) {
                                adOnTop = true
                                AdManager.show(adActivity) { adOnTop = false }
                            }
                            // 1. Desafío diario: guarda resultado + racha y alimenta los logros
                            // (daily_first / daily_streak_7), que hasta ahora eran inalcanzables.
                            val daily = activeDaily
                            if (daily != null) {
                                val streak = DailyChallengeManager.nextStreak(dailyResult, daily.date, won)
                                // Los puntos del reto son los del BANDO del jugador, no los de su
                                // asiento: en parejas el compañero tambien suma, y ensenar solo
                                // la puntuacion del asiento 0 parecia que faltaban puntos.
                                val myTeam = finishedEngine.players.firstOrNull()?.team ?: 0
                                val result = DailyChallengeResult(
                                    dayNumber = daily.dayNumber,
                                    won = won,
                                    points = if (finishedEngine.isTeamGame) {
                                        finishedEngine.teamScore(myTeam)
                                    } else {
                                        finishedEngine.players.firstOrNull()?.score ?: 0
                                    },
                                    streak = streak
                                )
                                DailyChallengeStore.save(context, result)
                                dailyResult = result
                                pendingDailySummary = result
                                val report = CareerReporter.reportFor(
                                    engine = finishedEngine,
                                    venueId = null,
                                    won = won,
                                    difficulty = activeDifficulty,
                                    isDailyChallenge = true
                                )
                                val (updatedProgress, newAchievements) = AchievementCatalog.applyReport(
                                    progress = careerProgress,
                                    report = report,
                                    dailyStreak = streak
                                )
                                careerProgress = updatedProgress
                                val achievementIds = AchievementCatalog.ALL.toSet()
                                newAchievements.firstOrNull { it in achievementIds }?.let {
                                    pendingAchievement = it
                                }
                                activeDaily = null
                                currentScreen = AppScreen.TITLE
                                return@DominoTableScreen
                            }
                            // 2. Partida libre: cuenta para estadisticas y logros, sin premios.
                            if (activeVenueId == null) {
                                val report = CareerReporter.reportFor(
                                    engine = finishedEngine,
                                    venueId = null,
                                    won = won,
                                    difficulty = activeDifficulty,
                                    isDailyChallenge = false
                                )
                                val (updatedProgress, newAchievements) = AchievementCatalog.applyReport(
                                    progress = careerProgress,
                                    report = report,
                                    dailyStreak = dailyStreak
                                )
                                careerProgress = updatedProgress
                                val achievementIds = AchievementCatalog.ALL.toSet()
                                newAchievements.firstOrNull { it in achievementIds }?.let {
                                    pendingAchievement = it
                                }
                                currentScreen = AppScreen.TITLE
                                return@DominoTableScreen
                            }
                            val report = CareerReporter.reportFor(
                                engine = finishedEngine,
                                venueId = activeVenueId,
                                won = won,
                                difficulty = activeDifficulty,
                                isDailyChallenge = false
                            )

                            val progressAfterWin = if (won) {
                                // ¡RETO SUPERADO! La transicion (avanzar de sede, desbloquear la
                                // siguiente y marcar el final de la gira) vive en CareerFlow, que
                                // tiene sus propios tests. Se aplica antes de evaluar logros para
                                // que "gira completa" vea las sedes completadas al día.
                                CareerFlow.afterWin(
                                    progress = careerProgress,
                                    venueIndex = careerProgress.currentVenueIndex,
                                    challengeIndex = careerProgress.currentChallengeIndex,
                                    venueId = currentChallenge.venueId
                                )
                            } else {
                                careerProgress
                            }

                            val (updatedProgress, newAchievements) = AchievementCatalog.applyReport(
                                progress = progressAfterWin,
                                report = report,
                                dailyStreak = dailyStreak
                            )
                            careerProgress = updatedProgress

                            val achievementIds = AchievementCatalog.ALL.toSet()
                            newAchievements.firstOrNull { it in achievementIds }?.let {
                                pendingAchievement = it
                            }
                            newAchievements.firstOrNull { it !in achievementIds }?.let {
                                pendingMission = it
                            }

                            if (won) {
                                CareerProgressStore.save(context, careerProgress)
                            }
                            // Regresa directamente a la pantalla de sede (siguiente reto o reintento).
                            currentScreen = AppScreen.VENUE_STAGE
                        },
                        onBack = {
                            DominoSoundManager.playTileTap()
                            // Salir de una partida libre o del desafio no debe dejar el modo
                            // "diario" activo para la siguiente partida.
                            activeDaily = null
                            currentScreen = if (activeVenueId == null) AppScreen.TITLE else AppScreen.VENUE_STAGE
                        }
                    )
                }

                AppScreen.RULES -> {
                    RulesGuideScreen(
                        onBack = {
                            DominoSoundManager.playTileTap()
                            currentScreen = AppScreen.TITLE
                        },
                        onPlayMode = { mode ->
                            DominoSoundManager.playTileTap()
                            activeMode = mode
                            activeCityName = DominoStrings.modeName(mode)
                            activeTargetScore = 50
                            activeVenueId = null
                            activeChallengeNumber = null
                            activePlayerCount = 4
                            activeIsTeamGame = false
                            activeDifficulty = Difficulty.STANDARD
                            activeRivalName = "Carlos 'El Rayo'"
                            activeDaily = null
                            activeHumanCount = 1
                            // Sin esto se reanudaba en fantasma la ultima partida libre guardada
                            // (su venueId tambien era null).
                            MatchSnapshotStore.clear(context)
                            currentScreen = AppScreen.MATCH_TABLE
                        }
                    )
                }

                AppScreen.TROPHIES -> {
                    TrophyRoomScreen(
                        items = trophies,
                        onBack = {
                            DominoSoundManager.playTileTap()
                            currentScreen = AppScreen.TITLE
                        }
                    )
                }

                AppScreen.ACHIEVEMENTS -> {
                    AchievementsScreen(
                        unlockedIds = careerProgress.unlockedAchievements,
                        onBack = {
                            DominoSoundManager.playTileTap()
                            currentScreen = AppScreen.TITLE
                        }
                    )
                }
            }

            // Ajustes (sonido, vibracion, idioma): persistentes entre sesiones
            if (showSettings) {
                SettingsDialog(onDismiss = { showSettings = false })
            }

            // Confirmacion al salir de una partida en curso con el boton Atras
            if (showExitConfirm) {
                AlertDialog(
                    onDismissRequest = { showExitConfirm = false },
                    containerColor = DarkNavy,
                    title = {
                        Text(
                            text = DominoStrings.exitMatchTitle(),
                            color = GoldAccent,
                            fontWeight = FontWeight.Black
                        )
                    },
                    text = {
                        Text(text = DominoStrings.exitMatchBody(), color = Color.White)
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                DominoSoundManager.playTileTap()
                                showExitConfirm = false
                                // Salir del desafio no debe dejarlo activo para la siguiente partida.
                                activeDaily = null
                                currentScreen = if (activeVenueId == null) AppScreen.TITLE else AppScreen.VENUE_STAGE
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldAccent,
                                contentColor = DarkNavy
                            )
                        ) {
                            Text(DominoStrings.exitMatchConfirm(), fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        Button(
                            onClick = { showExitConfirm = false },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White.copy(alpha = 0.12f),
                                contentColor = Color.White
                            )
                        ) {
                            Text(DominoStrings.exitMatchCancel(), fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }

            // Banner flotante de logros (oculto mientras hay un intersticial encima)
            if (!adOnTop) AchievementUnlockedBanner(
                achievementId = pendingAchievement,
                missionId = pendingMission,
                hapticsView = hapticAnchor,
                onDismissed = {
                    pendingAchievement = null
                    pendingMission = null
                }
            )
        }
    }
}
