package it.unipi.a.rossini6.geopages.ui.pagedetail

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.doOnLayout
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import it.unipi.a.rossini6.geopages.GeoPagesApplication
import it.unipi.a.rossini6.geopages.databinding.FragmentPageDetailBinding
import it.unipi.a.rossini6.geopages.di.AppModule
import it.unipi.a.rossini6.geopages.ui.common.GlobalLoadingHost
import it.unipi.a.rossini6.geopages.ui.common.UiEvent
import kotlinx.coroutines.launch
/**
 * Fragment che gestisce dettaglio pagina, commenti e preferiti.
 * Osserva il ViewModel, aggiorna il binding e gestisce solo interazioni di schermata.
 */
class PageDetailFragment : Fragment() {

    private var _binding: FragmentPageDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: PageDetailViewModel by viewModels {
        PageDetailViewModelFactory(
            appModule = appModule,
            pageId = arguments?.getString(ARG_PAGE_ID),
        )
    }

    private val appModule: AppModule
        get() {
            val application = requireActivity().application
            val geoPagesApplication = application as GeoPagesApplication
            return geoPagesApplication.appModule
        }

    private val commentsState = mutableStateOf(emptyList<CommentUiModel>())
    private var lastShownError: String? = null
    private val audioPlayer by lazy { appModule.audioPlayer }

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

        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    navigateBackWithGlobalLoading()
                }
            },
        )

        binding.pageCommentsCompose.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed,
        )
        binding.pageCommentsCompose.setContent {
            PageCommentsSection(comments = commentsState.value)
        }

        binding.pageCommentInput.doAfterTextChanged { text ->
            viewModel.onCommentDraftChanged(text?.toString().orEmpty())
            binding.root.post { updateScrollEndSpace() }
        }
        binding.pageCommentInput.setOnFocusChangeListener { _, hasFocus ->
            setKeyboardDismissOverlaysVisible(hasFocus)
            setCommentButtonAboveInput(hasFocus)
            binding.root.post { updateScrollEndSpace() }
        }
        binding.pageKeyboardTopDismissOverlay.setOnClickListener {
            hideKeyboard()
        }
        binding.pageKeyboardBottomDismissOverlay.setOnClickListener {
            hideKeyboard()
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
        binding.pageCommentInputContainer.doOnLayout {
            updateScrollEndSpace()
        }

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            renderState(state)
        }
        observeEvents()
    }

    override fun onDestroyView() {
        audioPlayer.release()
        _binding = null
        super.onDestroyView()
    }

    override fun onResume() {
        super.onResume()
        appModule.enqueueOneTimeSync()
        viewModel.refreshRemoteData()
    }

    private fun renderState(state: PageDetailUiState) {
        commentsState.value = state.comments

        val hasPageContent = state.pageId != null
        val shouldShowLoader = state.isLoading
        binding.pageDetailProgress.visibility = if (shouldShowLoader) View.VISIBLE else View.GONE
        binding.pageDetailContent.visibility =
            if (!shouldShowLoader && hasPageContent) View.VISIBLE else View.GONE
        binding.pageCommentInputContainer.visibility =
            if (!shouldShowLoader && hasPageContent) View.VISIBLE else View.GONE
        binding.pageDetailMessage.text = state.errorMessage
        binding.pageDetailMessage.visibility =
            if (!shouldShowLoader && !hasPageContent && state.errorMessage != null) {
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
            binding.pageImageCard.visibility = View.GONE
        } else {
            binding.pageImageCard.visibility = View.VISIBLE
            binding.pageImage.setImageURI(Uri.parse(state.imageUri))
        }

        binding.pageAudioButton.visibility =
            if (state.audioUri.isNullOrBlank()) View.GONE else View.VISIBLE

        binding.pageFavoriteButton.text = null
        binding.pageFavoriteButton.contentDescription = getString(
            if (state.isFavorite) {
                it.unipi.a.rossini6.geopages.R.string.page_detail_remove_favorite
            } else {
                it.unipi.a.rossini6.geopages.R.string.page_detail_add_favorite
            },
        )
        binding.pageFavoriteButton.setIconResource(
            if (state.isFavorite) {
                it.unipi.a.rossini6.geopages.R.drawable.ic_favorite_24
            } else {
                it.unipi.a.rossini6.geopages.R.drawable.ic_favorite_border_24
            },
        )

        binding.pageFavoriteButton.isEnabled = !state.isSubmitting
        binding.pageAddCommentButton.isEnabled =
            !state.isSubmitting && state.commentDraft.isNotBlank()
        binding.pageCommentInput.isEnabled = !state.isSubmitting
        binding.root.post { updateScrollEndSpace() }

        if (binding.pageCommentInput.text?.toString() != state.commentDraft) {
            binding.pageCommentInput.setText(state.commentDraft)
            binding.pageCommentInput.setSelection(binding.pageCommentInput.text?.length ?: 0)
        }
    }

    private fun observeEvents() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        UiEvent.NavigateBack -> navigateBackWithGlobalLoading()
                        is UiEvent.ShowMessage -> showToast(event.message)
                        else -> Unit
                    }
                }
            }
        }
    }

    private fun updateScrollEndSpace() {
        if (_binding == null) return

        val inputContainerHeight = binding.pageCommentInputContainer.height
        if (inputContainerHeight == 0) return

        val bottomMargin = (binding.pageCommentInputContainer.layoutParams as? ViewGroup.MarginLayoutParams)
            ?.bottomMargin
            ?: 0
        val desiredHeight = inputContainerHeight + bottomMargin + scrollEndExtraSpacePx()
        val layoutParams = binding.pageDetailScrollEndSpace.layoutParams
        if (layoutParams.height != desiredHeight) {
            layoutParams.height = desiredHeight
            binding.pageDetailScrollEndSpace.layoutParams = layoutParams
        }
    }

    private fun scrollEndExtraSpacePx(): Int =
        (8 * resources.displayMetrics.density).toInt()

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

    private fun hideKeyboard() {
        binding.pageCommentInput.clearFocus()
        setKeyboardDismissOverlaysVisible(false)
        val inputMethodManager = requireContext()
            .getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        inputMethodManager.hideSoftInputFromWindow(binding.pageCommentInput.windowToken, 0)
    }

    private fun navigateBackWithGlobalLoading() {
        hideKeyboard()
        val loadingHost = activity as? GlobalLoadingHost
        if (loadingHost == null) {
            findNavController().popBackStack()
            return
        }

        loadingHost.popBackStackWithGlobalLoading(
            getString(it.unipi.a.rossini6.geopages.R.string.global_loading),
        )
    }

    private fun setKeyboardDismissOverlaysVisible(isVisible: Boolean) {
        val visibility = if (isVisible) View.VISIBLE else View.GONE
        binding.pageKeyboardTopDismissOverlay.visibility = visibility
        binding.pageKeyboardBottomDismissOverlay.visibility = visibility
    }

    private fun setCommentButtonAboveInput(shouldMoveAbove: Boolean) {
        val parent = binding.pageCommentInputContent
        val button = binding.pageAddCommentButton
        val desiredIndex = if (shouldMoveAbove) 0 else parent.childCount - 1
        val currentIndex = parent.indexOfChild(button)
        if (currentIndex == desiredIndex || currentIndex == -1) return

        parent.removeView(button)
        parent.addView(button, desiredIndex)

        (button.layoutParams as? ViewGroup.MarginLayoutParams)?.let { layoutParams ->
            val spacing = (6 * resources.displayMetrics.density).toInt()
            layoutParams.topMargin = if (shouldMoveAbove) 0 else spacing
            layoutParams.bottomMargin = if (shouldMoveAbove) spacing else 0
            button.layoutParams = layoutParams
        }
    }

    private fun showToast(message: String) {
        if (isAdded) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }
    }

    private class PageDetailViewModelFactory(
        private val appModule: AppModule,
        private val pageId: String?,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PageDetailViewModel(
                pageId = pageId,
                getOrCreateLocalUser = appModule.getOrCreateLocalUserUseCase,
                getUserProfileById = appModule.getUserProfileByIdUseCase,
                getDiaryPageById = appModule.getDiaryPageByIdUseCase,
                getPageComments = appModule.getPageCommentsUseCase,
                refreshPageComments = appModule.refreshPageCommentsUseCase,
                addComment = appModule.addCommentUseCase,
                getFavoritePages = appModule.getFavoritePagesUseCase,
                refreshFavoritePages = appModule.refreshFavoritePagesUseCase,
                toggleFavorite = appModule.toggleFavoriteUseCase,
                observeSyncStatus = appModule.observeSyncStatusUseCase,
            ) as T
        }
    }

    companion object {
        const val ARG_PAGE_ID = "pageId"
    }
}
