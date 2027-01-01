package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.billing.PaymentHistoryItem
import com.example.billing.PaymentService
import com.example.billing.SubscriptionManager
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentHistoryScreen(
    subscriptionManager: SubscriptionManager,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var history by remember { mutableStateOf<List<PaymentHistoryItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    val paymentService = remember { PaymentService(context) }

    val settingsPrefs = remember { context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE) }
    val userId = remember {
        val email = settingsPrefs.getString("auth_email", "")?.trim()?.lowercase().orEmpty()
        val id = settingsPrefs.getString("user_id", "")?.trim().orEmpty()
        when {
            email.contains("@") -> email
            id.contains("@") -> id.lowercase()
            id.isNotBlank() -> id
            else -> {
                val name = settingsPrefs.getString("user_name", "")?.trim().orEmpty()
                if (name.isNotBlank() && name != "Usuario" && name != "[Usuario Anónimo]") name
                else settingsPrefs.getString("device_promo_id", "")?.trim().takeUnless { it.isNullOrBlank() } ?: "default_user"
            }
        }
    }

    suspend fun loadHistory(notifyChanges: Boolean = false) {
        val result = paymentService.getPaymentHistory(userId)
        val apiHistory = if (result.isSuccess) result.getOrNull() ?: emptyList() else emptyList()

        val localHistory = subscriptionManager.getPaymentRequests().mapNotNull { reqStr ->
            try {
                val parts = reqStr.split("|")
                val method = parts.getOrElse(0) { "MÉTODO DESCONOCIDO" }
                val ref = parts.getOrElse(1) { "SIN REFERENCIA" }
                val statusStr = parts.getOrElse(3) { "PENDIENTE" }

                PaymentHistoryItem(
                    id = ref,
                    amount = 20.0,
                    currency = if (method.contains("Móvil", ignoreCase = true)) "VES" else "USD",
                    method = method,
                    status = when (statusStr) {
                        "APPROVED", "SUCCESS" -> "APPROVED"
                        "DELETE", "REJECTED" -> "REJECTED"
                        else -> "PENDING"
                    },
                    createdAt = "Reciente",
                    reference = ref
                )
            } catch (e: Exception) {
                null
            }
        }

        val mergedHistory = (apiHistory + localHistory).distinctBy { it.reference?.trim().takeUnless { r -> r.isNullOrBlank() } ?: it.id }

        if (notifyChanges) {
            mergedHistory.forEach { newPayment ->
                val oldPayment = history.find { it.id == newPayment.id }
                if (oldPayment != null && oldPayment.status == "PENDING" && newPayment.status != "PENDING") {
                    snackbarHostState.showSnackbar("El pago (${newPayment.reference ?: newPayment.id}) cambió a ${newPayment.status}")
                }
            }
        }

        history = mergedHistory
        isLoading = false
    }

    LaunchedEffect(Unit) {
        loadHistory(notifyChanges = false)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Historial de Pagos",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás", tint = TextPrimary)
                    }
                },
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            isLoading = true
                            loadHistory(notifyChanges = true)
                        }
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualizar", tint = TextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BgPrimary,
                    titleContentColor = TextPrimary,
                    navigationIconContentColor = TextPrimary
                )
            )
        },
        containerColor = BgPrimary,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        when {
            isLoading -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = TextPrimary)
                }
            }
            history.isEmpty() -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.ReceiptLong,
                            contentDescription = null,
                            tint = TextTertiary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Sin pagos registrados",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Cuando realices un pago o reporte del Plan Profesional, aparecerá aquí con su estado en tiempo real.",
                            color = TextSecondary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .padding(padding)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(history, key = { it.id }) { payment ->
                        val statusColor = when (payment.status) {
                            "APPROVED" -> TextPrimary
                            "REJECTED" -> ErrorColor
                            else -> TextSecondary
                        }
                        val statusLabel = when (payment.status) {
                            "APPROVED" -> "APROBADO"
                            "REJECTED" -> "RECHAZADO"
                            else -> "PENDIENTE"
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SurfaceCard)
                                .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = payment.method,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(statusColor.copy(alpha = 0.14f))
                                        .border(1.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = statusLabel,
                                        color = statusColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = NexusMono
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Monto: ${payment.amount} ${payment.currency}",
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            if (!payment.reference.isNullOrBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Ref: ${payment.reference}",
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    fontFamily = NexusMono
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Fecha: ${payment.createdAt}",
                                color = TextTertiary,
                                fontSize = 12.sp
                            )
                            if (payment.status == "APPROVED" || payment.status == "SUCCESS") {
                                Spacer(Modifier.height(10.dp))
                                TextButton(
                                    onClick = {
                                        val ok = sharePaymentReceiptPdf(context, payment, userId)
                                        if (!ok) {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("No se pudo generar el recibo PDF.")
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.textButtonColors(
                                        containerColor = androidx.compose.ui.graphics.Color.White,
                                        contentColor = androidx.compose.ui.graphics.Color.Black
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Recibo PDF", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun sharePaymentReceiptPdf(
    context: Context,
    payment: PaymentHistoryItem,
    userId: String
): Boolean {
    return try {
        val doc = android.graphics.pdf.PdfDocument()
        val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = android.graphics.Paint().apply {
            color = android.graphics.Color.BLACK
            textSize = 24f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val subPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.DKGRAY
            textSize = 12f
            isAntiAlias = true
        }
        val labelPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.GRAY
            textSize = 11f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val valPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.BLACK
            textSize = 13f
            isAntiAlias = true
        }
        val linePaint = android.graphics.Paint().apply {
            color = android.graphics.Color.BLACK
            strokeWidth = 1.5f
        }

        canvas.drawColor(android.graphics.Color.WHITE)
        canvas.drawText("NEXUS STUDIOS", 48f, 70f, titlePaint)
        canvas.drawText("Recibo Oficial de Pago · Plan Profesional", 48f, 94f, subPaint)
        canvas.drawLine(48f, 114f, 547f, 114f, linePaint)

        val rows = listOf(
            "ESTADO" to "APROBADO",
            "REFERENCIA" to (payment.reference ?: payment.id),
            "MÉTODO DE PAGO" to payment.method,
            "MONTO" to "${payment.amount} ${payment.currency}",
            "CLIENTE" to userId,
            "FECHA" to payment.createdAt
        )
        var y = 158f
        for ((k, v) in rows) {
            canvas.drawText(k, 48f, y, labelPaint)
            canvas.drawText(v, 220f, y, valPaint)
            y += 34f
        }

        linePaint.color = android.graphics.Color.LTGRAY
        linePaint.strokeWidth = 1f
        canvas.drawLine(48f, y + 18f, 547f, y + 18f, linePaint)
        canvas.drawText("Documento digital emitido por Nexus Studios · com.nexus.studios", 48f, y + 40f, subPaint)

        doc.finishPage(page)

        val reportsDir = java.io.File(context.cacheDir, "reports").apply { mkdirs() }
        val safeRef = (payment.reference ?: payment.id).replace(Regex("[^A-Za-z0-9\\-_]"), "")
        val outFile = java.io.File(reportsDir, "recibo_${safeRef.ifBlank { "pago" }}.pdf")
        outFile.outputStream().use { doc.writeTo(it) }
        doc.close()

        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            putExtra(android.content.Intent.EXTRA_SUBJECT, "Recibo Nexus Studios - ${payment.reference ?: payment.id}")
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(android.content.Intent.createChooser(shareIntent, "Compartir recibo PDF").apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        true
    } catch (_: Exception) {
        false
    }
}
