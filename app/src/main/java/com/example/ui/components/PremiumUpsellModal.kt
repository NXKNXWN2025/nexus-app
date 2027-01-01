package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.billing.PaymentService
import com.example.billing.SubscriptionManager
import com.example.billing.PaymentHistoryItem
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

fun resizeBitmap(source: Bitmap, maxLength: Int): Bitmap {
    val srcWidth = source.width
    val srcHeight = source.height
    val ratio = srcWidth.toFloat() / srcHeight.toFloat()
    
    var newWidth = srcWidth
    var newHeight = srcHeight
    
    if (srcWidth > maxLength || srcHeight > maxLength) {
        if (ratio > 1) {
            newWidth = maxLength
            newHeight = (maxLength / ratio).toInt()
        } else {
            newHeight = maxLength
            newWidth = (maxLength * ratio).toInt()
        }
    }
    return Bitmap.createScaledBitmap(source, newWidth, newHeight, true)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PremiumUpsellModal(
    subscriptionManager: SubscriptionManager,
    euroRate: Double?,
    onDismiss: () -> Unit,
    onPaymentSuccess: (String) -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf("BINANCE") } // "BINANCE" or "PAGOMOVIL"
    var activeBankSelection by remember { mutableStateOf("Bancaribe") } // "Bancaribe" (0114)
    
    // Pago Movil Fields
    var referenceDigits by remember { mutableStateOf("") }
    var phonePrefix by remember { mutableStateOf("0414") }
    var phoneSuffix by remember { mutableStateOf("") }
    var bankCode by remember { mutableStateOf("") }
    
    // Binance payload Fields
    var binanceTxIdOrLink by remember { mutableStateOf("") }
    
    var bankExpanded by remember { mutableStateOf(false) }
    var prefixExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    

    // Upload attachment states
    var paymentScreenshotBase64 by remember { mutableStateOf<String?>(null) }
    var paymentScreenshotBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var paymentScreenshotUri by remember { mutableStateOf<Uri?>(null) }

    val banks = listOf(
        "100% Banco (0156)", "Bancamiga (0172)", "Bancaribe (0114)", "Banco Activo (0171)",
        "Banco Agrícola (0166)", "Banco Bicentenario (0175)", "Banco Caroní (0128)",
        "Banco de Venezuela (0102)", "Banco del Tesoro (0163)", "Banco Exterior (0115)",
        "Banco Plaza (0138)", "Banco Sofitasa (0137)", "Banco Venezolano Crédito (0104)",
        "Bancrecer (0168)", "Banesco (0134)", "BANFANB (0177)", "Banplus (0174)",
        "BNC (0191)", "Del Sur (0157)", "Fondo Común (0151)", "Mercantil (0105)",
        "Mi Banco (0169)", "Provincial (0108)"
    )
    val filteredBanks = banks.filter { it.contains(searchQuery, ignoreCase = true) }
    val prefixes = listOf("0414", "0424", "0412", "0416", "0426", "0212")

    val paymentService = remember { PaymentService(context) }
    val scope = rememberCoroutineScope()

    var isProcessing by remember { mutableStateOf(false) }
    
    // Real-time verification state
    var isVerifying by remember { mutableStateOf(false) }
    var verificationStatus by remember { mutableStateOf("IDLE") } // "IDLE", "CHECKING", "SUCCESSFUL", "FAILED", "PENDING_MANUAL"
    var verificationRef by remember { mutableStateOf("") }
    var verificationMethod by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf("") }
    var pollingCountdown by remember { mutableStateOf(15) }

    val settingsPrefs = remember { context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE) }
    val finalUserId = remember {
        val id = settingsPrefs.getString("user_id", "")?.trim().orEmpty()
        if (id.isNotBlank()) id else {
            val name = settingsPrefs.getString("user_name", "")?.trim().orEmpty()
            val surname = settingsPrefs.getString("user_surname", "")?.trim().orEmpty()
            val combined = listOf(name, surname).filter { it.isNotBlank() }.joinToString(" ").trim()
            if (combined.isNotBlank() && combined != "Usuario" && combined != "[Usuario Anónimo]") {
                combined
            } else {
                settingsPrefs.getString("device_promo_id", null)?.takeIf { it.isNotBlank() } ?: run {
                    val created = "android_${java.util.UUID.randomUUID().toString().take(10)}"
                    settingsPrefs.edit().putString("device_promo_id", created).apply()
                    created
                }
            }
        }
    }

    // Reset screenshot on tab change
    LaunchedEffect(activeTab) {
        paymentScreenshotBase64 = null
        paymentScreenshotBitmap = null
        paymentScreenshotUri = null
    }

    // Photo picker callback launcher
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            try {
                val inputStream = context.contentResolver.openInputStream(it)
                val bitmap = BitmapFactory.decodeStream(inputStream)
                inputStream?.close()
                
                if (bitmap != null) {
                    val resizedBitmap = resizeBitmap(bitmap, 800)
                    val byteArrayOutputStream = ByteArrayOutputStream()
                    resizedBitmap.compress(Bitmap.CompressFormat.JPEG, 75, byteArrayOutputStream)
                    val byteArray = byteArrayOutputStream.toByteArray()
                    val base64String = Base64.encodeToString(byteArray, Base64.DEFAULT)
                    
                    paymentScreenshotBase64 = base64String
                    paymentScreenshotBitmap = resizedBitmap
                    
                    // Save to local cache for sharing
                    try {
                        val reportsDir = java.io.File(context.cacheDir, "reports")
                        if (!reportsDir.exists()) reportsDir.mkdirs()
                        val file = java.io.File(reportsDir, "report_${System.currentTimeMillis()}.jpg")
                        val fos = java.io.FileOutputStream(file)
                        resizedBitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos)
                        fos.flush()
                        fos.close()
                        
                        paymentScreenshotUri = androidx.core.content.FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        )
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                    
                    Toast.makeText(context, "Captura agregada con éxito", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Error al procesar la imagen: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val reportPaymentViaWhatsApp = { paymentId: String, description: String ->
        val message = "Hola, he realizado un pago de $description. ID de pedido: $paymentId. Adjunto el comprobante de pago para su verificación y activación del Plan Profesional de Nexus."
        
        // Auto-copy to clipboard first so they have it no matter what is installed
        try {
            val clipboardManager = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
            if (clipboardManager != null) {
                val clip = android.content.ClipData.newPlainText("Mensaje de Pago", message)
                clipboardManager.setPrimaryClip(clip)
            }
        } catch (clipEx: Exception) {
            clipEx.printStackTrace()
        }

        try {
            val intent = if (paymentScreenshotUri != null) {
                // Share both Image and Text via ACTION_SEND
                Intent(Intent.ACTION_SEND).apply {
                    type = "image/*"
                    putExtra(Intent.EXTRA_STREAM, paymentScreenshotUri)
                    putExtra(Intent.EXTRA_TEXT, message)
                    putExtra("jid", "584124912534@s.whatsapp.net") // Specific contact shortcut (sometimes works)
                    setPackage("com.whatsapp")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                val whatsappUrl = "https://wa.me/584124912534?text=${Uri.encode(message)}"
                Intent(Intent.ACTION_VIEW, Uri.parse(whatsappUrl))
            }
            context.startActivity(intent)
            Toast.makeText(context, "Abriendo WhatsApp. Por favor ADJUNTE EL MENSAJE Y LA CAPTURA si no aparecen automáticamente.", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            e.printStackTrace()
            // Fallback for when WhatsApp is not installed or ACTION_SEND package not found
            try {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/*"
                    putExtra(Intent.EXTRA_STREAM, paymentScreenshotUri)
                    putExtra(Intent.EXTRA_TEXT, message)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Enviar reporte vía..."))
            } catch (ex2: Exception) {
                Toast.makeText(context, "No se pudo abrir WhatsApp. Escribe al +58 412-4912534 y adjunta tu captura.", Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(isVerifying, verificationStatus) {
        if (isVerifying && verificationStatus == "CHECKING") {
            var attempts = 15
            while (attempts > 0 && verificationStatus == "CHECKING") {
                kotlinx.coroutines.delay(3000)
                try {
                    val result = paymentService.getPaymentHistory(finalUserId)
                    if (result.isSuccess) {
                        val history: List<PaymentHistoryItem> = result.getOrNull() ?: emptyList()
                        Log.d("PaymentPolling", "Fetched history size: ${history.count()} for $finalUserId. Searching reference: $verificationRef")
                        val matchedPayment = history.find { item: PaymentHistoryItem ->
                            if (verificationId.isNotBlank()) {
                                item.id == verificationId
                            } else {
                                item.reference == verificationRef || (verificationRef.length >= 6 && item.reference?.endsWith(verificationRef) == true)
                            }
                        }
                        
                        if (matchedPayment != null) {
                            Log.d("PaymentPolling", "Found matched payment: status=${matchedPayment.status}")
                            if (matchedPayment.status == "APPROVED") {
                                // Sincronizar ANTES de cambiar el estado: el cambio de estado reinicia este efecto y cancelaría la sincronización
                                subscriptionManager.syncWithSupabase()
                                onPaymentSuccess("¡Pago verificado! Tu Plan Profesional está activo.")
                                verificationStatus = "SUCCESSFUL"
                                break
                            } else if (matchedPayment.status == "REJECTED") {
                                verificationStatus = "FAILED"
                                break
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("PaymentPolling", "Error polling payment status", e)
                }
                attempts--
                pollingCountdown = attempts
            }
            if (verificationStatus == "CHECKING") {
                verificationStatus = "PENDING_MANUAL"
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF0A0A0A),
            modifier = Modifier
                .padding(vertical = 12.dp, horizontal = 4.dp)
                .fillMaxWidth()
                .border(1.dp, Color(0xFF262626), RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isVerifying) {
                    // -------------------------------------------------------------------------
                    // VERIFICATION LOADER SCREEN (Monochrome)
                    // -------------------------------------------------------------------------
                    Text(
                        text = "Verificando Transacción",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Procesando pago seguro bajo confirmación",
                        color = Color(0xFF8E8E93),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(24.dp))

                    Box(
                        modifier = Modifier
                            .size(90.dp)
                            .background(Color(0xFF141414), shape = RoundedCornerShape(45.dp))
                            .border(1.dp, Color(0xFF2E2E2E), RoundedCornerShape(45.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (verificationStatus == "CHECKING") {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(40.dp),
                                strokeWidth = 3.dp
                            )
                        } else {
                            Text(
                                text = when (verificationStatus) {
                                    "SUCCESSFUL" -> "APROBADO"
                                    "FAILED" -> "RECHAZADO"
                                    "PENDING_MANUAL" -> "COLA"
                                    else -> "..."
                                },
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF141414)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFF222222), RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = when (verificationStatus) {
                                    "CHECKING" -> {
                                        if (verificationMethod == "Binance Pay") "VERIFICANDO PAGO EN TIEMPO REAL"
                                        else "CONSULTANDO SERVIDORES Y BOT"
                                    }
                                    "SUCCESSFUL" -> "PAGO VERIFICADO Y ACTIVADO"
                                    "FAILED" -> "REPORTE RECHAZADO"
                                    "PENDING_MANUAL" -> {
                                        if (verificationMethod == "Binance Pay") "VERIFICACIÓN EN COLA"
                                        else "APROBACIÓN EN COLA"
                                    }
                                    else -> "PROCESANDO"
                                },
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                            Text(
                                text = when (verificationStatus) {
                                    "CHECKING" -> {
                                        if (verificationMethod == "Binance Pay") "Esperando la confirmación de la plataforma de pagos de Binance Pay. El sistema verifica tu ID en tiempo real."
                                        else "El reporte de pago con su captura ha sido enviado al bot administrador. El administrador está inspeccionando la transacción en este instante."
                                    }
                                    "SUCCESSFUL" -> "Suscripción Profesional activada exitosamente por los siguientes 30 días. Tu cuenta ha sido acreditada."
                                    "FAILED" -> {
                                        if (verificationMethod == "Binance Pay") "El pago no pudo ser confirmado o fue rechazado. Por favor, asegúrate de completar el pago en Binance Pay e inténtalo nuevamente."
                                        else "El administrador ha rechazado la transacción. Por favor, verifica el número de referencia, la captura de pantalla adjunta e inténtalo nuevamente."
                                    }
                                    "PENDING_MANUAL" -> {
                                        if (verificationMethod == "Binance Pay") "La red está procesando el reporte. Si ya pagaste en Binance Pay, tu membresía se habilitará tan pronto como finalice la confirmación automática de la transacción."
                                        else "La red se encuentra procesando tu reporte en cola. No te preocupes, el administrador recibirá la notificación en su dispositivo y validará tu acceso a la brevedad."
                                    }
                                    else -> ""
                                },
                                color = Color(0xFFE5E5EA),
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F0F0F)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFF222222), RoundedCornerShape(10.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            val payLang = com.example.ui.i18n.LocalNexusStrings.current.langCode
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(com.example.ui.i18n.tr(payLang, "Método de pago", "Payment method", "Zahlungsmethode", "Moyen de paiement", "Método de pagamento", "Metodo di pagamento"), color = Color(0xFF8E8E93), fontSize = 11.sp)
                                Text(verificationMethod, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(com.example.ui.i18n.tr(payLang, "Referencia asignada", "Reference", "Referenz", "Référence", "Referência", "Riferimento"), color = Color(0xFF8E8E93), fontSize = 11.sp)
                                Text(
                                    text = if (verificationRef.isNotBlank()) verificationRef else com.example.ui.i18n.tr(payLang, "En espera", "Pending", "Ausstehend", "En attente", "Aguardando", "In attesa"),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(com.example.ui.i18n.tr(payLang, "Importe total", "Total amount", "Gesamtbetrag", "Montant total", "Valor total", "Importo totale"), color = Color(0xFF8E8E93), fontSize = 11.sp)
                                Text(
                                    text = if (verificationMethod == "Pago Móvil") {
                                        val amt = if (euroRate != null) 20.0 * euroRate else 800.0
                                        String.format("%.2f Bs.", amt)
                                    } else {
                                        "20.00 USDT"
                                    },
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (verificationStatus == "CHECKING") {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                            }
                        } else {
                            if (verificationStatus == "SUCCESSFUL") {
                                Button(
                                    onClick = onDismiss,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Comenzar ahora", "Get started", "Jetzt starten", "Commencer", "Começar agora", "Inizia ora"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            } else {
                                Button(
                                    onClick = {
                                        isVerifying = false
                                        verificationStatus = "IDLE"
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF111111)),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Regresar", "Back", "Zurück", "Retour", "Voltar", "Indietro"), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }

                                Button(
                                    onClick = onDismiss,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Cerrar", "Close", "Schließen", "Fermer", "Fechar", "Chiudi"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }



                } else {
                    // -------------------------------------------------------------------------
                    // STANDARD MODAL SELECTION & INTERFACE Flow (TAB SEPARATED DIRECT VIEW)
                    // -------------------------------------------------------------------------
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(Color(0xFF141414), shape = RoundedCornerShape(28.dp))
                            .border(1.dp, Color(0xFF222222), RoundedCornerShape(28.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "PRO",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    Text(
                        text = "Plan Profesional",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Acceso completo al Espacio Profesional, escalas oficiales y gestión clínica.",
                        color = Color(0xFF8E8E93),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))

                    // Plan pricing block
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF141414)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFF222222), RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Suscripción Mensual",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    text = "Acceso por 30 días · Renovación manual",
                                    color = Color(0xFF8E8E93),
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "$20.00 USD",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                if (euroRate != null) {
                                    Text(
                                        text = String.format("%.2f Bs. (Euro BCV)", 20.0 * euroRate),
                                        color = Color(0xFF8E8E93),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // ----------------------------------------------------
                    // SEPARATION TABS (Binance Pay on one, Pago Móvil on other)
                    // ----------------------------------------------------
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF141414), RoundedCornerShape(10.dp))
                            .border(1.dp, Color(0xFF222222), RoundedCornerShape(10.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val isBinance = activeTab == "BINANCE"
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(
                                    if (isBinance) Color.White else Color.Transparent, 
                                    RoundedCornerShape(8.dp)
                                )
                                .border(
                                    if (isBinance) 1.dp else 0.dp, 
                                    if (isBinance) Color.White else Color.Transparent,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { activeTab = "BINANCE" }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Binance Pay", 
                                color = if (isBinance) Color.Black else Color(0xFF8E8E93), 
                                fontSize = 12.sp, 
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(
                                    if (!isBinance) Color.White else Color.Transparent, 
                                    RoundedCornerShape(8.dp)
                                )
                                .border(
                                    if (!isBinance) 1.dp else 0.dp, 
                                    if (!isBinance) Color.White else Color.Transparent,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { activeTab = "PAGOMOVIL" }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Pago Móvil", 
                                color = if (!isBinance) Color.Black else Color(0xFF8E8E93), 
                                fontSize = 12.sp, 
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    if (activeTab == "BINANCE") {
                        // =========================================================================
                        // BINANCE PAY SYSTEM TAB (MANUAL REPORTING WITH COPYABLE ACTIONS)
                        // =========================================================================
                        // QR limpio de Binance Pay (solo QR + icono Binance)
                        Text(
                            text = "Escanea con Binance Pay",
                            color = Color(0xFF8E8E93),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )

                        Box(
                            modifier = Modifier
                                .size(220.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White)
                                .padding(10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.qr_binance_pay),
                                contentDescription = "QR Binance Pay",
                                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Resumen compacto: monto exacto + ID copiable (alineado limpio)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF141414))
                                .border(1.dp, Color(0xFF242424), RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Monto exacto", "Exact amount", "Exakter Betrag", "Montant exact", "Valor exato", "Importo esatto"), color = Color(0xFF8E8E93), fontSize = 11.sp)
                                Text("20.00 USDT", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text("Binance Pay · ID 1141200812", color = Color(0xFF8E8E93), fontSize = 11.sp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF242424))
                                    .clickable {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Binance Pay ID", "1141200812"))
                                        Toast.makeText(context, "ID: 1141200812", Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Copiar ID", "Copy ID", "ID kopieren", "Copier ID", "Copiar ID", "Copia ID"),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "CONFIRMAR PAGO", "CONFIRM PAYMENT", "ZAHLUNG BESTÄTIGEN", "CONFIRMER LE PAIEMENT", "CONFIRMAR PAGAMENTO", "CONFERMA PAGAMENTO"),
                            color = Color(0xFF8E8E93),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.align(Alignment.Start).padding(bottom = 8.dp)
                        )

                        OutlinedTextField(
                            value = binanceTxIdOrLink,
                            onValueChange = { binanceTxIdOrLink = it },
                            label = { Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "ID de orden / TXID de Binance", "Binance Order ID / TXID", "Binance Bestell-ID / TXID", "ID de commande / TXID Binance", "ID do pedido / TXID Binance", "ID ordine / TXID Binance"), fontSize = 12.sp, color = Color(0xFF8E8E93)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 13.sp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.White,
                                unfocusedBorderColor = Color(0xFF262626),
                                focusedContainerColor = Color(0xFF141414),
                                unfocusedContainerColor = Color(0xFF141414),
                                cursorColor = Color.White,
                                focusedLabelColor = Color.White,
                                unfocusedLabelColor = Color(0xFF8E8E93)
                            )
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Button(
                            onClick = {
                                if (binanceTxIdOrLink.isBlank()) {
                                    Toast.makeText(context, "Ingresa el ID de orden o TXID de Binance Pay", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                isProcessing = true
                                scope.launch {
                                    val referenceValue = binanceTxIdOrLink.trim()
                                    val binancePaymentId = "USDT-${System.currentTimeMillis().toString().takeLast(4)}-${(1000..9999).random()}"

                                    subscriptionManager.savePaymentRequest(
                                        method = "Binance Pay",
                                        referenceDigits = referenceValue,
                                        phone = "Binance Pay",
                                        bank = "Binance Pay",
                                        amount = "20.00 USDT",
                                        userId = finalUserId,
                                        screenshotBase64 = null
                                    )
                                    val result = paymentService.reportManualPayment(
                                        userId = finalUserId,
                                        amount = 20.0,
                                        reference = referenceValue,
                                        phone = "BinancePay",
                                        bank = "Binance Pay",
                                        paymentMethod = "BINANCE_PAY",
                                        receiptImg = null
                                    )

                                    isProcessing = false
                                    if (result.isSuccess) {
                                        val resp = result.getOrNull()
                                        verificationRef = referenceValue
                                        verificationId = resp?.paymentId ?: binancePaymentId
                                        verificationMethod = "Binance Pay"
                                        isVerifying = true
                                        if (resp?.autoApproved == true || resp?.premiumActivated == true || resp?.status == "SUCCESS") {
                                            verificationStatus = "SUCCESSFUL"
                                            subscriptionManager.syncWithSupabase()
                                            onPaymentSuccess("¡Pago verificado! Tu Plan Profesional está activo.")
                                        } else {
                                            verificationStatus = "CHECKING"
                                            onPaymentSuccess("Pago reportado. Verificando automáticamente con Binance Pay...")
                                        }
                                    } else {
                                        val err = result.exceptionOrNull()?.message ?: "No se pudo conectar con el servidor de pagos."
                                        Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            enabled = !isProcessing,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black,
                                disabledContainerColor = Color(0xFF141414),
                                disabledContentColor = Color(0xFF8E8E93)
                            )
                        ) {
                            if (isProcessing) {
                                CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(20.dp))
                            } else {
                                Text(
                                    text = "Reportar Pago por Binance", 
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    } else {
                        // =========================================================================
                        // PAGO MÓVIL REPORT SYSTEM TAB
                        // =========================================================================
                        
                        // QR limpio de Pago Móvil Bancaribe + monto automático a tasa Euro BCV
                        val destBankCode = "0114"
                        val amountBs = if (euroRate != null) 20.0 * euroRate else 800.0
                        val rawAmountBs = String.format("%.2f", amountBs).replace(",", ".")
                        val targetLabelAmount = String.format("%.2f Bs.", amountBs)

                        Text(
                            text = "Escanea con Pago Móvil · Bancaribe",
                            color = Color(0xFF8E8E93),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )

                        Box(
                            modifier = Modifier
                                .size(220.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White)
                                .padding(10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.qr_bancaribe_pagomovil),
                                contentDescription = "QR Pago Móvil Bancaribe",
                                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Monto automático a tasa Euro BCV (alineación limpia)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF141414))
                                .border(1.dp, Color(0xFF242424), RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Monto exacto (Euro BCV)", "Exact amount (Euro BCV)", "Betrag (Euro BCV)", "Montant exact (Euro BCV)", "Valor exato (Euro BCV)", "Importo esatto (Euro BCV)"), color = Color(0xFF8E8E93), fontSize = 11.sp)
                                Text(targetLabelAmount, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text("Bancaribe (0114) · Pago Móvil", color = Color(0xFF8E8E93), fontSize = 11.sp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF242424))
                                    .clickable {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Monto Bs", rawAmountBs))
                                        Toast.makeText(context, "$rawAmountBs Bs.", Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Copiar", "Copy", "Kopieren", "Copier", "Copiar", "Copia"),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Reportar pago (diseño limpio y ordenado)
                        Text(
                            text = com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "CONFIRMAR PAGO MÓVIL", "CONFIRM PAGO MÓVIL", "PAGO MÓVIL BESTÄTIGEN", "CONFIRMER PAGO MÓVIL", "CONFIRMAR PAGO MÓVIL", "CONFERMA PAGO MÓVIL"),
                            color = Color(0xFF8E8E93),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.align(Alignment.Start).padding(bottom = 10.dp)
                        )

                        // Selector de banco emisor
                        ExposedDropdownMenuBox(
                            expanded = bankExpanded,
                            onExpandedChange = { bankExpanded = !bankExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = if (bankExpanded) searchQuery else bankCode,
                                onValueChange = { searchQuery = it },
                                readOnly = !bankExpanded,
                                singleLine = true,
                                label = { Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Banco desde el que pagaste", "Bank you paid from", "Quellbank", "Banque émettrice", "Banco de origem", "Banca emittente"), fontSize = 12.sp, color = Color(0xFF8E8E93)) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = bankExpanded) },
                                modifier = Modifier.fillMaxWidth().menuAnchor(),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = Color.White,
                                    unfocusedBorderColor = Color(0xFF262626),
                                    focusedContainerColor = Color(0xFF141414),
                                    unfocusedContainerColor = Color(0xFF141414)
                                )
                            )
                            ExposedDropdownMenu(
                                expanded = bankExpanded,
                                onDismissRequest = { bankExpanded = false },
                                modifier = Modifier.background(Color(0xFF1E1E1E))
                            ) {
                                filteredBanks.forEach { selectionOption ->
                                    DropdownMenuItem(
                                        text = { Text(selectionOption, color = Color.White, fontSize = 13.sp) },
                                        onClick = {
                                            bankCode = selectionOption
                                            searchQuery = ""
                                            bankExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Un solo campo limpio de teléfono completo (11 dígitos, sin prefijo aplastado)
                        var fullSenderPhone by remember { mutableStateOf(if (phoneSuffix.isNotBlank()) "$phonePrefix$phoneSuffix" else "") }
                        OutlinedTextField(
                            value = fullSenderPhone,
                            onValueChange = { input ->
                                val digits = input.filter { it.isDigit() }.take(11)
                                fullSenderPhone = digits
                                if (digits.length >= 4) {
                                    phonePrefix = digits.take(4)
                                    phoneSuffix = digits.drop(4)
                                } else {
                                    phonePrefix = digits
                                    phoneSuffix = ""
                                }
                            },
                            singleLine = true,
                            label = { Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Teléfono emisor (ej. 04141234567)", "Sender phone (e.g. 04141234567)", "Absendertelefon (z.B. 04141234567)", "Téléphone émetteur", "Telefone emissor", "Telefono mittente"), fontSize = 12.sp, color = Color(0xFF8E8E93)) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color.White,
                                unfocusedBorderColor = Color(0xFF262626),
                                focusedContainerColor = Color(0xFF141414),
                                unfocusedContainerColor = Color(0xFF141414)
                            )
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Número de referencia
                        OutlinedTextField(
                            value = referenceDigits,
                            onValueChange = { referenceDigits = it.filter { char -> char.isDigit() }.take(14) },
                            singleLine = true,
                            label = { Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Número de referencia", "Reference number", "Referenznummer", "Numéro de référence", "Número de referência", "Numero riferimento"), fontSize = 12.sp, color = Color(0xFF8E8E93)) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color.White,
                                unfocusedBorderColor = Color(0xFF262626),
                                focusedContainerColor = Color(0xFF141414),
                                unfocusedContainerColor = Color(0xFF141414)
                            )
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        val phoneNumber = "$phonePrefix$phoneSuffix"
                        Button(
                            onClick = {
                                if (bankCode.isBlank() || phoneSuffix.length != 7 || referenceDigits.isBlank()) {
                                    Toast.makeText(context, "Completa banco, teléfono (11 dígitos) y referencia", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }

                                isProcessing = true
                                scope.launch {
                                    subscriptionManager.savePaymentRequest(
                                        method = "Pago Móvil",
                                        referenceDigits = referenceDigits,
                                        phone = "$phonePrefix-$phoneSuffix",
                                        bank = bankCode,
                                        amount = targetLabelAmount,
                                        userId = finalUserId,
                                        screenshotBase64 = null
                                    )
                                    val result = paymentService.reportManualPayment(
                                        userId = finalUserId,
                                        amount = amountBs,
                                        reference = referenceDigits,
                                        phone = phoneNumber,
                                        bank = bankCode,
                                        paymentMethod = "PAGOMOVIL_MANUAL",
                                        receiptImg = null
                                    )
                                    isProcessing = false

                                    if (result.isSuccess) {
                                        val resp = result.getOrNull()
                                        verificationRef = referenceDigits
                                        verificationId = resp?.paymentId.orEmpty()
                                        verificationMethod = "Pago Móvil"
                                        isVerifying = true
                                        if (resp?.autoApproved == true || resp?.premiumActivated == true || resp?.status == "SUCCESS") {
                                            verificationStatus = "SUCCESSFUL"
                                            subscriptionManager.syncWithSupabase()
                                            onPaymentSuccess("¡Pago Móvil verificado al instante! Plan Profesional activo.")
                                        } else {
                                            verificationStatus = "CHECKING"
                                            onPaymentSuccess("Pago Móvil reportado. Validando automáticamente con Bancaribe...")
                                        }
                                    } else {
                                        val err = result.exceptionOrNull()?.message ?: "No se pudo enviar el reporte. Revisa tu conexión."
                                        Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            enabled = !isProcessing,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                disabledContainerColor = Color(0xFF141414),
                                contentColor = Color.Black,
                                disabledContentColor = Color(0xFF8E8E93)
                            )
                        ) {
                            if (isProcessing) {
                                CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(20.dp))
                            } else {
                                Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Reportar y activar Pago Móvil", "Submit & activate Pago Móvil", "Melden & aktivieren", "Signaler et activer", "Enviar e ativar", "Invia e attiva"), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    TextButton(onClick = onDismiss, modifier = Modifier.wrapContentSize()) {
                        Text(com.example.ui.i18n.tr(com.example.ui.i18n.LocalNexusStrings.current.langCode, "Cerrar portal de pagos", "Close payment portal", "Zahlungsportal schließen", "Fermer le portail", "Fechar portal de pagamentos", "Chiudi portale pagamenti"), color = Color(0xFF8E8E93), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun PagoMovilQrCode(
    bankCode: String,
    modifier: Modifier = Modifier
) {
    val isMercantil = bankCode == "0105"
    val payload = if (isMercantil) {
        "0105;04244993344;V32349107"
    } else {
        "0114;04244993344;V32349107"
    }
    
    val qrImageBitmap = remember(payload) {
        try {
            val writer = QRCodeWriter()
            val bitMatrix = writer.encode(payload, BarcodeFormat.QR_CODE, 200, 200)
            val width = bitMatrix.width
            val height = bitMatrix.height
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
            for (x in 0 until width) {
                for (y in 0 until height) {
                    bitmap.setPixel(
                        x, 
                        y, 
                        if (bitMatrix.get(x, y)) android.graphics.Color.WHITE else android.graphics.Color.BLACK
                     )
                }
            }
            bitmap.asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
    
    Box(
        modifier = modifier
            .background(Color.Black, shape = RoundedCornerShape(8.dp))
            .border(1.dp, Color(0xFF222222), RoundedCornerShape(8.dp))
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        if (qrImageBitmap != null) {
            Image(
                bitmap = qrImageBitmap,
                contentDescription = "Código QR para Pago Móvil",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF141414)),
                contentAlignment = Alignment.Center
            ) {
                Text("QR", color = Color.White, fontSize = 10.sp)
            }
        }
    }
}

@Composable
fun BinancePayQrCode(
    payload: String = "TL84PSeB79mmqPGS1yxiidUUehs1c9Tumy",
    modifier: Modifier = Modifier
) {
    val qrImageBitmap = remember(payload) {
        try {
            val writer = QRCodeWriter()
            val bitMatrix = writer.encode(payload, BarcodeFormat.QR_CODE, 200, 200)
            val width = bitMatrix.width
            val height = bitMatrix.height
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565)
            for (x in 0 until width) {
                for (y in 0 until height) {
                    bitmap.setPixel(
                        x, 
                        y, 
                        if (bitMatrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
                     )
                }
            }
            bitmap.asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
    
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // QR Code Container
            Box(
                modifier = Modifier
                    .size(170.dp)
                    .background(Color.White, shape = RoundedCornerShape(8.dp))
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                if (qrImageBitmap != null) {
                    Image(
                        bitmap = qrImageBitmap,
                        contentDescription = "Código QR de Binance Pay",
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CircularProgressIndicator(color = Color.Black)
                }
            }
            
            Spacer(modifier = Modifier.height(14.dp))
            
            Text(
                text = "Address",
                color = Color(0xFF8E8E93),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.align(Alignment.Start)
            )
            
            val context = LocalContext.current
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = ClipData.newPlainText("Dirección USDT", payload)
                        clipboard.setPrimaryClip(clip)
                        Toast.makeText(context, "Dirección USDT copiada", Toast.LENGTH_SHORT).show()
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = payload,
                    color = Color.Black,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                
                Spacer(modifier = Modifier.width(8.dp))
                
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copiar Dirección",
                    tint = Color.Black,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
