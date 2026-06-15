package it.unipi.a.rossini6.geopages.ui.favorites

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.unipi.a.rossini6.geopages.R

private val ScreenBackground = Color(0xFFF8FAFC)
private val CardBorder = Color(0xFFE7E9EC)
private val PrimaryText = Color(0xFF303134)
private val SecondaryText = Color(0xFF5F6368)
private val FavoriteTint = Color(0xFF6200EE)
private val PhotoChipBackground = Color(0xFFE3F2FD)
private val PhotoChipText = Color(0xFF1565C0)
private val AudioChipBackground = Color(0xFFFFF3E0)
private val AudioChipText = Color(0xFFE65100)

@Composable
fun FavoritesScreen(
    state: FavoritesUiState,
    title: String,
    emptyMessage: String,
    onPageClick: (String) -> Unit,
) {
    MaterialTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = ScreenBackground,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = PrimaryText,
                    fontWeight = FontWeight.SemiBold,
                )

                Spacer(modifier = Modifier.height(14.dp))

                FavoritesContent(
                    state = state,
                    emptyMessage = emptyMessage,
                    onPageClick = onPageClick,
                )
            }
        }
    }
}

@Composable
private fun FavoritesContent(
    state: FavoritesUiState,
    emptyMessage: String,
    onPageClick: (String) -> Unit,
) {
    when {
        state.isLoading -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }

        state.pages.isEmpty() -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, CardBorder),
                    tonalElevation = 0.dp,
                    shadowElevation = 1.dp,
                ) {
                    Text(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                        text = state.errorMessage ?: emptyMessage,
                        style = MaterialTheme.typography.bodyLarge,
                        color = SecondaryText,
                    )
                }
            }
        }

        else -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(
                    items = state.pages,
                    key = { page -> page.pageId },
                ) { page ->
                    FavoritePageCard(
                        page = page,
                        onClick = { onPageClick(page.pageId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoritePageCard(
    page: FavoritePageUiModel,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = page.dateText,
                    style = MaterialTheme.typography.labelMedium,
                    color = PrimaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.width(12.dp))

                Icon(
                    modifier = Modifier.size(22.dp),
                    painter = painterResource(id = R.drawable.ic_favorite_24),
                    contentDescription = stringResource(id = R.string.diary_detail_page_favorite),
                    tint = FavoriteTint,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = page.authorText,
                style = MaterialTheme.typography.bodySmall,
                color = SecondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = page.previewText,
                style = MaterialTheme.typography.bodyLarge,
                color = PrimaryText,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )

            if (page.hasImage || page.hasAudio) {
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (page.hasImage) {
                        MediaChip(
                            text = stringResource(id = R.string.diary_detail_image_placeholder),
                            iconRes = R.drawable.ic_photo_20,
                            backgroundColor = PhotoChipBackground,
                            contentColor = PhotoChipText,
                        )
                    }

                    if (page.hasAudio) {
                        MediaChip(
                            text = stringResource(id = R.string.diary_detail_audio_placeholder),
                            iconRes = R.drawable.ic_mic_20,
                            backgroundColor = AudioChipBackground,
                            contentColor = AudioChipText,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaChip(
    text: String,
    iconRes: Int,
    backgroundColor: Color,
    contentColor: Color,
) {
    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                modifier = Modifier.size(18.dp),
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = contentColor,
            )

            Spacer(modifier = Modifier.width(6.dp))

            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
            )
        }
    }
}
