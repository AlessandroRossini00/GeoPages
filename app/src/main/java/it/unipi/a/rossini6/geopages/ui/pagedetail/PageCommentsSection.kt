package it.unipi.a.rossini6.geopages.ui.pagedetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun PageCommentsSection(
    comments: List<CommentUiModel>,
) {
    MaterialTheme {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            comments.forEach { comment ->
                CommentCard(comment = comment)
            }
        }
    }
}

@Composable
private fun CommentCard(
    comment: CommentUiModel,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
        ) {
            Text(
                text = comment.authorText,
                style = MaterialTheme.typography.labelMedium,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = comment.text,
                style = MaterialTheme.typography.bodyMedium,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = comment.createdAtText,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
