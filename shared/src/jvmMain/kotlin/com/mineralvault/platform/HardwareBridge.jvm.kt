package com.mineralvault.platform

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
actual fun CameraCaptureScreen(
    onPhotosConfirmed: (List<CapturedPhotoResult>) -> Unit,
    onClose: () -> Unit
) {
    Box {}
}

@Composable
actual fun rememberGalleryPhotoPicker(
    onPhotosPicked: (List<CapturedPhotoResult>) -> Unit
): () -> Unit = {}

@Composable
actual fun QrScannerScreen(
    onQrScanned: (String) -> Unit,
    onClose: () -> Unit
) {
    Box {}
}

@Composable
actual fun QrCodeImage(
    payload: String,
    modifier: Modifier
) {
    Box(modifier = modifier)
}

@Composable
actual fun LocalPhotoImage(
    path: String,
    contentDescription: String?,
    modifier: Modifier
) {
    Box(modifier = modifier)
}

actual class LabelShareHelper {
    actual fun shareQrLabelPdf(title: String, subtitle: String?, payload: String) = Unit
}
