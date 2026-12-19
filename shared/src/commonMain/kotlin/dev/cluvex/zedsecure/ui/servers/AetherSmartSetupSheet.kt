@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.cluvex.zedsecure.ui.servers

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.cluvex.zedsecure.ui.platform.appVerticalScroll
import kotlinx.coroutines.delay

private enum class SmartSetupPhase {
    Idle,
    Running,
    Done,
    Failed,
}

private data class SmartSetupStep(
    val title: String,
    val detail: String,
)

/**
 * One-tap Aether Smart setup card.
 *
 * Shows a progressive pipeline, then asks the caller to persist the Smart profile
 * into the server list. Real network assessment still happens at connect time
 * inside StartPlanner / AetherSmartAdvisor; this sheet owns the guided UX.
 */
@Composable
fun AetherSmartSetupSheet(
    onDismiss: () -> Unit,
    onComplete: () -> Unit,
) {
    val steps = remember {
        listOf(
            SmartSetupStep(
                title = "بررسی شبکه دستگاه",
                detail = "نوع اتصال، متره‌بودن و پهنای‌باند گزارش‌شده خوانده می‌شود — بدون دسترسی به سیم‌کارت یا موقعیت.",
            ),
            SmartSetupStep(
                title = "انتخاب مسیر ضدسانسور",
                detail = "بین اتر خالص، اتر+سایفون داخلی یا اتر+تور داخلی بر اساس محدودیت شبکه تصمیم‌گیری می‌شود.",
            ),
            SmartSetupStep(
                title = "تقویت ضد DPI",
                detail = "در شبکه محدود: MASQUE/H2، fragment، noize، SNI ایرانی و اسکن عمیق‌تر فعال می‌شود.",
            ),
            SmartSetupStep(
                title = "ساخت پروفایل هوشمند",
                detail = "پروفایل بدون کانفیگ دستی آماده می‌شود؛ endpoint را اسکنر native هنگام اتصال پیدا می‌کند.",
            ),
            SmartSetupStep(
                title = "افزودن به فهرست سرورها",
                detail = "پروفایل «Aether Smart» در فهرست ذخیره و در صورت نیاز به‌عنوان فعال تنظیم می‌شود.",
            ),
        )
    }

    var phase by remember { mutableStateOf(SmartSetupPhase.Idle) }
    var activeStep by remember { mutableIntStateOf(-1) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(phase) {
        if (phase != SmartSetupPhase.Running) return@LaunchedEffect
        errorMessage = null
        try {
            for (index in steps.indices) {
                activeStep = index
                delay(if (index == 0) 450L else 620L)
            }
            onComplete()
            activeStep = steps.lastIndex
            phase = SmartSetupPhase.Done
            delay(700L)
            onDismiss()
        } catch (t: Throwable) {
            errorMessage = t.message?.takeIf { it.isNotBlank() }
                ?: "ساخت پروفایل اتر هوشمند ناموفق بود."
            phase = SmartSetupPhase.Failed
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (phase != SmartSetupPhase.Running) onDismiss()
        },
        sheetState = rememberBottomSheetState(
            SheetValue.Hidden,
            setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .appVerticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "اتر هوشمند",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "یک ضربه تا ساخت خودکار مسیر اتصال بر اساس شبکه فعلی. بدون وارد کردن سرور، SNI یا کانفیگ دستی.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (phase == SmartSetupPhase.Running || phase == SmartSetupPhase.Done) {
                val progress = ((activeStep + 1).coerceAtLeast(0)).toFloat() / steps.size.toFloat()
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                steps.forEachIndexed { index, step ->
                    SmartStepRow(
                        index = index + 1,
                        title = step.title,
                        detail = step.detail,
                        state = when {
                            phase == SmartSetupPhase.Idle -> StepVisual.Pending
                            index < activeStep -> StepVisual.Done
                            index == activeStep && phase == SmartSetupPhase.Running -> StepVisual.Active
                            index == activeStep && phase == SmartSetupPhase.Done -> StepVisual.Done
                            index == activeStep && phase == SmartSetupPhase.Failed -> StepVisual.Failed
                            phase == SmartSetupPhase.Done -> StepVisual.Done
                            else -> StepVisual.Pending
                        },
                    )
                }
            }

            errorMessage?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            when (phase) {
                SmartSetupPhase.Idle -> {
                    Button(
                        onClick = { phase = SmartSetupPhase.Running },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                    ) {
                        Text("شروع خودکار", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("انصراف")
                    }
                }
                SmartSetupPhase.Running -> {
                    Text(
                        text = "در حال آماده‌سازی مسیر…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }
                SmartSetupPhase.Done -> {
                    Text(
                        text = "آماده شد. پروفایل به فهرست سرورها اضافه شد.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                SmartSetupPhase.Failed -> {
                    Button(
                        onClick = { phase = SmartSetupPhase.Running },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                    ) {
                        Text("تلاش دوباره", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("بستن")
                    }
                }
            }
        }
    }
}

private enum class StepVisual { Pending, Active, Done, Failed }

@Composable
private fun SmartStepRow(
    index: Int,
    title: String,
    detail: String,
    state: StepVisual,
) {
    val badgeColor by animateColorAsState(
        targetValue = when (state) {
            StepVisual.Done -> MaterialTheme.colorScheme.primary
            StepVisual.Active -> MaterialTheme.colorScheme.tertiary
            StepVisual.Failed -> MaterialTheme.colorScheme.error
            StepVisual.Pending -> MaterialTheme.colorScheme.outlineVariant
        },
        label = "smart-step-badge",
    )
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(badgeColor),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = when (state) {
                    StepVisual.Done -> "✓"
                    StepVisual.Failed -> "!"
                    else -> index.toString()
                },
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (state == StepVisual.Active) FontWeight.Bold else FontWeight.SemiBold,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
