package it.unipi.a.rossini6.geopages.ui.map

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import it.unipi.a.rossini6.geopages.databinding.ItemMapDiaryBinding

class MapDiaryAdapter(
    private val onDiaryClick: (String) -> Unit,
) : ListAdapter<DiaryMarkerUiModel, MapDiaryAdapter.DiaryViewHolder>(DiaryDiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DiaryViewHolder {
        val binding = ItemMapDiaryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return DiaryViewHolder(binding, onDiaryClick)
    }

    override fun onBindViewHolder(holder: DiaryViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class DiaryViewHolder(
        private val binding: ItemMapDiaryBinding,
        private val onDiaryClick: (String) -> Unit,
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: DiaryMarkerUiModel) {
            binding.diaryTitle.text = item.title
            binding.diarySubtitle.text = item.subtitle
            binding.root.setOnClickListener { onDiaryClick(item.diaryId) }
        }
    }

    private object DiaryDiffCallback : DiffUtil.ItemCallback<DiaryMarkerUiModel>() {
        override fun areItemsTheSame(
            oldItem: DiaryMarkerUiModel,
            newItem: DiaryMarkerUiModel,
        ): Boolean = oldItem.diaryId == newItem.diaryId

        override fun areContentsTheSame(
            oldItem: DiaryMarkerUiModel,
            newItem: DiaryMarkerUiModel,
        ): Boolean = oldItem == newItem
    }
}
