package com.example.data.community

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class CommunityPost(
    val id: String, val text: String, val createdAt: Long,
    val reactionCounts: Map<String, Long> = emptyMap(), val myReaction: String? = null
)

class PostsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val configured = FirebaseApp.getApps(appContext).isNotEmpty()
    private val auth = if (configured) FirebaseAuth.getInstance() else null
    private val db = if (configured) FirebaseFirestore.getInstance() else null
    private val functions = if (configured) FirebaseFunctions.getInstance("us-central1") else null

    private suspend fun ensureUser(): String {
        val firebaseAuth = auth ?: error("Firebase is not configured.")
        return firebaseAuth.currentUser?.uid ?: firebaseAuth.signInAnonymously().await().user?.uid
            ?: error("Anonymous sign-in failed.")
    }

    fun observePosts(): Flow<List<CommunityPost>> = callbackFlow {
        if (!configured || db == null || auth == null) { trySend(emptyList()); close(); return@callbackFlow }
        var listener: com.google.firebase.firestore.ListenerRegistration? = null
        val selectedReactions = java.util.concurrent.ConcurrentHashMap<String, String>()
        try {
            val uid = ensureUser()
            listener = db.collection("community_posts")
                .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(100).addSnapshotListener { snapshot, error ->
                    if (error != null) close(error) else {
                        val docs = snapshot?.documents.orEmpty()
                        val posts = docs.map { doc ->
                            val counts = (doc.get("reactionCounts") as? Map<*, *>)?.mapNotNull { (k,v) ->
                                (k as? String)?.let { it to ((v as? Number)?.toLong() ?: 0L) }
                            }?.toMap().orEmpty()
                            CommunityPost(doc.id, doc.getString("text") ?: "",
                                doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L, counts, selectedReactions[doc.id])
                        }
                        trySend(posts)
                        posts.forEach { post ->
                            db.collection("community_posts").document(post.id).collection("reactions").document(uid).get()
                                .addOnSuccessListener { reactionDoc ->
                                    reactionDoc.getString("type")?.let { selectedReactions[post.id] = it } ?: selectedReactions.remove(post.id)
                                    trySend(posts.map { it.copy(myReaction = selectedReactions[it.id]) })
                                }
                        }
                    }
                }
        } catch (e: Exception) { close(e) }
        awaitClose { listener?.remove() }
    }

    suspend fun createPost(text: String) {
        val clean = text.trim()
        require(clean.isNotEmpty()) { "Write something first." }
        require(clean.length <= 1000) { "Posts can be up to 1000 characters." }
        ensureUser()
        (functions ?: error("Firebase Functions is not configured."))
            .getHttpsCallable("createAnonymousPost").call(mapOf("text" to clean)).await()
    }

    suspend fun react(postId: String, type: String?) {
        require(type == null || type in setOf("like", "care", "love", "haha", "angry"))
        ensureUser()
        (functions ?: error("Firebase Functions is not configured."))
            .getHttpsCallable("setPostReaction").call(mapOf("postId" to postId, "type" to type)).await()
    }
}
