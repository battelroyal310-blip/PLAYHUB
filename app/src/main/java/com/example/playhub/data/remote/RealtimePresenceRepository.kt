package com.example.playhub.data.remote

import android.util.Log
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf

data class LiveActivityEvent(
    val id: String,
    val actorName: String,
    val message: String,
    val appId: String? = null,
    val timestampMillis: Long = 0L
)

class RealtimePresenceRepository(
    private val rtdbUrl: String = PlayHubRuntimeConfig.firebaseRtdbUrl
) {
    val isConfigured: Boolean
        get() = rtdbUrl.startsWith("https://")

    private val database: FirebaseDatabase? by lazy {
        if (!isConfigured) null else runCatching { FirebaseDatabase.getInstance(rtdbUrl) }.getOrNull()
    }

    fun attachPresence(uid: String, displayName: String, role: String) {
        val db = database ?: return
        if (uid.isBlank()) return
        val ref = db.getReference("presence").child(uid)
        val onlinePayload = mapOf(
            "online" to true,
            "displayName" to displayName.take(80),
            "role" to role,
            "lastSeenAt" to ServerValue.TIMESTAMP
        )
        val offlinePayload = mapOf(
            "online" to false,
            "displayName" to displayName.take(80),
            "role" to role,
            "lastSeenAt" to ServerValue.TIMESTAMP
        )
        ref.onDisconnect().setValue(offlinePayload)
        ref.setValue(onlinePayload).addOnFailureListener { err ->
            Log.w(TAG, "RTDB presence update failed: ${err.message}")
        }
    }

    fun detachPresence(uid: String, displayName: String, role: String) {
        val db = database ?: return
        if (uid.isBlank()) return
        db.getReference("presence").child(uid).setValue(
            mapOf(
                "online" to false,
                "displayName" to displayName.take(80),
                "role" to role,
                "lastSeenAt" to ServerValue.TIMESTAMP
            )
        )
    }

    fun observeOnlineUsersCount(): Flow<Int> {
        val db = database ?: return flowOf(0)
        return callbackFlow {
            val ref = db.getReference("presence")
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val count = snapshot.children.count { child ->
                        child.child("online").getValue(Boolean::class.java) == true
                    }
                    trySend(count)
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.w(TAG, "RTDB presence listen cancelled: ${error.message}")
                    trySend(0)
                }
            }
            ref.addValueEventListener(listener)
            awaitClose { ref.removeEventListener(listener) }
        }
    }

    fun observeLiveActivity(): Flow<List<LiveActivityEvent>> {
        val db = database ?: return flowOf(emptyList())
        return callbackFlow {
            val query = db.getReference("liveActivity").limitToLast(20)
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val events = snapshot.children.mapNotNull { child ->
                        val message = child.child("message").getValue(String::class.java) ?: return@mapNotNull null
                        LiveActivityEvent(
                            id = child.key.orEmpty(),
                            actorName = child.child("actorName").getValue(String::class.java) ?: "PLAYHUB",
                            message = message,
                            appId = child.child("appId").getValue(String::class.java),
                            timestampMillis = child.child("timestamp").getValue(Long::class.java) ?: 0L
                        )
                    }.reversed()
                    trySend(events)
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.w(TAG, "RTDB liveActivity cancelled: ${error.message}")
                    trySend(emptyList())
                }
            }
            query.addValueEventListener(listener)
            awaitClose { query.removeEventListener(listener) }
        }
    }

    fun pushLiveActivity(actorUid: String, actorName: String, message: String, appId: String? = null) {
        val db = database ?: return
        if (actorUid.isBlank()) return
        val ref = db.getReference("liveActivity").push()
        ref.setValue(
            mapOf(
                "actorUid" to actorUid,
                "actorName" to actorName.take(80),
                "message" to message.take(240),
                "appId" to appId,
                "timestamp" to ServerValue.TIMESTAMP
            )
        )
    }

    private companion object {
        const val TAG = "PlayHubRTDB"
    }
}
