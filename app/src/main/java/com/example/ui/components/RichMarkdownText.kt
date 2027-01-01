package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.imageLoader
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

@Composable
fun RichMarkdownText(
    text: String,
    textStyle: TextStyle,
    textColor: Color,
    onReplyWithImage: (String) -> Unit
) {
    val context = LocalContext.current
    val imageRegex = Regex("!\\[(.*?)]\\((.*?)\\)")
    val matches = imageRegex.findAll(text).toList()

    if (matches.isEmpty()) {
        FormattedMarkdownBlock(text = text, textStyle = textStyle, textColor = textColor)
        return
    }

    var selectedImageUrl by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxWidth()) {
        var lastIndex = 0
        for (match in matches) {
            val beforeText = text.substring(lastIndex, match.range.first)
            if (beforeText.isNotEmpty()) {
                FormattedMarkdownBlock(text = beforeText, textStyle = textStyle, textColor = textColor)
            }

            val imageUrl = match.groupValues[2]
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { selectedImageUrl = imageUrl }
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(imageUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = match.groupValues[1],
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            lastIndex = match.range.last + 1
        }
        val remainingText = text.substring(lastIndex)
        if (remainingText.isNotEmpty()) {
            FormattedMarkdownBlock(text = remainingText, textStyle = textStyle, textColor = textColor)
        }
    }

    selectedImageUrl?.let { url ->
        ImageGalleryDialog(
            imageUrl = url,
            onDismiss = { selectedImageUrl = null },
            onSave = { saveImageToGallery(context, url) },
            onReply = { localUriString -> 
                selectedImageUrl = null
                onReplyWithImage(localUriString)
            }
        )
    }
}

@Composable
fun ImageGalleryDialog(
    imageUrl: String,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onReply: (String) -> Unit
) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.9f))
        ) {
            AsyncImage(
                model = imageUrl,
                contentDescription = "Expanded Image",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )

            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White)
                }
                Row {
                    IconButton(onClick = onSave) {
                        Icon(Icons.Default.Download, contentDescription = "Guardar", tint = Color.White)
                    }
                    IconButton(onClick = {
                        val imageLoader = context.imageLoader
                        val request = ImageRequest.Builder(context)
                            .data(imageUrl)
                            .build()
                    
                        kotlinx.coroutines.GlobalScope.launch {
                            try {
                                val result = (imageLoader.execute(request) as coil.request.SuccessResult).drawable
                                val bitmap = (result as android.graphics.drawable.BitmapDrawable).bitmap
                                val file = File(context.cacheDir, "reply_img_${System.currentTimeMillis()}.png")
                                file.outputStream().use { out ->
                                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                                }
                                kotlinx.coroutines.Dispatchers.Main.let {
                                    onReply(Uri.fromFile(file).toString())
                                    onDismiss()
                                }
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }
                    }) {
                        Icon(Icons.Default.Reply, contentDescription = "Usar en chat", tint = Color.White)
                    }
                }
            }
        }
    }
}

fun saveImageToGallery(context: Context, url: String) {
    // In a real implementation this would fetch via Coil and save to MediaStore.
    // For this prompt's scope, we use a coroutine to fetch and save.
    val imageLoader = context.imageLoader
    val request = ImageRequest.Builder(context)
        .data(url)
        .build()

    kotlinx.coroutines.GlobalScope.launch {
        try {
            val result = (imageLoader.execute(request) as coil.request.SuccessResult).drawable
            val bitmap = (result as android.graphics.drawable.BitmapDrawable).bitmap
            val filename = "Nexus-Gen-${System.currentTimeMillis()}.png"
            
            val contentValues = android.content.ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Nexus")
            }
            
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                kotlinx.coroutines.Dispatchers.Main.let {
                    // Switch to main to toast
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

@Composable
private fun FormattedMarkdownBlock(
    text: String,
    textStyle: TextStyle,
    textColor: Color
) {
    val lines = remember(text) {
        text.split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "---" && it != "***" }
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        lines.forEach { rawLine ->
            when {
                rawLine.startsWith("#") -> {
                    val heading = rawLine.trimStart('#').trim()
                    Text(
                        text = buildInlineMarkdownAnnotated(heading, Color.White),
                        style = textStyle.copy(
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            color = Color.White
                        ),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                rawLine.startsWith("- ") || rawLine.startsWith("* ") || rawLine.startsWith("• ") -> {
                    val body = rawLine.drop(2).trim()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "•",
                            style = textStyle.copy(
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                color = Color.White
                            )
                        )
                        Text(
                            text = buildInlineMarkdownAnnotated(body, textColor),
                            style = textStyle,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                else -> {
                    Text(
                        text = buildInlineMarkdownAnnotated(rawLine, textColor),
                        style = textStyle
                    )
                }
            }
        }
    }
}

private fun buildInlineMarkdownAnnotated(
    line: String,
    baseColor: Color
): androidx.compose.ui.text.AnnotatedString {
    return androidx.compose.ui.text.buildAnnotatedString {
        var i = 0
        val n = line.length
        while (i < n) {
            if (i + 1 < n && line[i] == '*' && line[i + 1] == '*') {
                val close = line.indexOf("**", startIndex = i + 2)
                if (close > i + 2) {
                    pushStyle(
                        androidx.compose.ui.text.SpanStyle(
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            color = Color.White
                        )
                    )
                    append(line.substring(i + 2, close))
                    pop()
                    i = close + 2
                    continue
                }
            }
            if (line[i] == '*') {
                val close = line.indexOf('*', startIndex = i + 1)
                if (close > i + 1) {
                    pushStyle(
                        androidx.compose.ui.text.SpanStyle(
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            color = baseColor
                        )
                    )
                    append(line.substring(i + 1, close))
                    pop()
                    i = close + 1
                    continue
                }
            }
            pushStyle(androidx.compose.ui.text.SpanStyle(color = baseColor))
            append(line[i])
            pop()
            i++
        }
    }
}
