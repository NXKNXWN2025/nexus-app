package com.example.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Payment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.billing.AdminPaymentService
import com.example.billing.AdminPendingPayment
import com.example.billing.PaymentService
import com.example.billing.SubscriptionManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPaymentsScreen(
    subscriptionManager: SubscriptionManager,
    onBack: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsPrefs = remember { context.getSharedPreferences("NexusSettings", Context.MODE_PRIVATE) }
    val adminService = remember { AdminPaymentService(context) }
    val paymentService = remember { PaymentService(context) }

    var backendUrl by remember {
        mutableStateOf(settingsPrefs.getString("backend_url", "https://nexus-backend-b0vm.onrender.com/") ?: "")
    }
    var clientApiKey by remember { mutableStateOf(paymentService.getClientApiKey()) }
    var pendingPayments by remember { mutableStateOf<List<AdminPendingPayment>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showConfirmDialog by remember { mutableStateOf<Pair<AdminPendingPayment, String>?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showConfig by remember { mutableStateOf(false) }

    fun refreshPending() {
        scope.launch {
            isLoading = true
            errorMessage = null
            val result = adminService.listPending()
            isLoading = false
            if (result.isSuccess) {
                pendingPayments = result.getOrNull() ?: emptyList()
            } else {
                errorMessage = result.exceptionOrNull()?.message ?: "Error desconocido"
            }
        }
    }

    LaunchedEffect(Unit) { refreshPending() }

    val bgColor = Color.Black
    val borderColor = Color(0xFF161616)
    val textPrimary = Color.White
    val textSecondary = Color(0xFF808080)
    val accentStatus = Color.White

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "ADMINISTRACIÓN DE PAGOS",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.sp
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Regresar", tint = textPrimary)
                    }
                },
                actions = {
                    IconButton(onClick = { refreshPending() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualizar", tint = textPrimary)
                    }
                    IconButton(onClick = { showConfig = !showConfig }) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Configuración",
                            tint = if (showConfig) accentStatus else textPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = bgColor, titleContentColor = textPrimary)
            )
        },
        containerColor = bgColor
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 24.dp)
        ) {
            if (showConfig) {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF141414)),
                    border = BorderStroke(1.dp, accentStatus.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("CONFIGURACIÓN DE BACKEND", style = MaterialTheme.typography.labelSmall, color = accentStatus)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = backendUrl,
                            onValueChange = {
                                backendUrl = it
                                settingsPrefs.edit().putString("backend_url", it.trim()).apply()
                                paymentService.refreshBaseUrl()
                            },
                            label = { Text("URL del Servidor", color = textSecondary) },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.White),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentStatus,
                                unfocusedBorderColor = Color(0xFF2A2A30)
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = clientApiKey,
                            onValueChange = {
                                clientApiKey = it
                                paymentService.saveClientApiKey(it)
                            },
                            label = { Text("NEXUS_CLIENT_API_KEY", color = textSecondary) },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.White),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentStatus,
                                unfocusedBorderColor = Color(0xFF2A2A30)
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Pagos y aprobaciones se procesan vía API segura del backend.",
                            style = MaterialTheme.typography.labelSmall,
                            color = textSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = borderColor)
            }

            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Buscar por ID o referencia...") },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color(0xFF2A2A30),
                    focusedContainerColor = Color(0xFF0A0A0C),
                    unfocusedContainerColor = Color(0xFF0A0A0C)
                )
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text("PAGOS PENDIENTES (SERVIDOR)", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp), color = textSecondary)
            Spacer(modifier = Modifier.height(12.dp))

            when {
                isLoading -> {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = accentStatus)
                    }
                }
                errorMessage != null -> {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text(errorMessage!!, color = Color.Red, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                else -> {
                    val filtered = pendingPayments.filter {
                        it.id.contains(searchQuery, ignoreCase = true) ||
                            (it.reference?.contains(searchQuery, ignoreCase = true) == true) ||
                            (it.user_id?.contains(searchQuery, ignoreCase = true) == true)
                    }
                    if (filtered.isEmpty()) {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text("No hay pagos pendientes", color = textSecondary)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(filtered, key = { it.id }) { payment ->
                                AdminPaymentCard(
                                    payment = payment,
                                    accentStatus = accentStatus,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    onApprove = { showConfirmDialog = payment to "APPROVE" },
                                    onReject = { showConfirmDialog = payment to "REJECT" }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    showConfirmDialog?.let { (payment, action) ->
        val isApprove = action == "APPROVE"
        AlertDialog(
            onDismissRequest = { showConfirmDialog = null },
            containerColor = Color(0xFF0F0F11),
            title = {
                Text(
                    if (isApprove) "APROBAR PAGO" else "RECHAZAR PAGO",
                    color = textPrimary,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    if (isApprove) "¿Confirmas el depósito? Se activará el Plan Profesional automáticamente en la cuenta del usuario."
                    else "¿Rechazar este pago como inválido o fraudulento?",
                    color = textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        val result = if (isApprove) adminService.approve(payment.id) else adminService.reject(payment.id)
                        if (result.isSuccess) {
                            Toast.makeText(context, if (isApprove) "Pago aprobado" else "Pago rechazado", Toast.LENGTH_SHORT).show()
                            if (isApprove) subscriptionManager.syncWithSupabase()
                            refreshPending()
                        } else {
                            Toast.makeText(context, result.exceptionOrNull()?.message ?: "Error", Toast.LENGTH_LONG).show()
                        }
                        showConfirmDialog = null
                    }
                }) {
                    Text("CONFIRMAR", color = if (isApprove) Color.White else Color.Red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = null }) {
                    Text("CANCELAR", color = textSecondary)
                }
            }
        )
    }
}

@Composable
private fun AdminPaymentCard(
    payment: AdminPendingPayment,
    accentStatus: Color,
    textPrimary: Color,
    textSecondary: Color,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0A0A0C)),
        border = BorderStroke(1.dp, Color(0xFF1E1E24)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(Color(0xFF16161C), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Payment, contentDescription = null, tint = accentStatus, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        (payment.user_id ?: "CLIENTE DESCONOCIDO").uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                        color = textPrimary
                    )
                    Text("${payment.method} · ${payment.currency} ${payment.amount}", style = MaterialTheme.typography.labelSmall, color = textSecondary)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            DetailRow("ID PAGO", payment.id, textSecondary)
            DetailRow("REFERENCIA", payment.reference ?: "—", textSecondary)
            DetailRow("ESTADO", payment.status, textSecondary)
            Spacer(modifier = Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedButton(
                    onClick = onReject,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF2A2A30)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                ) {
                    Icon(Icons.Outlined.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("RECHAZAR")
                }
                Button(
                    onClick = onApprove,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("APROBAR", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = color)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
    }
}
