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
 * Adapter della timeline pagine nel dettaglio diario.
 *
 * Riceve `DiaryPageUiModel` già formattati dal ViewModel e si limita a fare binding della
 * riga XML. Questo mantiene RecyclerView come componente di rendering, senza logica di
 * dominio su commenti, preferiti o media.
 *
 * @param onPageClick callback invocata con l'id pagina quando l'utente apre una riga
 * @sideEffects aggiorna view holder RecyclerView e propaga click verso il Fragment
 * @threadSafety usare sul main thread Android, come richiesto da RecyclerView
 */
class DiaryPagesAdapter(
    private val onPageClick: (String) -> Unit,
) : ListAdapter<DiaryPageUiModel, DiaryPagesAdapter.PageViewHolder>(PageDiffCallback) {

    /**
     * Crea un view holder per una riga timeline.
     *
     * @param parent RecyclerView parent usato per inflare il layout riga
     * @param viewType tipo riga richiesto da RecyclerView
     * @return view holder configurato con binding e callback click
     * @sideEffects infla il layout XML della riga
     * @threadSafety chiamato da RecyclerView sul main thread
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageViewHolder {
        val binding = ItemDiaryPageBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return PageViewHolder(binding, onPageClick)
    }

    /**
     * Collega il modello UI alla riga visibile.
     *
     * @param holder view holder da aggiornare
     * @param position posizione gestita da RecyclerView
     * @sideEffects aggiorna la riga visibile
     * @threadSafety chiamato da RecyclerView sul main thread
     */
    override fun onBindViewHolder(holder: PageViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    /**
     * ViewHolder della singola pagina nella timeline.
     *
     * Non recupera dati aggiuntivi: ogni informazione necessaria al rendering arriva già
     * dal `DiaryPageUiModel`.
     */
    class PageViewHolder(
        private val binding: ItemDiaryPageBinding,
        private val onPageClick: (String) -> Unit,
    ) : RecyclerView.ViewHolder(binding.root) {
        /**
         * Renderizza una pagina nella riga timeline.
         *
         * @param item modello UI già pronto per il rendering
         * @sideEffects aggiorna testi, icone, visibilità media e listener click della riga
         * @threadSafety chiamare sul main thread Android
         */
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
        /**
         * Verifica se due righe rappresentano la stessa pagina.
         *
         * @param oldItem elemento precedente
         * @param newItem nuovo elemento
         * @return `true` quando l'identità della pagina è la stessa
         * @sideEffects nessuno
         * @threadSafety stateless
         */
        override fun areItemsTheSame(
            oldItem: DiaryPageUiModel,
            newItem: DiaryPageUiModel,
        ): Boolean = oldItem.pageId == newItem.pageId

        /**
         * Verifica se il contenuto visuale della riga è cambiato.
         *
         * @param oldItem elemento precedente
         * @param newItem nuovo elemento
         * @return `true` quando RecyclerView può evitare il re-bind della riga
         * @sideEffects nessuno
         * @threadSafety stateless
         */
        override fun areContentsTheSame(
            oldItem: DiaryPageUiModel,
            newItem: DiaryPageUiModel,
        ): Boolean = oldItem == newItem
    }
}
