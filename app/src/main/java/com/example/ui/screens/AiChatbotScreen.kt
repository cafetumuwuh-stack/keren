package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.scale
import com.example.data.ai.AiPersona
import com.example.data.ai.AttachedDocument
import com.example.data.ai.ChatMessage
import com.example.data.ai.DocumentAttachmentHelper
import com.example.data.ai.SupportedDocumentFormat
import com.example.data.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AiChatbotScreen(
    activeRole: UserRole,
    isOnline: Boolean,
    pendingSyncCount: Int,
    messages: List<ChatMessage>,
    selectedPersona: AiPersona,
    isThinking: Boolean,
    isFirebaseConnected: Boolean,
    onSelectPersona: (AiPersona) -> Unit,
    onSendMessage: (String, Bitmap?, AttachedDocument?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var pendingBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var pendingDocument by remember { mutableStateOf<AttachedDocument?>(null) }
    var selectedDocumentUri by remember { mutableStateOf<Uri?>(null) }
    var isLoadingDocument by remember { mutableStateOf(false) }
    var documentLoadError by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        selectedImageUri = uri
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            documentLoadError = null
            selectedDocumentUri = uri
        }
    }

    LaunchedEffect(selectedImageUri) {
        val uri = selectedImageUri
        if (uri != null) {
            pendingBitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        val source = ImageDecoder.createSource(context.contentResolver, uri)
                        ImageDecoder.decodeBitmap(source)
                    } else {
                        @Suppress("DEPRECATION")
                        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                    }
                    val maxDim = 960
                    if (decoded.width > maxDim || decoded.height > maxDim) {
                        val ratio = maxDim.toFloat() / maxOf(decoded.width, decoded.height)
                        decoded.scale(
                            (decoded.width * ratio).toInt().coerceAtLeast(1),
                            (decoded.height * ratio).toInt().coerceAtLeast(1)
                        )
                    } else {
                        decoded
                    }
                }.getOrNull()
            }
        }
    }

    LaunchedEffect(selectedDocumentUri) {
        val uri = selectedDocumentUri
        if (uri != null) {
            isLoadingDocument = true
            documentLoadError = null
            val result = DocumentAttachmentHelper.loadDocumentFromUri(context, uri)
            isLoadingDocument = false
            result.fold(
                onSuccess = { doc ->
                    pendingDocument = doc
                    documentLoadError = null
                },
                onFailure = { err ->
                    pendingDocument = null
                    documentLoadError = err.localizedMessage ?: "Gagal membaca berkas dokumen."
                    selectedDocumentUri = null
                }
            )
        }
    }

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val quickPrompts = remember(activeRole, pendingDocument != null) {
        if (pendingDocument != null) {
            listOf(
                "Ringkas poin utama dokumen ini",
                "Ekstrak tabel & angka penting dari file",
                "Soroti risiko, selisih, atau anomali",
                "Buat daftar tindak lanjut operasional"
            )
        } else {
            when (activeRole) {
                UserRole.MANAJEMEN -> listOf(
                    "Penjualan hari ini & per pusat pendapatan?",
                    "Stok apa yang menipis & estimasi cup?",
                    "Ringkas omzet per shift dan metode bayar",
                    "Growth bulanan & PO yang menunggu approval"
                )
                UserRole.PERGUDANGAN -> listOf(
                    "Stok apa yang menipis sekarang?",
                    "Cek estimasi cup & nilai equity gudang",
                    "Daftar PO menunggu approval & pengiriman",
                    "Ringkas hasil stock opname terakhir"
                )
                UserRole.KARYAWAN -> listOf(
                    "Penjualan saya hari ini berapa?",
                    "Stok menu apa yang menipis di Bar?",
                    "Cek estimasi cup yang bisa dijual",
                    "Panduan input transaksi GOR & Billiard"
                )
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (isFirebaseConnected) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isOnline) {
                            "Gemini AI • Akses ${activeRole.label} • Mendukung PDF, Word, Excel & PPT"
                        } else {
                            "Offline ($pendingSyncCount antre) • Gemini butuh koneksi untuk merespons"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // Persona Selector
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AiPersona.entries) { persona ->
                FilterChip(
                    selected = selectedPersona == persona,
                    onClick = { onSelectPersona(persona) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(persona.label) }
                )
            }
        }

        // Chat Message Thread
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                val alignment = if (msg.isFromUser) Alignment.CenterEnd else Alignment.CenterStart
                val containerColor = when {
                    msg.isFromUser -> MaterialTheme.colorScheme.primary
                    msg.isError -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surface
                }
                val contentColor = when {
                    msg.isFromUser -> MaterialTheme.colorScheme.onPrimary
                    msg.isError -> MaterialTheme.colorScheme.onErrorContainer
                    else -> MaterialTheme.colorScheme.onSurface
                }

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = alignment
                ) {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = containerColor),
                        border = if (msg.isFromUser) null else BorderStroke(
                            1.dp,
                            if (msg.isError) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.widthIn(max = 340.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            msg.attachedImage?.let { bmp ->
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Lampiran gambar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clip(MaterialTheme.shapes.medium)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            msg.attachedDocName?.let { docName ->
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = if (msg.isFromUser) {
                                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Description,
                                            contentDescription = "Lampiran dokumen",
                                            tint = contentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = docName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = contentColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val formatLabel = msg.attachedDocFormat?.badgeLabel ?: "DOKUMEN"
                                            val sizeLabel = msg.attachedDocSizeBytes?.let {
                                                " • ${DocumentAttachmentHelper.formatFileSize(it)}"
                                            }.orEmpty()
                                            Text(
                                                text = "$formatLabel$sizeLabel",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = contentColor.copy(alpha = 0.8f)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = contentColor
                            )
                            if (msg.isError && !msg.isFromUser) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Gagal memproses AI • Periksa koneksi lalu coba lagi",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            if (isThinking) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 6.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Gemini sedang menganalisis data & dokumen...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Quick Prompt Chips tailored to user's role or pending document
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(quickPrompts) { prompt ->
                AssistChip(
                    onClick = {
                        val docToSend = pendingDocument
                        val imgToSend = pendingBitmap
                        onSendMessage(prompt, imgToSend, docToSend)
                        pendingBitmap = null
                        selectedImageUri = null
                        pendingDocument = null
                        selectedDocumentUri = null
                    },
                    label = { Text(prompt) }
                )
            }
        }

        if (isLoadingDocument) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Membaca & mengekstrak isi dokumen...",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        documentLoadError?.let { errorText ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                ) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { documentLoadError = null },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup pesan galat dokumen",
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        pendingDocument?.let { doc ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = "Dokumen terlampir",
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = doc.fileName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${doc.format.badgeLabel} • ${DocumentAttachmentHelper.formatFileSize(doc.sizeBytes)} • Siap dianalisis",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    IconButton(
                        onClick = {
                            pendingDocument = null
                            selectedDocumentUri = null
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ai_remove_doc_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Hapus lampiran dokumen",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        pendingBitmap?.let { bmp ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(8.dp)
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Foto terlampir",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(MaterialTheme.shapes.small)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Foto nota/rak siap dianalisis",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            pendingBitmap = null
                            selectedImageUri = null
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Hapus lampiran")
                    }
                }
            }
        }

        Surface(
            tonalElevation = 3.dp,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_attach_image_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = "Lampirkan foto nota atau rak"
                    )
                }

                IconButton(
                    onClick = {
                        documentPickerLauncher.launch(SupportedDocumentFormat.supportedMimeTypes)
                    },
                    enabled = !isLoadingDocument && !isThinking,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_attach_doc_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = "Unggah dokumen PDF, Word, Excel, atau PowerPoint",
                        tint = if (pendingDocument != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Tanya stok, omzet, atau analisis file...") },
                    maxLines = 3,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_chat_input")
                )

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = {
                        onSendMessage(inputText, pendingBitmap, pendingDocument)
                        inputText = ""
                        pendingBitmap = null
                        selectedImageUri = null
                        pendingDocument = null
                        selectedDocumentUri = null
                    },
                    enabled = !isThinking && !isLoadingDocument && (
                        inputText.isNotBlank() || pendingBitmap != null || pendingDocument != null
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Kirim pesan",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
