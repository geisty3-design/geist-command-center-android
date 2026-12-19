package com.geist.commandcenter.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Pool
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.geist.commandcenter.ui.theme.Forest800
import com.geist.commandcenter.ui.theme.Gold400
import com.geist.commandcenter.ui.theme.Gold500

/**
 * Full-bleed editorial photographic hero card with multi-stop cinematic dark gradient scrim,
 * frosted glass status pill support, and zero cluttered walls of text.
 */
@Composable
fun PhotographicHeroCard(
    @DrawableRes photoRes: Int,
    modifier: Modifier = Modifier,
    minHeight: Dp = 216.dp,
    scrimTopAlpha: Float = 0.24f,
    scrimMidAlpha: Float = 0.56f,
    scrimBottomAlpha: Float = 0.88f,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight),
        shape = RoundedCornerShape(30.dp),
        shadowElevation = 6.dp,
        color = Color(0xFF0B1A13),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = photoRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0xFF07130E).copy(alpha = scrimTopAlpha),
                            0.45f to Color(0xFF0A1B14).copy(alpha = scrimMidAlpha),
                            1.0f to Color(0xFF07140E).copy(alpha = scrimBottomAlpha),
                        )
                    ),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

/**
 * Compact photographic banner card (for visual secondary features like Corridor Pairing,
 * Week-Ahead Readiness Ritual, and Hands-Free Audio Anchor).
 */
@Composable
fun PhotographicBannerCard(
    @DrawableRes photoRes: Int,
    eyebrow: String,
    title: String,
    badgeLabel: String? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(126.dp)
            .clip(RoundedCornerShape(26.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(26.dp),
        shadowElevation = 4.dp,
        color = Color(0xFF0B1A13),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = photoRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color(0xFF081610).copy(alpha = 0.88f),
                            0.65f to Color(0xFF0A1D15).copy(alpha = 0.62f),
                            1.0f to Color(0xFF081610).copy(alpha = 0.35f),
                        )
                    ),
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = eyebrow.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold400,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        if (!badgeLabel.isNullOrBlank()) {
                            FrostedGlassPill(text = badgeLabel)
                        }
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (trailingAction != null) {
                    trailingAction()
                }
            }
        }
    }
}

/**
 * Frosted glass translucent status pill designed to sit cleanly over dark photography.
 */
@Composable
fun FrostedGlassPill(
    text: String,
    accentColor: Color = Gold400,
    onClick: (() -> Unit)? = null,
) {
    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.44f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        modifier = if (onClick != null) {
            Modifier.clip(CircleShape).clickable(onClick = onClick)
        } else {
            Modifier
        },
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = accentColor,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * Embroidered-patch-inspired circular Merit Badge Medallion with metallic Silver ring for Eagle-required
 * badges and warm Gold stitched border for Elective badges + custom thematic iconography.
 */
@Composable
fun VisualMeritBadgeMedallion(
    badgeId: String,
    badgeName: String,
    isEagle: Boolean,
    selected: Boolean = false,
    scoutCount: Int = 0,
    onClick: () -> Unit,
) {
    val (icon, coreColor) = meritBadgeVisualStyle(badgeId)
    val outerRingColor = if (isEagle) Color(0xFFD6DCE5) else Gold400 // Silver Eagle border vs Gold Elective border

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                else Color.Transparent
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Box(
            modifier = Modifier.size(62.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                // Outer metallic embroidered rim
                drawCircle(color = outerRingColor, radius = r)
                // Inner khaki/forest cloth background
                drawCircle(color = coreColor, radius = r - 4.dp.toPx())
                // Subtle stitched dashed inner ring
                drawCircle(
                    color = Color.White.copy(alpha = 0.42f),
                    radius = r - 7.dp.toPx(),
                    style = Stroke(
                        width = 1.3.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f),
                    ),
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = badgeName,
                tint = Color.White,
                modifier = Modifier.size(26.dp),
            )
            if (scoutCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = Gold500,
                    border = BorderStroke(1.5.dp, Color(0xFF0F241A)),
                    modifier = Modifier.align(Alignment.BottomEnd),
                ) {
                    Text(
                        text = "$scoutCount",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = Color(0xFF0F241A),
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
        Text(
            text = badgeName,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * Scouting America Rank Shield / Medallion for Court of Honor & Eagle Trail Wall (Aubree & Chase).
 */
@Composable
fun ScoutRankMedallion(
    rankTitle: String,
    achieved: Boolean,
    activeTarget: Boolean = false,
) {
    val bg = when {
        achieved -> Forest800
        activeTarget -> Gold500.copy(alpha = 0.22f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = when {
        achieved -> Gold400
        activeTarget -> Gold500
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = bg,
            border = BorderStroke(2.dp, borderColor),
            modifier = Modifier.size(46.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (rankTitle == "Eagle") Icons.Default.WorkspacePremium else Icons.Default.Star,
                    contentDescription = rankTitle,
                    tint = when {
                        achieved -> Gold400
                        activeTarget -> Gold500
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    },
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Text(
            text = rankTitle,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (achieved || activeTarget) FontWeight.Bold else FontWeight.Normal,
            color = if (achieved || activeTarget) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

fun meritBadgeVisualStyle(badgeId: String): Pair<ImageVector, Color> = when (badgeId) {
    "first-aid" -> Icons.Default.MedicalServices to Color(0xFFB91C1C)
    "emergency-preparedness" -> Icons.Default.HealthAndSafety to Color(0xFF9A3412)
    "lifesaving" -> Icons.Default.Pool to Color(0xFF0369A1)
    "personal-fitness" -> Icons.Default.FitnessCenter to Color(0xFF15803D)
    "communication" -> Icons.Default.Campaign to Color(0xFF1D4ED8)
    "family-life" -> Icons.Default.Home to Color(0xFF7E22CE)
    "healthcare-professions" -> Icons.Default.LocalHospital to Color(0xFF0F766E)
    "disabilities-awareness" -> Icons.Default.Groups to Color(0xFF4338CA)
    "athletics" -> Icons.Default.DirectionsRun to Color(0xFFB45309)
    "artificial-intelligence" -> Icons.Default.Memory to Color(0xFF1E293B)
    "astronomy" -> Icons.Default.Public to Color(0xFF1E3A8A)
    "space-exploration" -> Icons.Default.RocketLaunch to Color(0xFF312E81)
    "competitive-gaming" -> Icons.Default.SportsEsports to Color(0xFF6D28D9)
    "geocaching" -> Icons.Default.Explore to Color(0xFF166534)
    "journalism" -> Icons.Default.Newspaper to Color(0xFF374151)
    "music" -> Icons.Default.MusicNote to Color(0xFF9D174D)
    "american-labor" -> Icons.Default.Build to Color(0xFF78350F)
    "truck-transportation" -> Icons.Default.LocalShipping to Color(0xFF0F4C5C)
    else -> Icons.Default.Explore to Color(0xFF183829)
}
