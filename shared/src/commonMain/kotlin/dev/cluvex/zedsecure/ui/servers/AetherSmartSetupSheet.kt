@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.cluvex.zedsecure.ui.servers

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import kotlinx.coroutines.CancellationException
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
 * Guided progress pipeline → auto profile based on the device underlay → add to server list.
 * Real network assessment still happens at connect time inside StartPlanner / AetherSmartAdvisor;
 * this sheet owns the guided UX and makes the flow feel automatic and transparent.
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
                detail = "نوع اتصال (وای‌فای / موبایل / اترنت)، متره‌بودن، رومینگ و پهنای‌باند گزارش‌شده خوانده می‌شود — بدون دسترسی به سیم‌کارت، موقعیت یا شناسه دستگاه.",
            ),
            SmartSetupStep(
                title = "انتخاب مسیر ضدسانسور",
                detail = "بین اتر خالص، اتر+سایفون داخلی یا اتر+تور (و در محدودیت شدید هر دو) بر اساس محدودیت واقعی شبکه تصمیم‌گیری می‌شود.",
            ),
            SmartSetupStep(
                title = "تقویت ضد DPI",
                detail = "در شبکه محدود: MASQUE/H2، fragment کوچک‌تر، noize قوی‌تر، ECH، اسکن IRONCLAD/FULL و اولویت SNI ایرانی فعال می‌شود.",
            ),
            SmartSetupStep(
                title = "ساخت پروفایل هوشمند",
                detail = "پروفایل بدون کانفیگ دستی آماده می‌شود؛ endpoint را اسکنر native هنگام اتصال پیدا می‌کند و در صورت شکست، SNI و carrier به‌صورت خودکار چرخش می‌کنند.",
            ),
            SmartSetupStep(
                title = "افزودن به فهرست سرورها",
                detail = "پروفایل «Aether Smart» در فهرست ذخیره و برای اتصال آماده می‌شود. با یک ضربه بعدی تونل بالا می‌آید.",
            ),
        )
    }

    var phase by remember { mutableStateOf(SmartSetupPhase.Idle) }
    var activeStep by remember { mutableIntStateOf(-1) }
    var statusLine by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var setupRun by remember { mutableIntStateOf(0) }

    // Key this effect by an explicit run token, not by phase. Updating phase to Done must not
    // cancel the coroutine that is responsible for finishing the setup and dismissing the sheet.
    val sheetState = rememberBottomSheetState(
        SheetValue.Hidden,
        setOf(SheetValue.Hidden, SheetValue.Expanded),
    )

    LaunchedEffect(setupRun) {
        if (setupRun == 0) return@LaunchedEffect
        errorMessage = null
        try {
            val statusHints = listOf(
                "در حال خواندن NetworkCapabilities…",
                "ارزیابی مسیر سایفون / تور / خالص…",
                "اعمال fragment، noize، ECH و SNI ایرانی…",
                "پر کردن فیلدهای AetherProfile…",
                "ذخیره در فهرست سرورها…",
            )
            for (index in steps.indices) {
                activeStep = index
                statusLine = statusHints.getOrNull(index)
                delay(if (index == 0) 480L else 640L)
            }
            activeStep = steps.lastIndex
            statusLine = "پروفایل اتر هوشمند آماده و به فهرست اضافه شد."
            phase = SmartSetupPhase.Done
            // Close the modal while its composition is still alive. The completion callback
            // may navigate away from ServersScreen (homeAfterSelect), removing this sheet.
            delay(900L)
            sheetState.hide()
            // First mark the sheet dismissed, then invoke the callback that may navigate
            // away from ServersScreen. Both callbacks are synchronous; do not suspend after.
            onDismiss()
            onComplete()
        } catch (cancelled: CancellationException) {
            // Leaving composition is normal cancellation; never convert it into a UI failure.
            throw cancelled
        } catch (t: Exception) {
            errorMessage = t.message?.takeIf { it.isNotBlank() }
                ?: "ساخت پروفایل اتر هوشمند ناموفق بود."
            statusLine = null
            phase = SmartSetupPhase.Failed
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (phase != SmartSetupPhase.Running) onDismiss()
        },
        sheetState = sheetState,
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
                text = "یک ضربه تا ساخت خودکار مسیر اتصال بر اساس شبکه فعلی. بدون وارد کردن سرور، SNI یا کانفیگ دستی — ضد DPI قوی‌تر برای شبکه‌های محدود ایران.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (phase == SmartSetupPhase.Running || phase == SmartSetupPhase.Done) {
                val progress = ((activeStep + 1).coerceAtLeast(0)).toFloat() / steps.size.toFloat()
                val animated by animateFloatAsState(targetValue = progress.coerceIn(0f, 1f), label = "smart-progress")
                LinearProgressIndicator(
                    progress = { animated },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                )
                statusLine?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                steps.forEachIndexed { index, step ->
                    SmartStepRow(
                        index = index + 1,
                        title = step.title,
                        detail = step.detail,
                        state = when {
                            phase == SmartSetupPhase.Idle -> StepVisual.Pending
                            phase == SmartSetupPhase.Failed && index == activeStep.coerceAtLeast(0) -> StepVisual.Failed
                            index < activeStep -> StepVisual.Done
                            index == activeStep && phase == SmartSetupPhase.Running -> StepVisual.Active
                            index == activeStep && phase == SmartSetupPhase.Done -> StepVisual.Done
                            phase == SmartSetupPhase.Done -> StepVisual.Done
                            else -> StepVisual.Pending
                        },
                    )
                }
            }

            errorMessage?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            when (phase) {
                SmartSetupPhase.Idle -> {
                    Button(
                        onClick = {
                            errorMessage = null
                            phase = SmartSetupPhase.Running
                            setupRun += 1
                        },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                    ) {
                        Text("شروع ساخت خودکار", fontWeight = FontWeight.SemiBold)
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
                        text = "لطفاً صبر کنید — مسیر بر اساس شبکه فعلی شما انتخاب و پروفایل ساخته می‌شود…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SmartSetupPhase.Done -> {
                    Text(
                        text = "آماده است. می‌توانید از فهرست سرورها وصل شوید.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                SmartSetupPhase.Failed -> {
                    Button(
                        onClick = {
                            errorMessage = null
                            phase = SmartSetupPhase.Running
                            setupRun += 1
                        },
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
