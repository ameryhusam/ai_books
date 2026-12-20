package com.example.ui.auth

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.EduMiniApplication
import com.example.R
import com.example.data.local.EduMiniDatabase
import com.example.data.local.UserAccountEntity
import com.example.data.workspace.BookMetadataMapper
import com.example.domain.curriculum.CurriculumDisplayFormatter
import com.example.model.LearnerProfile
import com.example.model.ParentProfile
import com.example.ui.theme.EduBg
import com.example.ui.theme.EduFieldBg
import com.example.ui.theme.EduGreen
import com.example.ui.theme.EduGreenDark
import com.example.ui.theme.EduInk
import com.example.ui.theme.EduLine
import com.example.ui.theme.EduMint
import com.example.ui.theme.EduMuted
import com.example.ui.theme.EduRed
import com.example.ui.theme.EduWhite
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.util.UUID

internal fun isFirebaseReady(context: Context): Boolean =
    EduMiniApplication.ensureFirebaseInitialized(context)

internal fun safeFirebaseAuth(context: Context): FirebaseAuth? =
    if (isFirebaseReady(context)) runCatching { Firebase.auth }.getOrNull() else null

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@SuppressLint("DiscouragedApi")
internal fun resolveDefaultWebClientId(context: Context): String {
    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    if (resId == 0) return ""
    return runCatching { context.getString(resId).trim() }.getOrDefault("")
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val auth = safeFirebaseAuth(context)
    if (auth == null) {
        onUnauthenticated()
        return
    }
    if (auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = resolveDefaultWebClientId(context)
    if (clientId.isEmpty()) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

internal tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val auth = safeFirebaseAuth(context)
    if (auth == null) {
        onAuthError("خدمات Firebase Auth غير مهيأة في هذا البناء (استخدم تبويب الدخول المحلي وإضافة مستخدم).")
        return
    }
    val clientId = resolveDefaultWebClientId(context)
    if (clientId.isEmpty()) {
        onAuthError("إعدادات Google Sign-In غير مكتملة (default_web_client_id مفقود).")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val activity = context.findActivity()
                ?: throw IllegalStateException("يتطلب تسجيل الدخول واجهة Activity صالحة.")
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("نوع بيانات الاعتماد المستلم غير متوقع.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("AuthMonitor", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            val (code, msg) = AuthDiagnosticLogger.logSignInError(e)
            onAuthError("فشل الدخول [$code]: $msg")
        }
    }
}

fun signOutFromFirebase(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    context: Context? = null,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                if (context == null || isFirebaseReady(context)) {
                    runCatching { Firebase.auth.signOut() }
                        .onFailure { Log.w("Auth", "Skipped FirebaseAuth signOut: ${it.message}") }
                }
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun GoogleSignInButton(
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }

    Button(
        onClick = {
            isLoading = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isLoading = false
                    onAuthError(msg)
                },
                scope = scope,
                onAuthCancelled = { isLoading = false }
            )
        },
        enabled = !isLoading,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = EduGreen,
            contentColor = EduWhite
        ),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("google_sign_in_button")
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = EduWhite,
                strokeWidth = 2.dp
            )
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Login,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = stringResource(R.string.auth_google_sign_in_cta),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private val authProfileJson = Json { ignoreUnknownKeys = true }
private const val AUTH_LEARNER_PREFS = "edumini_learner_profiles"

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onBypassForDemo: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var checkingSilentSignIn by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var lastErrorCode by remember { mutableStateOf<String?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) }

    var localLearners by remember { mutableStateOf(listOf(LearnerProfile.DEFAULT)) }
    var activeLearnerId by remember { mutableStateOf(LearnerProfile.DEFAULT_USER_ID) }
    var localParents by remember { mutableStateOf(listOf(ParentProfile.DEFAULT)) }
    var activeParentId by remember { mutableStateOf(ParentProfile.DEFAULT_PARENT_ID) }
    var showAddLearnerDialog by remember { mutableStateOf(false) }
    var showAddParentDialog by remember { mutableStateOf(false) }
    var localUserFeedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences(AUTH_LEARNER_PREFS, Context.MODE_PRIVATE)
        val rawLearners = prefs.getString("profiles_json", null)
        val loadedLearners = if (!rawLearners.isNullOrBlank()) {
            runCatching { authProfileJson.decodeFromString<List<LearnerProfile>>(rawLearners) }
                .getOrDefault(emptyList())
        } else emptyList()
        val normalizedLearners = loadedLearners
            .distinctBy { it.userId }
            .let { items ->
                if (items.any { it.userId == LearnerProfile.DEFAULT_USER_ID }) items
                else listOf(LearnerProfile.DEFAULT) + items
            }
        localLearners = normalizedLearners
        val savedLearnerId = prefs.getString("active_learner_id", LearnerProfile.DEFAULT_USER_ID)
            ?: LearnerProfile.DEFAULT_USER_ID
        activeLearnerId = if (normalizedLearners.any { it.userId == savedLearnerId }) savedLearnerId else LearnerProfile.DEFAULT_USER_ID

        val dbParents = withContext(Dispatchers.IO) {
            runCatching {
                EduMiniDatabase.getInstance(context).eduMiniDao()
                    .getUsersByRoleSnapshot(UserAccountEntity.ROLE_PARENT)
                    .map { ParentProfile(userId = it.userId, displayName = it.displayName, isDefault = it.isDefault) }
            }.getOrDefault(emptyList())
        }
        val normalizedParents = (listOf(ParentProfile.DEFAULT) + dbParents).distinctBy { it.userId }
        localParents = normalizedParents
        val savedParentId = prefs.getString("active_parent_id", ParentProfile.DEFAULT_PARENT_ID)
            ?: ParentProfile.DEFAULT_PARENT_ID
        activeParentId = if (normalizedParents.any { it.userId == savedParentId }) savedParentId else ParentProfile.DEFAULT_PARENT_ID

        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                checkingSilentSignIn = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                checkingSilentSignIn = false
            },
            scope = scope
        )
    }

    fun persistSelectedLearner(profiles: List<LearnerProfile>, nextActiveId: String) {
        localLearners = profiles
        activeLearnerId = nextActiveId
        context.getSharedPreferences(AUTH_LEARNER_PREFS, Context.MODE_PRIVATE).edit()
            .putString("profiles_json", authProfileJson.encodeToString(profiles))
            .putString("active_learner_id", nextActiveId)
            .apply()
    }

    fun addLocalLearner(name: String, gradeKey: String?) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        val cleanGrade = gradeKey?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
        val existing = localLearners.firstOrNull { it.displayName.equals(cleanName, ignoreCase = true) }
        val target = existing?.copy(enrolledGradeKey = cleanGrade ?: existing.enrolledGradeKey) ?: LearnerProfile(
            userId = "learner_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
            displayName = cleanName,
            enrolledGradeKey = cleanGrade
        )
        val updated = if (existing != null) {
            localLearners.map { if (it.userId == existing.userId) target else it }
        } else {
            localLearners + target
        }
        persistSelectedLearner(updated, target.userId)
        scope.launch(Dispatchers.IO) {
            runCatching {
                val nowIso = Instant.now().toString()
                EduMiniDatabase.getInstance(context).eduMiniDao().upsertUserAccount(
                    UserAccountEntity(
                        userId = target.userId,
                        role = UserAccountEntity.ROLE_LEARNER,
                        displayName = target.displayName,
                        enrolledGradeKey = target.enrolledGradeKey,
                        isDefault = target.userId == LearnerProfile.DEFAULT_USER_ID,
                        isActive = true,
                        createdAt = nowIso,
                        updatedAt = nowIso
                    )
                )
            }
        }
        val gradeLabel = target.enrolledGradeKey?.let { CurriculumDisplayFormatter.gradeDisplayName(it) }
        localUserFeedback = if (gradeLabel != null) {
            "تمت إضافة الطالب «${target.displayName}» ($gradeLabel) وتفعيله"
        } else {
            "تمت إضافة الطالب «${target.displayName}» وتفعيله"
        }
    }

    fun addLocalParent(name: String) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        val existing = localParents.firstOrNull { it.displayName.equals(cleanName, ignoreCase = true) }
        val target = existing ?: ParentProfile(
            userId = "parent_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
            displayName = cleanName,
            isDefault = false
        )
        localParents = (localParents + target).distinctBy { it.userId }
        activeParentId = target.userId
        context.getSharedPreferences(AUTH_LEARNER_PREFS, Context.MODE_PRIVATE).edit()
            .putString("active_parent_id", target.userId)
            .apply()
        scope.launch(Dispatchers.IO) {
            runCatching {
                val nowIso = Instant.now().toString()
                EduMiniDatabase.getInstance(context).eduMiniDao().upsertUserAccount(
                    UserAccountEntity(
                        userId = target.userId,
                        role = UserAccountEntity.ROLE_PARENT,
                        displayName = target.displayName,
                        isDefault = target.isDefault,
                        isActive = true,
                        createdAt = nowIso,
                        updatedAt = nowIso
                    )
                )
            }
        }
        localUserFeedback = "تمت إضافة ولي الأمر «${target.displayName}» وتفعيله"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(EduBg)
            .statusBarsPadding()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 500.dp),
            shape = RoundedCornerShape(24.dp),
            color = EduWhite,
            border = BorderStroke(1.dp, EduLine),
            shadowElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = EduMint,
                    tonalElevation = 1.dp,
                    border = BorderStroke(1.dp, EduGreen.copy(alpha = 0.14f)),
                    modifier = Modifier.fillMaxWidth().height(126.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_library_banner),
                            contentDescription = stringResource(R.string.cd_hero_banner),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            EduGreenDark.copy(alpha = 0.28f)
                                        )
                                    )
                                )
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = EduGreenDark,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.auth_screen_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = EduInk,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.auth_screen_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = EduMuted,
                    textAlign = TextAlign.Center
                )

                PrimaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = EduFieldBg,
                    contentColor = EduGreenDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.testTag("auth_tab_google"),
                        text = {
                            Text(
                                text = "حساب Google",
                                fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.testTag("auth_tab_local"),
                        text = {
                            Text(
                                text = "الدخول المحلي وإضافة مستخدم",
                                fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    )
                }

                if (selectedTab == 0) {
                    if (checkingSilentSignIn) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = EduGreen,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = stringResource(R.string.auth_checking_session),
                                style = MaterialTheme.typography.bodySmall,
                                color = EduMuted
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = EduFieldBg,
                        border = BorderStroke(1.dp, EduLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = null,
                                    tint = EduGreenDark,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "المزامنة السحابية وتحديد الدور تلقائياً",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = EduInk,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "سجّل بحساب Google للوصول إلى مسوداتك، سجل تقدم الطالب، ودورك السحابي الموثّق.",
                                style = MaterialTheme.typography.bodySmall,
                                color = EduMuted
                            )
                            GoogleSignInButton(
                                onAuthSuccess = {
                                    errorMessage = null
                                    lastErrorCode = null
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    errorMessage = msg
                                    lastErrorCode = msg.substringAfter("[").substringBefore("]")
                                }
                            )
                            errorMessage?.let { msg ->
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EduRed,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    AuthMonitorDiagnosticCard(
                        lastErrorCode = lastErrorCode,
                        lastErrorMessage = errorMessage
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = EduFieldBg,
                        border = BorderStroke(1.dp, EduLine),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "الطلاب (${localLearners.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EduInk,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(
                                    onClick = { showAddLearnerDialog = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("auth_add_learner_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("إضافة طالب", color = EduGreenDark, fontWeight = FontWeight.Bold)
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                localLearners.forEach { profile ->
                                    val selected = profile.userId == activeLearnerId
                                    val gradeLabel = profile.enrolledGradeKey?.takeIf { it.isNotBlank() }?.let {
                                        CurriculumDisplayFormatter.gradeDisplayName(it)
                                    } ?: "تلقائي"
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (selected) EduGreen else EduWhite,
                                        border = BorderStroke(1.dp, if (selected) EduGreenDark else EduLine),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(18.dp))
                                            .minimumInteractiveComponentSize()
                                            .clickable { persistSelectedLearner(localLearners, profile.userId) }
                                            .testTag("auth_learner_chip_${profile.userId}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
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

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "أولياء الأمور (${localParents.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EduInk,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(
                                    onClick = { showAddParentDialog = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("auth_add_parent_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = EduGreenDark, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("إضافة ولي أمر", color = EduGreenDark, fontWeight = FontWeight.Bold)
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                localParents.forEach { parent ->
                                    val selected = parent.userId == activeParentId
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (selected) EduGreenDark else EduWhite,
                                        border = BorderStroke(1.dp, if (selected) EduGreenDark else EduLine),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(18.dp))
                                            .minimumInteractiveComponentSize()
                                            .clickable {
                                                activeParentId = parent.userId
                                                context.getSharedPreferences(AUTH_LEARNER_PREFS, Context.MODE_PRIVATE)
                                                    .edit().putString("active_parent_id", parent.userId).apply()
                                            }
                                            .testTag("auth_parent_chip_${parent.userId}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.FamilyRestroom,
                                                contentDescription = null,
                                                tint = if (selected) EduWhite else EduMuted,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = parent.displayName,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) EduWhite else EduInk,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }

                            localUserFeedback?.let { feedback ->
                                Text(
                                    text = feedback,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EduGreenDark,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    val activeLearnerName = localLearners.firstOrNull { it.userId == activeLearnerId }?.displayName
                        ?: LearnerProfile.DEFAULT.displayName
                    Button(
                        onClick = onBypassForDemo,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EduGreen,
                            contentColor = EduWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("demo_mode_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "متابعة الدخول المحلي ($activeLearnerName)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (showAddLearnerDialog) {
        var nameInput by remember { mutableStateOf("") }
        var selectedGrade by remember { mutableStateOf<String?>(null) }
        var gradeExpanded by remember { mutableStateOf(false) }
        val selectedGradeLabel = selectedGrade?.let { CurriculumDisplayFormatter.gradeDisplayName(it) } ?: "تلقائي"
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
                            .testTag("auth_new_learner_name_input")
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
                                .testTag("auth_learner_grade_dropdown")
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
                                    .testTag("auth_new_learner_grade_AUTO")
                            )
                            BookMetadataMapper.allGrades().keys.forEach { key ->
                                DropdownMenuItem(
                                    text = { Text(CurriculumDisplayFormatter.gradeDisplayName(key)) },
                                    onClick = {
                                        selectedGrade = key
                                        gradeExpanded = false
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("auth_new_learner_grade_$key")
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        addLocalLearner(nameInput, selectedGrade)
                        showAddLearnerDialog = false
                    },
                    enabled = nameInput.trim().isNotEmpty(),
                    modifier = Modifier.testTag("auth_confirm_add_learner_button")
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
        var parentName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddParentDialog = false },
            containerColor = EduWhite,
            title = { Text("إضافة ولي أمر جديد", color = EduInk) },
            text = {
                OutlinedTextField(
                    value = parentName,
                    onValueChange = { parentName = it },
                    label = { Text("اسم ولي الأمر") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_new_parent_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        addLocalParent(parentName)
                        showAddParentDialog = false
                    },
                    enabled = parentName.trim().isNotEmpty(),
                    modifier = Modifier.testTag("auth_confirm_add_parent_button")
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
