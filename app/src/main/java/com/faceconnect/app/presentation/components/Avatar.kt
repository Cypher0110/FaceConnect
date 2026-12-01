package com.faceconnect.app.presentation.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AvatarColors = listOf(
    Color(0xFF1E5EFF), Color(0xFF00897B), Color(0xFF8E24AA),
    Color(0xFFEF6C00), Color(0xFFC62828), Color(0xFF3949AB)
)

/** Decodes a stored JPEG once per composition. */
@Composable
fun rememberPhoto(photo: ByteArray?): ImageBitmap? = remember(photo) {
    photo?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() }
}

/** Round avatar: the profile photo if there is one, otherwise coloured initials. */
@Composable
fun Avatar(name: String, modifier: Modifier = Modifier, size: Dp = 48.dp, photo: ByteArray? = null) {
    val image = rememberPhoto(photo)
    val initials = name.split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }
    val color = AvatarColors[(name.hashCode() and Int.MAX_VALUE) % AvatarColors.size]

    Box(
        modifier = modifier.size(size).clip(CircleShape).background(color),
        contentAlignment = Alignment.Center
    ) {
        if (image != null) {
            Image(image, contentDescription = name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(
                text = initials,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = (size.value * 0.38f).sp
            )
        }
    }
}
