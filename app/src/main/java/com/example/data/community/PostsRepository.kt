package com.example.data.community

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

data class CommunityPost(
    val id: String,
    val text: String,
    val createdAt: Long,
    val reactionCounts: Map<String, Long> = emptyMap(),
    val myReaction: String? = null
)

class PostsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val configured = FirebaseApp.getApps(appContext).isNotEmpty()
    private val auth = if (configured) FirebaseAuth.getInstance() else null
    private val db = if (configured) FirebaseFirestore.getInstance() else null
    private val allowedReactions = setOf("like", "care", "love", "haha", "angry")

    private suspend fun ensureUser(): String {
        val firebaseAuth = auth ?: error("Firebase is not configured.")
        return firebaseAuth.currentUser?.uid
            ?: firebaseAuth.signInAnonymously().await().user?.uid
            ?: error("Anonymous sign-in failed.")
    }

    fun observePosts(): Flow<List<CommunityPost>> = callbackFlow {
        val firestore = db
        val firebaseAuth = auth
        if (!configured || firestore == null || firebaseAuth == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        var postsListener: ListenerRegistration? = null
        val reactionListeners = ConcurrentHashMap<String, ListenerRegistration>()
        val postsById = ConcurrentHashMap<String, CommunityPost>()
        val uid = try {
            ensureUser()
        } catch (error: Exception) {
            close(error)
            return@callbackFlow
        }

        fun emitPosts() {
            trySend(postsById.values.sortedByDescending { it.createdAt })
        }

        postsListener = firestore.collection("community_posts")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val documents = snapshot?.documents.orEmpty()
                val currentIds = documents.map { it.id }.toSet()
                postsById.keys.filter { it !in currentIds }.forEach { id ->
                    postsById.remove(id)
                    reactionListeners.remove(id)?.remove()
                }

                documents.forEach { document ->
                    val createdAt = document.getTimestamp("createdAt")?.toDate()?.time ?: 0L
                    val existing = postsById[document.id]
                    postsById[document.id] = CommunityPost(
                        id = document.id,
                        text = document.getString("text").orEmpty(),
                        createdAt = createdAt,
                        reactionCounts = existing?.reactionCounts.orEmpty(),
                        myReaction = existing?.myReaction
                    )
                    if (!reactionListeners.containsKey(document.id)) {
                        val registration = firestore.collection("community_posts")
                            .document(document.id).collection("reactions")
                            .addSnapshotListener { reactions, reactionError ->
                                if (reactionError != null) return@addSnapshotListener
                                val counts = mutableMapOf<String, Long>()
                                var mine: String? = null
                                reactions?.documents.orEmpty().forEach { reaction ->
                                    val type = reaction.getString("type")
                                    if (type != null && type in allowedReactions) {
                                        counts[type!!] = (counts[type] ?: 0L) + 1L
                                        if (reaction.id == uid) mine = type
                                    }
                                }
                                postsById[document.id]?.let { post ->
                                    postsById[document.id] = post.copy(
                                        reactionCounts = counts,
                                        myReaction = mine
                                    )
                                    emitPosts()
                                }
                            }
                        reactionListeners[document.id] = registration
                    }
                }
                emitPosts()
            }

        awaitClose {
            postsListener?.remove()
            reactionListeners.values.forEach { it.remove() }
            reactionListeners.clear()
        }
    }

    suspend fun createPost(text: String) {
        val clean = text.trim()
        require(clean.isNotEmpty()) { "Write something first." }
        require(clean.length <= 1000) { "Posts can be up to 1000 characters." }
        ensureUser()
        val firestore = db ?: error("Firebase is not configured.")
        firestore.collection("community_posts").add(
            mapOf(
                "text" to clean,
                "createdAt" to FieldValue.serverTimestamp(),
                "reactionCounts" to mapOf(
                    "like" to 0, "care" to 0, "love" to 0, "haha" to 0, "angry" to 0
                )
            )
        ).await()
    }

    suspend fun react(postId: String, type: String?) {
        require(type == null || type in allowedReactions) { "Invalid reaction." }
        val uid = ensureUser()
        val firestore = db ?: error("Firebase is not configured.")
        val postRef = firestore.collection("community_posts").document(postId)
        val reactionRef = postRef.collection("reactions").document(uid)

        firestore.runTransaction { transaction ->
            val post = transaction.get(postRef)
            check(post.exists()) { "Post not found." }
            val previous = transaction.get(reactionRef)
            val oldType = previous.getString("type")
            val nextType = if (oldType == type) null else type
            val counts = mutableMapOf(
                "like" to 0L, "care" to 0L, "love" to 0L, "haha" to 0L, "angry" to 0L
            )
            (post.get("reactionCounts") as? Map<*, *>)?.forEach { (key, value) ->
                if (key is String && value is Number && key in allowedReactions) {
                    counts[key] = value.toLong()
                }
            }
            oldType?.let { previousType ->\n                if (previousType in allowedReactions) {\n                    counts[previousType] = (counts[previousType] ?: 0L).minus(1).coerceAtLeast(0)\n                }\n            }
            if (nextType != null) counts[nextType] = (counts[nextType] ?: 0L) + 1L

            transaction.update(postRef, "reactionCounts", counts)
            if (nextType == null) {
                transaction.delete(reactionRef)
            } else {
                transaction.set(
                    reactionRef,
                    mapOf("uid" to uid, "type" to nextType, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            null
        }.await()
    }
}
