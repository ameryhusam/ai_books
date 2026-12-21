package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.workspace.BookMetadataMapper
import com.example.domain.curriculum.CurriculumDisplayFormatter
import com.example.model.ImportedWorkspace
import com.example.model.LearnerProfile
import com.example.model.ParentProfile
import com.example.model.UserRole
import com.example.model.WorkspaceSummary
import com.example.ui.components.EduPanel
import com.example.ui.theme.EduBg
import com.example.ui.theme.EduFieldBg
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduHeroKicker
import com.example.ui.theme.EduHeroSub
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLilac
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMint
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduOrange
import com.example.ui.theme.EduPurple
import com.example.ui.theme.EduWhite
import com.example.ui.theme.EduYellow

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RoleEntryScreen(
    workspace: ImportedWorkspace?,
    workspaces: List<WorkspaceSummary> = emptyList(),
    availableLearners: List<LearnerProfile> = listOf(LearnerProfile.DEFAULT),
    activeLearner: LearnerProfile = LearnerProfile.DEFAULT,
    availableParents: List<ParentProfile> = listOf(ParentProfile.DEFAULT),
    activeParent: ParentProfile = ParentProfile.DEFAULT,
    parentLinksByParentId: Map<String, List<String>> = emptyMap(),
    isBusy: Boolean,
    onSelectLearner: (String) -> Unit = {},
    onSelectParent: (String) -> Unit = {},
    onSelectRole: (UserRole) -> Unit,
    onBindDirectFolder: () -> Unit,
    onOpenGoogleAuth: (() -> Unit)? = null,
    gradeNamesByKey: Map<String, String> = emptyMap(),
    onAddLearner: (String, String?) -> Unit = { _, _ -> },
    onAddParent: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val distinctGrades = remember(workspaces) {
        workspaces.map { it.gradeKey.uppercase() }.distinct().sorted()
    }
    val hasAnyWorkspace = workspaces.isNotEmpty() || workspace != null
    var showAddLearnerDialog by remember { mutableStateOf(false) }
    var showAddParentDialog by remember { mutableStateOf(false) }
    var showQuickSetupSheet by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(EduBg)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .testTag("role_entry_lazy_list"),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "entry_hero") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = EduGreenDark,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_dashboard_banner),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alpha = 0.22f,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            EduGreenDark.copy(alpha = 0.94f),
                                            EduGreen.copy(alpha = 0.85f),
                                            EduPurple.copy(alpha = 0.78f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "EDU MINI • بوابة الدخول",
                                style = MaterialTheme.typography.labelSmall,
                                color = EduHeroKicker
                            )
                            Text(
                                text = "اختر مسار الدخول إلى النظام",
                                style = MaterialTheme.typography.headlineMedium,
                                color = EduWhite
                            )
                            Text(
                                text = "يضبط المدير صفوفاً متعددة ويعيّن لكل طالب صفّه الدراسي، فيظهر للطالب صفّه المسجّل فقط.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EduHeroSub
                            )
                        }
                    }
                }
            }

            item(key = "workspace_status_compact") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (hasAnyWorkspace) EduMint.copy(alpha = 0.5f) else EduWhite,
                    border = BorderStroke(1.dp, if (hasAnyWorkspace) EduGreen else EduLine),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (hasAnyWorkspace) Icons.Rounded.CheckCircle else Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = if (hasAnyWorkspace) EduGreenDark else EduPurple,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = when {
                                distinctGrades.size > 1 -> "${distinctGrades.size} صفوف مهيأة"
                                workspace != null -> CurriculumDisplayFormatter.gradeDisplayName(workspace.gradeKey, gradeNamesByKey, workspace.title)
                                workspaces.isNotEmpty() -> CurriculumDisplayFormatter.gradeDisplayName(workspaces.first().gradeKey, gradeNamesByKey, workspaces.first().title)
                                else -> "مساحة العمل غير مربوطة بعد"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = EduInk,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { showQuickSetupSheet = true },
                            enabled = !isBusy,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("entry_quick_setup_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = EduGreenDark,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "إعداد سريع",
                                color = EduGreenDark,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item(key = "role_learner_card") {
                val enrolledGrade = activeLearner.enrolledGradeKey?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
                val enrolledGradeLabel = enrolledGrade?.let {
                    com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(it, gradeNamesByKey)
                }
                val effectiveGradeNotice = when {
                    enrolledGrade != null && distinctGrades.any { it.equals(enrolledGrade, ignoreCase = true) } ->
                        "الصف المسجّل للطالب «${activeLearner.displayName}»: $enrolledGradeLabel (سيظهر له هذا الصف فقط)"
                    enrolledGrade != null ->
                        "الطالب «${activeLearner.displayName}» مسجّل في $enrolledGradeLabel (لم يُربط مجلده بعد من حساب المدير)"
                    distinctGrades.size == 1 ->
                        "الطالب «${activeLearner.displayName}» سيدخل إلى الصف المتاح: ${com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(distinctGrades.first(), gradeNamesByKey)}"
                    distinctGrades.size > 1 ->
                        "توجد عدة صفوف مهيأة؛ لم يُعيَّن صف للطالب «${activeLearner.displayName}» بعد — اضبطه من حساب المدير."
                    else ->
                        "اربط صفّاً دراسياً أولاً ثم ادخل كمتعلّم."
                }
                RoleChoiceCard(
                    title = "الدخول كمتعلّم",
                    badgeText = "مسار الطالب",
                    description = "عرض المواد والوحدات ومسار الدروس المنجزة الخاصة بصف الطالب المسجّل فقط، مع التفاعلي واختبارات الإتقان.",
                    ctaLabel = if (enrolledGradeLabel != null) "دخول الطالب (${activeLearner.displayName} • $enrolledGradeLabel)" else "دخول المتعلّم (${activeLearner.displayName})",
                    icon = Icons.Rounded.School,
                    accentColor = EduGreen,
                    containerTint = EduWhite,
                    buttonContainer = EduYellow,
                    buttonContent = EduInk,
                    testTag = "enter_as_learner_button",
                    extraContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "اختر حساب الطالب:",
                                style = MaterialTheme.typography.labelMedium,
                                color = EduInk,
                                fontWeight = FontWeight.Bold
                            )
                            if (availableLearners.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    availableLearners.forEach { profile ->
                                        val selected = profile.userId == activeLearner.userId
                                        val gradeLabel = profile.enrolledGradeKey?.takeIf { it.isNotBlank() }?.let { key ->
                                            com.example.domain.curriculum.CurriculumDisplayFormatter.gradeDisplayName(key, gradeNamesByKey)
                                        } ?: "غير مسجّل"
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = if (selected) EduGreen else EduFieldBg,
                                            border = BorderStroke(1.dp, if (selected) EduGreenDark else EduLine),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(20.dp))
                                                .minimumInteractiveComponentSize()
                                                .clickable { onSelectLearner(profile.userId) }
                                                .testTag("entry_learner_chip_${profile.userId}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Person,
                                                    contentDescription = null,
                                                    tint = if (selected) EduWhite else EduMuted,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "${profile.displayName} • $gradeLabel",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (selected) EduWhite else EduInk,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            }
                                        }
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (enrolledGrade == null && distinctGrades.size > 1) EduOrange.copy(alpha = 0.14f) else EduMint.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = effectiveGradeNotice,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EduInk,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    },
                    onClick = { onSelectRole(UserRole.LEARNER) }
                )
            }

            item(key = "role_parent_card") {
                val linkedIds = parentLinksByParentId[activeParent.userId].orEmpty().toSet()
                val authorizedLearners = if (linkedIds.isNotEmpty()) {
                    availableLearners.filter { it.userId in linkedIds }
                } else if (activeParent.userId != ParentProfile.DEFAULT_PARENT_ID) {
                    emptyList()
                } else {
                    availableLearners
                }
                val previewChild = authorizedLearners.firstOrNull { it.userId == activeLearner.userId }
                    ?: authorizedLearners.firstOrNull()
                val enrolledGrade = previewChild?.enrolledGradeKey?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
                val enrolledGradeLabel = enrolledGrade?.let {
                    CurriculumDisplayFormatter.gradeDisplayName(it, gradeNamesByKey)
                }
                val parentTargetLabel = when {
                    previewChild != null && enrolledGradeLabel != null ->
                        "دخول ${activeParent.displayName} (${previewChild.displayName} • $enrolledGradeLabel)"
                    previewChild != null ->
                        "دخول ${activeParent.displayName} (${previewChild.displayName})"
                    else -> "دخول ${activeParent.displayName}"
                }
                RoleChoiceCard(
                    title = "الدخول كولي أمر",
                    badgeText = "لوحة ولي الأمر",
                    description = "متابعة مستوى إنجاز الطالب لكل مادة، دقة الاختبارات، ملخص الامتحانات المراقبة، نقاط القوة، والتوصيات التربوية دون عرض محتوى الدروس.",
                    ctaLabel = parentTargetLabel,
                    icon = Icons.Rounded.FamilyRestroom,
                    accentColor = EduGreenDark,
                    containerTint = EduWhite,
                    buttonContainer = EduGreenDark,
                    buttonContent = EduWhite,
                    testTag = "enter_as_parent_button",
                    extraContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "حساب ولي الأمر:",
                                style = MaterialTheme.typography.labelMedium,
                                color = EduInk,
                                fontWeight = FontWeight.Bold
                            )
                            if (availableParents.size > 1 || linkedIds.isNotEmpty() || activeParent.userId != ParentProfile.DEFAULT_PARENT_ID) {
                                if (availableParents.size > 1) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                        verticalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        availableParents.forEach { parent ->
                                            val selected = parent.userId == activeParent.userId
                                            val count = parentLinksByParentId[parent.userId].orEmpty().size
                                            Surface(
                                                shape = RoundedCornerShape(20.dp),
                                                color = if (selected) EduGreenDark else EduFieldBg,
                                                border = BorderStroke(1.dp, if (selected) EduGreenDark else EduLine),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(20.dp))
                                                    .minimumInteractiveComponentSize()
                                                    .clickable { onSelectParent(parent.userId) }
                                                    .testTag("entry_parent_chip_${parent.userId}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.FamilyRestroom,
                                                        contentDescription = null,
                                                        tint = if (selected) EduWhite else EduMuted,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = if (count > 0) "${parent.displayName} ($count)" else parent.displayName,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (selected) EduWhite else EduInk,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                val linkNotice = when {
                                    authorizedLearners.isEmpty() ->
                                        "لا يوجد طلاب مرتبطون بحساب «${activeParent.displayName}» بعد — اربطهم من حساب المدير."
                                    linkedIds.isNotEmpty() ->
                                        "الطلاب المرتبطون: ${authorizedLearners.joinToString("، ") { it.displayName }}"
                                    else ->
                                        "سيتم عرض تقدم: ${previewChild?.displayName ?: activeLearner.displayName}"
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (authorizedLearners.isEmpty()) EduOrange.copy(alpha = 0.14f) else EduMint.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = linkNotice,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EduInk,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    },
                    onClick = { onSelectRole(UserRole.PARENT) }
                )
            }

            item(key = "role_admin_card") {
                RoleChoiceCard(
                    title = "الدخول كمدير / معلم",
                    badgeText = "الإدارة والتوليد",
                    description = "ربط وضبط أكثر من صف دراسي، تسجيل كل طالب في صفّه، استوديو توليد الشروح وبنوك الأسئلة والدروس التفاعلية، وإدارة مزودي AI.",
                    ctaLabel = "دخول المدير",
                    icon = Icons.Rounded.AdminPanelSettings,
                    accentColor = EduPurple,
                    containerTint = EduWhite,
                    buttonContainer = EduPurple,
                    buttonContent = EduWhite,
                    testTag = "enter_as_admin_button",
                    onClick = { onSelectRole(UserRole.ADMIN) }
                )
            }

            if (onOpenGoogleAuth != null) {
                item(key = "return_to_google_auth") {
                    OutlinedButton(
                        onClick = onOpenGoogleAuth,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, EduGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("entry_google_sign_in_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Login,
                            contentDescription = null,
                            tint = EduGreenDark,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "تسجيل الدخول بحساب Google للتحقق من الدور",
                            color = EduGreenDark,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (showQuickSetupSheet) {
        val quickSetupSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showQuickSetupSheet = false },
            sheetState = quickSetupSheetState,
            containerColor = EduWhite
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
                    .testTag("entry_quick_setup_sheet"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "إعداد سريع لمساحة العمل والحسابات",
                    style = MaterialTheme.typography.titleMedium,
                    color = EduInk,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "اربط مجلد الصفوف أو أضف حساب طالب/ولي أمر جديد. لإدارة الصفوف والربط الكامل ادخل لوحة الإدارة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted
                )
                HorizontalDivider(color = EduLine)
                OutlinedButton(
                    onClick = {
                        showQuickSetupSheet = false
                        onBindDirectFolder()
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EduGreen),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("entry_bind_folder_button")
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (hasAnyWorkspace) "إضافة أو تحديث مجلد الصفوف" else "ربط مجلد مساحة العمل",
                        color = EduGreenDark,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = {
                        showQuickSetupSheet = false
                        showAddLearnerDialog = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EduLine),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("entry_add_learner_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إضافة طالب جديد", color = EduInk, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = {
                        showQuickSetupSheet = false
                        showAddParentDialog = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EduLine),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("entry_add_parent_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إضافة ولي أمر جديد", color = EduInk, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showAddLearnerDialog) {
        var nameInput by remember { mutableStateOf("") }
        var selectedGrade by remember { mutableStateOf<String?>(null) }
        var gradeExpanded by remember { mutableStateOf(false) }
        val gradeOptions = remember(gradeNamesByKey) {
            (gradeNamesByKey.keys + BookMetadataMapper.allGrades().keys)
                .map { it.trim().uppercase() }
                .filter { it.isNotBlank() }
                .distinct()
        }
        val selectedGradeLabel = selectedGrade?.let {
            CurriculumDisplayFormatter.gradeDisplayName(it, gradeNamesByKey)
        } ?: "تلقائي"
        AlertDialog(
            onDismissRequest = { showAddLearnerDialog = false },
            containerColor = EduWhite,
            title = { Text("إضافة طالب جديد", color = EduInk) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("اسم الطالب") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("entry_new_learner_name_input")
                    )
                    ExposedDropdownMenuBox(
                        expanded = gradeExpanded,
                        onExpandedChange = { gradeExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedGradeLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("الصف الدراسي (اختياري)") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(gradeExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("entry_learner_grade_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = gradeExpanded,
                            onDismissRequest = { gradeExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("تلقائي") },
                                onClick = {
                                    selectedGrade = null
                                    gradeExpanded = false
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("entry_new_learner_grade_AUTO")
                            )
                            gradeOptions.forEach { key ->
                                DropdownMenuItem(
                                    text = { Text(CurriculumDisplayFormatter.gradeDisplayName(key, gradeNamesByKey)) },
                                    onClick = {
                                        selectedGrade = key
                                        gradeExpanded = false
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("entry_new_learner_grade_$key")
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddLearner(nameInput.trim(), selectedGrade)
                        showAddLearnerDialog = false
                    },
                    enabled = nameInput.trim().isNotEmpty(),
                    modifier = Modifier.testTag("entry_confirm_add_learner_button")
                ) {
                    Text("إضافة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddLearnerDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showAddParentDialog) {
        var parentNameInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddParentDialog = false },
            containerColor = EduWhite,
            title = { Text("إضافة ولي أمر جديد", color = EduInk) },
            text = {
                OutlinedTextField(
                    value = parentNameInput,
                    onValueChange = { parentNameInput = it },
                    label = { Text("اسم ولي الأمر") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("entry_new_parent_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddParent(parentNameInput.trim())
                        showAddParentDialog = false
                    },
                    enabled = parentNameInput.trim().isNotEmpty(),
                    modifier = Modifier.testTag("entry_confirm_add_parent_button")
                ) {
                    Text("إضافة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddParentDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun RoleChoiceCard(
    title: String,
    badgeText: String,
    description: String,
    ctaLabel: String,
    icon: ImageVector,
    accentColor: Color,
    containerTint: Color,
    buttonContainer: Color,
    buttonContent: Color,
    testTag: String,
    extraContent: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerTint,
        border = BorderStroke(1.3.dp, accentColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(50.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = EduInk,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = EduMuted
            )

            extraContent?.invoke()

            Button(
                onClick = onClick,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = buttonContainer,
                    contentColor = buttonContent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag(testTag)
            ) {
                Text(
                    text = ctaLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
