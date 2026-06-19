package it.unipi.a.rossini6.geopages.ui.diarydetail

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.databinding.ItemDiaryPageBinding
/**
 * Adapter RecyclerView che traduce i modelli UI in righe visibili e cliccabili.
 */
class DiaryPagesAdapter(
    private val onPageClick: (String) -> Unit,
) : ListAdapter<DiaryPageUiModel, DiaryPagesAdapter.PageViewHolder>(PageDiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageViewHolder {
        val binding = ItemDiaryPageBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return PageViewHolder(binding, onPageClick)
    }

    override fun onBindViewHolder(holder: PageViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class PageViewHolder(
        private val binding: ItemDiaryPageBinding,
        private val onPageClick: (String) -> Unit,
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: DiaryPageUiModel) {
            val context = binding.root.context
            binding.diaryPageDate.text = item.dateText
            binding.diaryPageAuthor.text = item.authorName
            binding.diaryPageText.text = item.text
            binding.diaryPageComments.text = item.commentCountText
            binding.diaryPageFavorite.setImageResource(
                if (item.isFavorite) R.drawable.ic_favorite_24 else R.drawable.ic_favorite_border_24,
            )
            binding.diaryPageFavorite.contentDescription = context.getString(
                if (item.isFavorite) {
                    R.string.diary_detail_page_favorite
                } else {
                    R.string.diary_detail_page_not_favorite
                },
            )
            binding.diaryPageImagePlaceholder.visibility =
                if (item.hasImage) View.VISIBLE else View.GONE
            binding.diaryPageAudioPlaceholder.visibility =
                if (item.hasAudio) View.VISIBLE else View.GONE
            binding.root.setOnClickListener { onPageClick(item.pageId) }
        }
    }

    private object PageDiffCallback : DiffUtil.ItemCallback<DiaryPageUiModel>() {
        override fun areItemsTheSame(
            oldItem: DiaryPageUiModel,
            newItem: DiaryPageUiModel,
        ): Boolean = oldItem.pageId == newItem.pageId

        override fun areContentsTheSame(
            oldItem: DiaryPageUiModel,
            newItem: DiaryPageUiModel,
        ): Boolean = oldItem == newItem
    }
}
