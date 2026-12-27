package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ai.AiChatMessage
import com.example.core.ai.AiWellnessService
import com.example.core.ai.PrakritiAnalysisResult
import com.example.core.ai.PrakritiQuizAnswer
import com.example.core.i18n.AppLanguage
import com.example.data.model.Medicine
import com.example.data.model.PrakritiAssessmentRecord
import com.example.ui.components.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PrakritiQuestion(
    val id: String,
    val questionEn: String,
    val questionHi: String,
    val optionsEn: List<String>,
    val optionsHi: List<String>
)

val prakritiQuestions: List<PrakritiQuestion> = listOf(
    PrakritiQuestion(
        id = "frame",
        questionEn = "How would you describe your natural body frame?",
        questionHi = "आपकी प्राकृतिक शारीरिक बनावट कैसी है?",
        optionsEn = listOf(
            "Lean, light, narrow shoulders or joints",
            "Medium, athletic, well-proportioned build",
            "Broad, sturdy, gains weight easily"
        ),
        optionsHi = listOf(
            "दुबला-पतला, हल्का शरीर या पतले जोड़",
            "मध्यम, सुगठित और संतुलित बनावट",
            "चौड़ा, मजबूत, आसानी से वजन बढ़ता है"
        )
    ),
    PrakritiQuestion(
        id = "skin",
        questionEn = "How does your skin usually feel through the seasons?",
        questionHi = "अधिकांश मौसमों में आपकी त्वचा कैसी रहती है?",
        optionsEn = listOf(
            "Dry, rough, cool, or prone to flaking",
            "Warm, sensitive, slightly oily or prone to redness",
            "Smooth, soft, thick, or naturally moisturized"
        ),
        optionsHi = listOf(
            "रूखी, ठंडी या जल्दी फटने वाली",
            "गर्म, संवेदनशील या हल्की तैलीय / लालिमा वाली",
            "मुलायम, चिकनी और प्राकृतिक रूप से नम"
        )
    ),
    PrakritiQuestion(
        id = "appetite",
        questionEn = "What is your typical appetite and digestion rhythm?",
        questionHi = "आपकी भूख और पाचन की सामान्य स्थिति कैसी है?",
        optionsEn = listOf(
            "Variable appetite; occasional gas or bloating",
            "Strong, sharp hunger; gets irritable if meals are delayed",
            "Steady, mild hunger; feels heavy after big meals"
        ),
        optionsHi = listOf(
            "कभी तेज़ कभी कम भूख; गैस या फूलने की समस्या",
            "तेज़ भूख; देर होने पर चिड़चिड़ापन या जलन",
            "संतुलित/कम भूख; भारी भोजन के बाद सुस्ती"
        )
    ),
    PrakritiQuestion(
        id = "sleep",
        questionEn = "How do you usually sleep at night?",
        questionHi = "रात में आपकी नींद कैसी होती है?",
        optionsEn = listOf(
            "Light sleeper, wakes easily, racing thoughts",
            "Moderate 6–7 hours, vivid dreams, wakes warm",
            "Deep, heavy sleeper, loves sleeping in"
        ),
        optionsHi = listOf(
            "हल्की नींद, जल्दी टूटती है, मन में विचार चलते हैं",
            "मध्यम 6–7 घंटे, स्पष्ट सपने, गर्मी लग सकती है",
            "गहरी और लंबी नींद, सुबह उठने में आलस"
        )
    ),
    PrakritiQuestion(
        id = "climate",
        questionEn = "Which weather makes you feel most comfortable?",
        questionHi = "किस मौसम में आप सबसे अधिक सहज महसूस करते हैं?",
        optionsEn = listOf(
            "Warm, sunny, and humid weather",
            "Cool, breezy, and shaded environments",
            "Warm, dry, and brisk weather"
        ),
        optionsHi = listOf(
            "गर्म, धूप वाला और हल्का नम मौसम",
            "ठंडा, हवादार और छायादार मौसम",
            "गर्म, सूखा और ताज़ा मौसम"
        )
    ),
    PrakritiQuestion(
        id = "energy",
        questionEn = "How does your daily energy usually flow?",
        questionHi = "दिनभर आपकी ऊर्जा का स्तर कैसा रहता है?",
        optionsEn = listOf(
            "Bursts of energy followed by sudden fatigue",
            "Focused, driven, and intense until burnout",
            "Slow to start, steady stamina through the day"
        ),
        optionsHi = listOf(
            "कभी बहुत सक्रिय, फिर अचानक थकान",
            "लक्ष्य-केंद्रित और तेज़ ऊर्जा, पर जल्दी तनाव",
            "धीरे शुरुआत, लेकिन दिनभर स्थिर सहनशक्ति"
        )
    ),
    PrakritiQuestion(
        id = "stress",
        questionEn = "How do you typically respond under stress?",
        questionHi = "तनाव की स्थिति में आपकी सामान्य प्रतिक्रिया क्या होती है?",
        optionsEn = listOf(
            "Worry, restlessness, or overthinking",
            "Impatience, frustration, or sharp reactions",
            "Quiet withdrawal, sluggishness, or comfort eating"
        ),
        optionsHi = listOf(
            "चिंता, बेचैनी या बहुत अधिक सोचना",
            "अधीरता, गुस्सा या तीखी प्रतिक्रिया",
            "चुप हो जाना, आलस या ज़्यादा खाना"
        )
    ),
    PrakritiQuestion(
        id = "mind",
        questionEn = "How would friends describe your speech & thinking?",
        questionHi = "मित्र आपकी बातचीत और सोचने के तरीके को कैसे बताते हैं?",
        optionsEn = listOf(
            "Fast, creative, spontaneous, jumps between ideas",
            "Clear, articulate, analytical, decisive",
            "Calm, thoughtful, soft-spoken, steady memory"
        ),
        optionsHi = listOf(
            "तेज़, रचनात्मक, नए विचारों से भरपूर",
            "स्पष्ट, तार्किक और निर्णायक",
            "शांत, सौम्य और अच्छी स्थायी स्मरण शक्ति"
        )
    )
)

data class AiWellnessUiState(
    val currentStep: Int = 0,
    val selectedOptions: Map<String, Int> = emptyMap(),
    val analysisState: UiState<PrakritiAnalysisResult>? = null,
    val savedToProfile: Boolean = false,
    val messages: List<AiChatMessage> = emptyList(),
    val isStreamingChat: Boolean = false,
    val chatError: String? = null
)

class AiWellnessViewModel(
    private val aiService: AiWellnessService
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiWellnessUiState())
    val uiState: StateFlow<AiWellnessUiState> = _uiState.asStateFlow()

    private var activeChatJob: Job? = null

    fun selectAnswer(questionId: String, optionIndex: Int) {
        _uiState.value = _uiState.value.copy(
            selectedOptions = _uiState.value.selectedOptions + (questionId to optionIndex)
        )
    }

    fun nextStep() {
        val next = (_uiState.value.currentStep + 1).coerceAtMost(prakritiQuestions.lastIndex)
        _uiState.value = _uiState.value.copy(currentStep = next)
    }

    fun previousStep() {
        val prev = (_uiState.value.currentStep - 1).coerceAtLeast(0)
        _uiState.value = _uiState.value.copy(currentStep = prev)
    }

    fun resetQuiz() {
        _uiState.value = _uiState.value.copy(
            currentStep = 0,
            selectedOptions = emptyMap(),
            analysisState = null,
            savedToProfile = false
        )
    }

    fun loadExistingAssessment(record: PrakritiAssessmentRecord?) {
        if (record == null || _uiState.value.analysisState != null) return
        _uiState.value = _uiState.value.copy(
            analysisState = UiState.Success(
                PrakritiAnalysisResult(
                    vataScore = record.vataScore,
                    pittaScore = record.pittaScore,
                    kaphaScore = record.kaphaScore,
                    primaryDosha = record.primaryDosha,
                    headline = record.headline,
                    summary = record.summary,
                    dailyRoutine = record.dailyRoutine,
                    dietTips = record.dietTips,
                    recommendedCategories = record.recommendedCategories,
                    shouldBookVaidya = true
                )
            ),
            savedToProfile = true
        )
    }

    fun markSavedToProfile() {
        _uiState.value = _uiState.value.copy(savedToProfile = true)
    }

    private fun buildCatalogSummary(medicines: List<Medicine>): String =
        medicines.filter { !it.isOutOfStock() }.take(14).joinToString("\n") { med ->
            "- ${med.name} (${med.category}, ${med.doshaSuitability}): ${med.symptoms.take(60)}"
        }

    fun analyzePrakriti(language: AppLanguage, approvedMedicines: List<Medicine>) {
        val selections = _uiState.value.selectedOptions
        val answers = prakritiQuestions.mapNotNull { q ->
            val idx = selections[q.id] ?: return@mapNotNull null
            val qText = if (language == AppLanguage.HINDI) q.questionHi else q.questionEn
            val optText = if (language == AppLanguage.HINDI) {
                q.optionsHi.getOrNull(idx) ?: q.optionsEn[idx]
            } else {
                q.optionsEn[idx]
            }
            PrakritiQuizAnswer(question = qText, selectedOption = optText)
        }
        if (answers.size < prakritiQuestions.size) return

        _uiState.value = _uiState.value.copy(
            analysisState = UiState.Loading,
            savedToProfile = false
        )
        viewModelScope.launch {
            try {
                val result = aiService.analyzePrakriti(
                    answers = answers,
                    language = language,
                    catalogSummary = buildCatalogSummary(approvedMedicines)
                )
                _uiState.value = _uiState.value.copy(analysisState = UiState.Success(result))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    analysisState = UiState.Error(
                        e.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "Unable to reach the AI wellness service. Please check your connection and try again."
                    )
                )
            }
        }
    }

    fun sendChatMessage(
        promptText: String,
        language: AppLanguage,
        doshaContext: String,
        approvedMedicines: List<Medicine>
    ) {
        val trimmed = promptText.trim()
        if (trimmed.isEmpty() || _uiState.value.isStreamingChat) return

        val historySnapshot = _uiState.value.messages
        val updatedWithUser = historySnapshot + AiChatMessage(role = "user", text = trimmed)
        val placeholderIndex = updatedWithUser.size
        _uiState.value = _uiState.value.copy(
            messages = updatedWithUser + AiChatMessage(role = "model", text = ""),
            isStreamingChat = true,
            chatError = null
        )

        activeChatJob?.cancel()
        activeChatJob = viewModelScope.launch {
            try {
                val finalReply = aiService.streamWellnessReply(
                    history = historySnapshot,
                    userMessage = trimmed,
                    language = language,
                    doshaContext = doshaContext,
                    catalogSummary = buildCatalogSummary(approvedMedicines),
                    onPartialText = { partial ->
                        val current = _uiState.value.messages.toMutableList()
                        if (placeholderIndex < current.size) {
                            current[placeholderIndex] = AiChatMessage(role = "model", text = partial)
                            _uiState.value = _uiState.value.copy(messages = current)
                        }
                    }
                )
                val finalList = _uiState.value.messages.toMutableList()
                if (placeholderIndex < finalList.size) {
                    finalList[placeholderIndex] = AiChatMessage(
                        role = "model",
                        text = finalReply.ifBlank { "I could not generate a response right now. Please try rephrasing your question." }
                    )
                }
                _uiState.value = _uiState.value.copy(
                    messages = finalList,
                    isStreamingChat = false
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val rolledBack = _uiState.value.messages.filterIndexed { idx, _ -> idx != placeholderIndex }
                _uiState.value = _uiState.value.copy(
                    messages = rolledBack,
                    isStreamingChat = false,
                    chatError = e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "AI assistant could not respond right now. Please try again."
                )
            }
        }
    }

    fun clearChatError() {
        _uiState.value = _uiState.value.copy(chatError = null)
    }

    fun clearChat() {
        activeChatJob?.cancel()
        _uiState.value = _uiState.value.copy(
            messages = emptyList(),
            isStreamingChat = false,
            chatError = null
        )
    }
}
