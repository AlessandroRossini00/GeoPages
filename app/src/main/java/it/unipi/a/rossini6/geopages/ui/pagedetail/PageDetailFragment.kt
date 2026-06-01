package it.unipi.a.rossini6.geopages.ui.pagedetail

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import it.unipi.a.rossini6.geopages.data.local.database.GeoPagesDatabase
import it.unipi.a.rossini6.geopages.core.media.AudioPlayer
import it.unipi.a.rossini6.geopages.data.repository.LocalAuthRepository
import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository
import it.unipi.a.rossini6.geopages.databinding.FragmentPageDetailBinding
import it.unipi.a.rossini6.geopages.domain.usecase.auth.CreateLocalUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.comment.AddCommentUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.comment.GetPageCommentsUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.GetFavoritePagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.ToggleFavoriteUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.GetDiaryPageByIdUseCase

class PageDetailFragment : Fragment() {

    private var _binding: FragmentPageDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: PageDetailViewModel by viewModels {
        PageDetailViewModelFactory(
            context = requireContext().applicationContext,
            pageId = arguments?.getString(ARG_PAGE_ID),
        )
    }

    private val commentsState = mutableStateOf(emptyList<CommentUiModel>())
    private var lastShownError: String? = null
    private val audioPlayer by lazy { AudioPlayer(requireContext().applicationContext) }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentPageDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.pageCommentsCompose.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed,
        )
        binding.pageCommentsCompose.setContent {
            PageCommentsSection(comments = commentsState.value)
        }

        binding.pageCommentInput.doAfterTextChanged { text ->
            viewModel.onCommentDraftChanged(text?.toString().orEmpty())
        }
        binding.pageAddCommentButton.setOnClickListener {
            viewModel.addComment()
        }
        binding.pageFavoriteButton.setOnClickListener {
            viewModel.toggleFavorite()
        }
        binding.pageAudioButton.setOnClickListener {
            viewModel.uiState.value?.audioUri?.let(::playAudio)
        }

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            renderState(state)
        }
    }

    override fun onDestroyView() {
        audioPlayer.release()
        _binding = null
        super.onDestroyView()
    }

    private fun renderState(state: PageDetailUiState) {
        commentsState.value = state.comments

        val hasPageContent = state.pageId != null
        binding.pageDetailProgress.visibility = if (state.isLoading) View.VISIBLE else View.GONE
        binding.pageDetailContent.visibility =
            if (!state.isLoading && hasPageContent) View.VISIBLE else View.GONE
        binding.pageCommentInputContainer.visibility =
            if (!state.isLoading && hasPageContent) View.VISIBLE else View.GONE
        binding.pageDetailMessage.text = state.errorMessage
        binding.pageDetailMessage.visibility =
            if (!state.isLoading && !hasPageContent && state.errorMessage != null) {
                View.VISIBLE
            } else {
                View.GONE
            }

        if (hasPageContent && state.errorMessage != null && state.errorMessage != lastShownError) {
            lastShownError = state.errorMessage
            showToast(state.errorMessage)
        } else if (state.errorMessage == null) {
            lastShownError = null
        }

        binding.pageDate.text = state.dateText
        binding.pageAuthor.text = state.authorText
        binding.pageText.text = state.text
        binding.pageCommentsTitle.text = resources.getQuantityString(
            it.unipi.a.rossini6.geopages.R.plurals.page_detail_comments_count,
            state.comments.size,
            state.comments.size,
        )
        binding.pageCommentsEmpty.visibility =
            if (state.comments.isEmpty()) View.VISIBLE else View.GONE
        binding.pageCommentsCompose.visibility =
            if (state.comments.isEmpty()) View.GONE else View.VISIBLE

        if (state.imageUri.isNullOrBlank()) {
            binding.pageImage.visibility = View.GONE
        } else {
            binding.pageImage.visibility = View.VISIBLE
            binding.pageImage.setImageURI(Uri.parse(state.imageUri))
        }

        binding.pageAudioButton.visibility =
            if (state.audioUri.isNullOrBlank()) View.GONE else View.VISIBLE

        binding.pageFavoriteButton.setText(
            if (state.isFavorite) {
                it.unipi.a.rossini6.geopages.R.string.page_detail_remove_favorite
            } else {
                it.unipi.a.rossini6.geopages.R.string.page_detail_add_favorite
            },
        )
        binding.pageFavoriteButton.setCompoundDrawablesWithIntrinsicBounds(
            if (state.isFavorite) {
                it.unipi.a.rossini6.geopages.R.drawable.ic_favorite_24
            } else {
                it.unipi.a.rossini6.geopages.R.drawable.ic_favorite_border_24
            },
            0,
            0,
            0,
        )

        binding.pageFavoriteButton.isEnabled = !state.isSubmitting
        binding.pageAddCommentButton.isEnabled =
            !state.isSubmitting && state.commentDraft.isNotBlank()
        binding.pageCommentInput.isEnabled = !state.isSubmitting

        if (binding.pageCommentInput.text?.toString() != state.commentDraft) {
            binding.pageCommentInput.setText(state.commentDraft)
            binding.pageCommentInput.setSelection(binding.pageCommentInput.text?.length ?: 0)
        }
    }

    private fun playAudio(audioUri: String) {
        val didStart = audioPlayer.play(audioUri)
        if (!didStart) {
            Toast.makeText(
                requireContext(),
                it.unipi.a.rossini6.geopages.R.string.page_detail_audio_unavailable,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private fun showToast(message: String) {
        if (isAdded) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }
    }

    private class PageDetailViewModelFactory(
        private val context: android.content.Context,
        private val pageId: String?,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val database = GeoPagesDatabase.getInstance(context)
            val authRepository = LocalAuthRepository(database.userProfileDao())
            val diaryRepository = LocalDiaryRepository(
                diaryDao = database.diaryDao(),
                diaryPageDao = database.diaryPageDao(),
                commentDao = database.commentDao(),
                favoriteDao = database.favoriteDao(),
            )
            return PageDetailViewModel(
                pageId = pageId,
                getCurrentUser = GetCurrentUserUseCase(authRepository),
                createLocalUser = CreateLocalUserUseCase(authRepository),
                getDiaryPageById = GetDiaryPageByIdUseCase(diaryRepository),
                getPageComments = GetPageCommentsUseCase(diaryRepository),
                addComment = AddCommentUseCase(diaryRepository),
                getFavoritePages = GetFavoritePagesUseCase(diaryRepository),
                toggleFavorite = ToggleFavoriteUseCase(diaryRepository),
            ) as T
        }
    }

    companion object {
        const val ARG_PAGE_ID = "pageId"
    }
}
