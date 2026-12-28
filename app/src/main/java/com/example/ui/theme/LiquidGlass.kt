package com.example.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Full-screen atmospheric gradient mesh + soft glowing radial orbs
 * so frosted Liquid Glass boxes reveal crisp depth and light refraction.
 */
@Composable
fun LiquidGlassBackground(
    darkTheme: Boolean = LocalSalonDarkTheme.current,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val baseBrush = if (darkTheme) {
                Brush.linearGradient(
                    colors = listOf(Color(0xFF06080E), Color(0xFF0C101A), Color(0xFF120B12)),
                    start = Offset.Zero,
                    end = Offset(w, h)
                )
            } else {
                Brush.linearGradient(
                    colors = listOf(Color(0xFFEFF2FA), Color(0xFFF7F2F5), Color(0xFFE9EEF8)),
                    start = Offset.Zero,
                    end = Offset(w, h)
                )
            }
            drawRect(brush = baseBrush)

            // Top-right ruby bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (darkTheme) DarkOrbRuby else LightOrbRuby).copy(alpha = if (darkTheme) 0.24f else 0.42f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.92f, h * 0.08f),
                    radius = w * 0.78f
                ),
                center = Offset(w * 0.92f, h * 0.08f),
                radius = w * 0.78f
            )

            // Mid-left cool ice/indigo bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (darkTheme) DarkOrbIndigo else LightOrbIce).copy(alpha = if (darkTheme) 0.14f else 0.46f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.08f, h * 0.42f),
                    radius = w * 0.72f
                ),
                center = Offset(w * 0.08f, h * 0.42f),
                radius = w * 0.72f
            )

            // Bottom-right soft champagne amber bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (darkTheme) DarkOrbAmber else LightOrbGold).copy(alpha = if (darkTheme) 0.11f else 0.28f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.85f, h * 0.84f),
                    radius = w * 0.68f
                ),
                center = Offset(w * 0.85f, h * 0.84f),
                radius = w * 0.68f
            )

            // Bottom-left ruby echo for floating bottom nav glass refraction
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (darkTheme) DarkOrbRuby else LightOrbRuby).copy(alpha = if (darkTheme) 0.16f else 0.26f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.18f, h * 0.95f),
                    radius = w * 0.62f
                ),
                center = Offset(w * 0.18f, h * 0.95f),
                radius = w * 0.62f
            )
        }
        content()
    }
}

/**
 * Primary frosted Liquid Glass container card with translucent vertical sheen,
 * specular diagonal rim highlight, and soft modern elevation.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    accentBorderColor: Color? = null,
    tintColor: Color? = null,
    borderWidth: Dp = 1.dp,
    shadowElevation: Dp = 6.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalSalonDarkTheme.current

    val fillBrush = when {
        tintColor != null -> Brush.verticalGradient(
            colors = listOf(
                tintColor.copy(alpha = if (isDark) 0.42f else 0.72f),
                tintColor.copy(alpha = if (isDark) 0.24f else 0.48f)
            )
        )
        isDark -> Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1F2638).copy(alpha = 0.76f),
                Color(0xFF131722).copy(alpha = 0.70f)
            )
        )
        else -> Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.84f),
                Color(0xFFF6F8FD).copy(alpha = 0.70f)
            )
        )
    }

    val borderBrush = if (accentBorderColor != null) {
        Brush.linearGradient(
            colors = listOf(
                accentBorderColor.copy(alpha = 0.85f),
                accentBorderColor.copy(alpha = 0.35f)
            )
        )
    } else if (isDark) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.26f),
                Color.White.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.14f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.96f),
                Color(0xFF0E1117).copy(alpha = 0.09f),
                Color.White.copy(alpha = 0.78f)
            )
        )
    }

    val shadowColor = if (isDark) Color.Black.copy(alpha = 0.45f) else Color(0xFF1E293B).copy(alpha = 0.12f)

    Column(
        modifier = modifier
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            )
            .clip(shape)
            .background(fillBrush)
            .border(width = borderWidth, brush = borderBrush, shape = shape),
        content = content
    )
}

/**
 * Smoked Obsidian Liquid Glass Hero Card with ruby ambient light bloom and crisp specular edge.
 */
@Composable
fun LiquidGlassHeroCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalSalonDarkTheme.current
    val shadowColor = if (isDark) DarkOrbRuby.copy(alpha = 0.22f) else Color(0xFF0E1117).copy(alpha = 0.24f)

    Box(
        modifier = modifier
            .shadow(
                elevation = 14.dp,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = if (isDark) {
                        listOf(Color(0xFF1E1320).copy(alpha = 0.92f), Color(0xFF101522).copy(alpha = 0.90f), Color(0xFF171324).copy(alpha = 0.92f))
                    } else {
                        listOf(Color(0xFF111520), Color(0xFF1A1522), Color(0xFF0E121B))
                    }
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.34f),
                        BurnishedBrass.copy(alpha = 0.45f),
                        Color.White.copy(alpha = 0.12f)
                    )
                ),
                shape = shape
            )
    ) {
        // Subtle specular glass glare inside hero card
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(WarmAmberGlow.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(size.width * 0.92f, size.height * 0.08f),
                    radius = size.width * 0.62f
                ),
                center = Offset(size.width * 0.92f, size.height * 0.08f),
                radius = size.width * 0.62f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(size.width * 0.12f, 0f),
                    radius = size.width * 0.55f
                ),
                center = Offset(size.width * 0.12f, 0f),
                radius = size.width * 0.55f
            )
        }
        content()
    }
}

/**
 * Crisp small translucent glass tile for stats, metrics, and boxed info blocks.
 */
@Composable
fun LiquidGlassMiniBox(
    modifier: Modifier = Modifier,
    onDarkSurface: Boolean = false,
    tintColor: Color? = null,
    accentBorderColor: Color? = null,
    shape: Shape = RoundedCornerShape(14.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalSalonDarkTheme.current || onDarkSurface

    val fill = when {
        tintColor != null -> tintColor.copy(alpha = if (isDark) 0.20f else 0.12f)
        onDarkSurface -> Color.White.copy(alpha = 0.09f)
        isDark -> Color.White.copy(alpha = 0.06f)
        else -> Color.White.copy(alpha = 0.68f)
    }

    val rim = if (accentBorderColor != null) {
        accentBorderColor.copy(alpha = 0.55f)
    } else if (isDark) {
        Color.White.copy(alpha = 0.18f)
    } else {
        Color.White.copy(alpha = 0.92f)
    }

    val outerStroke = if (!isDark && accentBorderColor == null) Color(0xFF0E1117).copy(alpha = 0.08f) else Color.Transparent

    Box(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .border(width = 1.dp, color = rim, shape = shape)
            .then(
                if (outerStroke != Color.Transparent) {
                    Modifier.border(width = 0.5.dp, color = outerStroke, shape = shape)
                } else Modifier
            ),
        content = content
    )
}

/**
 * Small frosted pill badge with thin glass edge.
 */
@Composable
fun LiquidGlassPill(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
    borderColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
    contentColor: Color = MaterialTheme.colorScheme.primary
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .border(width = 0.8.dp, color = borderColor, shape = RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

data class GlassNavItem(
    val label: String,
    val contentDesc: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
    val badgeCount: Int = 0
)

/**
 * Floating translucent Liquid Glass capsule bottom bar respecting WindowInsets.navigationBars.
 */
@Composable
fun FloatingGlassNavBar(
    items: List<GlassNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalSalonDarkTheme.current
    val shape = RoundedCornerShape(28.dp)
    val shadowColor = if (isDark) Color.Black.copy(alpha = 0.55f) else Color(0xFF0E1117).copy(alpha = 0.16f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .shadow(elevation = 16.dp, shape = shape, ambientColor = shadowColor, spotColor = shadowColor)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = if (isDark) {
                            listOf(Color(0xFF202638).copy(alpha = 0.86f), Color(0xFF111520).copy(alpha = 0.88f))
                        } else {
                            listOf(Color.White.copy(alpha = 0.88f), Color(0xFFF3F6FC).copy(alpha = 0.82f))
                        }
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = if (isDark) {
                            listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.18f))
                        } else {
                            listOf(Color.White, Color(0xFF0E1117).copy(alpha = 0.10f), Color.White.copy(alpha = 0.88f))
                        }
                    ),
                    shape = shape
                )
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items.forEachIndexed { idx, item ->
                val selected = selectedIndex == idx
                val activeBg = if (isDark) {
                    Brush.linearGradient(listOf(WarmAmberGlow, BurnishedBrass))
                } else {
                    Brush.linearGradient(listOf(BurnishedBrass, BurnishedBrassDark))
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .then(
                            if (selected) {
                                Modifier
                                    .background(activeBg)
                                    .border(0.8.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                            } else {
                                Modifier
                            }
                        )
                        .clickable { onSelect(idx) }
                        .testTag(item.tag),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val iconVec = if (selected) item.selectedIcon else item.unselectedIcon
                        val tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        if (item.badgeCount > 0) {
                            BadgedBox(
                                badge = {
                                    Badge(
                                        containerColor = if (selected) Color.White else MaterialTheme.colorScheme.primary,
                                        contentColor = if (selected) BurnishedBrass else Color.White
                                    ) {
                                        Text("${item.badgeCount}")
                                    }
                                }
                            ) {
                                Icon(iconVec, contentDescription = item.contentDesc, tint = tint, modifier = Modifier.size(21.dp))
                            }
                        } else {
                            Icon(iconVec, contentDescription = item.contentDesc, tint = tint, modifier = Modifier.size(21.dp))
                        }
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Small frosted circular glass icon chip wrapper (48.dp touch target).
 */
@Composable
fun GlassIconChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalSalonDarkTheme.current
    Box(
        modifier = modifier
            .size(48.dp)
            .padding(4.dp)
            .clip(CircleShape)
            .background(
                if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.72f)
            )
            .border(
                width = 1.dp,
                color = if (isDark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.92f),
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}
