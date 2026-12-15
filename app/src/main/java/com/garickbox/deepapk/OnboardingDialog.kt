package com.garickbox.deepapk

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/**
 * Онбординг первого запуска (стадия 1): провайдер → API-ключ → модель, вместо
 * голого поля ключа в настройках. Выборы применяет OnboardingPolicy.
 */
@Composable
internal fun OnboardingDialog(
    initial: AppSettings,
    onFinish: (AppSettings) -> Unit,
    onSkip: () -> Unit
) {
    val ctx = LocalContext.current
    var step by remember { mutableStateOf(0) }
    var provider by remember { mutableStateOf(initial.provider) }
    var keyText by remember { mutableStateOf("") }
    var modelId by remember { mutableStateOf(ModelCatalog.modelsFor(initial.provider).firstOrNull()?.id ?: "") }
    val meta = ModelCatalog.findProvider(provider)
    val stepTitles = listOf("Провайдер", "API-ключ", "Модель")

    fun chooseProvider(id: String) {
        provider = id
        modelId = ModelCatalog.modelsFor(id).firstOrNull()?.id ?: ""
    }

    Dialog(onDismissRequest = onSkip) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Text("👋 Настройка DeepApk", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Шаг ${step + 1} из 3: ${stepTitles[step]}",
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                when (step) {
                    0 -> {
                        ModelCatalog.providers.forEach { p ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { chooseProvider(p.id) }.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(if (p.id == provider) "●" else "○", fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("${p.title} · ${p.badge}", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    Text(p.desc, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    1 -> {
                        Text(meta.desc, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = keyText,
                            onValueChange = { keyText = it },
                            label = { Text("API-ключ (${meta.title})") },
                            placeholder = { Text(meta.keyHint) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (provider == "kilo") {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Ключ можно оставить пустым: бесплатные :free модели Kilo работают анонимно.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (provider == "custom") {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Base URL по умолчанию — ProxyAPI; свой адрес меняется позже в настройках (Base URL).",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = {
                            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(meta.keyUrl))) }
                        }) {
                            Text("🌐 Получить ключ: ${meta.keyUrl}", fontSize = 12.5.sp)
                        }
                    }
                    else -> {
                        ModelCatalog.modelsFor(provider).forEach { m ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { modelId = m.id }.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(if (m.id == modelId) "●" else "○", fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("${m.id} · ${m.tag}", fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                                    Text(m.fitsFor, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onSkip) { Text("Пропустить", fontSize = 13.sp) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (step > 0) {
                            OutlinedButton(onClick = { step-- }) { Text("Назад", fontSize = 13.sp) }
                        }
                        if (step < 2) {
                            Button(
                                enabled = step == 0 || OnboardingPolicy.canFinish(provider, keyText),
                                onClick = { step++ }
                            ) { Text("Далее", fontSize = 13.sp) }
                        } else {
                            Button(
                                enabled = OnboardingPolicy.canFinish(provider, keyText),
                                onClick = { onFinish(OnboardingPolicy.applyTo(initial, provider, modelId, keyText)) }
                            ) { Text("✅ Готово", fontSize = 13.sp) }
                        }
                    }
                }
            }
        }
    }
}
