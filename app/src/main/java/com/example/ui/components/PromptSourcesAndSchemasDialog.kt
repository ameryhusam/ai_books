package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Schema
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ai.BookIndexPromptRegistry
import com.example.model.LessonRef
import com.example.model.PromptBlueprintSpec
import com.example.model.TaskType
import com.example.ui.theme.EduBg
import com.example.ui.theme.EduBlue
import com.example.ui.theme.EduFieldBg
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMint
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduWhite

@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PromptSourcesAndSchemasDialog(
    selectedLesson: LessonRef?,
    activeTask: TaskType,
    questionCount: Int,
    sourceText: String,
    extraInstructions: String,
    onApplyBlueprint: (PromptBlueprintSpec) -> Unit,
    onLoadSampleIntoEditor: (TaskType, String) -> Unit,
    onShowFeedback: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0: المخططات المدعومة, 1: عقود البيانات

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            shape = RoundedCornerShape(22.dp),
            color = EduBg
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(color = EduGreenDark, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Terminal, contentDescription = null, tint = EduWhite)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "مواصفات المهام وعقود البيانات",
                                style = MaterialTheme.typography.titleMedium,
                                color = EduWhite
                            )
                            Text(
                                text = "مرجع المهام المدعومة داخل الاستوديو ومعايير المخرجات المعتمدة",
                                style = MaterialTheme.typography.bodySmall,
                                color = EduWhite.copy(alpha = 0.82f)
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("prompt_sources_close_button")
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "إغلاق", tint = EduWhite)
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EduPill(
                        text = "المهام المدعومة (${BookIndexPromptRegistry.blueprints.size})",
                        active = activeTab == 0,
                        onClick = { activeTab = 0 },
                        testTag = "prompt_sources_tab_blueprints"
                    )
                    EduPill(
                        text = "عقود المخرجات (${BookIndexPromptRegistry.schemas.size})",
                        active = activeTab == 1,
                        onClick = { activeTab = 1 },
                        testTag = "prompt_sources_tab_schemas"
                    )
                }

                AnimatedContent(
                    targetState = activeTab,
                    label = "prompt_sources_tabs",
                    modifier = Modifier.weight(1f)
                ) { tab ->
                    when (tab) {
                        0 -> LazyColumn(
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(BookIndexPromptRegistry.blueprints, key = { it.id }) { bp ->
                                EduPanel(
                                    modifier = Modifier.fillMaxWidth(),
                                    borderColor = if (bp.task == activeTask) EduGreen else EduLine,
                                    containerColor = if (bp.task == activeTask) EduMint.copy(alpha = 0.3f) else EduWhite
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = bp.titleAr,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = EduInk,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(shape = RoundedCornerShape(8.dp), color = EduMint) {
                                            Text(
                                                text = bp.task.labelAr,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EduGreenDark,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Text(bp.subtitleAr, style = MaterialTheme.typography.bodySmall, color = EduMuted)
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = EduFieldBg,
                                        border = BorderStroke(1.dp, EduLine),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "معيار الخرج: ${bp.outputContract}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = EduInk
                                            )
                                            Text(
                                                text = "التوجيه: ${bp.quickInstructions}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = EduGreenDark
                                            )
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            onApplyBlueprint(bp)
                                            onShowFeedback("تم اختيار مهمة «${bp.titleAr}» في الاستوديو")
                                            onDismiss()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = EduGreen, contentColor = EduWhite),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("تطبيق في الاستوديو", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }

                        else -> LazyColumn(
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(BookIndexPromptRegistry.schemas, key = { it.id }) { schema ->
                                EduPanel(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Outlined.Schema, contentDescription = null, tint = EduBlue, modifier = Modifier.size(18.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(schema.titleAr, style = MaterialTheme.typography.titleSmall, color = EduInk)
                                        }
                                    }
                                    Text(schema.descriptionAr, style = MaterialTheme.typography.bodySmall, color = EduMuted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
