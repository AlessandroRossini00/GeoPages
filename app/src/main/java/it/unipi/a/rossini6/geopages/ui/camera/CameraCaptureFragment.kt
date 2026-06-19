package it.unipi.a.rossini6.geopages.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.core.media.ImageManager
import it.unipi.a.rossini6.geopages.databinding.FragmentCameraCaptureBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
/**
 * Fragment che gestisce la fotocamera interna e restituisce immagini confermate dall utente.
 * Osserva il ViewModel, aggiorna il binding e gestisce solo interazioni di schermata.
 */
class CameraCaptureFragment : Fragment() {
    private var _binding: FragmentCameraCaptureBinding? = null
    private val binding get() = _binding!!

    /*
     * ImageCapture e' lo use case CameraX dedicato allo scatto fotografico.
     * Lo conserviamo come proprieta' per poterlo configurare una volta quando
     * la camera parte e riusarlo quando l'utente preme il pulsante di scatto.
     */
    private var imageCapture: ImageCapture? = null
    private var lensFacing = CameraSelector.LENS_FACING_BACK

    /*
     * Questo riferimento serve solo a ripulire il file se lo scatto fallisce.
     * Il file viene creato prima dello scatto, poi CameraX ci scrive dentro il JPEG.
     */
    private var pendingImage: ImageManager.LocalImage? = null
    private var capturedImage: ImageManager.LocalImage? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentCameraCaptureBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.cameraCloseButton.setOnClickListener {
            findNavController().popBackStack()
        }
        binding.cameraCaptureButton.setOnClickListener {
            takePhoto()
        }
        binding.cameraSwitchButton.setOnClickListener {
            switchCamera()
        }
        binding.cameraRetakeButton.setOnClickListener {
            retakePhoto()
        }
        binding.cameraConfirmButton.setOnClickListener {
            confirmPhoto()
        }

        if (hasCameraPermission()) {
            startCamera()
        } else {
            showToast(getString(R.string.camera_permission_missing))
            findNavController().popBackStack()
        }
    }

    override fun onDestroyView() {
        pendingImage?.let { image -> ImageManager.deleteImageIfEmpty(image.file) }
        capturedImage?.file?.delete()
        pendingImage = null
        capturedImage = null
        _binding = null
        super.onDestroyView()
    }

    private fun startCamera() {
        /*
         * ProcessCameraProvider collega CameraX al lifecycle del Fragment.
         * Questo e' il motivo per cui CameraX e' piu semplice di camera2:
         * apertura e rilascio della camera seguono automaticamente il lifecycle.
         */
        val cameraProviderFuture = ProcessCameraProvider.getInstance(requireContext())
        cameraProviderFuture.addListener(
            {
                /*
                 * getInstance() e' asincrono: se l'utente chiude la schermata
                 * prima che CameraX sia pronto, la view non esiste piu. In quel
                 * caso usciamo senza toccare il binding per evitare crash.
                 */
                val currentBinding = _binding ?: return@addListener
                val cameraProvider = cameraProviderFuture.get()

                /*
                 * Preview e' lo use case CameraX che mostra l'inquadratura.
                 * Il surfaceProvider collega la preview alla PreviewView XML.
                 */
                val preview = Preview.Builder()
                    .build()
                    .also { previewUseCase ->
                        previewUseCase.surfaceProvider = currentBinding.cameraPreview.surfaceProvider
                    }

                /*
                 * ImageCapture e' lo use case che produce il file JPEG.
                 * MINIMIZE_LATENCY privilegia uno scatto rapido, utile per
                 * evitare la sensazione di ritardo dopo la pressione del bottone.
                 */
                imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()

                try {
                    val cameraSelector = CameraSelector.Builder()
                        .requireLensFacing(lensFacing)
                        .build()

                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        viewLifecycleOwner,
                        cameraSelector,
                        preview,
                        imageCapture,
                    )
                } catch (_: Exception) {
                    handleCameraStartFailure()
                }
            },
            ContextCompat.getMainExecutor(requireContext()),
        )
    }

    private fun switchCamera() {
        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
            CameraSelector.LENS_FACING_FRONT
        } else {
            CameraSelector.LENS_FACING_BACK
        }
        startCamera()
    }

    private fun handleCameraStartFailure() {
        if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
            lensFacing = CameraSelector.LENS_FACING_BACK
            showToast(getString(R.string.camera_front_unavailable))
            startCamera()
        } else {
            showToast(getString(R.string.camera_unavailable))
            findNavController().popBackStack()
        }
    }

    private fun takePhoto() {
        val imageCapture = imageCapture ?: return
        val localImage = createLocalImage()
        pendingImage = localImage
        setSaving(true)

        /*
         * CameraX scrive direttamente nel File passato a OutputFileOptions.
         * Noi usiamo ImageManager per creare file in cartelle private dell'app,
         * quindi non c'e nessun accesso alla galleria e l'utente puo solo scattare.
         */
        val outputOptions = ImageCapture.OutputFileOptions.Builder(localImage.file).build()
        imageCapture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(requireContext()),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    viewLifecycleOwner.lifecycleScope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                ImageManager.compressImageFile(localImage.file)
                            }
                        }
                        showCapturedPreview(localImage)
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    ImageManager.deleteImageIfEmpty(localImage.file)
                    pendingImage = null
                    setSaving(false)
                    showToast(exception.message ?: getString(R.string.camera_capture_failed))
                }
            },
        )
    }

    private fun showCapturedPreview(localImage: ImageManager.LocalImage) {
        pendingImage = null
        capturedImage?.file?.delete()
        capturedImage = localImage
        _binding?.apply {
            cameraCapturedPreview.setImageURI(Uri.parse(localImage.uri.toString()))
            cameraCapturedPreview.visibility = View.VISIBLE
            cameraPreview.visibility = View.GONE
            cameraCaptureButton.visibility = View.GONE
            cameraSwitchButton.visibility = View.GONE
            cameraPreviewActions.visibility = View.VISIBLE
            cameraSavingOverlay.visibility = View.GONE
            cameraCloseButton.isEnabled = true
        }
    }

    private fun retakePhoto() {
        capturedImage?.file?.delete()
        capturedImage = null
        binding.cameraCapturedPreview.setImageDrawable(null)
        binding.cameraCapturedPreview.visibility = View.GONE
        binding.cameraPreview.visibility = View.VISIBLE
        binding.cameraCaptureButton.visibility = View.VISIBLE
        binding.cameraSwitchButton.visibility = View.VISIBLE
        binding.cameraCaptureButton.isEnabled = true
        binding.cameraSwitchButton.isEnabled = true
        binding.cameraCloseButton.isEnabled = true
        binding.cameraPreviewActions.visibility = View.GONE
        startCamera()
    }

    private fun confirmPhoto() {
        val localImage = capturedImage ?: return
        capturedImage = null

        /*
         * Il Fragment chiamante osserva questi valori tramite
         * SavedStateHandle. In questo modo CameraCaptureFragment
         * resta riusabile per profilo, diario e pagina.
         */
        findNavController().previousBackStackEntry
            ?.savedStateHandle
            ?.set(RESULT_IMAGE_URI, localImage.uri.toString())
        findNavController().previousBackStackEntry
            ?.savedStateHandle
            ?.set(RESULT_IMAGE_FILE_PATH, localImage.file.absolutePath)
        findNavController().popBackStack()
    }

    private fun createLocalImage(): ImageManager.LocalImage =
        /*
         * Lo stesso Fragment camera viene usato in tre casi diversi.
         * L'argomento imageType decide in quale cartella salvare la foto.
         */
        when (arguments?.getString(ARG_IMAGE_TYPE)) {
            IMAGE_TYPE_AVATAR -> ImageManager.createAvatarImage(requireContext())
            IMAGE_TYPE_PAGE -> ImageManager.createPageImage(requireContext())
            else -> ImageManager.createDiaryCoverImage(requireContext())
        }

    private fun setSaving(isSaving: Boolean) {
        /*
         * Durante lo scatto disabilitiamo i pulsanti per impedire doppi tap.
         * Il ProgressBar comunica all'utente che la foto e' in salvataggio.
         */
        _binding?.cameraSavingOverlay?.visibility = if (isSaving) View.VISIBLE else View.GONE
        _binding?.cameraCaptureButton?.isEnabled = !isSaving
        _binding?.cameraSwitchButton?.isEnabled = !isSaving
        _binding?.cameraCloseButton?.isEnabled = !isSaving
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED

    private fun showToast(message: String) {
        if (isAdded) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        const val ARG_IMAGE_TYPE = "imageType"
        const val IMAGE_TYPE_AVATAR = "avatar"
        const val IMAGE_TYPE_DIARY_COVER = "diaryCover"
        const val IMAGE_TYPE_PAGE = "page"
        const val RESULT_IMAGE_URI = "cameraImageUri"
        const val RESULT_IMAGE_FILE_PATH = "cameraImageFilePath"
    }
}
