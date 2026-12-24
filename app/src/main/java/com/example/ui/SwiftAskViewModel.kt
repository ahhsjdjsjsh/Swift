package com.example.ui

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.SpeedMode
import com.example.ai.SwiftAskAiRepository
import com.example.data.PreferencesRepository
import com.example.data.ConversationHistoryRepository
import com.example.data.SavedConversation
import com.example.data.SavedTurn
import com.example.voice.SpeechOutputManager
import com.example.voice.VoiceCaptureManager
import com.example.voice.VoiceState
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "SwiftAskViewModel"

enum class InputSource {
    VOICE,
    TYPED
}

sealed interface AnswerStatus {
    data object Thinking : AnswerStatus
    data object Streaming : AnswerStatus
    data object Completed : AnswerStatus
    data class Error(val message: String) : AnswerStatus
}

data class QaExchange(
    val id: String = UUID.randomUUID().toString(),
    val question: String,
    val inputSource: InputSource,
    val answerText: String = "",
    val status: AnswerStatus = AnswerStatus.Thinking,
    val elapsedMs: Long = 0L,
    val firstTokenMs: Long? = null,
    val speedMode: SpeedMode = SpeedMode.TURBO_3S
)

data class SwiftAskUiState(
    val exchanges: List<QaExchange> = emptyList(),
    val draftText: String = "",
    val speedMode: SpeedMode = SpeedMode.TURBO_3S,
    val autoSpeakEnabled: Boolean = false,
    val voiceState: VoiceState = VoiceState.Idle,
    val speakingItemId: String? = null,
    val isSpeechAvailable: Boolean = true,
    val micPermissionDenied: Boolean = false,
    val savedConversations: List<SavedConversation> = emptyList(),
    val showHistory: Boolean = false,
    val activeTopicId: String? = null
) {
    val isGenerating: Boolean
        get() = exchanges.any { it.status is AnswerStatus.Thinking || it.status is AnswerStatus.Streaming }

    val averageResponseSeconds: Float?
        get() {
            val completed = exchanges.filter { it.status is AnswerStatus.Completed && it.elapsedMs > 0L }
            if (completed.isEmpty()) return null
            return completed.map { it.elapsedMs }.average().toFloat() / 1000f
        }
}

class SwiftAskViewModel(application: Application) : AndroidViewModel(application) {

    private val aiRepository = SwiftAskAiRepository()
    private val preferencesRepository = PreferencesRepository(application)
    private val historyRepository = ConversationHistoryRepository(application)
    private var activeConversationId: String = UUID.randomUUID().toString()
    private var activeTopicId: String? = null
    private val speechOutputManager = SpeechOutputManager(application)
    private val voiceCaptureManager = VoiceCaptureManager(application) { transcript ->
        submitQuestion(question = transcript, source = InputSource.VOICE)
    }

    private val conversationHistory = mutableListOf<Content>()
    private var activeGenerationJob: Job? = null

    private val _uiState = MutableStateFlow(
        SwiftAskUiState(isSpeechAvailable = voiceCaptureManager.isAvailable)
    )
    val uiState: StateFlow<SwiftAskUiState> = _uiState.asStateFlow()

    init {
        _uiState.update { it.copy(savedConversations = historyRepository.load()) }
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                _uiState.update {
                    it.copy(
                        autoSpeakEnabled = prefs.autoSpeakAnswers,
                        speedMode = prefs.speedMode
                    )
                }
            }
        }
        viewModelScope.launch {
            voiceCaptureManager.voiceState.collect { vState ->
                _uiState.update { it.copy(voiceState = vState) }
            }
        }
        viewModelScope.launch {
            speechOutputManager.speakingItemId.collect { speakingId ->
                _uiState.update { it.copy(speakingItemId = speakingId) }
            }
        }
    }

    fun openHistory() { _uiState.update { it.copy(showHistory = true) } }
    fun closeHistory() { _uiState.update { it.copy(showHistory = false) } }

    fun newConversation() {
        activeGenerationJob?.cancel()
        speechOutputManager.stop()
        voiceCaptureManager.cancel()
        activeConversationId = UUID.randomUUID().toString()
        activeTopicId = null
        conversationHistory.clear()
        _uiState.update { it.copy(exchanges = emptyList(), draftText = "", showHistory = false, activeTopicId = null) }
    }

    fun openConversation(id: String) {
        activeGenerationJob?.cancel()
        speechOutputManager.stop()
        val saved = _uiState.value.savedConversations.firstOrNull { it.id == id } ?: return
        activeConversationId = saved.id
        activeTopicId = null
        conversationHistory.clear()
        saved.turns.forEach { turn ->
            conversationHistory.add(content("user") { text(turn.question) })
            conversationHistory.add(content("model") { text(turn.answer) })
        }
        val restored = saved.turns.map { turn ->
            QaExchange(question = turn.question, inputSource = InputSource.TYPED,
                answerText = turn.answer, status = AnswerStatus.Completed)
        }
        _uiState.update { it.copy(exchanges = restored, showHistory = false, draftText = "", activeTopicId = null) }
    }

    fun openPoliceDepartment() {
        activeGenerationJob?.cancel()
        speechOutputManager.stop()
        voiceCaptureManager.cancel()
        activeTopicId = "police_department"
        activeConversationId = "police_department"
        val turns = historyRepository.loadPoliceDepartment()
        conversationHistory.clear()
        turns.forEach { turn ->
            conversationHistory.add(content("user") { text(turn.question) })
            conversationHistory.add(content("model") { text(turn.answer) })
        }
        val restored = turns.map { turn -> QaExchange(question = turn.question, inputSource = InputSource.TYPED,
            answerText = turn.answer, status = AnswerStatus.Completed) }
        _uiState.update { it.copy(exchanges = restored, showHistory = false, draftText = "", activeTopicId = "police_department") }
    }

    fun openHospital() {
        activeGenerationJob?.cancel()
        speechOutputManager.stop()
        voiceCaptureManager.cancel()
        activeTopicId = "hospital"
        activeConversationId = "hospital"
        val turns = historyRepository.loadHospital()
        conversationHistory.clear()
        turns.forEach { turn ->
            conversationHistory.add(content("user") { text(turn.question) })
            conversationHistory.add(content("model") { text(turn.answer) })
        }
        val restored = turns.map { turn -> QaExchange(question = turn.question, inputSource = InputSource.TYPED,
            answerText = turn.answer, status = AnswerStatus.Completed) }
        _uiState.update { it.copy(exchanges = restored, showHistory = false, draftText = "", activeTopicId = "hospital") }
    }

    fun openNewsNetwork() {
        activeGenerationJob?.cancel()
        speechOutputManager.stop()
        voiceCaptureManager.cancel()
        activeTopicId = "news_network"
        activeConversationId = "news_network"
        val turns = historyRepository.loadNewsNetwork()
        conversationHistory.clear()
        turns.forEach { turn ->
            conversationHistory.add(content("user") { text(turn.question) })
            conversationHistory.add(content("model") { text(turn.answer) })
        }
        val restored = turns.map { turn -> QaExchange(question = turn.question, inputSource = InputSource.TYPED,
            answerText = turn.answer, status = AnswerStatus.Completed) }
        _uiState.update { it.copy(exchanges = restored, showHistory = false, draftText = "", activeTopicId = "news_network") }
    }

    fun openGovernment() {
        activeGenerationJob?.cancel()
        speechOutputManager.stop()
        voiceCaptureManager.cancel()
        activeTopicId = "government"
        activeConversationId = "government"
        val turns = historyRepository.loadGovernment()
        conversationHistory.clear()
        turns.forEach { turn ->
            conversationHistory.add(content("user") { text(turn.question) })
            conversationHistory.add(content("model") { text(turn.answer) })
        }
        val restored = turns.map { turn -> QaExchange(question = turn.question, inputSource = InputSource.TYPED,
            answerText = turn.answer, status = AnswerStatus.Completed) }
        _uiState.update { it.copy(exchanges = restored, showHistory = false, draftText = "", activeTopicId = "government") }
    }

    fun openSIS() {
        activeGenerationJob?.cancel()
        speechOutputManager.stop()
        voiceCaptureManager.cancel()
        activeTopicId = "sis"
        activeConversationId = "sis"
        val turns = historyRepository.loadSIS()
        conversationHistory.clear()
        turns.forEach { turn ->
            conversationHistory.add(content("user") { text(turn.question) })
            conversationHistory.add(content("model") { text(turn.answer) })
        }
        val restored = turns.map { turn -> QaExchange(question = turn.question, inputSource = InputSource.TYPED,
            answerText = turn.answer, status = AnswerStatus.Completed) }
        _uiState.update { it.copy(exchanges = restored, showHistory = false, draftText = "", activeTopicId = "sis") }
    }

    fun openMilitaryUnit() {
        activeGenerationJob?.cancel()
        speechOutputManager.stop()
        voiceCaptureManager.cancel()
        activeTopicId = "military_unit"
        activeConversationId = "military_unit"
        val turns = historyRepository.loadMilitaryUnit()
        conversationHistory.clear()
        turns.forEach { turn ->
            conversationHistory.add(content("user") { text(turn.question) })
            conversationHistory.add(content("model") { text(turn.answer) })
        }
        val restored = turns.map { turn -> QaExchange(question = turn.question, inputSource = InputSource.TYPED,
            answerText = turn.answer, status = AnswerStatus.Completed) }
        _uiState.update { it.copy(exchanges = restored, showHistory = false, draftText = "", activeTopicId = "military_unit") }
    }

    fun openAdmin() {
        activeGenerationJob?.cancel()
        speechOutputManager.stop()
        voiceCaptureManager.cancel()
        activeTopicId = "admin"
        activeConversationId = "admin"
        val turns = historyRepository.loadAdmin()
        conversationHistory.clear()
        turns.forEach { turn ->
            conversationHistory.add(content("user") { text(turn.question) })
            conversationHistory.add(content("model") { text(turn.answer) })
        }
        val restored = turns.map { turn -> QaExchange(question = turn.question, inputSource = InputSource.TYPED,
            answerText = turn.answer, status = AnswerStatus.Completed) }
        _uiState.update { it.copy(exchanges = restored, showHistory = false, draftText = "", activeTopicId = "admin") }
    }

    fun deleteConversation(id: String) {
        val updated = _uiState.value.savedConversations.filterNot { it.id == id }
        historyRepository.save(updated)
        _uiState.update { it.copy(savedConversations = updated) }
        if (activeConversationId == id) newConversation()
    }

    fun deleteExchange(id: String) {
        activeGenerationJob?.cancel()
        speechOutputManager.stop()
        val remaining = _uiState.value.exchanges.filterNot { it.id == id }
        conversationHistory.clear()
        remaining.filter { it.status is AnswerStatus.Completed && it.answerText.isNotBlank() }.forEach { exchange ->
            conversationHistory.add(content("user") { text(exchange.question) })
            conversationHistory.add(content("model") { text(exchange.answerText) })
        }
        _uiState.update { it.copy(exchanges = remaining) }
        persistCurrentConversation()
    }

    private fun persistCurrentConversation() {
        val turns = _uiState.value.exchanges
            .filter { it.status is AnswerStatus.Completed && it.answerText.isNotBlank() }
            .map { SavedTurn(it.question, it.answerText) }
        if (activeTopicId == "police_department") {
            historyRepository.savePoliceDepartment(turns)
            return
        }
        if (activeTopicId == "hospital") {
            historyRepository.saveHospital(turns)
            return
        }
        if (activeTopicId == "news_network") {
            historyRepository.saveNewsNetwork(turns)
            return
        }
        if (activeTopicId == "military_unit") {
            historyRepository.saveMilitaryUnit(turns)
            return
        }
        if (activeTopicId == "government") {
            historyRepository.saveGovernment(turns)
            return
        }
        if (activeTopicId == "admin") {
            historyRepository.saveAdmin(turns)
            return
        }
        if (turns.isEmpty()) {
            val updated = _uiState.value.savedConversations.filterNot { it.id == activeConversationId }
            historyRepository.save(updated)
            _uiState.update { it.copy(savedConversations = updated) }
            return
        }
        val title = turns.first().question.take(48)
        val record = SavedConversation(activeConversationId, title, System.currentTimeMillis(), turns)
        val updated = (_uiState.value.savedConversations.filterNot { it.id == activeConversationId } + record)
            .sortedByDescending { it.updatedAt }.take(100)
        historyRepository.save(updated)
        _uiState.update { it.copy(savedConversations = updated) }
    }

    fun onDraftTextChanged(text: String) {
        _uiState.update { it.copy(draftText = text) }
    }

    fun onMicPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(micPermissionDenied = !granted) }
        if (granted) {
            startVoiceCapture()
        }
    }

    fun startVoiceCapture() {
        speechOutputManager.stop()
        _uiState.update { it.copy(micPermissionDenied = false) }
        voiceCaptureManager.startListening()
    }

    fun stopVoiceAndAsk() {
        voiceCaptureManager.stopAndSubmit()
    }

    fun cancelVoiceCapture() {
        voiceCaptureManager.cancel()
    }

    fun dismissVoiceError() {
        voiceCaptureManager.clearError()
        _uiState.update { it.copy(micPermissionDenied = false) }
    }

    fun toggleSpeedMode() {
        val next = when (_uiState.value.speedMode) {
            SpeedMode.TURBO_3S -> SpeedMode.DEEP
            SpeedMode.DEEP -> SpeedMode.TURBO_3S
        }
        _uiState.update { it.copy(speedMode = next) }
        viewModelScope.launch {
            preferencesRepository.setSpeedMode(next)
        }
    }

    fun toggleAutoSpeak() {
        val next = !_uiState.value.autoSpeakEnabled
        if (!next) {
            speechOutputManager.stop()
        }
        _uiState.update { it.copy(autoSpeakEnabled = next) }
        viewModelScope.launch {
            preferencesRepository.setAutoSpeak(next)
        }
    }

    fun toggleSpeakExchange(exchange: QaExchange) {
        if (exchange.answerText.isNotBlank()) {
            speechOutputManager.toggleSpeak(exchange.id, exchange.answerText)
        }
    }

    fun submitTypedQuestion() {
        val query = _uiState.value.draftText.trim()
        if (query.isEmpty()) return
        _uiState.update { it.copy(draftText = "") }
        submitQuestion(question = query, source = InputSource.TYPED)
    }

    fun submitQuickPrompt(prompt: String) {
        submitQuestion(question = prompt, source = InputSource.TYPED)
    }

    fun stopGeneration() {
        val hasActive = _uiState.value.exchanges.any {
            it.status is AnswerStatus.Thinking || it.status is AnswerStatus.Streaming
        }
        if (!hasActive) return
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        speechOutputManager.stop()
        _uiState.update { state ->
            state.copy(exchanges = state.exchanges.map { exchange ->
                if (exchange.status is AnswerStatus.Thinking || exchange.status is AnswerStatus.Streaming) {
                    exchange.copy(status = AnswerStatus.Error("Response stopped. Tap Retry to continue."))
                } else exchange
            })
        }
    }

    fun retryExchange(exchange: QaExchange) {
        submitQuestion(question = exchange.question, source = exchange.inputSource)
    }

    fun clearSession() {
        activeGenerationJob?.cancel()
        speechOutputManager.stop()
        voiceCaptureManager.cancel()
        conversationHistory.clear()
        _uiState.update { it.copy(exchanges = emptyList(), draftText = "") }
        persistCurrentConversation()
        if (activeTopicId == null) {
            newConversation()
        }
    }

    fun submitQuestion(question: String, source: InputSource) {
        val cleaned = question.trim()
        if (cleaned.isEmpty()) return

        activeGenerationJob?.cancel()
        speechOutputManager.stop()

        val mode = _uiState.value.speedMode
        val exchangeId = UUID.randomUUID().toString()
        val newExchange = QaExchange(
            id = exchangeId,
            question = cleaned,
            inputSource = source,
            status = AnswerStatus.Thinking,
            speedMode = mode
        )

        _uiState.update { it.copy(exchanges = it.exchanges + newExchange) }

        val historySnapshot = conversationHistory.toList()
        val startElapsed = SystemClock.elapsedRealtime()

        activeGenerationJob = viewModelScope.launch {
            // Live stopwatch ticks smoothly every 50ms until generation finishes
            val timerJob = launch {
                while (isActive) {
                    val elapsed = SystemClock.elapsedRealtime() - startElapsed
                    updateExchange(exchangeId) { item ->
                        if (item.status is AnswerStatus.Thinking || item.status is AnswerStatus.Streaming) {
                            item.copy(elapsedMs = elapsed)
                        } else {
                            item
                        }
                    }
                    delay(50L)
                }
            }

            try {
                val result = aiRepository.streamAnswer(
                    question = cleaned,
                    history = historySnapshot,
                    speedMode = mode,
                    knowledgeContext = when (activeTopicId) {
                        "police_department" -> com.example.data.PoliceDepartmentKnowledge.content + "\n\n" + com.example.data.PoliceDepartmentKnowledge.additionalContent
                        "hospital" -> com.example.data.HospitalKnowledge.content
                        "news_network" -> com.example.data.NewsNetworkKnowledge.content
                        "government" -> com.example.data.GovernmentKnowledge.content
                        "sis" -> com.example.data.SISKnowledge.content
                        "military_unit" -> com.example.data.MilitaryUnitKnowledge.content
                        "admin" -> com.example.data.AdminKnowledge.content
                        else -> null
                    },
                    onAttemptReset = {
                        updateExchange(exchangeId) { item ->
                            item.copy(answerText = "", status = AnswerStatus.Thinking)
                        }
                    },
                    onFirstToken = {
                        val ttft = SystemClock.elapsedRealtime() - startElapsed
                        updateExchange(exchangeId) { item ->
                            item.copy(firstTokenMs = ttft, status = AnswerStatus.Streaming)
                        }
                    },
                    onChunk = { accumulated ->
                        val elapsed = SystemClock.elapsedRealtime() - startElapsed
                        updateExchange(exchangeId) { item ->
                            item.copy(
                                answerText = accumulated,
                                status = AnswerStatus.Streaming,
                                elapsedMs = elapsed
                            )
                        }
                    }
                )

                timerJob.cancel()
                val totalElapsed = SystemClock.elapsedRealtime() - startElapsed

                if (result.fullText.isNotBlank()) {
                    conversationHistory.add(content("user") { text(cleaned) })
                    conversationHistory.add(content("model") { text(result.fullText) })
                    updateExchange(exchangeId) { item ->
                        item.copy(
                            answerText = result.fullText,
                            status = AnswerStatus.Completed,
                            elapsedMs = totalElapsed
                        )
                    }
                    persistCurrentConversation()
                    if (_uiState.value.autoSpeakEnabled) {
                        speechOutputManager.speak(exchangeId, result.fullText)
                    }
                } else {
                    updateExchange(exchangeId) { item ->
                        item.copy(
                            status = AnswerStatus.Error("The AI returned an empty answer. Tap Retry."),
                            elapsedMs = totalElapsed
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                timerJob.cancel()
                Log.e(TAG, "AI generation timed out", e)
                updateExchange(exchangeId) { item ->
                    item.copy(
                        status = AnswerStatus.Error("Answer timed out. Check your connection and retry."),
                        elapsedMs = SystemClock.elapsedRealtime() - startElapsed
                    )
                }
            } catch (e: CancellationException) {
                timerJob.cancel()
                throw e
            } catch (e: Exception) {
                timerJob.cancel()
                Log.e(TAG, "AI generation failed", e)
                updateExchange(exchangeId) { item ->
                    item.copy(
                        status = AnswerStatus.Error(
                            e.localizedMessage ?: "Couldn't reach AI right now. Tap Retry."
                        ),
                        elapsedMs = SystemClock.elapsedRealtime() - startElapsed
                    )
                }
            }
        }
    }

    private fun updateExchange(id: String, transform: (QaExchange) -> QaExchange) {
        _uiState.update { state ->
            state.copy(
                exchanges = state.exchanges.map { item ->
                    if (item.id == id) transform(item) else item
                }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeGenerationJob?.cancel()
        voiceCaptureManager.release()
        speechOutputManager.release()
    }
}
