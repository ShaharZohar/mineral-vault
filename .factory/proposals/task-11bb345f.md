# Factory Draft Proposal — Add an option to add photos from gallery

- **Task ID:** `task-11bb345f`
- **Project:** mineral-vault
- **Agent:** Qwen Coder #2 (`qwen2.5:7b`)
- **Branch:** `factory/task-11bb345f-7910`
- **Generated:** 2026-12-29T18:57:11.101Z

---

# Implementation Plan for Adding Photo Gallery Option

## Root Cause / Plan
To add an option to add photos from the gallery, we need to:
1. Add necessary dependencies for image picking.
2. Create a Composable function to handle gallery picking.
3. Integrate this Composable into the appropriate screen.

## Exact File Changes

### Add Dependencies
<<<FILE: androidApp/build.gradle.kts>>>
```kotlin
dependencies {
    implementation(project(":shared"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.camera:camera-core:1.2.0")
    implementation("androidx.camera:camera-view:1.2.0")
    implementation("com.google.mlkit:image-labeling:18.0.0")
}
END_FILE

### Create Gallery Picker Composable
<<<FILE: shared/src/main/kotlin/com/mineralvault/ui/common/GalleryPicker.kt>>>
```kotlin
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.common.InputImage
import com.mineralvault.R

@Composable
fun GalleryPicker(onPickImage: (InputImage) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onPickImage(InputImage.fromBitmap(pickImageFromGallery())) },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_gallery),
            contentDescription = "Gallery",
            modifier = Modifier.padding(16.dp)
        )
        Text(text = "Add Photo", color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface)
    }
}

fun pickImageFromGallery(): Bitmap {
    // Placeholder function to pick image from gallery
    // Implement actual logic here
    return Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
}
END_FILE

### Integrate Gallery Picker into App
<<<FILE: androidApp/src/main/java/com/mineralvault/ui/screens/AddSpecimenScreen.kt>>>
```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.common.InputImage
import com.mineralvault.ui.common.GalleryPicker

@Composable
fun AddSpecimenScreen() {
    val context = LocalContext.current
    val onPickImage = remember { { image: InputImage -> /* Handle image */ } }

    GalleryPicker(onPickImage = onPickImage)
}
END_FILE

## Verification Command
```sh
./.factory/verify.sh
```
