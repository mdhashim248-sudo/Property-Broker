package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.model.ListingType
import com.example.data.model.PropertyCategory
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class ParsedPropertyDraft(
  val listingType: ListingType,
  val category: PropertyCategory,
  val title: String,
  val description: String,
  val price: Long?,
  val depositAmount: Long?,
  val monthlyRent: Long?,
  val areaSqFt: Long?,
  val bedrooms: Long?,
  val floor: String,
  val buildingAge: String,
  val hasLift: Boolean?,
  val location: String,
  val pinCode: String,
  val city: String,
  val state: String,
  val ownerName: String,
  val contactPhone: String,
  val extractedFieldCount: Int,
)

sealed interface SmartParseUiState {
  data object Idle : SmartParseUiState

  data object Parsing : SmartParseUiState

  data class Success(val draft: ParsedPropertyDraft) : SmartParseUiState

  data class Error(val message: String) : SmartParseUiState
}

class PropertySmartParseViewModel : ViewModel() {

  private val parserSchema =
    Schema.obj(
      properties =
        mapOf(
          "listingType" to
            Schema.enumeration(
              values = listOf("SALE", "RENT", "HEAVY_DEPOSIT"),
              description =
                "SALE for buy/sell listings, RENT for monthly rental listings, HEAVY_DEPOSIT for heavy deposit / lease without normal rent.",
            ),
          "propertyCategory" to
            Schema.enumeration(
              values =
                listOf(
                  "APARTMENT",
                  "VILLA",
                  "HOUSE",
                  "SHOP",
                  "GALA",
                  "OFFICE",
                  "STUDIO",
                  "COMMERCIAL",
                  "PLOT",
                ),
              description = "Closest matching property category.",
            ),
          "title" to
            Schema.string(
              description =
                "Clean, concise professional property title (max 90 chars), e.g. '2BHK Flat in Andheri West'.",
            ),
          "description" to
            Schema.string(
              description =
                "Clean, well-sorted summary of remaining details, amenities, facing, parking, furnishing, or terms from the pasted message (max 1000 chars).",
            ),
          "priceInr" to
            Schema.integer(
              description =
                "Main amount in full INR integer digits: Sale Price for SALE, Monthly Rent for RENT, or Heavy Deposit amount for HEAVY_DEPOSIT. Convert Cr/Lakh/K (e.g. 1.5 Cr = 15000000, 45 Lakh = 4500000, 35k = 35000). Use 0 if not mentioned.",
            ),
          "depositAmountInr" to
            Schema.integer(
              description =
                "Security deposit in full INR integer digits for RENT listings (0 if not mentioned or not a RENT listing).",
            ),
          "monthlyRentInr" to
            Schema.integer(
              description =
                "Monthly rent in full INR integer digits for HEAVY_DEPOSIT listings (0 if zero or not mentioned).",
            ),
          "areaSqFt" to
            Schema.integer(
              description =
                "Area in square feet as integer (convert sq.m or sq.yd/gaj to sq.ft if needed; 0 if not mentioned).",
            ),
          "bedrooms" to
            Schema.integer(
              description =
                "Number of bedrooms/BHK (e.g. 1RK = 1, 2BHK = 2, 3BHK = 3; 0 for commercial/shop/gala/office/plot or if unknown).",
            ),
          "floor" to
            Schema.string(
              description =
                "Floor information like 'Ground', '3rd Floor', '5th of 12' (empty string if not mentioned).",
            ),
          "buildingAge" to
            Schema.string(
              description =
                "Building age such as 'New', '1-5 Years', '5-10 Years', '10+ Years', or exact mentioned age (empty string if not mentioned).",
            ),
          "hasLift" to
            Schema.boolean(
              description = "true if lift/elevator is explicitly available; false otherwise.",
            ),
          "liftMentioned" to
            Schema.boolean(
              description = "true only if the pasted text mentions lift/elevator availability.",
            ),
          "address" to
            Schema.string(
              description =
                "Street, building/society name, landmark, and locality/area without duplicating pin code (max 120 chars).",
            ),
          "pinCode" to
            Schema.string(
              description = "6-digit Indian Pin Code if present in the message, else empty string.",
            ),
          "city" to
            Schema.string(
              description = "City name inferred or extracted (e.g. Mumbai, Pune, Thane, Delhi), else empty string.",
            ),
          "state" to
            Schema.string(
              description = "Indian state name inferred from city/pin or extracted (e.g. Maharashtra, Gujarat), else empty string.",
            ),
          "ownerName" to
            Schema.string(
              description = "Owner or broker contact name if present in text, else empty string.",
            ),
          "contactPhone" to
            Schema.string(
              description =
                "Primary Indian phone/WhatsApp number digits if present (e.g. 9820123456), else empty string.",
            ),
        ),
    )

  private val model by lazy {
    val config =
      generationConfig {
        responseMimeType = "application/json"
        responseSchema = parserSchema
      }
    Firebase.ai.generativeModel(
      modelName = MODEL_NAME,
      generationConfig = config,
      systemInstruction =
        content {
          text(
            "You are an expert Indian real-estate listing parser for the Property Broker Android app. " +
              "Users paste raw, messy property messages copied from WhatsApp, SMS, Facebook, or notes (in English, Hindi, or Hinglish). " +
              "Your job is to accurately sort and extract every property detail into clean structured JSON so the Add Property form is automatically ready to save. " +
              "Handle Indian real-estate shorthand accurately: " +
              "'Cr'/'Crore' = 10,000,000; 'L'/'Lac'/'Lakh' = 100,000; 'K'/'Hazaar' = 1,000; " +
              "'HD'/'Heavy Dep'/'Heavy Deposit' -> HEAVY_DEPOSIT; 'On Rent'/'Kiraye'/'Rent' -> RENT; 'For Sale'/'Bechna'/'Buy' -> SALE; " +
              "'Flat'/'BHK'/'RK' -> APARTMENT; 'Gala'/'Godown'/'Industrial' -> GALA; 'Dukan'/'Showroom'/'Shop' -> SHOP; " +
              "'Bungalow'/'Row House'/'Villa' -> VILLA; 'Plot'/'Zameen'/'Land' -> PLOT; 'Office' -> OFFICE. " +
              "Infer the Indian State when the City is unambiguous (e.g. Mumbai/Thane/Mira Road/Navi Mumbai/Pune -> Maharashtra). " +
              "Strip emojis, WhatsApp formatting stars (*), and forwarding headers from structured fields, and never fabricate phone numbers or prices that are not in the input."
          )
        },
    )
  }

  private val _uiState = MutableStateFlow<SmartParseUiState>(SmartParseUiState.Idle)
  val uiState: StateFlow<SmartParseUiState> = _uiState.asStateFlow()

  fun parseRawPropertyText(
    rawText: String,
    defaultListingType: ListingType,
  ) {
    val cleanInput = rawText.trim()
    if (cleanInput.length < 5) {
      _uiState.value =
        SmartParseUiState.Error("Please paste property details (from WhatsApp or anywhere) first.")
      return
    }
    if (_uiState.value is SmartParseUiState.Parsing) return

    _uiState.value = SmartParseUiState.Parsing

    val prompt =
      buildString {
        appendLine("Current form default listing type (use ONLY if the pasted text does not specify Sale, Rent, or Heavy Deposit): ${defaultListingType.name}")
        appendLine()
        appendLine("Pasted Property Message:")
        append(cleanInput.take(MAX_INPUT_CHARS))
      }

    viewModelScope.launch {
      try {
        val response =
          withTimeout(INFERENCE_TIMEOUT_MS) {
            model.generateContent(prompt)
          }
        val jsonText =
          response.text?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("AI returned an empty response. Please try again.")

        val draft = parseJsonToDraft(jsonText, defaultListingType)
        _uiState.value = SmartParseUiState.Success(draft)
      } catch (e: TimeoutCancellationException) {
        if (BuildConfig.DEBUG) Log.e(TAG, "Smart paste AI parse timed out", e) else Log.e(TAG, "Smart paste AI parse timed out")
        _uiState.value =
          SmartParseUiState.Error("AI parsing timed out after 60 seconds. Check your internet and try again.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        if (BuildConfig.DEBUG) Log.e(TAG, "Smart paste AI parse failed", e) else Log.e(TAG, "Smart paste AI parse failed")
        _uiState.value =
          SmartParseUiState.Error(
            (if (BuildConfig.DEBUG) e.localizedMessage else null)
              ?: "Unable to sort property details right now. Please try again."
          )
      }
    }
  }

  fun resetState() {
    if (_uiState.value !is SmartParseUiState.Parsing) {
      _uiState.value = SmartParseUiState.Idle
    }
  }

  private fun parseJsonToDraft(
    jsonText: String,
    fallbackListingType: ListingType,
  ): ParsedPropertyDraft {
    val json = JSONObject(jsonText)

    val rawListingType = json.optString("listingType", fallbackListingType.name).trim()
    val listingType =
      ListingType.entries.firstOrNull { it.name.equals(rawListingType, ignoreCase = true) }
        ?: fallbackListingType

    val rawCategory = json.optString("propertyCategory", PropertyCategory.APARTMENT.name).trim()
    val category =
      PropertyCategory.entries.firstOrNull { it.name.equals(rawCategory, ignoreCase = true) }
        ?: PropertyCategory.APARTMENT

    val title = json.optString("title", "").trim().take(100)
    val description = json.optString("description", "").trim().take(1200)
    val price = json.optLong("priceInr", 0L).takeIf { it > 0L }
    val depositAmount = json.optLong("depositAmountInr", 0L).takeIf { it > 0L }
    val monthlyRent = json.optLong("monthlyRentInr", 0L).takeIf { it > 0L }
    val areaSqFt = json.optLong("areaSqFt", 0L).takeIf { it in 1L..1_000_000L }
    val bedrooms = json.optLong("bedrooms", 0L).takeIf { it in 1L..20L }
    val floor = json.optString("floor", "").trim().take(40)
    val buildingAge = json.optString("buildingAge", "").trim().take(40)
    val liftMentioned = json.optBoolean("liftMentioned", false)
    val hasLift = if (liftMentioned) json.optBoolean("hasLift", false) else null
    val location = json.optString("address", "").trim().take(120)
    val pinCode = json.optString("pinCode", "").filter(Char::isDigit).take(6)
    val city = json.optString("city", "").trim().take(80)
    val state = json.optString("state", "").trim().take(80)
    val ownerName = json.optString("ownerName", "").trim().take(80)
    val contactPhone =
      json.optString("contactPhone", "")
        .trim()
        .filter { it.isDigit() || it == '+' }
        .take(20)

    var count = 2 // listingType + category always sorted
    if (title.isNotEmpty()) count++
    if (description.isNotEmpty()) count++
    if (price != null) count++
    if (depositAmount != null) count++
    if (monthlyRent != null) count++
    if (areaSqFt != null) count++
    if (bedrooms != null) count++
    if (floor.isNotEmpty()) count++
    if (buildingAge.isNotEmpty()) count++
    if (hasLift != null) count++
    if (location.isNotEmpty()) count++
    if (pinCode.length == 6) count++
    if (city.isNotEmpty()) count++
    if (state.isNotEmpty()) count++
    if (ownerName.isNotEmpty()) count++
    if (contactPhone.length >= 7) count++

    return ParsedPropertyDraft(
      listingType = listingType,
      category = category,
      title = title,
      description = description,
      price = price,
      depositAmount = depositAmount,
      monthlyRent = monthlyRent,
      areaSqFt = areaSqFt,
      bedrooms = bedrooms,
      floor = floor,
      buildingAge = buildingAge,
      hasLift = hasLift,
      location = location,
      pinCode = pinCode,
      city = city,
      state = state,
      ownerName = ownerName,
      contactPhone = contactPhone,
      extractedFieldCount = count,
    )
  }

  private companion object {
    const val TAG = "PropertySmartParseVM"
    const val MODEL_NAME = "gemini-3.8-flash"
    const val INFERENCE_TIMEOUT_MS = 60_000L
    const val MAX_INPUT_CHARS = 3500
  }
}
