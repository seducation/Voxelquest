package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.VoxelAmber
import com.example.ui.theme.VoxelCyan
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Result of evaluating a raw drag delta (dx, dy) relative to the joystick ring center.
 *
 * @property strafe Normalized horizontal movement in [-1f, 1f] (+1 = right, -1 = left).
 * @property forward Normalized forward/backward movement in [-1f, 1f] (+1 = forward/up, -1 = back/down).
 * @property thumbOffsetX Clamped visual X offset (pixels) from ring center for the thumbstick handle.
 * @property thumbOffsetY Clamped visual Y offset (pixels) from ring center for the thumbstick handle.
 * @property showSprintPrompt True once thumb passes the top edge of the outer ring, revealing the Sprint Lock badge.
 * @property isSprintLockArmed True when dragged past [sprintLockThresholdRatio] * radius straight upward.
 */
data class JoystickDragResult(
    val strafe: Float,
    val forward: Float,
    val thumbOffsetX: Float,
    val thumbOffsetY: Float,
    val showSprintPrompt: Boolean,
    val isSprintLockArmed: Boolean
)

/**
 * Pure math helper for 360-degree proportional movement and auto-sprint lock thresholding.
 */
object VirtualJoystickMath {
    const val DEADZONE_RATIO = 0.08f
    const val SPRINT_PROMPT_RATIO = 0.88f
    const val SPRINT_LOCK_THRESHOLD_RATIO = 1.30f
    const val SPRINT_LOCK_VISUAL_RATIO = 1.36f
    const val SPRINT_CONE_MAX_X_RATIO = 0.78f

    fun evaluateDrag(
        dx: Float,
        dy: Float,
        outerRadiusPx: Float
    ): JoystickDragResult {
        if (outerRadiusPx <= 0f) {
            return JoystickDragResult(0f, 0f, 0f, 0f, showSprintPrompt = false, isSprintLockArmed = false)
        }

        val dist = hypot(dx, dy)
        val rawMag = (dist / outerRadiusPx).coerceIn(0f, 1f)

        // Apply circular deadzone so slight accidental touches do not drift the player
        val scaledMag = if (rawMag < DEADZONE_RATIO) {
            0f
        } else {
            ((rawMag - DEADZONE_RATIO) / (1f - DEADZONE_RATIO)).coerceIn(0f, 1f)
        }

        val strafe = if (dist > 0.001f) (dx / dist) * scaledMag else 0f
        // Screen Y grows downward, so dragging UP (dy < 0) means moving FORWARD (+1f)
        val forward = if (dist > 0.001f) (-dy / dist) * scaledMag else 0f

        val upwardDistance = -dy
        val inUpwardCone = abs(dx) <= outerRadiusPx * SPRINT_CONE_MAX_X_RATIO
        val showSprintPrompt = upwardDistance >= outerRadiusPx * SPRINT_PROMPT_RATIO && inUpwardCone
        val isSprintLockArmed = upwardDistance >= outerRadiusPx * SPRINT_LOCK_THRESHOLD_RATIO && inUpwardCone

        // Allow thumb handle to glide past the top border when pushing into the Sprint Lock corridor
        val visualMaxDist = if (showSprintPrompt) {
            outerRadiusPx * SPRINT_LOCK_VISUAL_RATIO
        } else {
            outerRadiusPx
        }
        val clampFactor = if (dist > visualMaxDist && dist > 0.001f) visualMaxDist / dist else 1f

        return JoystickDragResult(
            strafe = strafe,
            forward = forward,
            thumbOffsetX = dx * clampFactor,
            thumbOffsetY = dy * clampFactor,
            showSprintPrompt = showSprintPrompt,
            isSprintLockArmed = isSprintLockArmed
        )
    }
}

/**
 * 360-degree Virtual Joystick with proportional speed scaling and Auto-Sprint Lock.
 *
 * Mechanics:
 * 1. Drag inside or along the outer ring for smooth 360° walk-to-run speed scaling.
 * 2. Drag straight upward past the top edge to reveal the Sprint Lock indicator; pushing >= 1.3x radius arms it.
 * 3. Releasing while armed locks Auto-Sprint: the handle snaps to the top Sprint Lock icon and drives forward = 1f.
 * 4. Touching the joystick again (or pulling downward) immediately cancels the lock and restores manual control.
 */
@Composable
fun VirtualJoystick(
    modifier: Modifier = Modifier,
    outerDiameter: Dp = 116.dp,
    thumbDiameter: Dp = 44.dp,
    externalLockCancelSignal: Boolean = false,
    onMoveChange: (strafe: Float, forward: Float, isAutoSprintLocked: Boolean) -> Unit
) {
    val density = LocalDensity.current
    val extraTopHeadroom = 52.dp
    val horizontalPad = 10.dp

    val totalWidth = outerDiameter + horizontalPad * 2
    val totalHeight = outerDiameter + extraTopHeadroom

    val outerRadiusPx = with(density) { (outerDiameter / 2).toPx() }
    val thumbRadiusPx = with(density) { (thumbDiameter / 2).toPx() }
    val centerXPx = with(density) { (totalWidth / 2).toPx() }
    val centerYPx = with(density) { (extraTopHeadroom + outerDiameter / 2).toPx() }
    val lockSnapOffsetYPx = -outerRadiusPx * VirtualJoystickMath.SPRINT_LOCK_VISUAL_RATIO

    var thumbOffsetX by remember { mutableFloatStateOf(0f) }
    var thumbOffsetY by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var showPrompt by remember { mutableStateOf(false) }
    var isArmed by remember { mutableStateOf(false) }
    var isSprintLocked by remember(externalLockCancelSignal) { mutableStateOf(false) }

    // Keep handle snapped to the top Sprint Lock indicator while locked
    val renderThumbX = if (isSprintLocked && !isDragging) 0f else thumbOffsetX
    val renderThumbY = if (isSprintLocked && !isDragging) lockSnapOffsetYPx else thumbOffsetY

    Box(
        modifier = modifier
            .width(totalWidth)
            .height(totalHeight)
            .testTag("virtual_joystick")
            .pointerInput(outerRadiusPx, centerXPx, centerYPx) {
                awaitEachGesture {
                    val down: PointerInputChange = awaitFirstDown(requireUnconsumed = false)
                    down.consume()

                    // Rule 4: Touching the joystick while Auto-Sprint is locked immediately cancels the lock
                    if (isSprintLocked) {
                        isSprintLocked = false
                    }

                    isDragging = true
                    val initialEval = VirtualJoystickMath.evaluateDrag(
                        dx = down.position.x - centerXPx,
                        dy = down.position.y - centerYPx,
                        outerRadiusPx = outerRadiusPx
                    )
                    thumbOffsetX = initialEval.thumbOffsetX
                    thumbOffsetY = initialEval.thumbOffsetY
                    showPrompt = initialEval.showSprintPrompt
                    isArmed = initialEval.isSprintLockArmed
                    onMoveChange(initialEval.strafe, initialEval.forward, false)

                    val activePointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == activePointerId } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()

                        val eval = VirtualJoystickMath.evaluateDrag(
                            dx = change.position.x - centerXPx,
                            dy = change.position.y - centerYPx,
                            outerRadiusPx = outerRadiusPx
                        )
                        thumbOffsetX = eval.thumbOffsetX
                        thumbOffsetY = eval.thumbOffsetY
                        showPrompt = eval.showSprintPrompt
                        isArmed = eval.isSprintLockArmed
                        // Manual drag cancels any active lock even while moving downward
                        onMoveChange(eval.strafe, eval.forward, false)
                    }

                    // Pointer released: Rule 2 & 3 -> Engage Auto-Sprint Lock if released past 1.3x threshold
                    isDragging = false
                    if (isArmed) {
                        isSprintLocked = true
                        thumbOffsetX = 0f
                        thumbOffsetY = lockSnapOffsetYPx
                        showPrompt = true
                        isArmed = false
                        onMoveChange(0f, 1f, true)
                    } else {
                        isSprintLocked = false
                        thumbOffsetX = 0f
                        thumbOffsetY = 0f
                        showPrompt = false
                        isArmed = false
                        onMoveChange(0f, 0f, false)
                    }
                }
            }
    ) {
        // Subtle "Sprint Lock" indicator above the outer boundary (shown when dragging up or locked)
        AnimatedVisibility(
            visible = showPrompt || isSprintLocked,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 2.dp)
                .testTag("sprint_lock_indicator")
        ) {
            val activeAccent = when {
                isSprintLocked -> VoxelAmber
                isArmed -> VoxelAmber
                else -> VoxelCyan
            }
            Surface(
                color = if (isSprintLocked || isArmed) Color(0xE6291A06) else Color(0xCC0B121E),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.2.dp, activeAccent)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isSprintLocked) Icons.Default.Lock else Icons.AutoMirrored.Filled.DirectionsRun,
                        contentDescription = "Sprint Lock",
                        tint = activeAccent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (isSprintLocked) "SPRINT LOCKED" else if (isArmed) "RELEASE TO LOCK" else "SPRINT LOCK",
                        style = MaterialTheme.typography.labelSmall,
                        color = activeAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Semi-transparent outer circular boundary & guide line to Sprint Lock zone
        Canvas(modifier = Modifier.fillMaxSize()) {
            val ringCenter = Offset(centerXPx, centerYPx)

            // Subtle guide corridor when pulling upward toward Sprint Lock
            if (showPrompt || isSprintLocked) {
                drawLine(
                    color = (if (isArmed || isSprintLocked) VoxelAmber else VoxelCyan).copy(alpha = 0.55f),
                    start = Offset(centerXPx, centerYPx - outerRadiusPx * 0.85f),
                    end = Offset(centerXPx, centerYPx + lockSnapOffsetYPx),
                    strokeWidth = 3f
                )
            }

            // Semi-transparent outer background disc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x380F172A),
                        Color(0x72090F1A)
                    ),
                    center = ringCenter,
                    radius = outerRadiusPx
                ),
                radius = outerRadiusPx,
                center = ringCenter
            )

            // Outer circular boundary ring
            val ringColor = when {
                isSprintLocked || isArmed -> VoxelAmber.copy(alpha = 0.90f)
                isDragging -> VoxelCyan.copy(alpha = 0.82f)
                else -> SlateBorder.copy(alpha = 0.85f)
            }
            drawCircle(
                color = ringColor,
                radius = outerRadiusPx,
                center = ringCenter,
                style = Stroke(width = 3.5f)
            )

            // Inner subtle crosshair tick at ring center
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = 5f,
                center = ringCenter
            )
        }

        // Smaller solid inner circular thumbstick (handle)
        val thumbColor = when {
            isSprintLocked || isArmed -> VoxelAmber
            isDragging -> Color.White
            else -> Color(0xFFE2E8F0)
        }
        Surface(
            color = thumbColor,
            shape = CircleShape,
            shadowElevation = 6.dp,
            border = BorderStroke(
                width = 2.dp,
                color = if (isSprintLocked || isArmed) Color.White else VoxelCyan.copy(alpha = 0.85f)
            ),
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (centerXPx + renderThumbX - thumbRadiusPx).roundToInt(),
                        y = (centerYPx + renderThumbY - thumbRadiusPx).roundToInt()
                    )
                }
                .size(thumbDiameter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
                    .background(
                        color = if (isSprintLocked || isArmed) Color(0xFF291A06) else Color(0xFF0F172A),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSprintLocked) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Auto-Sprint Locked",
                        tint = VoxelAmber,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
