package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.game.GamePhase
import com.example.game.GameState
import com.example.ui.theme.AccentCoral
import com.example.ui.theme.AccentGlow
import com.example.ui.theme.GoldBadge
import com.example.ui.theme.SkyNightTop
import com.example.ui.theme.SurfaceGlass
import com.example.ui.theme.SurfaceGlassBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun SkyStackApp(gameViewModel: GameViewModel = viewModel()) {
  val state by gameViewModel.gameState.collectAsStateWithLifecycle()

  // Continuous 60/120Hz frame loop tied cleanly to Compose lifecycle
  LaunchedEffect(gameViewModel) {
    var lastNanos = 0L
    while (true) {
      withFrameNanos { frameNanos ->
        if (lastNanos != 0L) {
          val dtSec = (frameNanos - lastNanos) / 1_000_000_000f
          gameViewModel.onFrame(dtSec)
        }
        lastNanos = frameNanos
      }
    }
  }

  val tapModifier =
    if (state.phase == GamePhase.PLAYING) {
      Modifier.pointerInput(Unit) {
        detectTapGestures { gameViewModel.onTapToDrop() }
      }
    } else {
      Modifier
    }

  BackHandler(enabled = state.phase != GamePhase.MENU) {
    gameViewModel.onReturnToMenu()
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .testTag("game_root")
        .then(tapModifier)
  ) {
    // Full-bleed living game & sky canvas
    TowerCanvas(state = state, modifier = Modifier.fillMaxSize())

    // Crisp floating callout texts ("PERFECT x3") over the canvas
    FloatingCalloutsOverlay(state = state)

    // Safe-area aware UI chrome
    Box(
      modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
      // Minimalist Start Screen Overlay
      AnimatedVisibility(
        visible = state.phase == GamePhase.MENU,
        enter = fadeIn(tween(260)),
        exit = fadeOut(tween(200)) + scaleOut(targetScale = 0.94f, animationSpec = tween(200)),
        modifier = Modifier.fillMaxSize(),
      ) {
        StartOverlay(
          highScore = state.highScore,
          onPlayClick = gameViewModel::onStartGame,
        )
      }

      // Clean In-Game HUD (Score + active Combo + Mute toggle)
      AnimatedVisibility(
        visible = state.phase == GamePhase.PLAYING || state.phase == GamePhase.DROPPING,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(180)),
        modifier = Modifier.fillMaxSize(),
      ) {
        InGameHud(
          score = state.score,
          comboStreak = state.comboStreak,
          isMuted = state.isMuted,
          onToggleMute = gameViewModel::onToggleMute,
        )
      }

      // Top-right mute button also accessible on Menu for convenience
      if (state.phase == GamePhase.MENU) {
        MuteButton(
          isMuted = state.isMuted,
          onClick = gameViewModel::onToggleMute,
          modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
        )
      }

      // Smooth Game Over Overlay
      AnimatedVisibility(
        visible = state.phase == GamePhase.GAME_OVER && state.showGameOverOverlay,
        enter =
          fadeIn(tween(280)) +
            scaleIn(
              initialScale = 0.88f,
              animationSpec =
                spring(
                  dampingRatio = Spring.DampingRatioMediumBouncy,
                  stiffness = Spring.StiffnessMediumLow,
                ),
            ),
        exit = fadeOut(tween(160)),
        modifier = Modifier.fillMaxSize(),
      ) {
        GameOverOverlay(
          finalScore = state.score,
          bestScore = state.highScore,
          isNewBest = state.isNewBest,
          onPlayAgainClick = gameViewModel::onStartGame,
        )
      }
    }
  }
}

@Composable
private fun StartOverlay(highScore: Int, onPlayClick: () -> Unit) {
  Column(
    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    // Upper branding block floating above preview tower
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(top = 48.dp),
    ) {
      Text(
        text = stringResource(R.string.app_name),
        style =
          MaterialTheme.typography.displayLarge.copy(
            fontSize = 60.sp,
            shadow =
              Shadow(
                color = Color(0x80000000),
                offset = Offset(0f, 8f),
                blurRadius = 26f,
              ),
          ),
        color = TextPrimary,
        textAlign = TextAlign.Center,
        maxLines = 1,
      )

      Spacer(modifier = Modifier.height(14.dp))

      // High Score Pill Badge
      Surface(
        shape = CircleShape,
        color = SurfaceGlass.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, SurfaceGlassBorder),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.EmojiEvents,
            contentDescription = null,
            tint = GoldBadge,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "${stringResource(R.string.high_score_label)}  $highScore",
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
          )
        }
      }
    }

    // Bottom glowing PLAY button hovering below tower base
    Box(
      modifier = Modifier.padding(bottom = 28.dp),
      contentAlignment = Alignment.Center,
    ) {
      GlowingActionButton(
        text = stringResource(R.string.play_button),
        icon = Icons.Rounded.PlayArrow,
        onClick = onPlayClick,
        testTag = "play_button",
        modifier = Modifier.widthIn(min = 210.dp),
      )
    }
  }
}

@Composable
private fun InGameHud(
  score: Int,
  comboStreak: Int,
  isMuted: Boolean,
  onToggleMute: () -> Unit,
) {
  // Subtle punchy bounce whenever score increments
  val scoreBounce = remember { Animatable(1f) }
  LaunchedEffect(score) {
    if (score > 0) {
      scoreBounce.snapTo(1.26f)
      scoreBounce.animateTo(
        targetValue = 1f,
        animationSpec =
          spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
      )
    }
  }

  val hintPulse =
    rememberInfiniteTransition(label = "hintPulse")
      .animateFloat(
        initialValue = 0.40f,
        targetValue = 0.88f,
        animationSpec =
          infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
          ),
        label = "hintAlpha",
      )

  Box(modifier = Modifier.fillMaxSize()) {
    // Score + Combo centered near top
    Column(
      modifier = Modifier.align(Alignment.TopCenter).padding(top = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = score.toString(),
        style =
          MaterialTheme.typography.displayLarge.copy(
            fontSize = 68.sp,
            fontFeatureSettings = "tnum",
            shadow =
              Shadow(
                color = Color(0x70000000),
                offset = Offset(0f, 6f),
                blurRadius = 18f,
              ),
          ),
        color = TextPrimary,
        modifier = Modifier.scale(scoreBounce.value).testTag("score_text"),
      )

      Spacer(modifier = Modifier.height(6.dp))

      AnimatedVisibility(
        visible = comboStreak >= 2,
        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.72f),
        exit = fadeOut(tween(240)) + scaleOut(targetScale = 0.85f),
      ) {
        Surface(
          shape = CircleShape,
          color = AccentGlow.copy(alpha = 0.24f),
          border = BorderStroke(1.2.dp, AccentGlow.copy(alpha = 0.85f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              tint = GoldBadge,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = "${stringResource(R.string.combo_prefix)} x$comboStreak",
              style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
              color = GoldBadge,
              modifier = Modifier.testTag("combo_badge"),
            )
          }
        }
      }
    }

    // Small Sound Mute toggle in top-right (full 48dp touch target)
    MuteButton(
      isMuted = isMuted,
      onClick = onToggleMute,
      modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
    )

    // Subtle first-drop hint that vanishes immediately after layer 1
    AnimatedVisibility(
      visible = score == 0,
      enter = fadeIn(tween(300)),
      exit = fadeOut(tween(220)),
      modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp),
    ) {
      Text(
        text = stringResource(R.string.tap_to_drop_hint),
        style = MaterialTheme.typography.labelMedium,
        color = TextPrimary,
        modifier = Modifier.alpha(hintPulse.value),
      )
    }
  }
}

@Composable
private fun MuteButton(
  isMuted: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.clip(CircleShape),
    shape = CircleShape,
    color = SurfaceGlass.copy(alpha = 0.45f),
    border = BorderStroke(1.dp, SurfaceGlassBorder.copy(alpha = 0.35f)),
  ) {
    IconButton(
      onClick = onClick,
      modifier = Modifier.testTag("mute_button"),
    ) {
      Icon(
        imageVector =
          if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff
          else Icons.AutoMirrored.Rounded.VolumeUp,
        contentDescription =
          if (isMuted) stringResource(R.string.unmute_sound_cd)
          else stringResource(R.string.mute_sound_cd),
        tint = if (isMuted) TextSecondary else TextPrimary,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}

@Composable
private fun GameOverOverlay(
  finalScore: Int,
  bestScore: Int,
  isNewBest: Boolean,
  onPlayAgainClick: () -> Unit,
) {
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Color(0x55080B18))
        .padding(horizontal = 28.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(30.dp),
      color = SurfaceGlass,
      border = BorderStroke(1.2.dp, SurfaceGlassBorder),
      tonalElevation = 12.dp,
      modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(
          text = stringResource(R.string.game_over_title),
          style = MaterialTheme.typography.headlineMedium,
          color = TextPrimary,
          textAlign = TextAlign.Center,
        )

        if (isNewBest) {
          Spacer(modifier = Modifier.height(10.dp))
          Surface(
            shape = CircleShape,
            color = GoldBadge.copy(alpha = 0.22f),
            border = BorderStroke(1.dp, GoldBadge),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = GoldBadge,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = stringResource(R.string.new_best_badge),
                style = MaterialTheme.typography.labelMedium,
                color = GoldBadge,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(26.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ScoreMetric(
            label = stringResource(R.string.score_label),
            value = finalScore,
            accentColor = TextPrimary,
          )
          Box(
            modifier = Modifier.width(1.dp).height(46.dp).background(SurfaceGlassBorder)
          )
          ScoreMetric(
            label = stringResource(R.string.best_label),
            value = bestScore,
            accentColor = GoldBadge,
          )
        }

        Spacer(modifier = Modifier.height(30.dp))

        GlowingActionButton(
          text = stringResource(R.string.play_again_button),
          icon = Icons.Rounded.Replay,
          onClick = onPlayAgainClick,
          testTag = "play_again_button",
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }
}

@Composable
private fun ScoreMetric(label: String, value: Int, accentColor: Color) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = TextSecondary,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = value.toString(),
      style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
      color = accentColor,
    )
  }
}

@Composable
private fun GlowingActionButton(
  text: String,
  icon: ImageVector,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressScale by
    animateFloatAsState(
      targetValue = if (isPressed) 0.94f else 1f,
      animationSpec = spring(stiffness = Spring.StiffnessHigh),
      label = "btnPress",
    )

  val glowPulse by
    rememberInfiniteTransition(label = "glowPulse")
      .animateFloat(
        initialValue = 10f,
        targetValue = 22f,
        animationSpec =
          infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
          ),
        label = "glowRadius",
      )

  val gradient =
    Brush.horizontalGradient(
      colors = listOf(AccentCoral, AccentGlow, GoldBadge),
    )

  Surface(
    modifier =
      modifier
        .scale(pressScale)
        .height(58.dp)
        .shadow(
          elevation = glowPulse.dp,
          shape = CircleShape,
          ambientColor = AccentGlow,
          spotColor = AccentCoral,
        )
        .clip(CircleShape)
        .background(gradient)
        .clickable(
          interactionSource = interactionSource,
          indication = androidx.compose.material3.ripple(bounded = true, color = Color.White),
          onClick = onClick,
        )
        .testTag(testTag),
    shape = CircleShape,
    color = Color.Transparent,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 32.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = SkyNightTop,
        modifier = Modifier.size(26.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = text,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = SkyNightTop,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun FloatingCalloutsOverlay(state: GameState) {
  if (state.callouts.isEmpty()) return
  val density = LocalDensity.current

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val widthPx = with(density) { maxWidth.toPx() }
    val heightPx = with(density) { maxHeight.toPx() }
    val playfieldWidth = minOf(widthPx, heightPx * 0.64f)
    val unitPx = playfieldWidth / (com.example.game.GameEngine.WORLD_HALF_WIDTH * 2f)
    val layerHeightPx =
      with(density) {
        (playfieldWidth * 0.095f).coerceIn(18.dp.toPx(), 42.dp.toPx())
      }
    val baseScreenY = heightPx * 0.78f

    for (callout in state.callouts) {
      val t = callout.progress.coerceIn(0f, 1f)
      val risePx = with(density) { (t * 66f).dp.toPx() }
      val xPx = widthPx * 0.5f + callout.centerX * unitPx
      val yPx = baseScreenY - (callout.y - state.cameraY) * layerHeightPx - risePx
      val alpha = (1f - t * t).coerceIn(0f, 1f)
      val scale = 0.85f + 0.35f * (1f - (1f - t).let { it * it * it })

      Text(
        text = callout.text,
        style =
          MaterialTheme.typography.labelLarge.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            shadow =
              Shadow(
                color = Color(0xAA000000),
                offset = Offset(0f, 3f),
                blurRadius = 10f,
              ),
          ),
        color = GoldBadge,
        modifier =
          Modifier.offset {
              IntOffset(
                x = (xPx - with(density) { 64.dp.toPx() }).roundToInt(),
                y = yPx.roundToInt(),
              )
            }
            .width(128.dp)
            .scale(scale)
            .alpha(alpha),
        textAlign = TextAlign.Center,
      )
    }
  }
}
