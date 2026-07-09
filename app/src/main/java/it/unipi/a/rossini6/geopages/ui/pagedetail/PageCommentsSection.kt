package it.unipi.a.rossini6.geopages.ui.pagedetail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Sezione Compose che renderizza i commenti della pagina.
 *
 * Viene usata dentro un Fragment XML per mantenere il layout principale tradizionale e usare
 * Compose solo dove semplifica la lista compatta dei commenti.
 *
 * @param comments commenti già preparati dal ViewModel per il rendering
 * @sideEffects nessuno diretto
 * @threadSafety eseguire nel runtime Compose sul main thread
 */
@Composable
fun PageCommentsSection(
    comments: List<CommentUiModel>,
) {
    MaterialTheme {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            comments.forEach { comment ->
                CommentCard(comment = comment)
            }
        }
    }
}

/**
 * Card visuale di un singolo commento.
 *
 * La card riceve dati già formattati: non risolve autori, date o regole di visibilità per
 * restare un componente puramente presentazionale.
 *
 * @param comment modello UI del commento
 * @sideEffects nessuno diretto
 * @threadSafety eseguire nel runtime Compose sul main thread
 */
@Composable
private fun CommentCard(
    comment: CommentUiModel,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE7E9EC)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = comment.authorText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF202124),
                )

                Spacer(modifier = Modifier.width(10.dp))

                Text(
                    text = comment.createdAtText,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF5F6368),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = comment.text,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF303134),
            )
        }
    }
}
