package com.example.data

import android.util.Log
import com.example.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>

  data class Success<T>(val data: T) : UiState<T>

  data class Error(val message: String) : UiState<Nothing>
}

enum class OperationType(val value: String) {
  CREATE("create"),
  UPDATE("update"),
  DELETE("delete"),
  LIST("list"),
  GET("get"),
  WRITE("write"),
}

fun handleFirestoreError(
  exception: Throwable,
  operationType: OperationType,
  path: String?,
): String {
  val causes = generateSequence(exception) { it.cause }
  val rootError =
    causes.firstOrNull { it is FirebaseFirestoreException }
      ?: causes.firstOrNull { it !is CancellationException }
      ?: exception

  val safeMessage = rootError.message ?: rootError.javaClass.simpleName

  val errorCode =
    generateSequence(exception) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()?.code?.name ?: "UNKNOWN"

  if (!BuildConfig.DEBUG) {
    Log.e("FirestoreError", "Firestore operation failed (${operationType.value}, code=$errorCode)")
    return "Unable to complete request. Please try again."
  }

  val auth = FirebaseAuth.getInstance()
  val currentUser = auth.currentUser

  val providerInfoList =
    currentUser?.providerData?.map { provider ->
      JSONObject().apply {
        put("providerId", provider.providerId)
      }
    } ?: emptyList()

  val authInfoJson =
    JSONObject().apply {
      put("signedIn", currentUser != null)
      put("emailVerified", currentUser?.isEmailVerified)
      put("providerInfo", JSONArray(providerInfoList))
    }

  val errorInfoJson =
    JSONObject().apply {
      put("code", errorCode)
      put("operationType", operationType.value)
      put("path", path)
      put("authInfo", authInfoJson)
    }

  val jsonString = errorInfoJson.toString()
  Log.e("FirestoreError", "Firestore Error: $jsonString")
  return jsonString
}

fun extractFirestoreErrorMessage(error: Throwable, fallback: String): String {
  val firestoreError =
    generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
  return when (firestoreError?.code) {
    FirebaseFirestoreException.Code.PERMISSION_DENIED ->
      "Access restricted by security rules. Please verify permissions or unlock status."
    FirebaseFirestoreException.Code.UNAVAILABLE,
    FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
      "Network unavailable. Changes will sync when back online."
    FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
      "Service is busy right now. Please try again shortly."
    else -> fallback
  }
}
