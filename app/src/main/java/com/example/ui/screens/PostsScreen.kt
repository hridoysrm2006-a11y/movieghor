package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.community.CommunityPost
import com.example.data.community.PostsRepository
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val postReactions = listOf("like" to "👍 Like", "care" to "🤗 Care", "love" to "❤️ Love", "haha" to "😂 Haha", "angry" to "😡 Angry")

@Composable
fun PostsScreen(repository: PostsRepository) {
    val scope = rememberCoroutineScope()
    var posts by remember { mutableStateOf<List<CommunityPost>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var showComposer by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(repository) {
        runCatching { repository.observePosts().collect { posts = it; loading = false } }
            .onFailure { loading = false; error = it.localizedMessage ?: "Could not load posts." }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF0D0B13))) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Text("Community Posts", color = Color.White, style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 14.dp))
            Row(Modifier.fillMaxWidth().background(Color(0xFF1B1824), RoundedCornerShape(16.dp))
                .border(1.dp, Color(0xFF393447), RoundedCornerShape(16.dp)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Share something anonymously", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Your profile name won't be shown.", color = Color(0xFFAAA4B6), style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = { showComposer = true }) { Icon(Icons.Default.Add, "Create post", tint = Color(0xFFFF5577)) }
            }
            Spacer(Modifier.size(12.dp))
            if (loading) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally), color = Color(0xFFFF5577))
            else if (posts.isEmpty()) Text("No posts yet. Be the first to post!", color = Color(0xFFAAA4B6), modifier = Modifier.padding(20.dp))
            else LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
                items(posts, key = { it.id }) { post ->
                    PostCard(post) { type ->
                        scope.launch { runCatching { repository.react(post.id, type) }
                            .onFailure { error = it.localizedMessage ?: "Reaction failed." } }
                    }
                }
            }
            error?.let { Text(it, color = Color(0xFFFF8A8A), style = MaterialTheme.typography.bodySmall) }
        }
        FloatingActionButton(onClick = { showComposer = true }, modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
            containerColor = Color(0xFFFF5577), contentColor = Color.White) { Icon(Icons.Default.Add, "Create post") }
    }

    if (showComposer) AlertDialog(
        onDismissRequest = { if (!sending) showComposer = false },
        title = { Text("Create anonymous post") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = draft, onValueChange = { if (it.length <= 1000) draft = it },
                modifier = Modifier.fillMaxWidth(), minLines = 4, maxLines = 7, placeholder = { Text("What's on your mind?") })
            Text("Posts are automatically checked for community safety.", style = MaterialTheme.typography.bodySmall)
        } },
        confirmButton = { TextButton(enabled = draft.isNotBlank() && !sending, onClick = {
            sending = true
            scope.launch {
                runCatching { repository.createPost(draft) }
                    .onSuccess { draft = ""; showComposer = false; error = null }
                    .onFailure { error = it.localizedMessage ?: "Post could not be published." }
                sending = false
            }
        }) { if (sending) CircularProgressIndicator(Modifier.size(18.dp)) else Text("Post") } },
        dismissButton = { TextButton(onClick = { showComposer = false }, enabled = !sending) { Text("Cancel") } }
    )
}

@Composable
private fun PostCard(post: CommunityPost, onReact: (String?) -> Unit) {
    var reactionMenu by remember(post.id) { mutableStateOf(false) }
    val selected = postReactions.firstOrNull { it.first == post.myReaction }
    val total = postReactions.sumOf { post.reactionCounts[it.first] ?: 0L }
    Column(Modifier.fillMaxWidth().background(Color(0xFF1B1824), RoundedCornerShape(18.dp))
        .border(1.dp, Color(0xFF393447), RoundedCornerShape(18.dp)).padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).background(Color(0xFF342B42), CircleShape), contentAlignment = Alignment.Center) { Text("👤") }
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Text("Anonymous", color = Color.White, fontWeight = FontWeight.SemiBold)
                Text(if (post.createdAt > 0) SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(post.createdAt)) else "Just now",
                    color = Color(0xFFAAA4B6), style = MaterialTheme.typography.labelSmall)
            }
        }
        Text(post.text, color = Color(0xFFF1EEF6), style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                Row(Modifier.combinedClickable(onClick = { onReact(if (selected == null) "like" else null) },
                    onLongClick = { reactionMenu = true }).padding(vertical = 8.dp, horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(selected?.second ?: "👍 Like", color = if (selected == null) Color(0xFFCAC5D4) else Color(0xFFFF6A8A))
                }
                DropdownMenu(expanded = reactionMenu, onDismissRequest = { reactionMenu = false }) {
                    postReactions.forEach { (type, label) -> DropdownMenuItem(text = { Text(label) },
                        onClick = { reactionMenu = false; onReact(type) }) }
                }
            }
            Spacer(Modifier.weight(1f))
            Text("$total reactions", color = Color(0xFFAAA4B6), style = MaterialTheme.typography.labelSmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            postReactions.forEach { (type, label) ->
                val count = post.reactionCounts[type] ?: 0L
                if (count > 0) Text("${label.substringBefore(' ')} $count", color = Color(0xFFAAA4B6), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
