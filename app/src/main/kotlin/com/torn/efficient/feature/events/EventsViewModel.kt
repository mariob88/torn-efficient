package com.torn.efficient.feature.events

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.torn.efficient.core.api.ApiException
import com.torn.efficient.core.api.DailyLimitException
import com.torn.efficient.core.api.InvalidKeyException
import com.torn.efficient.core.api.NetworkException
import com.torn.efficient.core.di.ServiceContainer
import com.torn.efficient.core.model.ForumCategory
import com.torn.efficient.core.model.ForumPost
import com.torn.efficient.core.model.ForumThread
import com.torn.efficient.core.model.ForumThreadExtended
import com.torn.efficient.core.model.TornEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Loading state for the thread reader (floating window). */
data class ForumReaderState(
    val threadId: Long,
    val loading: Boolean = true,
    val error: String? = null,
    val thread: ForumThreadExtended? = null,
    val posts: List<ForumPost> = emptyList(),
    val hasMore: Boolean = false,
)

data class EventsUiState(
    val events: List<TornEvent> = emptyList(),
    val forumThreads: List<ForumThread> = emptyList(),
    val forumCategories: List<ForumCategory> = emptyList(),
    val selectedForumThread: Long? = null,
    val forumReader: ForumReaderState? = null,
    val refreshing: Boolean = false,
    val loading: Boolean = true,
    val error: String? = null,
)

class EventsViewModel(
    private val container: ServiceContainer,
) : ViewModel() {

    private val repo = container.eventsRepository()
    private val forumRepo = container.forumRepository()
    private val _state = MutableStateFlow(EventsUiState())
    val state: StateFlow<EventsUiState> = _state

    private var started = false

    init {
        startObservation()
    }

    /**
     * Called by the screen on every entry. Screen-open refresh is explicitly
     * allowed by the performance rules. Also fixes late sign-in: a ViewModel
     * created before a key existed starts observing and refreshing here.
     */
    fun onScreenOpened() {
        if (!container.settingsRepository().hasKey) return
        if (!started) {
            started = true
            startObservation()
        }
        refresh()
        refreshForum()
    }

    private fun startObservation() {
        if (started || !container.settingsRepository().hasKey) return
        started = true
        viewModelScope.launch {
            repo.observe().collect { events ->
                _state.update { cur ->
                    // Room emits the cached list immediately (possibly empty);
                    // only a non-empty emission ends the skeleton phase.
                    cur.copy(events = events, loading = if (events.isEmpty()) cur.loading else false)
                }
            }
        }
    }

    fun refresh() {
        if (!container.settingsRepository().hasKey) return
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true, error = null) }
        viewModelScope.launch {
            try {
                repo.refresh().getOrThrow()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(refreshing = false, loading = false, error = describe(e)) }
                return@launch
            }
            _state.update { it.copy(refreshing = false, loading = false) }
        }
    }

    private fun describe(e: Throwable): String =
        when (e) {
            is InvalidKeyException -> "API key invalid or expired — check the Account tab."
            is NetworkException -> "Couldn't reach Torn. Showing cached events."
            is DailyLimitException -> "Torn daily read limit reached. Try again later."
            is ApiException -> e.message ?: "API error"
            else -> e.message ?: "Refresh failed"
        }

    /** Load latest forum threads + category names for the Events tab feed. */
    fun refreshForum() {
        if (!container.settingsRepository().hasKey) return
        viewModelScope.launch {
            try {
                val threads = forumRepo.getLatestThreads(limit = 5)
                _state.update { it.copy(forumThreads = threads) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Forum load failure is non-fatal — just log and continue.
                _state.update { it.copy(forumThreads = emptyList()) }
            }
            try {
                val categories = forumRepo.getCategories()
                _state.update { it.copy(forumCategories = categories) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Non-fatal: section headers fall back to "Forum".
            }
        }
    }

    /** Open a thread in the floating reader window. */
    fun openForumThread(threadId: Long) {
        if (!container.settingsRepository().hasKey) return
        _state.update {
            it.copy(
                selectedForumThread = threadId,
                forumReader = ForumReaderState(threadId = threadId),
            )
        }
        viewModelScope.launch {
            try {
                // stripTags=true: we render plain text (no HTML rendering in v1).
                val batch = forumRepo.getThreadWithPosts(
                    threadId,
                    offset = 0,
                    limit = 20,
                    stripTags = true,
                )
                val posts = batch.posts
                val totalPosts = (batch.thread?.replyCount ?: 0) + 1
                _state.update { cur ->
                    cur.copy(
                        forumReader = cur.forumReader?.let {
                            it.copy(
                                loading = false,
                                thread = batch.thread,
                                posts = posts,
                                hasMore = posts.size < totalPosts,
                            )
                        },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { cur ->
                    cur.copy(
                        forumReader = cur.forumReader?.let {
                            it.copy(loading = false, error = describe(e))
                        },
                    )
                }
            }
        }
    }

    /** Load the next page of replies (older-first offset paging). */
    fun loadMoreForumPosts() {
        val cur = _state.value
        val reader = cur.forumReader ?: return
        if (reader.loading || !reader.hasMore) return
        val threadId = reader.threadId
        val offset = reader.posts.size
        _state.update { s -> s.copy(forumReader = s.forumReader?.copy(loading = true)) }
        viewModelScope.launch {
            try {
                val more = forumRepo.getPosts(
                    threadId,
                    offset = offset,
                    limit = 20,
                    stripTags = true,
                )
                _state.update { s ->
                    val r = s.forumReader ?: return@update s
                    val posts = r.posts + more
                    s.copy(
                        forumReader = r.copy(
                            loading = false,
                            posts = posts,
                            hasMore = more.size == 20 && posts.size < (r.thread?.replyCount ?: 0) + 1,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { s ->
                    val r = s.forumReader ?: return@update s
                    s.copy(forumReader = r.copy(loading = false, hasMore = false))
                }
            }
        }
    }

    /** Close the floating reader window and forget its state. */
    fun closeForumThread() {
        _state.update { it.copy(selectedForumThread = null, forumReader = null) }
    }
}
