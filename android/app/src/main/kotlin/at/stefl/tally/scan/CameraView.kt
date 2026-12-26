package at.stefl.tally.scan

import android.hardware.display.DisplayManager
import androidx.camera.core.Camera
import androidx.camera.core.CameraInfoUnavailableException
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.InitializationException
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.Executors
import kotlinx.coroutines.awaitCancellation

/**
 * The live picture. It reports the codes of every frame, in dp from the top left, and stands still
 * while [isFrozen]. It stops when it leaves the screen.
 */
@Composable
fun CameraView(
    isFrozen: Boolean,
    isLightOn: Boolean,
    onSeen: (List<SeenCode>) -> Unit,
    onFrozen: (android.graphics.Bitmap?) -> Unit,
    onLightFound: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val density = LocalDensity.current.density
    val report by rememberUpdatedState(onSeen)
    var size by remember { mutableStateOf(IntSize.Zero) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    val analyst = remember { Executors.newSingleThreadExecutor() }
    val view = remember {
        PreviewView(context).apply {
            // A texture can be moved with the picture, and read when the picture is frozen.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    // Half a turn changes neither the size nor the configuration.
    val screen = LocalView.current
    var rotation by remember { mutableIntStateOf(screen.display?.rotation ?: 0) }
    DisposableEffect(screen) {
        val displays = context.getSystemService(DisplayManager::class.java)
        val listener =
            object : DisplayManager.DisplayListener {
                override fun onDisplayAdded(id: Int) = Unit

                override fun onDisplayRemoved(id: Int) = Unit

                override fun onDisplayChanged(id: Int) {
                    screen.display?.let { rotation = it.rotation }
                }
            }
        displays.registerDisplayListener(listener, null)
        onDispose { displays.unregisterDisplayListener(listener) }
    }

    AndroidView({ view }, modifier.fillMaxSize().onSizeChanged { size = it })

    LaunchedEffect(size, rotation, owner) {
        if (size == IntSize.Zero) return@LaunchedEffect
        val provider =
            try {
                ProcessCameraProvider.awaitInstance(context)
            } catch (_: InitializationException) {
                // The camera of the phone doesn't answer. Photos still work.
                return@LaunchedEffect
            }
        val port = view.viewPort ?: return@LaunchedEffect
        // Without this it is 4:3, and a tall screen shows less than half of it. Both have the same
        // shape, so that a tag sits on its code.
        val shape = AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY
        val preview =
            Preview.Builder()
                .setTargetRotation(rotation)
                .setResolutionSelector(
                    ResolutionSelector.Builder().setAspectRatioStrategy(shape).build()
                )
                .build()
        preview.surfaceProvider = view.surfaceProvider
        val analysis =
            ImageAnalysis.Builder()
                .setTargetRotation(rotation)
                .setResolutionSelector(
                    ResolutionSelector.Builder()
                        .setAspectRatioStrategy(shape)
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                android.util.Size(1920, 1080),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER,
                            )
                        )
                        .build()
                )
                .build()
        val reader = CodeReader()
        analysis.setAnalyzer(analyst) { image ->
            image.use {
                val isTurned = it.imageInfo.rotationDegrees % 180 != 0
                val crop = it.cropRect
                val width = if (isTurned) crop.height() else crop.width()
                val height = if (isTurned) crop.width() else crop.height()
                val scaleX = size.width / density / width
                val scaleY = size.height / density / height
                val seen =
                    reader.read(it).map { code ->
                        val corners = code.corners.map { p -> Offset(p.x * scaleX, p.y * scaleY) }
                        code.copy(corners = corners)
                    }
                view.post { report(seen) }
            }
        }
        // The same part of the picture for the screen and for reading.
        val group =
            UseCaseGroup.Builder()
                .setViewPort(port)
                .addUseCase(preview)
                .addUseCase(analysis)
                .build()
        try {
            provider.unbindAll()
            val selector =
                if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                    CameraSelector.DEFAULT_BACK_CAMERA
                } else {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }
            camera = provider.bindToLifecycle(owner, selector, group)
            onLightFound(camera?.cameraInfo?.hasFlashUnit() == true)
            awaitCancellation()
        } catch (_: IllegalArgumentException) {
            // No camera that can do both. Photos still work.
        } catch (_: CameraInfoUnavailableException) {
            // The same.
        } finally {
            camera = null
            analysis.clearAnalyzer()
            provider.unbind(preview, analysis)
        }
    }
    LaunchedEffect(isLightOn, camera) { camera?.cameraControl?.enableTorch(isLightOn) }
    LaunchedEffect(isFrozen) { if (isFrozen) onFrozen(view.bitmap) }
    DisposableEffect(Unit) { onDispose { analyst.shutdown() } }
}
