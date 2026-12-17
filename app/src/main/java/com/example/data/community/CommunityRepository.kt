package com.example.data.community

import android.content.Context
import android.util.Base64
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class CommunityComment(
    val id: String,
    val author: String,
    val text: String,
    val createdAt: Long
)

data class CommunitySnapshot(
    val configured: Boolean = true,
    val loading: Boolean = true,
    val likes: Long = 0,
    val dislikes: Long = 0,
    val views: Long = 0,
    val myReaction: Int = 0,
    val comments: List<CommunityComment> = emptyList(),
    val error: String? = null
)

class CommunityRepository(context: Context) {
    private val appContext = context.applicationContext
    private val configured = FirebaseApp.getApps(appContext).isNotEmpty()
    private val auth: FirebaseAuth? = if (configured) FirebaseAuth.getInstance() else null
    private val firestore: FirebaseFirestore? = if (configured) FirebaseFirestore.getInstance() else null

    private fun key(id: String): String =
        Base64.encodeToString(id.toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    private suspend fun userId(): String {
        val firebaseAuth = auth ?: error("Firebase is not configured. Add google-services.json first.")
        return firebaseAuth.currentUser?.uid ?: firebaseAuth.signInAnonymously().await().user?.uid
            ?: error("Anonymous sign-in failed.")
    }

    private fun titleRef(contentId: String) =
        firestore!!.collection("movieghor_titles").document(key(contentId))

    fun observe(contentId: String): Flow<CommunitySnapshot> = callbackFlow {
        if (!configured || firestore == null || auth == null) {
            trySend(CommunitySnapshot(configured = false, loading = false,
                error = "Firebase setup required. Add google-services.json to enable Community."))
            close()
            return@callbackFlow
        }

        var statsListener: ListenerRegistration? = null
        var commentsListener: ListenerRegistration? = null
        var latestStats = CommunitySnapshot(loading = true)
        var latestComments: List<CommunityComment> = emptyList()
        try {
            val uid = userId()
            val title = titleRef(contentId)
            val reactionRef = title.collection("reactions").document(uid)
            val viewRef = title.collection("views").document(uid)

            firestore.runTransaction { tx ->
                val viewed = tx.get(viewRef)
                if (!viewed.exists()) {
                    tx.set(viewRef, mapOf("uid" to uid, "createdAt" to FieldValue.serverTimestamp()))
                    tx.set(title, mapOf("views" to FieldValue.increment(1)), SetOptions.merge())
                }
                null
            }.await()

            val reaction = reactionRef.get().await().getLong("value")?.toInt() ?: 0
            latestStats = latestStats.copy(myReaction = reaction, loading = false)
            trySend(latestStats)

            statsListener = title.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(latestStats.copy(error = error.localizedMessage ?: "Could not load stats"))
                } else {
                    latestStats = latestStats.copy(
                        likes = snapshot?.getLong("likes") ?: 0L,
                        dislikes = snapshot?.getLong("dislikes") ?: 0L,
                        views = snapshot?.getLong("views") ?: 0L,
                        loading = false
                    )
                    trySend(latestStats.copy(comments = latestComments))
                }
            }

            commentsListener = title.collection("comments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(latestStats.copy(error = error.localizedMessage ?: "Could not load comments"))
                    } else {
                        latestComments = snapshot?.documents.orEmpty().map { doc ->
                            CommunityComment(
                                id = doc.id,
                                author = doc.getString("author") ?: "MovieghorUser",
                                text = doc.getString("text") ?: "",
                                createdAt = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L
                            )
                        }
                        trySend(latestStats.copy(comments = latestComments, loading = false))
                    }
                }
        } catch (error: Exception) {
            trySend(CommunitySnapshot(loading = false, error = error.localizedMessage ?: "Community unavailable"))
        }

        awaitClose {
            statsListener?.remove()
            commentsListener?.remove()
        }
    }

    suspend fun setReaction(contentId: String, reaction: Int) {
        require(reaction == -1 || reaction == 0 || reaction == 1)
        val uid = userId()
        val title = titleRef(contentId)
        val reactionRef = title.collection("reactions").document(uid)
        firestore!!.runTransaction { tx ->
            val old = tx.get(reactionRef).getLong("value")?.toInt() ?: 0
            if (old != reaction) {
                if (old == 1) tx.update(title, "likes", FieldValue.increment(-1))
                if (old == -1) tx.update(title, "dislikes", FieldValue.increment(-1))
                if (reaction == 1) tx.set(title, mapOf("likes" to FieldValue.increment(1)), SetOptions.merge())
                if (reaction == -1) tx.set(title, mapOf("dislikes" to FieldValue.increment(1)), SetOptions.merge())
                if (reaction == 0) tx.delete(reactionRef)
                else tx.set(reactionRef, mapOf("uid" to uid, "value" to reaction, "updatedAt" to FieldValue.serverTimestamp()))
            }
            null
        }.await()
    }

    suspend fun addComment(contentId: String, text: String) {
        val clean = text.trim()
        require(clean.isNotEmpty()) { "Write a comment first." }
        require(clean.length <= 500) { "Comments can be up to 500 characters." }
        val uid = userId()
        val author = "MovieghorUser-${uid.takeLast(4).uppercase()}"
        titleRef(contentId).collection("comments").add(
            mapOf(
                "uid" to uid,
                "author" to author,
                "text" to clean,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }
}
