package com.example.bajeti.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.example.bajeti.data.ApiClient
import com.example.bajeti.data.createTransactionOnce
import com.example.bajeti.data.CreateTransactionRequest
import com.example.bajeti.data.newClientIdempotencyKey
import com.example.bajeti.data.SmsCategory
import com.example.bajeti.data.apiErrorMessage
import com.example.bajeti.ui.theme.AppBackground
import com.example.bajeti.ui.theme.DividerColor
import com.example.bajeti.ui.theme.ExpenseRed
import com.example.bajeti.ui.theme.SurfaceWhite
import com.example.bajeti.ui.theme.TealPrimary
import com.example.bajeti.ui.theme.TextPrimary
import com.example.bajeti.ui.theme.TextSecondary
import com.example.bajeti.widget.enqueueWidgetRefresh
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

private data class VoiceDraft(
    val amount: Double,
    val type: String,
    val category: SmsCategory,
    val transcript: String,
)

private fun VoiceDraft.toCreateRequest(notes: String): CreateTransactionRequest =
    CreateTransactionRequest(
        amount = amount,
        categoryId = category.id,
        date = todayStringForVoice(),
        notes = notes.ifBlank { transcript },
        type = type,
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceTransactionSheet(
    onDismiss: () -> Unit,
    onEdit: (CreateTransactionRequest) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currency = remember {
        context.getSharedPreferences("bajeti_settings", Context.MODE_PRIVATE)
            .getString("currency", "USD") ?: "USD"
    }
    var transcript by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var categories by remember { mutableStateOf<List<SmsCategory>>(emptyList()) }
    var isLoadingCategories by remember { mutableStateOf(true) }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasAudioPermission = granted
        if (!granted) error = "Microphone permission is needed for voice entry."
    }

    val recognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }
    }

    val listenIntent = remember {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Tell Bajeti what happened")
        }
    }

    fun startListening() {
        if (!hasAudioPermission) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (recognizer == null) {
            error = "Speech recognition is not available on this device."
            return
        }
        error = null
        transcript = ""
        isListening = true
        recognizer.startListening(listenIntent)
    }

    fun stopListening() {
        recognizer?.stopListening()
        isListening = false
    }

    DisposableEffect(recognizer) {
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() {
                isListening = false
            }

            override fun onError(errorCode: Int) {
                isListening = false
                error = when (errorCode) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "I did not catch that. Try again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard. Try again."
                    else -> "Voice recognition failed. Try again."
                }
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (text.isNotBlank()) transcript = text
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (text.isNotBlank()) transcript = text
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        onDispose {
            recognizer?.cancel()
            recognizer?.destroy()
        }
    }

    LaunchedEffect(Unit) {
        try {
            val token = when (val result = Clerk.auth.getToken()) {
                is ClerkResult.Success -> result.value
                else -> null
            } ?: return@LaunchedEffect
            categories = ApiClient.summaryApi.getCategories("Bearer $token")
        } catch (_: Exception) {
            error = "Could not load categories."
        } finally {
            isLoadingCategories = false
        }
    }

    val draft = remember(transcript, categories) {
        parseVoiceDraft(transcript, categories)
    }
    // A new key per parsed draft, so re-tapping Save on the same draft can't duplicate it.
    val voiceRequest = remember(draft, transcript) {
        draft?.toCreateRequest(notes = transcript)?.copy(idempotencyKey = newClientIdempotencyKey())
    }

    ModalBottomSheet(
        sheetState = sheetState,
        onDismissRequest = {
            recognizer?.cancel()
            onDismiss()
        },
        containerColor = SurfaceWhite,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            Text("Voice entry", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Text("Say something like: spent 500 on food", fontSize = 12.sp, color = TextSecondary)
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = transcript,
                onValueChange = { transcript = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 150.dp, max = 220.dp),
                placeholder = {
                    Text(
                        if (isListening) "Listening..." else "Tap the mic and speak",
                        fontSize = 24.sp,
                        lineHeight = 30.sp,
                        color = TextSecondary,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                textStyle = TextStyle(
                    color = TextPrimary,
                    fontSize = 28.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                ),
                shape = RoundedCornerShape(14.dp),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = TealPrimary,
                    unfocusedIndicatorColor = DividerColor,
                    focusedContainerColor = AppBackground,
                    unfocusedContainerColor = AppBackground,
                    cursorColor = TealPrimary,
                ),
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                Button(
                    onClick = { if (isListening) stopListening() else startListening() },
                    shape = CircleShape,
                    modifier = Modifier.size(72.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isListening) ExpenseRed else TealPrimary,
                    ),
                ) {
                    Icon(
                        if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = if (isListening) "Stop listening" else "Start listening",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            if (isLoadingCategories) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = TealPrimary, strokeWidth = 2.dp)
                    Text(" Loading categories", fontSize = 12.sp, color = TextSecondary)
                }
            } else if (draft != null) {
                VoiceDraftCard(draft = draft, currency = currency)
            } else if (transcript.isNotBlank()) {
                Text(
                    "I found the words, but I still need an amount.",
                    fontSize = 13.sp,
                    color = ExpenseRed,
                )
            }

            voiceRequest?.let { request ->
                TransactionRuleButton(request.type, request.categoryId, enabled = !isSaving)
            }

            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(error!!, fontSize = 13.sp, color = ExpenseRed)
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    enabled = !isSaving,
                    border = BorderStroke(1.dp, DividerColor),
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Cancel", modifier = Modifier.size(20.dp))
                }
                OutlinedButton(
                    onClick = {
                        voiceRequest?.let(onEdit)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    enabled = voiceRequest != null && !isSaving,
                    border = BorderStroke(1.dp, DividerColor),
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit", modifier = Modifier.size(20.dp))
                }
                Button(
                    onClick = {
                        val request = voiceRequest ?: return@Button
                        scope.launch {
                            isSaving = true
                            error = null
                            try {
                                val token = when (val result = Clerk.auth.getToken()) {
                                    is ClerkResult.Success -> result.value
                                    else -> null
                                } ?: kotlin.error("Not authenticated")
                                val response = ApiClient.smsApi.createTransactionOnce(
                                    "Bearer $token",
                                    request,
                                )
                                if (response.status == "duplicate") {
                                    error = response.message ?: "This transaction is already saved."
                                } else {
                                    enqueueWidgetRefresh(context)
                                    onDismiss()
                                }
                            } catch (e: Exception) {
                                error = e.apiErrorMessage("Failed to save voice transaction")
                            } finally {
                                isSaving = false
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    enabled = voiceRequest != null && !isSaving,
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Check, contentDescription = "Save", modifier = Modifier.size(20.dp))
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun VoiceDraftCard(
    draft: VoiceDraft,
    currency: String,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, DividerColor),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("Transaction preview", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Spacer(Modifier.height(6.dp))
            VoicePreviewRow(label = "Amount", value = formatCurrency(draft.amount, currency))
            VoicePreviewRow(label = "Type", value = draft.type.replaceFirstChar { it.uppercase() })
            VoicePreviewRow(label = "Category", value = draft.category.name)
            VoicePreviewRow(label = "Date", value = todayStringForVoice())
        }
    }
}

@Composable
private fun VoicePreviewRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 11.sp, color = TextSecondary)
        Text(
            value,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary,
            textAlign = TextAlign.End,
        )
    }
}

private fun parseVoiceDraft(transcript: String, categories: List<SmsCategory>): VoiceDraft? {
    val normalized = transcript.lowercase(Locale.US)
    if (normalized.isBlank()) return null

    val amount = extractAmount(normalized) ?: return null
    val type = if (
        listOf("received", "receive", "earned", "income", "salary", "paid me", "deposit")
            .any { normalized.contains(it) }
    ) {
        "income"
    } else {
        "expense"
    }

    val typeCategories = categories.filter { it.type == type }
    val matchedCategory = typeCategories
        .sortedByDescending { it.name.length }
        .firstOrNull { normalized.contains(it.name.lowercase(Locale.US)) }
    val fallbackCategory = typeCategories.firstOrNull {
        val name = it.name.lowercase(Locale.US)
        if (type == "income") name == "other income" || name == "other" else name == "other"
    }
    val category = matchedCategory ?: fallbackCategory ?: typeCategories.firstOrNull()
        ?: return null

    return VoiceDraft(amount = amount, type = type, category = category, transcript = transcript)
}

private fun extractAmount(text: String): Double? {
    val match = Regex("""(?:kes|ksh|shillings?)?\s*(\d[\d,]*(?:\.\d+)?)(k)?""")
        .find(text)
        ?: return null
    val base = match.groupValues.getOrNull(1)
        ?.replace(",", "")
        ?.toDoubleOrNull()
        ?: return null
    val multiplier = if (match.groupValues.getOrNull(2) == "k") 1000.0 else 1.0
    return base * multiplier
}

private fun todayStringForVoice(): String {
    val cal = Calendar.getInstance()
    return "%04d-%02d-%02d".format(
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH),
    )
}
