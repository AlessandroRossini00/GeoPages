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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.unipi.a.rossini6.geopages.R

/**
 * Schermata Compose dei preferiti.
 *
 * La composable è stateless rispetto ai dati applicativi: riceve uno stato completo e
 * propaga solo l'id pagina selezionato. Questo la rende riusabile e semplice da verificare
 * senza dipendere direttamente da ViewModel o Navigation.
 *
 * @param state stato UI completo della schermata
 * @param title titolo localizzato fornito dal Fragment
 * @param emptyMessage messaggio localizzato per lista vuota
 * @param onPageClick callback invocata con l'id pagina selezionata
 * @sideEffects nessuno diretto; eventuale navigazione è delegata al callback
 * @threadSafety eseguire nel runtime Compose sul main thread
 */
@Composable
fun FavoritesScreen(
    state: FavoritesUiState,
    title: String,
    emptyMessage: String,
    onPageClick: (String) -> Unit,
) {
    MaterialTheme {
        val screenBackground = colorResource(id = R.color.md_surface)
        val primaryText = colorResource(id = R.color.md_on_surface)

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = screenBackground,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = primaryText,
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

/**
 * Seleziona il contenuto da mostrare in base allo stato della schermata.
 *
 * Lo stato loading lascia spazio al loader globale del Fragment, evitando due indicatori
 * concorrenti nella stessa schermata.
 *
 * @param state stato UI corrente
 * @param emptyMessage messaggio da mostrare quando non ci sono preferiti
 * @param onPageClick callback per l'apertura del dettaglio pagina
 * @sideEffects nessuno diretto
 * @threadSafety eseguire nel runtime Compose sul main thread
 */
@Composable
private fun FavoritesContent(
    state: FavoritesUiState,
    emptyMessage: String,
    onPageClick: (String) -> Unit,
) {
    val cardBorder = colorResource(id = R.color.md_outline)
    val surface = colorResource(id = R.color.md_surface)
    val secondaryText = colorResource(id = R.color.md_on_surface_variant)

    when {
        state.isLoading -> {
            Box(
                modifier = Modifier.fillMaxSize(),
            )
        }

        state.pages.isEmpty() -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, cardBorder),
                    tonalElevation = 0.dp,
                    shadowElevation = 1.dp,
                ) {
                    Text(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                        text = state.errorMessage ?: emptyMessage,
                        style = MaterialTheme.typography.bodyLarge,
                        color = secondaryText,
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

/**
 * Card di una pagina preferita.
 *
 * La card non calcola dati né accede a risorse di dominio: visualizza il modello già
 * preparato dal ViewModel e propaga l'interazione verso il Fragment.
 *
 * @param page modello UI della pagina preferita
 * @param onClick callback di apertura dettaglio
 * @sideEffects può invocare `onClick` quando l'utente seleziona la card
 * @threadSafety eseguire nel runtime Compose sul main thread
 */
@Composable
private fun FavoritePageCard(
    page: FavoritePageUiModel,
    onClick: () -> Unit,
) {
    val cardBorder = colorResource(id = R.color.md_outline)
    val cardSurface = colorResource(id = R.color.white)
    val primaryText = colorResource(id = R.color.md_on_surface)
    val secondaryText = colorResource(id = R.color.md_on_surface_variant)
    val mediaInfoBackground = colorResource(id = R.color.chip_info_bg)
    val mediaInfoText = colorResource(id = R.color.chip_info_text)
    val mediaAudioBackground = colorResource(id = R.color.chip_audio_bg)
    val mediaAudioText = colorResource(id = R.color.chip_audio_text)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardSurface),
        border = BorderStroke(1.dp, cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = page.dateText,
                    style = MaterialTheme.typography.titleSmall,
                    color = primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = page.authorText,
                style = MaterialTheme.typography.bodySmall,
                color = secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = page.previewText,
                style = MaterialTheme.typography.bodyLarge,
                color = primaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (page.hasImage || page.hasAudio) {
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (page.hasImage) {
                        MediaChip(
                            text = stringResource(id = R.string.diary_detail_image_placeholder),
                            iconRes = R.drawable.ic_photo_20,
                            backgroundColor = mediaInfoBackground,
                            contentColor = mediaInfoText,
                        )
                    }

                    if (page.hasAudio) {
                        MediaChip(
                            text = stringResource(id = R.string.diary_detail_audio_placeholder),
                            iconRes = R.drawable.ic_mic_20,
                            backgroundColor = mediaAudioBackground,
                            contentColor = mediaAudioText,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Badge compatto per indicare media associati alla pagina.
 *
 * Il componente isola lo stile dei badge immagine/audio, così eventuali modifiche visuali
 * restano localizzate senza duplicare layout e colori nelle card.
 *
 * @param text testo localizzato del badge
 * @param iconRes risorsa drawable dell'icona
 * @param backgroundColor colore di sfondo
 * @param contentColor colore di testo e icona
 * @sideEffects nessuno diretto
 * @threadSafety eseguire nel runtime Compose sul main thread
 */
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
