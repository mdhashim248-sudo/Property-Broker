package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.model.ListingType
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyFormatters
import com.example.data.model.PropertyListing
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.util.UUID

data class AiAssistantMessage(
  val id: String = UUID.randomUUID().toString(),
  val isUser: Boolean,
  val text: String,
  val isStreaming: Boolean = false,
)

data class PropertyAiUiState(
  val messages: List<AiAssistantMessage> = emptyList(),
  val isGenerating: Boolean = false,
  val errorMessage: String? = null,
)

class PropertyAiViewModel : ViewModel() {

  private val systemPromptContent by lazy {
    content {
      text(
        "You are the AI Real Estate Assistant built into the Property Broker app in India. " +
          "Help buyers, sellers, renters, and property brokers with practical, concise, accurate guidance: " +
          "matching properties from the provided catalog, estimating Indian EMI and stamp duty, " +
          "drafting professional Sale/Rent/Heavy Deposit listing descriptions, comparing Apartment/Villa/Shop/Gala options, " +
          "and offering clear negotiation and verification checklists. " +
          "Format responses cleanly with short bullet points and INR values (₹, Lakhs, Crores). " +
          "Never invent fake owner phone numbers."
      )
    }
  }

  private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig =
        generationConfig {
          thinkingConfig = thinkingConfig {
            thinkingLevel = level
          }
        },
      systemInstruction = systemPromptContent,
    )

  private val primaryModel by lazy {
    createModel(modelName = PRIMARY_MODEL_NAME, level = ThinkingLevel.LOW)
  }

  private val fallbackModel by lazy {
    createModel(modelName = FALLBACK_MODEL_NAME, level = ThinkingLevel.MINIMAL)
  }

  private val _uiState = MutableStateFlow(PropertyAiUiState())
  val uiState: StateFlow<PropertyAiUiState> = _uiState.asStateFlow()

  private var lastPrompt: String? = null
  private var lastCatalogSnapshot: List<PropertyListing> = emptyList()

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) return true
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
        TRANSIENT_PHRASES.any { it in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
    block: suspend (GenerativeModel) -> T,
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary AI assistant timed out; falling back to flash-lite", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) throw e
      Log.w(TAG, "Primary AI assistant hit transient error; falling back to flash-lite", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
  }

  fun askAssistant(
    userPrompt: String,
    catalog: List<PropertyListing>,
  ) {
    val cleanPrompt = userPrompt.trim()
    if (cleanPrompt.isEmpty() || _uiState.value.isGenerating) return

    lastPrompt = cleanPrompt
    lastCatalogSnapshot = catalog

    val userMessage = AiAssistantMessage(isUser = true, text = cleanPrompt)
    val assistantId = UUID.randomUUID().toString()
    val placeholderReply =
      AiAssistantMessage(id = assistantId, isUser = false, text = "", isStreaming = true)

    _uiState.update { state ->
      state.copy(
        messages = state.messages + userMessage + placeholderReply,
        isGenerating = true,
        errorMessage = null,
      )
    }

    val fullPrompt = buildContextualPrompt(cleanPrompt, catalog, _uiState.value.messages.dropLast(2))

    viewModelScope.launch {
      try {
        val finalReply =
          runWithFallback { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
              val piece = chunk.text
              if (!piece.isNullOrEmpty()) {
                accumulated.append(piece)
                val currentText = accumulated.toString()
                _uiState.update { state ->
                  state.copy(
                    messages =
                      state.messages.map { msg ->
                        if (msg.id == assistantId) msg.copy(text = currentText, isStreaming = true)
                        else msg
                      }
                  )
                }
              }
            }
            accumulated.toString().trim()
          }

        if (finalReply.isNotEmpty()) {
          _uiState.update { state ->
            state.copy(
              isGenerating = false,
              messages =
                state.messages.map { msg ->
                  if (msg.id == assistantId) msg.copy(text = finalReply, isStreaming = false)
                  else msg
                },
            )
          }
        } else {
          removeStreamingPlaceholder(
            assistantId = assistantId,
            error = "AI returned an empty response. Please try again.",
          )
        }
      } catch (e: TimeoutCancellationException) {
        if (BuildConfig.DEBUG) Log.e(TAG, "AI generation timed out", e) else Log.e(TAG, "AI generation timed out")
        removeStreamingPlaceholder(
          assistantId = assistantId,
          error = "AI request timed out. Check your connection and try again.",
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        if (BuildConfig.DEBUG) Log.e(TAG, "Firebase AI generation failed", e) else Log.e(TAG, "Firebase AI generation failed")
        removeStreamingPlaceholder(
          assistantId = assistantId,
          error = mapUserFriendlyError(e),
        )
      }
    }
  }

  private fun mapUserFriendlyError(e: Exception): String {
    if (BuildConfig.DEBUG) {
      e.localizedMessage?.takeIf { it.isNotBlank() }?.let { return it }
    }
    val raw = e.message.orEmpty().lowercase()
    return when {
      e is QuotaExceededException || "429" in raw || "quota" in raw ->
        "AI service is busy right now. Please wait a minute and try again."
      e is IOException || "network" in raw || "unable to resolve host" in raw ->
        "No internet connection. Please connect and try again."
      "app check" in raw || "403" in raw || "permission_denied" in raw ->
        "App verification failed for AI service. Please update the app or try again later."
      "503" in raw || "504" in raw || "unavailable" in raw || "overloaded" in raw ->
        "AI service is temporarily unavailable. Please try again shortly."
      else -> "Unable to reach AI assistant right now."
    }
  }

  fun retryLastPrompt() {
    val prompt = lastPrompt ?: return
    _uiState.update { it.copy(errorMessage = null) }
    askAssistant(prompt, lastCatalogSnapshot)
  }

  fun clearConversation() {
    if (_uiState.value.isGenerating) return
    _uiState.value = PropertyAiUiState()
    lastPrompt = null
  }

  private fun removeStreamingPlaceholder(assistantId: String, error: String) {
    _uiState.update { state ->
      state.copy(
        isGenerating = false,
        errorMessage = error,
        messages = state.messages.filterNot { it.id == assistantId && it.text.isBlank() },
      )
    }
  }

  private fun buildContextualPrompt(
    userPrompt: String,
    catalog: List<PropertyListing>,
    priorMessages: List<AiAssistantMessage>,
  ): String {
    val catalogSummary =
      if (catalog.isEmpty()) {
        "Current app listings: None posted yet."
      } else {
        catalog
          .take(15)
          .joinToString(separator = "\n") { item ->
            val type = ListingType.fromRaw(item.listingType).label
            val cat = PropertyCategory.fromRaw(item.propertyCategory).label
            val price = PropertyFormatters.formatInrPrice(item.price, item.listingType)
            val area = if (item.areaSqFt > 0L) "${item.areaSqFt} sq.ft" else "Area N/A"
            val bhk = if (item.bedrooms > 0L) ", ${item.bedrooms} BHK" else ""
            "- ${item.title} | $type | $cat ($area$bhk) | ${item.location} | $price"
          }
      }

    val recentHistory =
      priorMessages
        .takeLast(4)
        .filter { it.text.isNotBlank() }
        .joinToString(separator = "\n") { msg ->
          val speaker = if (msg.isUser) "User" else "Assistant"
          "$speaker: ${msg.text.take(400)}"
        }

    return buildString {
      appendLine("Available Properties in App:")
      appendLine(catalogSummary)
      if (recentHistory.isNotBlank()) {
        appendLine()
        appendLine("Recent Conversation:")
        appendLine(recentHistory)
      }
      appendLine()
      appendLine("User Request:")
      append(userPrompt)
    }
  }

  private companion object {
    const val TAG = "PropertyAiVM"
    const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
    const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
    const val PRIMARY_TIMEOUT_MS = 25_000L
    const val FALLBACK_TIMEOUT_MS = 35_000L

    val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
    val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
    val TRANSIENT_PHRASES =
      listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded",
      )
  }
}
