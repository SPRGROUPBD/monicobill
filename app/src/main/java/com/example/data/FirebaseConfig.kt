package com.example.data

import com.example.BuildConfig

/**
 * Unified Firebase configuration pointing both Delivery/IOU and Office Bills suites
 * to the existing Bill Management System project (bill-managment-system-9eb4b).
 *
 * Optional CI/local overrides can be supplied via Gradle BuildConfig / Secrets.
 */
object FirebaseConfig {
  const val PROJECT_ID = "bill-managment-system-9eb4b"
  const val AUTH_DOMAIN = "bill-managment-system-9eb4b.firebaseapp.com"
  const val DATABASE_URL =
    "https://bill-managment-system-9eb4b-default-rtdb.europe-west1.firebasedatabase.app"
  const val STORAGE_BUCKET = "bill-managment-system-9eb4b.firebasestorage.app"
  const val MESSAGING_SENDER_ID = "892965689484"
  const val APP_ID = "1:892965689484:web:0dff1de9620845dfd643a9"

  // Public Firebase Web API Key for the user's existing Bill Management System project
  const val API_KEY = "AIzaSyBEfqrkg43zgcswURyDkmd_2uRipyPOKNg"

  // Optional BuildConfig check helper if extended later
  val isConfigured: Boolean
    get() = DATABASE_URL.startsWith("https://") && PROJECT_ID.isNotBlank() && BuildConfig.APPLICATION_ID.isNotBlank()
}
