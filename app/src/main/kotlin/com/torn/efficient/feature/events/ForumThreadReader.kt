package com.torn.efficient.feature.events

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.torn.efficient.core.model.ForumCategory
import com.torn.efficient.core.model.ForumPost
import com.torn.efficient.core.model.ForumThreadExtended
import com.torn.efficient.ui.Formatting

/**
 * Floating window (modal bottom sheet) showing a forum thread: the topic post
 * as a highlighted card, then its replies as individual cards, with real
 * pagination (page x of y), jump-to-top/bottom buttons and prev/next paging.
 * Read-only — the app has no write endpoints for forums.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ForumThreadReader(
    reader: ForumReaderState,
    categories: List<ForumCategory>,
    nowMs: Long,
    onDismiss: () -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onGoTop: () -> Unit,
    onGoBottom: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp)
                    .size(width = 32.dp, height = 4.dp)
                    .shadow(
                        elevation = 2.dp,
                        shape = RoundedCornerShape(50),
                        ambientColor = Color.Black,
                        spotColor = Color.Black,
                    )
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f), shape = RoundedCornerShape(50)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 24.dp),
        ) {
            // Header: title + category + close.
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

            val thread = reader.thread
            if (thread == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = reader.error ?: "Couldn't load this thread.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                return@ModalBottomSheet
            }

            val totalPages = reader.pageCount
            val page = reader.page

            // Jump-to-top / jump-to-bottom. Pinned below the header so they
            // are always reachable without scrolling (and without risking a
            // drag-to-dismiss of the sheet).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                JumpChip(
                    icon = Icons.Filled.KeyboardArrowUp,
                    label = "Top",
                    enabled = page > 0 && !reader.loading,
                    onClick = onGoTop,
                    modifier = Modifier.weight(1f),
                )
                JumpChip(
                    icon = Icons.Filled.KeyboardArrowDown,
                    label = "Bottom",
                    enabled = page < totalPages - 1 && !reader.loading,
                    onClick = onGoBottom,
                    modifier = Modifier.weight(1f),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                // Topic post — highlighted card.
                ThreadContent(thread = thread, nowMs = nowMs)

                // Replies — one card each, subtle separation between them.
                reader.posts.filter { it.isTopic != true }.forEach { post ->
                    PostBlock(post = post, nowMs = nowMs)
                }

                if (reader.loading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            // Pager: prev · page x of y · next. Pinned at the bottom so it is
            // always reachable without scrolling.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onPrevPage,
                    enabled = page > 0 && !reader.loading,
                ) {
                    Text("Prev")
                }
                Spacer(Modifier.width(16.dp))
                Text(
                    text = "Page ${page + 1} of ${totalPages.coerceAtLeast(1)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(16.dp))
                TextButton(
                    onClick = onNextPage,
                    enabled = page < totalPages - 1 && !reader.loading,
                ) {
                    Text("Next")
                }
            }
        }
    }
}

/** Slim "jump to top/bottom" chip. */
@Composable
private fun JumpChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Text(label)
        }
    }
}

/** Topic post: highlighted card with author, creation date and content. */
@Composable
private fun ThreadContent(thread: ForumThreadExtended, nowMs: Long) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .shadow(
                elevation = 6.dp,
                shape = shape,
                ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
            )
            .background(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = shape,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        PostHeader(
            username = thread.author?.username,
            time = thread.firstPostTime,
            nowMs = nowMs,
            isTopic = true,
            likes = null,
            dislikes = null,
        )
        thread.content?.takeIf { it.isNotBlank() }?.let { content ->
            Text(
                text = content,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

/** One reply: plain card with author, date and content. */
@Composable
private fun PostBlock(post: ForumPost, nowMs: Long) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .shadow(
                elevation = 3.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.25f),
                spotColor = Color.Black.copy(alpha = 0.30f),
            )
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = shape,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        PostHeader(
            username = post.author?.username,
            time = post.createdTime,
            nowMs = nowMs,
            isTopic = false,
            likes = post.likes,
            dislikes = post.dislikes,
        )
        post.content?.takeIf { it.isNotBlank() }?.let { content ->
            Text(
                text = content,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/**
 * Author name + creation date + optional topic flag, with the post's
 * like/dislike counts on the trailing edge (the forum payload carries no
 * author image, so there is deliberately no avatar slot).
 */
@Composable
private fun PostHeader(
    username: String?,
    time: Long?,
    nowMs: Long,
    isTopic: Boolean,
    likes: Int?,
    dislikes: Int?,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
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
        ReactionCounts(likes = likes, dislikes = dislikes)
    }
}

/** Compact `▲ n` / `▼ n` reaction column. */
@Composable
private fun ReactionCounts(likes: Int?, dislikes: Int?) {
    Column(horizontalAlignment = Alignment.End) {
        ReactionLine(glyph = "▲", count = likes, positive = true)
        ReactionLine(glyph = "▼", count = dislikes, positive = false)
    }
}

@Composable
private fun ReactionLine(glyph: String, count: Int?, positive: Boolean) {
    val value = count ?: 0
    Text(
        text = "$glyph $value",
        style = MaterialTheme.typography.labelSmall,
        color = if (positive && value > 0) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
}
