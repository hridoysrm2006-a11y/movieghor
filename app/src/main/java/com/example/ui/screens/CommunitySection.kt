package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import com.example.data.community.CommunityRepository
import com.example.data.community.CommunitySnapshot
import com.example.ui.theme.MgNeonRed
import com.example.ui.theme.MgTextPrimary
import com.example.ui.theme.MgTextSecondary
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun MovieCommunitySection(
    contentId: String,
    repository: CommunityRepository,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val stateHolder = remember(contentId) { mutableStateOf(CommunitySnapshot()) }
    val state by stateHolder
    var commentText by remember(contentId) { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(contentId, repository) {
        repository.observe(contentId).collect { stateHolder.value = it }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF171522), RoundedCornerShape(20.dp))
            .border(1.dp, Color(0xFF393447), RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("MovieGhor Community", color = MgTextPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        if (!state.configured) {
            Text(state.error ?: "Firebase setup required.", color = MgTextSecondary, style = MaterialTheme.typography.bodySmall)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReactionAction(
                    icon = { tint -> Icon(Icons.Default.ThumbUp, null, tint = tint) },
                    label = formatCount(state.likes),
                    selected = state.myReaction == 1,
                    onClick = {
                        scope.launch {
                            val next = if (state.myReaction == 1) 0 else 1
                            runCatching { repository.setReaction(contentId, next) }
                                .onSuccess { stateHolder.value = stateHolder.value.copy(myReaction = next); actionError = null }
                                .onFailure { actionError = it.localizedMessage ?: "Like failed" }
                        }
                    }
                )
                ReactionAction(
                    icon = { tint -> Icon(Icons.Default.ThumbDown, null, tint = tint) },
                    label = formatCount(state.dislikes),
                    selected = state.myReaction == -1,
                    onClick = {
                        scope.launch {
                            val next = if (state.myReaction == -1) 0 else -1
                            runCatching { repository.setReaction(contentId, next) }
                                .onSuccess { stateHolder.value = stateHolder.value.copy(myReaction = next); actionError = null }
                                .onFailure { actionError = it.localizedMessage ?: "Dislike failed" }
                        }
                    }
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(formatCount(state.views), color = MgTextPrimary, fontWeight = FontWeight.Bold)
                    Text("Views", color = MgTextSecondary, style = MaterialTheme.typography.labelSmall)
                }
            }

            Text("Comments", color = MgTextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { if (it.length <= 500) commentText = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Write a comment...", color = MgTextSecondary) },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = false,
                    maxLines = 3
                )
                IconButton(
                    enabled = commentText.isNotBlank() && !sending,
                    onClick = {
                        val message = commentText
                        sending = true
                        scope.launch {
                            runCatching { repository.addComment(contentId, message) }
                                .onSuccess { commentText = ""; actionError = null }
                                .onFailure { actionError = it.localizedMessage ?: "Could not send comment" }
                            sending = false
                        }
                    }
                ) {
                    if (sending) CircularProgressIndicator(Modifier.size(20.dp), color = MgNeonRed, strokeWidth = 2.dp)
                    else Icon(Icons.Default.Send, contentDescription = "Send comment", tint = MgNeonRed)
                }
            }

            actionError?.let { Text(it, color = Color(0xFFFF8A8A), style = MaterialTheme.typography.bodySmall) }
            state.error?.let { Text(it, color = MgTextSecondary, style = MaterialTheme.typography.bodySmall) }

            if (state.loading && state.comments.isEmpty()) {
                CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally), color = MgNeonRed)
            } else if (state.comments.isEmpty()) {
                Text("No comments yet. Be the first to comment!", color = MgTextSecondary, style = MaterialTheme.typography.bodySmall)
            } else {
                state.comments.forEach { comment ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                comment.author,
                                color = MgTextPrimary,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text("commented", color = MgTextSecondary, style = MaterialTheme.typography.labelSmall)
                        }
                        Text(comment.text, color = MgTextPrimary, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReactionAction(
    icon: @Composable (Color) -> Unit,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    TextButton(onClick = onClick) {
        icon(if (selected) MgNeonRed else MgTextSecondary)
        Spacer(Modifier.size(6.dp))
        Text(label, color = if (selected) MgNeonRed else MgTextPrimary)
    }
}

private fun formatCount(value: Long): String = when {
    value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
    value >= 1_000 -> String.format(Locale.US, "%.1fK", value / 1_000.0)
    else -> value.toString()
}
