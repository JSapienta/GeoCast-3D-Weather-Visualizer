package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.model.GeminiDioramaState
import com.example.model.GeminiDioramaStyle
import com.example.model.LocationInfo
import com.example.model.SceneRealismMode
import com.example.model.WeatherCondition
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AtmosphericSkyBackdrop(
    condition: WeatherCondition,
    customStyle: GeminiDioramaStyle?,
    modifier: Modifier = Modifier
) {
    val defaultColors = when (condition) {
        WeatherCondition.SUNNY -> Triple(Color(0xFF0369A1), Color(0xFF0EA5E9), Color(0xFF0F172A))
        WeatherCondition.SUNSET -> Triple(Color(0xFF431407), Color(0xFF9A3412), Color(0xFF1E1B4B))
        WeatherCondition.RAINY -> Triple(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF334155))
        WeatherCondition.STORMY -> Triple(Color(0xFF090D16), Color(0xFF1E1B4B), Color(0xFF3B2864))
        WeatherCondition.SNOWY -> Triple(Color(0xFF1E293B), Color(0xFF334155), Color(0xFF475569))
        WeatherCondition.FOGGY -> Triple(Color(0xFF1F2937), Color(0xFF374151), Color(0xFF4B5563))
        WeatherCondition.CLEAR_NIGHT -> Triple(Color(0xFF030712), Color(0xFF0F172A), Color(0xFF1E1B4B))
        WeatherCondition.CLOUDY, WeatherCondition.PARTLY_CLOUDY -> Triple(Color(0xFF0F172A), Color(0xFF1E3A5F), Color(0xFF1E293B))
    }

    val topTarget = customStyle?.let { Color(it.skyTopColor) } ?: defaultColors.first
    val midTarget = customStyle?.let { Color(it.skyMidColor) } ?: defaultColors.second
    val bottomTarget = customStyle?.let { Color(it.skyBottomColor) } ?: defaultColors.third

    val topColor by animateColorAsState(topTarget, tween(600), label = "sky_top")
    val midColor by animateColorAsState(midTarget, tween(600), label = "sky_mid")
    val bottomColor by animateColorAsState(bottomTarget, tween(600), label = "sky_bottom")

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(topColor, midColor, bottomColor)))
    ) {
        WeatherAtmosphereCanvas(condition = condition)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DioramaHeroCard(
    location: LocationInfo,
    condition: WeatherCondition,
    likelyNextCondition: WeatherCondition,
    dioramaState: GeminiDioramaState,
    realismMode: SceneRealismMode,
    isFavorite: Boolean,
    gyroEnabled: Boolean,
    onToggleRealismMode: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleGyro: () -> Unit,
    onExpandFullscreen: () -> Unit,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var dragTiltX by remember(location.name) { mutableFloatStateOf(0f) }
    var dragTiltY by remember(location.name) { mutableFloatStateOf(0f) }
    var sensorTiltX by remember { mutableFloatStateOf(0f) }
    var sensorTiltY by remember { mutableFloatStateOf(0f) }

    val context = LocalContext.current
    DisposableEffect(gyroEnabled, context) {
        if (!gyroEnabled) {
            sensorTiltX = 0f
            sensorTiltY = 0f
            onDispose { }
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    val values = event?.values ?: return
                    val targetY = (values[0] * 1.4f).coerceIn(-12f, 12f)
                    val targetX = ((values[1] - 4.5f) * 1.1f).coerceIn(-10f, 10f)
                    sensorTiltY = sensorTiltY * 0.82f + targetY * 0.18f
                    sensorTiltX = sensorTiltX * 0.82f + targetX * 0.18f
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            if (accel != null) {
                sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
            }
            onDispose {
                sensorManager?.unregisterListener(listener)
            }
        }
    }

    val animatedTiltX by animateFloatAsState(
        targetValue = (dragTiltX + sensorTiltX).coerceIn(-20f, 20f),
        animationSpec = spring(stiffness = 280f, dampingRatio = 0.78f),
        label = "tilt_x"
    )
    val animatedTiltY by animateFloatAsState(
        targetValue = (dragTiltY + sensorTiltY).coerceIn(-24f, 24f),
        animationSpec = spring(stiffness = 280f, dampingRatio = 0.78f),
        label = "tilt_y"
    )

    val style = dioramaState.customStyle

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(280.dp)
            .testTag("diorama_container")
            .pointerInput(location.name) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    dragTiltY = (dragTiltY + dragAmount.x * 0.14f).coerceIn(-20f, 20f)
                    dragTiltX = (dragTiltX - dragAmount.y * 0.14f).coerceIn(-16f, 16f)
                }
            }
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationX = animatedTiltX
                    rotationY = animatedTiltY
                    cameraDistance = 16f * density
                }
                .clip(RoundedCornerShape(26.dp))
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(style?.glowColor ?: 0xFF38BDF8).copy(alpha = 0.7f),
                            Color.White.copy(alpha = 0.18f),
                            Color(style?.glowColor ?: 0xFF38BDF8).copy(alpha = 0.35f)
                        )
                    ),
                    shape = RoundedCornerShape(26.dp)
                ),
            color = Color(0x44000000),
            shape = RoundedCornerShape(26.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                DioramaArtworkLayer(
                    location = location,
                    condition = condition,
                    dioramaState = dioramaState,
                    realismMode = realismMode,
                    modifier = Modifier.fillMaxSize()
                )

                // Subtle Sky Sun/Moon Glow overlay when sunny or likely sunny
                if (condition == WeatherCondition.SUNNY ||
                    condition == WeatherCondition.SUNSET ||
                    likelyNextCondition == WeatherCondition.SUNNY
                ) {
                    HeroSunBeamOverlay(
                        isIntense = condition == WeatherCondition.SUNNY || condition == WeatherCondition.SUNSET,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Bottom gradient scrim for readable landmark chips & scene caption
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.28f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.78f)
                                )
                            )
                        )
                )

                // Loading overlay when Gemini is synthesizing
                AnimatedVisibility(
                    visible = dioramaState.isLoading,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.62f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            CircularProgressIndicator(
                                color = Color(0xFF67E8F9),
                                modifier = Modifier.size(34.dp),
                                strokeWidth = 3.dp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Gemini 3D Studio",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Synthesizing lifelike 3D scene...",
                                color = Color(0xFFE2E8F0),
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                // Top-start Badge: Current Location / Realism Mode
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.68f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = if (location.isCurrentLocation) {
                                    Icons.Default.MyLocation
                                } else {
                                    Icons.Default.AutoAwesome
                                },
                                contentDescription = null,
                                tint = if (location.isCurrentLocation) Color(0xFF34D399) else Color(0xFFFBBF24),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    location.isCurrentLocation -> "My Spot • ${location.name}"
                                    dioramaState.bitmap != null -> "Gemini Live 3D Scene"
                                    !dioramaState.isUsingFallback && style != null -> "Gemini • ${style.highlightTag}"
                                    else -> realismMode.label
                                },
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (location.fallbackDrawableRes != null) {
                        Surface(
                            onClick = onToggleRealismMode,
                            color = Color.Black.copy(alpha = 0.62f),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                0.8.dp,
                                Color(0xFF38BDF8).copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.testTag("toggle_realism_mode_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = if (realismMode == SceneRealismMode.HUMANOID_STREETLIFE) {
                                        Icons.Default.People
                                    } else {
                                        Icons.Default.LocationCity
                                    },
                                    contentDescription = "Switch scene style",
                                    tint = Color(0xFF67E8F9),
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (realismMode == SceneRealismMode.HUMANOID_STREETLIFE) {
                                        "People & Streetlife ▾"
                                    } else {
                                        "City Landmarks ▾"
                                    },
                                    color = Color(0xFFE0F2FE),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // Top-end Action Icons
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dragTiltX != 0f || dragTiltY != 0f) {
                        SmallOverlayIconButton(
                            icon = Icons.Default.CenterFocusStrong,
                            contentDescription = "Reset 3D Angle",
                            tint = Color.White,
                            onClick = {
                                dragTiltX = 0f
                                dragTiltY = 0f
                            }
                        )
                    }
                    SmallOverlayIconButton(
                        icon = Icons.Default.Explore,
                        contentDescription = if (gyroEnabled) "Disable motion tilt" else "Enable motion tilt",
                        tint = if (gyroEnabled) Color(0xFF34D399) else Color.White.copy(alpha = 0.65f),
                        onClick = onToggleGyro
                    )
                    SmallOverlayIconButton(
                        icon = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (isFavorite) "Remove from favorites" else "Save city",
                        tint = if (isFavorite) Color(0xFFF472B6) else Color.White,
                        onClick = onToggleFavorite,
                        modifier = Modifier.testTag("favorite_city_button")
                    )
                    SmallOverlayIconButton(
                        icon = Icons.Default.Fullscreen,
                        contentDescription = "Fullscreen 3D view",
                        tint = Color.White,
                        onClick = onExpandFullscreen,
                        modifier = Modifier.testTag("fullscreen_diorama_button")
                    )
                    SmallOverlayIconButton(
                        icon = Icons.Default.Info,
                        contentDescription = "Diorama details",
                        tint = Color(0xFF67E8F9),
                        onClick = onInfoClick
                    )
                }

                // Bottom Landmark Chips + Optional Gemini Scene Caption
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val caption = style?.sceneCaption.orEmpty()
                    if (caption.isNotBlank()) {
                        Text(
                            text = caption,
                            color = Color(0xFFE0F2FE),
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            location.iconicLandmarks.forEach { landmark ->
                                Surface(
                                    color = Color.Black.copy(alpha = 0.58f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = androidx.compose.foundation.BorderStroke(
                                        0.5.dp,
                                        Color.White.copy(alpha = 0.35f)
                                    )
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LocationCity,
                                            contentDescription = null,
                                            tint = Color(0xFF38BDF8),
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = landmark,
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Surface(
                            color = Color.Black.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ScreenRotation,
                                    contentDescription = null,
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier.size(10.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Drag 3D",
                                    color = Color(0xFFCBD5E1),
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HeroSunBeamOverlay(
    isIntense: Boolean,
    modifier: Modifier = Modifier
) {
    val alphaScale = if (isIntense) 1f else 0.55f
    Box(
        modifier = modifier.drawWithCache {
            val minDim = size.minDimension
            val safeRadius = (minDim * 0.52f).coerceAtLeast(1f)
            val sunPos = Offset(size.width * 0.84f, size.height * 0.20f)
            val glowBrush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFFBEB).copy(alpha = 0.65f * alphaScale),
                    Color(0xFFFDE047).copy(alpha = 0.35f * alphaScale),
                    Color(0xFFF59E0B).copy(alpha = 0.12f * alphaScale),
                    Color.Transparent
                ),
                center = sunPos,
                radius = safeRadius
            )
            onDrawBehind {
                if (minDim <= 1f) return@onDrawBehind
                drawCircle(
                    brush = glowBrush,
                    radius = safeRadius,
                    center = sunPos
                )
            }
        }
    )
}

fun selectWeatherPeopleDrawable(condition: WeatherCondition): Int {
    return when (condition) {
        WeatherCondition.SUNNY -> R.drawable.img_weather_sunny_people
        WeatherCondition.RAINY, WeatherCondition.STORMY -> R.drawable.img_weather_rainy_people
        WeatherCondition.SNOWY -> R.drawable.img_weather_snowy_people
        WeatherCondition.CLEAR_NIGHT -> R.drawable.img_weather_night_people
        WeatherCondition.SUNSET,
        WeatherCondition.PARTLY_CLOUDY,
        WeatherCondition.CLOUDY,
        WeatherCondition.FOGGY -> R.drawable.img_weather_cloudy_people
    }
}

@Composable
fun DioramaArtworkLayer(
    location: LocationInfo,
    condition: WeatherCondition,
    dioramaState: GeminiDioramaState,
    realismMode: SceneRealismMode = SceneRealismMode.HUMANOID_STREETLIFE,
    modifier: Modifier = Modifier
) {
    val style = dioramaState.customStyle
    val colorMatrix = remember(style?.contrast, style?.brightness) {
        val c = style?.contrast ?: 1.0f
        val b = (style?.brightness ?: 0f) * 255f
        val translate = (1f - c) * 128f + b
        ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, translate,
                0f, c, 0f, 0f, translate,
                0f, 0f, c, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    val chosenDrawableRes = remember(location, condition, realismMode) {
        when {
            realismMode == SceneRealismMode.CITY_LANDMARKS && location.fallbackDrawableRes != null -> {
                location.fallbackDrawableRes
            }
            else -> selectWeatherPeopleDrawable(condition)
        }
    }

    val context = LocalContext.current

    Box(modifier = modifier) {
        Crossfade(
            targetState = Pair(dioramaState.bitmap, chosenDrawableRes),
            animationSpec = tween(360),
            label = "diorama_artwork_crossfade"
        ) { (bitmap, drawableRes) ->
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Gemini realistic 3D scene of ${location.name}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val imageRequest = remember(drawableRes, context) {
                    ImageRequest.Builder(context)
                        .data(drawableRes)
                        .crossfade(250)
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = "Realistic ${condition.title} streetlife scene for ${location.name}",
                    contentScale = ContentScale.Crop,
                    colorFilter = ColorFilter.colorMatrix(colorMatrix),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (style != null && style.tintAlpha > 0.01f && dioramaState.bitmap == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(style.skyTopColor).copy(alpha = style.tintAlpha * 0.55f),
                                Color(style.tintColor).copy(alpha = style.tintAlpha * 0.85f),
                                Color(style.glowColor).copy(alpha = style.tintAlpha * 0.35f)
                            )
                        )
                    )
            )
        }
    }
}

@Composable
private fun SmallOverlayIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = Color.Black.copy(alpha = 0.6f),
        shape = CircleShape,
        modifier = modifier.size(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
fun FullscreenDioramaDialog(
    location: LocationInfo,
    condition: WeatherCondition,
    dioramaState: GeminiDioramaState,
    realismMode: SceneRealismMode,
    onDismiss: () -> Unit
) {
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xEE020617))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${location.name}, ${location.country}",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = dioramaState.customStyle?.highlightTag ?: realismMode.label,
                            color = Color(0xFF38BDF8),
                            fontSize = 12.sp
                        )
                    }

                    Surface(
                        onClick = onDismiss,
                        color = Color.White.copy(alpha = 0.15f),
                        shape = CircleShape,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close fullscreen",
                                tint = Color.White
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 20.dp)
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                tiltY = (tiltY + dragAmount.x * 0.16f).coerceIn(-24f, 24f)
                                tiltX = (tiltX - dragAmount.y * 0.16f).coerceIn(-20f, 20f)
                            }
                        }
                        .graphicsLayer {
                            rotationX = tiltX
                            rotationY = tiltY
                            cameraDistance = 14f * density
                        },
                    shape = RoundedCornerShape(28.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.5.dp,
                        Color.White.copy(alpha = 0.35f)
                    )
                ) {
                    DioramaArtworkLayer(
                        location = location,
                        condition = condition,
                        dioramaState = dioramaState,
                        realismMode = realismMode,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Text(
                    text = dioramaState.customStyle?.sceneCaption?.ifBlank { location.landmarkClusterDescription }
                        ?: location.landmarkClusterDescription,
                    color = Color(0xFFCBD5E1),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }
        }
    }
}

@Composable
fun WeatherAtmosphereCanvas(condition: WeatherCondition) {
    val infiniteTransition = rememberInfiniteTransition(label = "weather_atmosphere")

    val animationProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "atmosphere_loop"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val width = size.width
                val height = size.height
                val sunCenter = Offset(width * 0.85f, height * 0.14f)
                val sunBrush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x66FDE047),
                        Color(0x22F59E0B),
                        Color.Transparent
                    ),
                    center = sunCenter,
                    radius = 220f
                )

                onDrawBehind {
                    if (width <= 1f || height <= 1f) return@onDrawBehind
                    val safeWidthInt = width.toInt().coerceAtLeast(1)

                    when (condition) {
                        WeatherCondition.RAINY, WeatherCondition.STORMY -> {
                            for (i in 0 until 28) {
                                val x = ((i * 97 + animationProgress * 240) % width)
                                val y = ((i * 71 + animationProgress * height * 1.4f) % height)
                                drawLine(
                                    color = Color(0x5593C5FD),
                                    start = Offset(x, y),
                                    end = Offset(x - 10f, y + 22f),
                                    strokeWidth = 1.8f
                                )
                            }
                        }
                        WeatherCondition.SNOWY -> {
                            for (i in 0 until 24) {
                                val sway = sin((animationProgress * 6.28f + i).toDouble()).toFloat() * 14f
                                val x = ((i * 107 + sway) % width).coerceIn(0f, width)
                                val y = ((i * 79 + animationProgress * height) % height)
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.6f),
                                    radius = (i % 3 + 2f),
                                    center = Offset(x, y)
                                )
                            }
                        }
                        WeatherCondition.SUNNY, WeatherCondition.SUNSET -> {
                            drawCircle(
                                brush = sunBrush,
                                radius = 220f,
                                center = sunCenter
                            )
                        }
                        WeatherCondition.FOGGY, WeatherCondition.CLOUDY -> {
                            for (i in 0 until 2) {
                                val yOffset = height * (0.18f + i * 0.22f)
                                val xOffset = ((animationProgress * 90f + i * 70f) % (width * 0.35f)) - (width * 0.15f)
                                drawOval(
                                    color = Color.White.copy(alpha = 0.06f),
                                    topLeft = Offset(xOffset, yOffset),
                                    size = Size(width * 1.2f, 64f)
                                )
                            }
                        }
                        WeatherCondition.CLEAR_NIGHT -> {
                            val maxStarHeight = (height * 0.38f).toInt().coerceAtLeast(1)
                            for (i in 0 until 22) {
                                val x = (i * 139 % safeWidthInt).toFloat()
                                val y = (i * 89 % maxStarHeight).toFloat()
                                val alpha = (sin((animationProgress * 6.28f + i).toDouble()).toFloat() * 0.3f + 0.55f)
                                    .coerceIn(0.2f, 0.85f)
                                drawCircle(
                                    color = Color.White.copy(alpha = alpha),
                                    radius = (i % 2 + 1.2f),
                                    center = Offset(x, y)
                                )
                            }
                        }
                        WeatherCondition.PARTLY_CLOUDY -> {
                            val maxMoteHeight = (height * 0.32f).toInt().coerceAtLeast(1)
                            for (i in 0 until 10) {
                                val x = ((i * 113 + animationProgress * 26) % width)
                                val y = (i * 73 % maxMoteHeight).toFloat()
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.25f),
                                    radius = 2.2f,
                                    center = Offset(x, y)
                                )
                            }
                        }
                    }
                }
            }
    )
}
