package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.navigation.Screen
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme

@Composable
fun MedZCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MedZTheme.colors.cardSurface,
    cornerRadius: Dp = MedZRadii.card,
    border: BorderStroke? = null,
    onClick: (() -> Unit)? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    glassVariant: Glass? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.97f else 1f,
        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
        label = "card_scale"
    )
    val shape = RoundedCornerShape(cornerRadius)

    Surface(
        modifier = modifier.then(
            if (glassVariant != null) Modifier.glass(glassVariant, shape, interactionSource)
            else Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
                .shadow(4.dp, shape, ambientColor = Color.Black.copy(alpha = 0.03f), spotColor = Color.Black.copy(alpha = 0.03f))
        )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = androidx.compose.material3.ripple(),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClick()
                        }
                    )
                } else Modifier
            ),
        shape = shape,
        color = if (glassVariant == null) containerColor else Color.Transparent,
        border = border,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(content = content)
    }
}

@Composable
fun BentoTile(
    title: String,
    subtitle: String,
    icon: Icon3DName,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "bento_${title.lowercase().replace(" ", "_")}"
) {
    val colors = MedZTheme.colors
    val interactions = remember { MutableInteractionSource() }

    MedZCard(
        modifier = modifier.testTag(testTag),
        interactionSource = interactions,
        containerColor = containerColor,
        cornerRadius = MedZRadii.card,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon3D(icon, Modifier.size(60.dp), interactions = interactions)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (containerColor == Color.White) colors.inkSecondary else colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StatTile(
    label: String,
    value: String,
    unit: String,
    statusLabel: String? = null,
    statusColor: Color = MedZTheme.colors.statusGood,
    footerLabel: String? = null,
    icon: ImageVector,
    containerColor: Color = MedZTheme.colors.cardSurface,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    val badgeBg = Color.White.copy(alpha = 0.92f)

    MedZCard(
        modifier = modifier.testTag("stat_tile_${label.lowercase().replace(" ", "_")}"),
        containerColor = containerColor,
        cornerRadius = MedZRadii.tile,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                if (!statusLabel.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(MedZRadii.chip))
                            .background(statusColor.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor,
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = if (value.length > 5) 20.sp else 26.sp),
                    fontWeight = FontWeight.Normal,
                    color = colors.inkPrimary,
                    maxLines = 1
                )
                if (unit.isNotBlank()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }
            if (!footerLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = footerLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: Glass = Glass.Clear,
    iconTint: Color = variant.ink,
    showNotificationDot: Boolean = false,
    size: Dp = 44.dp
) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(size)
            .glassClick(variant) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp)
        )
        if (showNotificationDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-7).dp, y = 7.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFF8868))
            )
        }
    }
}

@Composable
fun PillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .semantics { this.selected = selected }
            .glassClick(if (selected) Glass.Thumb else Glass.Track, role = Role.Tab) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = Glass.Clear.ink
        )
    }
}

@Composable
fun MedZSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val colors = MedZTheme.colors
    val count = options.size.coerceAtLeast(1)
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .glass(Glass.Track)
            .padding(4.dp)
    ) {
        val segmentWidthDp = maxWidth / count
        val targetOffsetPx = with(density) { (segmentWidthDp * selectedIndex.coerceIn(0, count - 1)).toPx() }
        val animatedOffsetPx by animateFloatAsState(
            targetValue = targetOffsetPx,
            animationSpec = spring(
                dampingRatio = 0.82f,
                stiffness = 380f
            ),
            label = "segment_slide_tx"
        )

        // GPU-accelerated sliding indicator pill
        Box(
            modifier = Modifier
                .width(segmentWidthDp)
                .height(40.dp)
                .graphicsLayer { translationX = animatedOffsetPx }
                .glass(Glass.Thumb)
        )

        Row(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val fg = if (selected) colors.inkPrimary else Color(0xFF414750)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(MedZRadii.chip))
                        .glassClick(Glass.Bare, role = Role.Tab) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(index)
                        }
                        .semantics { this.selected = selected }
                        .testTag("segment_${label.lowercase().replace(" ", "_")}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun FloatingPillTabBar(
    items: List<Screen>,
    currentRoute: String?,
    onSelect: (Screen) -> Unit,
    onQuickActionClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    backdrop: GlassBackdrop? = null
) {
    val haptic = LocalHapticFeedback.current
    val colors = MedZTheme.colors
    Box(
        modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        backdrop?.let { FrostedBackdrop(it, Modifier.widthIn(max = 312.dp).fillMaxWidth().height(64.dp), 22.dp, 1.8f) }
        BoxWithConstraints(
            Modifier.widthIn(max = 312.dp).fillMaxWidth().height(64.dp)
                .then(if (backdrop == null) Modifier.background(Color.White.copy(alpha = .72f), CircleShape) else Modifier)
                .glass(Glass.Dock).padding(8.dp)
                .testTag("med_z_bottom_navigation")
        ) {
            val slot = maxWidth / (items.size + 1)
            val index = items.indexOfFirst { it.route == currentRoute }
            val x by animateFloatAsState(
                with(LocalDensity.current) { (slot * (if (index >= 2) index + 1 else index) + (slot - 48.dp) / 2).toPx() },
                spring(dampingRatio = 0.82f, stiffness = 380f), label = "tab"
            )
            if (index >= 0) {
                Box(Modifier.size(48.dp).graphicsLayer { translationX = x }.glass(Glass.Thumb))
            }
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceAround) {
                items.forEachIndexed { i, screen ->
                    if (i == 2) {
                        RoundIconButton(Icons.Rounded.Add, "Quick Actions", onQuickActionClick,
                            modifier = Modifier.testTag("nav_quick_action_button"),
                            variant = Glass.Primary, size = 48.dp)
                    }
                    FloatingTabPillItem(screen, currentRoute == screen.route, onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(screen)
                    })
                }
            }
        }
    }
}

@Composable
private fun FloatingTabPillItem(screen: Screen, selected: Boolean, onClick: () -> Unit, rail: Boolean = false) {
    val colors = MedZTheme.colors
    Box(
        Modifier.size(48.dp)
            .glassClick(if (rail && selected) Glass.Thumb else Glass.Bare, role = Role.Tab, onClick = onClick)
            .testTag("nav_item_${screen.route}")
            .semantics { this.selected = selected; contentDescription = screen.title },
        contentAlignment = Alignment.Center
    ) {
        screen.unselectedIcon?.let {
            Icon(it, null, tint = if (selected) Glass.Primary.ink else Color(0xFF414750),
                modifier = Modifier.size(23.dp))
        }
    }
}

@Composable
fun MedZNavigationRail(
    items: List<Screen>,
    currentRoute: String?,
    onSelect: (Screen) -> Unit,
    onQuickActionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val colors = MedZTheme.colors

    Column(
        modifier = modifier
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 12.dp, vertical = 16.dp)
            .width(84.dp)
            .shadow(
                elevation = 14.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = Color.Black.copy(alpha = 0.08f),
                spotColor = Color.Black.copy(alpha = 0.08f)
            )
            .clip(RoundedCornerShape(28.dp))
            .background(colors.tabBarBg)
            .border(0.75.dp, colors.divider, RoundedCornerShape(28.dp))
            .padding(vertical = 14.dp)
            .testTag("med_z_navigation_rail"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MedZBrandLogo(
            size = 38.dp,
            cornerRadius = 12.dp,
            modifier = Modifier.testTag("rail_brand_logo")
        )

        Box(
            modifier = Modifier
                .size(50.dp)
                .glassClick(Glass.Primary) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onQuickActionClick()
                }
                .testTag("rail_quick_action_button")
                .semantics { contentDescription = "Quick Actions" },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Quick Actions",
                tint = Glass.Primary.ink,
                modifier = Modifier.size(26.dp)
            )
        }

        items.forEach { screen ->
            FloatingTabPillItem(
                screen = screen,
                rail = true,
                selected = currentRoute == screen.route,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(screen)
                }
            )
        }
    }
}

@Composable
fun AnimatedVitalNumber(
    targetValue: Int,
    style: TextStyle = MaterialTheme.typography.displayLarge,
    color: Color = MedZTheme.colors.inkPrimary,
    modifier: Modifier = Modifier
) {
    Text(
        text = targetValue.toString(),
        style = style.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.Normal),
        color = color,
        modifier = modifier
    )
}

@Composable
fun UserAvatar(
    photoUrl: String?,
    displayName: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val colors = MedZTheme.colors
    val initials = remember(displayName) {
        displayName.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "U" }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.bentoButter)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = "$displayName profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
            )
        } else {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    showIllustration: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors

    MedZCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = colors.cardSurface,
        cornerRadius = MedZRadii.card
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (showIllustration) {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_health_1796569738378),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 148.dp, height = 104.dp)
                        .clip(RoundedCornerShape(20.dp))
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onActionClick != null) {
                Spacer(modifier = Modifier.height(18.dp))
                GlassButton(
                    onClick = onActionClick,
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val opacity by transition.animateFloat(
        initialValue = 0.42f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmer_opacity"
    )
    Box(modifier.graphicsLayer { alpha = opacity }.background(Color(0xFFECECEF), RoundedCornerShape(cornerRadius)))
}

@Composable
fun ErrorRetryCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors

    MedZCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.errorContainer,
        cornerRadius = MedZRadii.tile
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            RoundIconButton(
                icon = Icons.Rounded.Refresh,
                contentDescription = "Retry",
                onClick = onRetry,
                iconTint = colors.inkPrimary,
                size = 40.dp
            )
        }
    }
}

@Composable
fun SourceBadge(
    label: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MedZTheme.colors.iconButtonBg,
    contentColor: Color = MedZTheme.colors.inkSecondary
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(MedZRadii.chip))
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .testTag("source_badge_${label.lowercase().replace(" ", "_")}"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MedZBrandLogo(
    size: Dp = 40.dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = "Med Z Logo"
) {
    val colors = MedZTheme.colors
    val shape = RoundedCornerShape(cornerRadius)
    Image(
        painter = painterResource(id = R.drawable.ic_med_z_logo),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Color.White)
            .border(
                width = 0.75.dp,
                color = colors.divider,
                shape = shape
            )
    )
}

