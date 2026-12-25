package com.attendx.nova.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.attendx.nova.data.ProfilePhotoStorage
import com.attendx.nova.ui.theme.LocalAttendXColors
import java.io.File

/**
 * Shared circular avatar rendering the locally saved profile photo when available,
 * falling back cleanly to the representative's initials.
 */
@Composable
fun ProfileAvatar(
    photoPath: String,
    initials: String,
    size: Dp = 54.dp,
    borderWidth: Dp = 2.dp,
    contentDescription: String = "Class representative profile photo",
    initialsStyle: TextStyle = MaterialTheme.typography.titleLarge,
    avatarVersion: Int = 0,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    val lastModified = remember(photoPath, avatarVersion) {
        if (photoPath.isBlank()) 0L else runCatching { File(photoPath).lastModified() }.getOrDefault(0L)
    }
    val bitmap = remember(photoPath, avatarVersion, lastModified) {
        ProfilePhotoStorage.loadSavedAvatar(photoPath)
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(ext.accentContainer)
            .border(borderWidth, ext.accent, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initials.ifBlank { "CR" },
                style = initialsStyle,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}
