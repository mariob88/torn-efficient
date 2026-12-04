package com.torn.efficient.feature.events

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.torn.efficient.core.model.ForumCategory
import com.torn.efficient.core.model.ForumPost
import com.torn.efficient.core.model.ForumThreadExtended
import com.torn.efficient.ui.Formatting

/**
 * Floating window (modal bottom sheet) showing a forum thread: topic content
 * plus replies, with "load more" paging. Read-only — the app has no write
 * endpoints for forums.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ForumThreadReader(
    reader: ForumReaderState,
    categories: List<ForumCategory>,
    nowMs: Long,
    onDismiss: () -> Unit,
    onLoadMore: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp),
        ) {
            // Header: title + category + close
            val categoryTitle = categories.firstOrNull { it.id == reader.thread?.forumId }?.title
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = reader.thread?.title ?: "Thread",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (categoryTitle != null) {
                        Text(
                            text = categoryTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close thread",
                    )
                }
            }

            if (reader.loading && reader.thread == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
                return@ModalBottomSheet
            }

            reader.error?.let { message ->
                if (reader.thread == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    return@ModalBottomSheet
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                reader.thread?.let { thread ->
                    ThreadContent(thread = thread, nowMs = nowMs)
                }

                // The API's posts list (offset 0) starts with the topic post,
                // which is already rendered above — skip it to avoid a duplicate.
                reader.posts.filter { it.isTopic != true }.forEach { post ->
                    PostBlock(post = post, nowMs = nowMs)
                }

                if (reader.hasMore) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        TextButton(onClick = onLoadMore, enabled = !reader.loading) {
                            if (reader.loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text("Load more replies")
                        }
                    }
                }
            }
        }
    }
}

/** Topic post: author, creation date, plain-text content. */
@Composable
private fun ThreadContent(thread: ForumThreadExtended, nowMs: Long) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp),
    ) {
        PostHeader(
            username = thread.author?.username,
            time = thread.firstPostTime,
            nowMs = nowMs,
            isTopic = true,
        )
        thread.content?.takeIf { it.isNotBlank() }?.let { content ->
            Text(
                text = content,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** One reply: author, date, plain-text content. */
@Composable
private fun PostBlock(post: ForumPost, nowMs: Long) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp),
    ) {
        PostHeader(
            username = post.author?.username,
            time = post.createdTime,
            nowMs = nowMs,
            isTopic = post.isTopic == true,
        )
        post.content?.takeIf { it.isNotBlank() }?.let { content ->
            Text(
                text = content,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/** Author avatar + name + creation date + optional topic flag. */
@Composable
private fun PostHeader(
    username: String?,
    time: Long?,
    nowMs: Long,
    isTopic: Boolean,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.Person,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = username ?: "Unknown",
                    style = MaterialTheme.typography.labelLarge,
                )
                if (isTopic) {
                    Text(
                        text = "  ·  Topic",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            time?.let { t ->
                Text(
                    text = Formatting.dateTime(t, nowMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
