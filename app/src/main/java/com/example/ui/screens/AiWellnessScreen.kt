package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ai.AiChatMessage
import com.example.core.ai.PrakritiAnalysisResult
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.data.model.DoshaType
import com.example.data.model.Medicine
import com.example.data.model.MedicineCategory
import com.example.data.model.PrakritiAssessmentRecord
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.UiState
import com.example.ui.theme.KaphaSage
import com.example.ui.theme.PittaAmber
import com.example.ui.theme.SuccessJade
import com.example.ui.theme.VataSlate
import com.example.ui.viewmodel.AiWellnessViewModel
import com.example.ui.viewmodel.prakritiQuestions

@Composable
fun AiWellnessScreen(
    viewModel: AiWellnessViewModel,
    approvedMedicines: List<Medicine>,
    existingAssessment: PrakritiAssessmentRecord?,
    userDoshaProfile: String,
    isGuest: Boolean,
    onSaveAssessmentToProfile: (PrakritiAnalysisResult) -> Unit,
    onBookVaidyaClick: () -> Unit,
    onExploreCategoryClick: (String) -> Unit,
    onRequestSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(existingAssessment?.id) {
        if (existingAssessment != null) {
            viewModel.loadExistingAssessment(existingAssessment)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = strings.aiScreenTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (language == AppLanguage.HINDI) {
                            "AI संचालित • पारंपरिक आयुर्वेदिक मार्गदर्शन"
                        } else {
                            "AI-guided • Traditional Ayurvedic wellness"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            DisclaimerBanner(text = strings.aiMedicalDisclaimer)
        }

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(strings.aiTabQuiz) },
                modifier = Modifier.testTag("ai_tab_quiz")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(strings.aiTabChat) },
                modifier = Modifier.testTag("ai_tab_chat")
            )
        }

        when (selectedTab) {
            0 -> PrakritiQuizPane(
                currentStep = uiState.currentStep,
                selectedOptions = uiState.selectedOptions,
                analysisState = uiState.analysisState,
                savedToProfile = uiState.savedToProfile,
                isGuest = isGuest,
                onSelectOption = viewModel::selectAnswer,
                onPrev = viewModel::previousStep,
                onNext = viewModel::nextStep,
                onAnalyze = { viewModel.analyzePrakriti(language, approvedMedicines) },
                onRetake = viewModel::resetQuiz,
                onSaveToProfile = { result ->
                    if (isGuest) {
                        onRequestSignIn()
                    } else {
                        onSaveAssessmentToProfile(result)
                        viewModel.markSavedToProfile()
                    }
                },
                onBookVaidyaClick = onBookVaidyaClick,
                onExploreCategoryClick = onExploreCategoryClick
            )
            else -> WellnessChatPane(
                messages = uiState.messages,
                isStreaming = uiState.isStreamingChat,
                errorMessage = uiState.chatError,
                onSend = { prompt ->
                    viewModel.sendChatMessage(
                        promptText = prompt,
                        language = language,
                        doshaContext = userDoshaProfile,
                        approvedMedicines = approvedMedicines
                    )
                },
                onClearChat = viewModel::clearChat,
                onDismissError = viewModel::clearChatError
            )
        }
    }
}

@Composable
private fun PrakritiQuizPane(
    currentStep: Int,
    selectedOptions: Map<String, Int>,
    analysisState: UiState<PrakritiAnalysisResult>?,
    savedToProfile: Boolean,
    isGuest: Boolean,
    onSelectOption: (String, Int) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onAnalyze: () -> Unit,
    onRetake: () -> Unit,
    onSaveToProfile: (PrakritiAnalysisResult) -> Unit,
    onBookVaidyaClick: () -> Unit,
    onExploreCategoryClick: (String) -> Unit
) {
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val quizTotal = prakritiQuestions.size.coerceAtLeast(1)
    val progress by animateFloatAsState(
        targetValue = (currentStep.coerceIn(0, quizTotal - 1) + 1).toFloat() / quizTotal.toFloat(),
        label = "quiz_progress"
    )

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        when (analysisState) {
            is UiState.Loading -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(28.dp)
                        ) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = if (language == AppLanguage.HINDI) {
                                    "आपकी प्रकृति का विश्लेषण किया जा रहा है..."
                                } else {
                                    "Analyzing your Prakriti constitution..."
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (language == AppLanguage.HINDI) {
                                    "कृपया कुछ क्षण प्रतीक्षा करें"
                                } else {
                                    "Crafting your personalized Dinacharya & herb guide"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = analysisState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onAnalyze,
                                    modifier = Modifier.testTag("quiz_retry_button")
                                ) {
                                    Text(strings.retry)
                                }
                                OutlinedButton(onClick = onRetake) {
                                    Text(strings.quizRetakeCta)
                                }
                            }
                        }
                    }
                }
            }
            is UiState.Success -> {
                item {
                    PrakritiResultCard(
                        result = analysisState.data,
                        savedToProfile = savedToProfile,
                        isGuest = isGuest,
                        onSave = { onSaveToProfile(analysisState.data) },
                        onRetake = onRetake,
                        onBookVaidya = onBookVaidyaClick,
                        onExploreCategory = onExploreCategoryClick
                    )
                }
            }
            null -> {
                val total = prakritiQuestions.size
                val question = prakritiQuestions[currentStep.coerceIn(0, total - 1)]
                val qText = if (language == AppLanguage.HINDI) question.questionHi else question.questionEn
                val options = if (language == AppLanguage.HINDI) question.optionsHi else question.optionsEn
                val selectedIdx = selectedOptions[question.id]

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = strings.quizIntroTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = strings.quizIntroSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${strings.quizStepLabel} ${currentStep + 1} / $total",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${selectedOptions.size}/$total",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(18.dp)
                        ) {
                            Text(
                                text = qText,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            options.forEachIndexed { idx, label ->
                                val isSelected = selectedIdx == idx
                                Surface(
                                    onClick = { onSelectOption(question.id, idx) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("quiz_option_${question.id}_$idx")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.Spa,
                                            contentDescription = null,
                                            tint = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onPrev,
                            enabled = currentStep > 0,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quiz_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(strings.quizBack)
                        }
                        if (currentStep < total - 1) {
                            Button(
                                onClick = onNext,
                                enabled = selectedIdx != null,
                                modifier = Modifier
                                    .weight(1.3f)
                                    .testTag("quiz_next_button")
                            ) {
                                Text(strings.quizNext)
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            Button(
                                onClick = onAnalyze,
                                enabled = selectedOptions.size == total,
                                modifier = Modifier
                                    .weight(1.5f)
                                    .testTag("quiz_analyze_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(strings.quizAnalyzeCta)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrakritiResultCard(
    result: PrakritiAnalysisResult,
    savedToProfile: Boolean,
    isGuest: Boolean,
    onSave: () -> Unit,
    onRetake: () -> Unit,
    onBookVaidya: () -> Unit,
    onExploreCategory: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val doshaLabel = DoshaType.fromKey(result.primaryDosha).label

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(18.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.quizResultTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = doshaLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = result.headline,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = result.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                DoshaBarRow(label = "Vata", percent = result.vataScore, color = VataSlate)
                DoshaBarRow(label = "Pitta", percent = result.pittaScore, color = PittaAmber)
                DoshaBarRow(label = "Kapha", percent = result.kaphaScore, color = KaphaSage)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onSave,
                        enabled = !savedToProfile || isGuest,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quiz_save_profile_button")
                    ) {
                        Icon(
                            imageVector = if (savedToProfile && !isGuest) Icons.Rounded.BookmarkAdded else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (savedToProfile && !isGuest) strings.quizSavedNotice else strings.quizSaveToProfile)
                    }
                    OutlinedButton(
                        onClick = onRetake,
                        modifier = Modifier.testTag("quiz_retake_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = strings.quizRetakeCta,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (result.dailyRoutine.isNotEmpty()) {
            GuidanceBulletCard(title = strings.quizDailyRoutine, bullets = result.dailyRoutine)
        }
        if (result.dietTips.isNotEmpty()) {
            GuidanceBulletCard(title = strings.quizDietGuidance, bullets = result.dietTips)
        }

        if (result.recommendedCategories.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = strings.quizMatchedCategories,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        result.recommendedCategories.forEach { catKey ->
                            val cat = MedicineCategory.fromKey(catKey)
                            FilterChip(
                                selected = false,
                                onClick = { onExploreCategory(cat.key) },
                                label = { Text(cat.label) }
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = onBookVaidya,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quiz_book_vaidya_cta")
        ) {
            Icon(
                imageVector = Icons.Rounded.MedicalServices,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(strings.quizBookVaidyaCta)
        }
    }
}

@Composable
private fun DoshaBarRow(label: String, percent: Int, color: Color) {
    val fraction by animateFloatAsState(
        targetValue = percent.coerceIn(0, 100) / 100f,
        label = "dosha_bar_$label"
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            Text("$percent%", style = MaterialTheme.typography.labelLarge, color = color, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun GuidanceBulletCard(title: String, bullets: List<String>) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            bullets.forEach { tip ->
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = SuccessJade,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(15.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = tip,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun WellnessChatPane(
    messages: List<AiChatMessage>,
    isStreaming: Boolean,
    errorMessage: String?,
    onSend: (String) -> Unit,
    onClearChat: () -> Unit,
    onDismissError: () -> Unit
) {
    val strings = LocalAppStrings.current
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            item {
                ChatBubble(
                    message = AiChatMessage(role = "model", text = strings.chatWelcome),
                    isStreaming = false
                )
            }
            if (messages.isEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(strings.chatQuickPrompts) { prompt ->
                            AssistChip(
                                onClick = { onSend(prompt) },
                                label = { Text(prompt) }
                            )
                        }
                    }
                }
            }
            items(messages) { msg ->
                val isLastStreaming = isStreaming && msg === messages.lastOrNull() && msg.role == "model"
                ChatBubble(message = msg, isStreaming = isLastStreaming)
            }
            if (errorMessage != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onDismissError) {
                                Text(strings.retry)
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = onClearChat,
                        enabled = !isStreaming,
                        modifier = Modifier.testTag("ai_chat_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "New chat",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text(strings.chatPlaceholder) },
                    maxLines = 3,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_chat_input")
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val toSend = draft.trim()
                        if (toSend.isNotEmpty()) {
                            draft = ""
                            onSend(toSend)
                        }
                    },
                    enabled = draft.isNotBlank() && !isStreaming,
                    modifier = Modifier.testTag("ai_chat_send_button")
                ) {
                    if (isStreaming) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = strings.chatSend,
                            tint = if (draft.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(message: AiChatMessage, isStreaming: Boolean) {
    val isUser = message.role == "user"
    Row(
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            color = if (isUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Text(
                text = if (message.text.isBlank() && isStreaming) "..." else message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}
