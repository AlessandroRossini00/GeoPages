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
 * Schermata CameraX riusabile per acquisire immagini interne all'app.
 *
 * Il Fragment non apre galleria né app fotocamera esterne: crea un file privato tramite
 * `ImageManager`, lascia CameraX scriverci il JPEG e restituisce URI/path al chiamante
 * tramite `SavedStateHandle`. Questa scelta mantiene coerente il requisito "foto scattata
 * sul momento" per avatar, cover diario e immagini pagina.
 *
 * @sideEffects usa la fotocamera, crea/comprime/elimina file locali e scrive il risultato nel back stack
 * @threadSafety usare sul main thread Android; il binding è valido solo tra `onCreateView` e `onDestroyView`
 */
class CameraCaptureFragment : Fragment() {
    private var _binding: FragmentCameraCaptureBinding? = null
    private val binding get() = _binding!!

    /*
     * ImageCapture è lo use case CameraX dedicato allo scatto fotografico. Lo conserviamo
     * come stato del Fragment perché viene creato insieme alla preview e riusato quando
     * l'utente preme il pulsante di scatto.
     */
    private var imageCapture: ImageCapture? = null
    private var lensFacing = CameraSelector.LENS_FACING_BACK

    /*
     * Il file viene creato prima dello scatto perché CameraX richiede una destinazione.
     * Teniamo questi riferimenti per cancellare file vuoti, scatti falliti o foto scartate.
     */
    private var pendingImage: ImageManager.LocalImage? = null
    private var capturedImage: ImageManager.LocalImage? = null

    /**
     * Crea il binding della schermata CameraX.
     *
     * @param inflater inflater fornito dal FragmentManager
     * @param container parent opzionale della view
     * @param savedInstanceState stato Android ripristinato, se presente
     * @return root view del layout fotocamera
     * @sideEffects inizializza il binding di view
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentCameraCaptureBinding.inflate(inflater, container, false)
        return binding.root
    }

    /**
     * Collega i controlli della fotocamera e avvia CameraX se il permesso è disponibile.
     *
     * Il permesso non viene richiesto qui: i Fragment chiamanti devono farlo prima di
     * navigare alla camera, così questa schermata resta focalizzata sulla cattura.
     *
     * @param view root view già creata
     * @param savedInstanceState stato Android ripristinato, se presente
     * @sideEffects registra listener, può avviare CameraX o chiudere la schermata
     * @threadSafety chiamato dal framework sul main thread
     */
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

    /**
     * Rilascia binding e file temporanei non confermati.
     *
     * Se l'utente esce senza confermare, lo scatto non deve restare nello storage locale.
     *
     * @sideEffects elimina eventuali file pendenti o scartati e invalida il binding
     * @threadSafety chiamato dal framework sul main thread
     */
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
         * Questo è il motivo per cui CameraX è più semplice di camera2:
         * apertura e rilascio della camera seguono automaticamente il lifecycle.
         */
        val cameraProviderFuture = ProcessCameraProvider.getInstance(requireContext())
        cameraProviderFuture.addListener(
            {
                /*
                 * getInstance() è asincrono: se l'utente chiude la schermata
                 * prima che CameraX sia pronto, la view non esiste più. In quel
                 * caso usciamo senza toccare il binding per evitare crash.
                 */
                val currentBinding = _binding ?: return@addListener
                val cameraProvider = cameraProviderFuture.get()

                /*
                 * Preview è lo use case CameraX che mostra l'inquadratura.
                 * Il surfaceProvider collega la preview alla PreviewView XML.
                 */
                val preview = Preview.Builder()
                    .build()
                    .also { previewUseCase ->
                        previewUseCase.surfaceProvider = currentBinding.cameraPreview.surfaceProvider
                    }

                /*
                 * ImageCapture è lo use case che produce il file JPEG.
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
         * quindi non c'è nessun accesso alla galleria e l'utente può solo scattare.
         */
        val outputOptions = ImageCapture.OutputFileOptions.Builder(localImage.file).build()
        imageCapture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(requireContext()),
            object : ImageCapture.OnImageSavedCallback {
                /**
                 * Gestisce il completamento dello scatto CameraX.
                 *
                 * La compressione avviene su dispatcher IO perché lavora sul file appena
                 * scritto e non deve bloccare il main thread.
                 *
                 * @param outputFileResults risultato CameraX non usato perché il file è già noto
                 * @sideEffects comprime il file e mostra la preview di conferma
                 * @threadSafety callback eseguita sul main executor configurato
                 */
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

                /**
                 * Gestisce un errore durante lo scatto.
                 *
                 * @param exception errore prodotto da CameraX durante scrittura o acquisizione
                 * @sideEffects elimina il file incompleto, riabilita la UI e mostra un messaggio
                 * @threadSafety callback eseguita sul main executor configurato
                 */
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
         * Il ProgressBar comunica all'utente che la foto è in salvataggio.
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
        /**
         * Argomento Navigation che indica quale destinazione logica deve ricevere l'immagine.
         *
         * Il valore decide la cartella privata usata da `ImageManager`.
         */
        const val ARG_IMAGE_TYPE = "imageType"

        /** Tipo immagine usato per avatar profilo. */
        const val IMAGE_TYPE_AVATAR = "avatar"

        /** Tipo immagine usato per cover obbligatoria del diario. */
        const val IMAGE_TYPE_DIARY_COVER = "diaryCover"

        /** Tipo immagine usato per foto opzionali delle pagine. */
        const val IMAGE_TYPE_PAGE = "page"

        /**
         * Chiave `SavedStateHandle` con l'URI dell'immagine confermata.
         *
         * I Fragment chiamanti la usano per aggiornare UI e modelli dominio senza conoscere
         * la posizione fisica del file.
         */
        const val RESULT_IMAGE_URI = "cameraImageUri"

        /**
         * Chiave `SavedStateHandle` con il path locale del file confermato.
         *
         * Serve ai flussi che devono gestire o pulire il file locale oltre a mostrarne l'URI.
         */
        const val RESULT_IMAGE_FILE_PATH = "cameraImageFilePath"
    }
}
