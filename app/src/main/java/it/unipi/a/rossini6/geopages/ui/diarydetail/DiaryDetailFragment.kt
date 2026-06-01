package it.unipi.a.rossini6.geopages.ui.diarydetail

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.core.location.LocationResult
import it.unipi.a.rossini6.geopages.core.location.LocationService
import it.unipi.a.rossini6.geopages.data.local.database.GeoPagesDatabase
import it.unipi.a.rossini6.geopages.data.repository.LocalAuthRepository
import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository
import it.unipi.a.rossini6.geopages.databinding.FragmentDiaryDetailBinding
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.comment.GetPageCommentsUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.GetDiaryByIdUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.GetFavoritePagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.GetDiaryPagesUseCase
import kotlinx.coroutines.launch

class DiaryDetailFragment : Fragment() {

    private var _binding: FragmentDiaryDetailBinding? = null
    private val binding get() = _binding!!
    private lateinit var locationService: LocationService

    private val viewModel: DiaryDetailViewModel by viewModels {
        DiaryDetailViewModelFactory(
            context = requireContext().applicationContext,
            diaryId = arguments?.getString("diaryId"),
        )
    }

    private val diaryPagesAdapter = DiaryPagesAdapter { pageId ->
        findNavController().navigate(
            R.id.navigation_page_detail,
            Bundle().apply { putString("pageId", pageId) },
        )
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val isGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (isGranted) {
            loadCurrentLocation()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDiaryDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        locationService = LocationService(requireContext().applicationContext)

        binding.diaryPagesRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.diaryPagesRecycler.adapter = diaryPagesAdapter
        requestCurrentLocation()

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            renderState(state)
        }
    }

    override fun onDestroyView() {
        binding.diaryPagesRecycler.adapter = null
        _binding = null
        super.onDestroyView()
    }

    private fun renderState(state: DiaryDetailUiState) {
        diaryPagesAdapter.submitList(state.pages)

        binding.diaryDetailProgress.visibility = if (state.isLoading) View.VISIBLE else View.GONE
        binding.diaryDetailContent.visibility =
            if (!state.isLoading && state.errorMessage == null) View.VISIBLE else View.GONE
        binding.diaryDetailMessage.text = state.errorMessage ?: getString(R.string.diary_detail_empty_pages)
        binding.diaryDetailMessage.visibility =
            if (!state.isLoading && (state.errorMessage != null || state.pages.isEmpty())) {
                View.VISIBLE
            } else {
                View.GONE
            }
        binding.diaryPagesRecycler.visibility =
            if (state.pages.isEmpty()) View.GONE else View.VISIBLE

        binding.diaryDetailTitle.text = state.titleText
        binding.diaryDetailPosition.text = state.positionText
        binding.diaryDetailCreatedBy.text = state.createdByText
        binding.diaryDetailCreatedAt.text = state.createdAtText

        if (state.coverImageUri.isNullOrBlank()) {
            binding.diaryCoverImage.setImageResource(R.drawable.ic_map_24)
        } else {
            binding.diaryCoverImage.setImageURI(Uri.parse(state.coverImageUri))
        }
    }

    private fun requestCurrentLocation() {
        val hasFineLocation = ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarseLocation = ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

        if (hasFineLocation || hasCoarseLocation) {
            loadCurrentLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    private fun loadCurrentLocation() {
        viewLifecycleOwner.lifecycleScope.launch {
            when (val result = locationService.getCurrentLocation()) {
                is LocationResult.Success -> viewModel.setUserLocation(result.location)
                LocationResult.PermissionMissing -> Unit
                LocationResult.ProviderDisabled -> showToast("Posizione disattivata: mostro solo le coordinate.")
                LocationResult.Unavailable -> showToast("Posizione non disponibile: mostro solo le coordinate.")
            }
        }
    }

    private fun showToast(message: String) {
        if (isAdded) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }
    }

    private class DiaryDetailViewModelFactory(
        private val context: android.content.Context,
        private val diaryId: String?,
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
            return DiaryDetailViewModel(
                diaryId = diaryId,
                getCurrentUser = GetCurrentUserUseCase(authRepository),
                getDiaryById = GetDiaryByIdUseCase(diaryRepository),
                getDiaryPages = GetDiaryPagesUseCase(diaryRepository),
                getPageComments = GetPageCommentsUseCase(diaryRepository),
                getFavoritePages = GetFavoritePagesUseCase(diaryRepository),
            ) as T
        }
    }
}
