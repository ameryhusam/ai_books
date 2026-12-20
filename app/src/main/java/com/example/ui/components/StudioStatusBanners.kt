package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduMint
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduPurple
import com.example.ui.theme.EduRadii
import com.example.ui.theme.EduRed
import com.example.ui.theme.EduSpacing
import com.example.ui.theme.EduWhite

@Composable
fun StudioLiveGenerationBanner(
    isBusy: Boolean,
    generationStage: String?,
    generationProgressPercent: Int?,
    onCancelGeneration: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isBusy) return
    val stageLabel = generationStage?.takeIf { it.isNotBlank() } ?: "جارٍ تنفيذ مهمة التوليد بالذكاء الاصطناعي..."
    val clampedPct = generationProgressPercent?.coerceIn(0, 100)

    EduPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("studio_live_generation_banner"),
        containerColor = EduMint.copy(alpha = 0.55f),
        borderColor = EduGreen,
        contentPadding = PaddingValues(EduSpacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = EduGreenDark,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "التنفيذ جارٍ داخل الاستوديو",
                    style = MaterialTheme.typography.labelLarge,
                    color = EduGreenDark,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stageLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = EduInk
                )
            }
            if (clampedPct != null) {
                Surface(
                    shape = RoundedCornerShape(EduRadii.pill),
                    color = EduGreen
                ) {
                    Text(
                        text = "$clampedPct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = EduWhite,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (clampedPct != null) {
            val animatedPct by animateFloatAsState(
                targetValue = clampedPct / 100f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "studio_live_gen_progress"
            )
            LinearProgressIndicator(
                progress = { animatedPct },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(EduRadii.pill)),
                color = EduPurple,
                trackColor = EduWhite
            )
        } else {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(EduRadii.pill)),
                color = EduPurple,
                trackColor = EduWhite
            )
        }

        OutlinedButton(
            onClick = onCancelGeneration,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, EduRed),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("studio_inline_cancel_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Stop,
                contentDescription = null,
                tint = EduRed,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "إيقاف التوليد الحالي",
                style = MaterialTheme.typography.labelMedium,
                color = EduRed,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun StudioBulkSummaryBanner(
    summary: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (summary.isBlank()) return

    EduPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("studio_bulk_summary_banner"),
        containerColor = EduMint.copy(alpha = 0.42f),
        borderColor = EduGreen.copy(alpha = 0.65f),
        contentPadding = PaddingValues(EduSpacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = EduGreenDark,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "ملخص نتائج التشغيل",
                    style = MaterialTheme.typography.titleSmall,
                    color = EduGreenDark,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = EduInk
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("dismiss_bulk_summary_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "إخفاء ملخص التشغيل",
                    tint = EduMuted
                )
            }
        }
    }
}
