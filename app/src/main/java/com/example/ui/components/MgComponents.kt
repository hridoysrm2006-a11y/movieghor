package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.HeroBanner
import com.example.domain.model.MediaContent
import com.example.domain.model.WatchProgress
import com.example.ui.theme.MgBlack
import com.example.ui.theme.MgDeepPurple
import com.example.ui.theme.MgElectricViolet
import com.example.ui.theme.MgGlassBorder
import com.example.ui.theme.MgGlassSheenBottom
import com.example.ui.theme.MgGlassSheenTop
import com.example.ui.theme.MgGlassSpecular
import com.example.ui.theme.MgGoldStar
import com.example.ui.theme.MgNeonPurple
import com.example.ui.theme.MgNeonRed
import com.example.ui.theme.MgRoyalVoid
import com.example.ui.theme.MgSurfaceGlass
import com.example.ui.theme.MgSurfaceGlassDark
import com.example.ui.theme.MgSurfaceGlassLight
import com.example.ui.theme.MgTextMuted
import com.example.ui.theme.MgTextPrimary
import com.example.ui.theme.MgTextSecondary

/**
 * Reusable frosted glassmorphism surface modifier with multi-stop translucent sheen
 * and specular neon-edge reflection border.
 */
fun Modifier.mgGlassSurface(
    shape: Shape = RoundedCornerShape(16.dp),
    isSelected: Boolean = false,
    accentRed: Boolean = false,
    borderWidth: Dp = 1.dp
): Modifier {
    val fillBrush = if (isSelected) {
        Brush.horizontalGradient(
            colors = listOf(
                Color(0xFFE50914),
                Color(0xFF9D174D),
                Color(0xFF7B2CBF)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                MgGlassSheenTop,
                MgSurfaceGlassLight,
                MgSurfaceGlass,
                MgSurfaceGlassDark
            )
        )
    }

    val borderBrush = when {
        isSelected || accentRed -> Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.65f),
                MgNeonRed.copy(alpha = 0.9f),
                MgNeonPurple.copy(alpha = 0.8f)
            )
        )
        else -> Brush.linearGradient(
            colors = listOf(
                MgGlassSpecular,
                MgGlassBorder,
                MgGlassSheenBottom
            )
        )
    }

    return this
        .clip(shape)
        .background(fillBrush, shape)
        .border(borderWidth, borderBrush, shape)
}

@Composable
fun MgAtmosphericBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF07030D),
                        MgBlack,
                        Color(0xFF0D0419)
                    )
                )
            )
    ) {
        // Ambient radial glows + signature red/purple light wave at bottom matching references
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle top-right violet glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MgNeonPurple.copy(alpha = 0.25f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.14f),
                    radius = size.width * 0.65f
                ),
                radius = size.width * 0.65f,
                center = Offset(size.width * 0.85f, size.height * 0.14f)
            )
            // Subtle top-left crimson hint
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MgNeonRed.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * 0.08f),
                    radius = size.width * 0.50f
                ),
                radius = size.width * 0.50f,
                center = Offset(size.width * 0.12f, size.height * 0.08f)
            )
            // Mid purple glow behind cards
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF6D28D9).copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(size.width * 0.50f, size.height * 0.52f),
                    radius = size.width * 0.80f
                ),
                radius = size.width * 0.80f,
                center = Offset(size.width * 0.50f, size.height * 0.52f)
            )
            // Bottom glowing neon red & purple cinema wave
            val waveY = size.height * 0.96f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MgNeonRed.copy(alpha = 0.34f), Color.Transparent),
                    center = Offset(size.width * 0.18f, waveY),
                    radius = size.width * 0.60f
                ),
                radius = size.width * 0.60f,
                center = Offset(size.width * 0.18f, waveY)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(MgNeonPurple.copy(alpha = 0.36f), Color.Transparent),
                    center = Offset(size.width * 0.82f, waveY),
                    radius = size.width * 0.65f
                ),
                radius = size.width * 0.65f,
                center = Offset(size.width * 0.82f, waveY)
            )

            val wavePath = Path().apply {
                moveTo(0f, size.height * 0.94f)
                cubicTo(
                    size.width * 0.30f, size.height * 0.99f,
                    size.width * 0.65f, size.height * 0.92f,
                    size.width, size.height * 0.965f
                )
            }
            drawPath(
                path = wavePath,
                brush = Brush.horizontalGradient(
                    listOf(MgNeonRed.copy(alpha = 0.85f), Color(0xFFD946EF), MgNeonPurple.copy(alpha = 0.85f))
                ),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        content()
    }
}

@Composable
fun MgBrandLogo(modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Brush.linearGradient(listOf(MgNeonRed, Color(0xFFB91C1C)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "M.G Logo",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "M.G",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp
            )
        }
        Text(
            text = "S T R E A M I N G",
            style = MaterialTheme.typography.labelSmall,
            color = MgTextSecondary,
            fontSize = 8.sp,
            letterSpacing = 2.2.sp,
            modifier = Modifier.padding(start = 2.dp)
        )
    }
}

@Composable
fun MgBrandHeader(
    unreadNotifications: Int,
    avatarUrl: String?,
    onSearchClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MgBrandLogo(modifier = Modifier.weight(1f))

        // Circular Glass Search Button
        IconButton(
            onClick = onSearchClick,
            modifier = Modifier
                .size(44.dp)
                .mgGlassSurface(shape = CircleShape)
                .testTag("header_search_button")
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search",
                tint = MgTextPrimary
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Circular Glass Notifications Button with red badge
        Box(modifier = Modifier.size(44.dp)) {
            IconButton(
                onClick = onNotificationsClick,
                modifier = Modifier
                    .fillMaxSize()
                    .mgGlassSurface(shape = CircleShape)
                    .testTag("header_notifications_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = "Notifications",
                    tint = MgTextPrimary
                )
            }
            if (unreadNotifications > 0) {
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .align(Alignment.TopEnd)
                        .padding(1.dp)
                        .clip(CircleShape)
                        .background(MgNeonRed)
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Circular Glass Profile Avatar Button
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .border(1.2.dp, Brush.linearGradient(listOf(MgGlassSpecular, MgNeonPurple)), CircleShape)
                .clickable(onClick = onProfileClick)
                .testTag("header_profile_button")
        ) {
            if (!avatarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = "Profile",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_mg_avatar_default),
                    contentDescription = "Profile",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

enum class HomeTopCategory(val label: String, val icon: ImageVector) {
    ALL("All", Icons.Default.Home),
    MOVIES("Movies", Icons.Default.Movie),
    SERIES("Series", Icons.Default.LiveTv),
    ANIME("Anime", Icons.Default.Pets),
    MORE("More", Icons.Default.GridView)
}

@Composable
fun MgCategoryPillBar(
    selected: HomeTopCategory,
    onSelect: (HomeTopCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(HomeTopCategory.entries) { cat ->
            val isSelected = cat == selected
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .mgGlassSurface(
                        shape = RoundedCornerShape(50),
                        isSelected = isSelected,
                        accentRed = isSelected
                    )
                    .clickable { onSelect(cat) }
                    .padding(horizontal = 13.dp, vertical = 8.dp)
                    .testTag("home_pill_${cat.name.lowercase()}")
            ) {
                Icon(
                    imageVector = cat.icon,
                    contentDescription = cat.label,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = cat.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontSize = 12.sp
                )
            }
        }
    }
}

/**
 * Exact 3-column poster card matching Reference 1 ("Oppenheimer / Spider-Man / Naruto")
 * with top-right HD badge, bottom title, gold star rating, and circular play button.
 */
@Composable
fun MgHomePosterGridCard(
    content: MediaContent,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.67f)
            .mgGlassSurface(shape = RoundedCornerShape(14.dp), borderWidth = 1.dp)
            .clickable(onClick = onClick)
            .testTag("content_card_${content.id}")
    ) {
        if (!content.posterUrl.isNullOrBlank()) {
            AsyncImage(
                model = content.posterUrl,
                contentDescription = content.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Movie, contentDescription = null, tint = MgTextMuted, modifier = Modifier.size(34.dp))
            }
        }

        // Bottom dark cinematic gradient
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xCC06030C), Color(0xF206030C))
                    )
                )
        )

        // Top-right HD badge
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xB3090512))
                .border(0.8.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = "HD",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Bottom Title + Star Rating + Circular Play Button
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp)
        ) {
            Text(
                text = content.title,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = MgGoldStar,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (content.rating > 0) String.format("%.1f", content.rating) else "HD",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(0x99120A22))
                        .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play ${content.title}",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun HeroBannerCarousel(
    banners: List<HeroBanner>,
    onBannerClick: (MediaContent) -> Unit,
    onWatchClick: (MediaContent) -> Unit,
    onAddToListClick: (MediaContent) -> Unit,
    modifier: Modifier = Modifier
) {
    if (banners.isEmpty()) return
    val pagerState = rememberPagerState(pageCount = { banners.size })

    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
        ) { page ->
            val banner = banners[page]
            val item = banner.content
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .mgGlassSurface(shape = RoundedCornerShape(22.dp), borderWidth = 1.dp)
                    .clickable { onBannerClick(item) }
                    .testTag("hero_banner_card_$page")
            ) {
                if (!item.backdropUrl.isNullOrBlank() || !item.posterUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.backdropUrl ?: item.posterUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_mg_hero_fallback),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, MgBlack.copy(alpha = 0.88f))
                            )
                        )
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .mgGlassSurface(shape = RoundedCornerShape(50), isSelected = true)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = banner.badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MgTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${if (item.rating > 0) "★ ${String.format("%.1f", item.rating)} • " else ""}${banner.tagline.orEmpty()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MgTextSecondary,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .mgGlassSurface(shape = RoundedCornerShape(50), isSelected = true)
                            .clickable { onWatchClick(item) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text("Watch", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun SectionHeaderRow(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MgTextPrimary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onActionClick != null) {
            Text(
                text = "$actionLabel >",
                style = MaterialTheme.typography.labelLarge,
                color = MgElectricViolet,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun ContentPosterRow(
    title: String,
    items: List<MediaContent>,
    onItemClick: (MediaContent) -> Unit,
    onSeeAllClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth()) {
        SectionHeaderRow(
            title = title,
            actionLabel = if (onSeeAllClick != null) "See All" else null,
            onActionClick = onSeeAllClick
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(items, key = { "${title}_${it.id}" }) { item ->
                MgHomePosterGridCard(
                    content = item,
                    onClick = { onItemClick(item) },
                    modifier = Modifier.width(122.dp)
                )
            }
        }
    }
}

@Composable
fun ContentPosterCard(
    content: MediaContent,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    MgHomePosterGridCard(
        content = content,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
fun ContinueWatchingRow(
    items: List<WatchProgress>,
    onItemClick: (WatchProgress) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth()) {
        SectionHeaderRow(title = "Continue Watching")
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items, key = { "${it.contentId}_${it.episodeId.orEmpty()}" }) { progress ->
                ContinueWatchingCard(
                    progress = progress,
                    onClick = { onItemClick(progress) }
                )
            }
        }
    }
}

@Composable
fun ContinueWatchingCard(
    progress: WatchProgress,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(210.dp)
            .mgGlassSurface(shape = RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(6.dp)
            .testTag("continue_card_${progress.contentId}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(114.dp)
                .clip(RoundedCornerShape(12.dp))
        ) {
            AsyncImage(
                model = progress.backdropUrl ?: progress.posterUrl,
                contentDescription = progress.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MgBlack.copy(alpha = 0.25f))
            )
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .align(Alignment.Center)
                    .mgGlassSurface(shape = CircleShape, accentRed = true),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Resume", tint = Color.White)
            }
            LinearProgressIndicator(
                progress = { progress.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .align(Alignment.BottomCenter),
                color = MgNeonRed,
                trackColor = Color.White.copy(alpha = 0.25f)
            )
        }
        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
            Text(
                text = progress.title,
                style = MaterialTheme.typography.titleSmall,
                color = MgTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val epLabel = if (progress.seasonNumber != null && progress.episodeNumber != null) {
                "S${progress.seasonNumber} • E${progress.episodeNumber} ${progress.episodeTitle.orEmpty()}"
            } else {
                progress.contentType.label
            }
            Text(
                text = epLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MgTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GlassFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .mgGlassSurface(shape = RoundedCornerShape(50), isSelected = selected)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else MgTextSecondary
        )
    }
}

@Composable
fun ShimmerLoadingGrid(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerShift"
    )
    val shimmerBrush = Brush.linearGradient(
        colors = listOf(MgSurfaceGlass, MgRoyalVoid.copy(alpha = 0.7f), MgSurfaceGlass),
        start = Offset(shift - 300f, 0f),
        end = Offset(shift, 300f)
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(3) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(0.67f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(shimmerBrush)
                            .border(1.dp, MgGlassBorder, RoundedCornerShape(14.dp))
                    )
                }
            }
        }
    }
}

@Composable
fun GlassStateCard(
    title: String,
    message: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    isError: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(20.dp)
            .mgGlassSurface(shape = RoundedCornerShape(22.dp), accentRed = isError)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (isError) Icons.Outlined.WarningAmber else Icons.Outlined.Movie,
            contentDescription = null,
            tint = if (isError) MgNeonRed else MgElectricViolet,
            modifier = Modifier.size(42.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MgTextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MgTextSecondary,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onActionClick,
                colors = ButtonDefaults.buttonColors(containerColor = MgNeonRed)
            ) {
                Text(actionLabel)
            }
        }
    }
}
