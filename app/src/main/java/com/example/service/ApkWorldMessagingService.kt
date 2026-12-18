package com.example.service

import android.util.Log
import com.example.R
import com.example.util.NotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class ApkWorldMessagingService : FirebaseMessagingService() {

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = Firebase.auth.currentUser?.uid ?: return
        val dbId = try {
            getString(R.string.firestore_database_id)
        } catch (_: Exception) {
            return
        }
        val db = FirebaseFirestore.getInstance(dbId)
        db.collection("users").document(uid)
            .update(
                mapOf(
                    "fcmToken" to token,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            .addOnFailureListener { e ->
                Log.w(TAG, "Unable to persist FCM token: ${e.message}")
            }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title ?: message.data["title"] ?: "divu स्टोर्स"
        val body = message.notification?.body ?: message.data["body"] ?: "You have a new marketplace update."
        NotificationHelper.showNotification(
            context = applicationContext,
            channelId = NotificationHelper.CHANNEL_MARKETPLACE,
            notificationId = System.currentTimeMillis().toInt(),
            title = title,
            body = body
        )
    }

    private companion object {
        const val TAG = "ApkWorldFCM"
    }
}
