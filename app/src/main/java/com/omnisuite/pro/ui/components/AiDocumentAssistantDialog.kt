package com.omnisuite.pro.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnisuite.pro.ai.AiAssistantEngine
import com.omnisuite.pro.ai.AiDocAction
import com.omnisuite.pro.ui.theme.GlassCard
import com.omnisuite.pro.ui.theme.LocalLiquidGlass
import kotlinx.coroutines.launch

@Composable
fun AiDocumentAssistantDialog(
    aiEngine: AiAssistantEngine,
    documentText: String,
    onDismiss: () -> Unit,
    onAppendResult: (String) -> Unit
) {
    val g = LocalLiquidGlass.current
    val scope = rememberCoroutineScope()
    var customQuestion by remember { mutableStateOf("") }
    var isRunning by remember { mutableStateOf(false) }
    var resultText by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    fun execute(action: AiDocAction, custom: String? = null) {
        scope.launch {
            isRunning = true
            errorText = null
            resultText = null
            aiEngine.runAction(action, documentText, custom)
                .onSuccess { resultText = it }
                .onFailure { errorText = it.message ?: "Lỗi kết nối AI" }
            isRunning = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = g.accentCyan)
                Text("Trợ Lý AI Tài Liệu")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Chọn thao tác nhanh hoặc hỏi bất kỳ điều gì về tài liệu:", fontSize = 12.sp, color = g.textSecondary)
                AiDocAction.entries.forEach { action ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 12.dp,
                        onClick = { if (!isRunning) execute(action) }
                    ) {
                        Text(
                            text = action.labelVi,
                            color = g.textPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = customQuestion,
                        onValueChange = { customQuestion = it },
                        label = { Text("Hỏi AI về tài liệu...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = !isRunning && customQuestion.isNotBlank(),
                        onClick = { execute(AiDocAction.SUMMARIZE, customQuestion) }
                    ) { Text("Hỏi") }
                }

                if (isRunning) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = g.accentCyan)
                        Text("AI đang phân tích tài liệu...", fontSize = 13.sp, color = g.accentCyan)
                    }
                }
                errorText?.let { err ->
                    Text(err, color = g.accentRose, fontSize = 12.5.sp)
                }
                resultText?.let { res ->
                    Spacer(Modifier.height(4.dp))
                    GlassCard(modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp), cornerRadius = 14.dp, accentGlow = g.accentCyan) {
                        Text(
                            text = res,
                            color = g.textPrimary,
                            fontSize = 13.sp,
                            modifier = Modifier.verticalScroll(rememberScrollState()).padding(12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (!resultText.isNullOrBlank()) {
                Button(onClick = {
                    onAppendResult(resultText!!)
                    onDismiss()
                }) { Text("Chèn vào tài liệu") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Đóng") }
        }
    )
}
