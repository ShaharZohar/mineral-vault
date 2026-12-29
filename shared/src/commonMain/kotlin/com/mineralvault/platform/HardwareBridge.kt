package com.mineralvault.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mineralvault.model.MediaRole

data class CapturedPhotoResult(
    val id: String,
    val role: MediaRole,
    val localOrig: String,
    val localThumb: String,
    val localPrev: String,
    val sha256: String
)

@Composable
expect fun CameraCaptureScreen(
    onPhotosConfirmed: (List<CapturedPhotoResult>) -> Unit,
    onClose: () -> Unit
)

@Composable
expect fun rememberGalleryPhotoPicker(
    onPhotosPicked: (List<CapturedPhotoResult>) -> Unit
): () -> Unit

@Composable
expect fun QrScannerScreen(
    onQrScanned: (String) -> Unit,
    onClose: () -> Unit
)

@Composable
expect fun QrCodeImage(
    payload: String,
    modifier: Modifier = Modifier
)

@Composable
expect fun LocalPhotoImage(
    path: String,
    contentDescription: String?,
    modifier: Modifier = Modifier
)

expect class LabelShareHelper {
    fun shareQrLabelPdf(title: String, subtitle: String?, payload: String)
}
