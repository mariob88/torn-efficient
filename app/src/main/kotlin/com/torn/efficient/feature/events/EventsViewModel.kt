package com.torn.efficient.feature.events

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.torn.efficient.core.api.ApiException
import com.torn.efficient.core.api.DailyLimitException
import com.torn.efficient.core.api.ErrorMessages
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

/**
 * Loading state for the thread reader (floating window).
 *
 * Replies are paged: [posts] holds the currently visible page (topic post
 * first, then that page's replies, oldest first). [page] is 0-based; the
 * thread has ceil((replyCount + 1) / PAGE_SIZE) pages (the topic post
 * occupies one slot of the first page).
 */
data class ForumReaderState(
    val threadId: Long,
    val loading: Boolean = true,
    val error: String? = null,
    val thread: ForumThreadExtended? = null,
    val posts: List<ForumPost> = emptyList(),
    val page: Int = 0,
    val pageCount: Int = 0,
)

data class EventsUiState(
    val events: List<TornEvent> = emptyList(),
    val unseenEvents: Int = 0,
    val forumThreads: List<ForumThread> = emptyList(),
    val forumCategories: List<ForumCategory> = emptyList(),
    val selectedForumTab: Int = 0,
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
        // The Social tab badge lives in the app shell, so the count is loaded
        // as soon as the shell creates this ViewModel rather than only when
        // the Social tab is opened.
        viewModelScope.launch {
            repo.unseenEventCount.collect { count ->
                _state.update { it.copy(unseenEvents = count) }
            }
        }
        refreshUnseenCount()
    }

    /** Best-effort unseen-event count for the Social tab badge and banner. */
    private fun refreshUnseenCount() {
        if (!container.settingsRepository().hasKey) return
        viewModelScope.launch { repo.unseenCount() }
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
        // Independent of the feed result: the count comes from Torn's own
        // tracking and is best-effort (0 on failure).
        refreshUnseenCount()
    }

    private fun describe(e: Throwable): String = ErrorMessages.forEvents(e)

    // --- Forum tab (Events screen) -------------------------------------------

    /** Load categories and the latest threads of the currently selected tab. */
    fun refreshForum() {
        if (!container.settingsRepository().hasKey) return
        viewModelScope.launch {
            try {
                val categories = forumRepo.getCategories()
                _state.update { it.copy(forumCategories = categories) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Non-fatal: the "Latest" tab still works without names.
            }
            loadForumThreads(_state.value.selectedForumTab)
        }
    }

    /** Switch the forum tab and load its latest threads. */
    fun selectForumTab(tab: Int) {
        if (tab == _state.value.selectedForumTab) return
        _state.update { it.copy(selectedForumTab = tab, forumThreads = emptyList()) }
        loadForumThreads(tab)
    }

    private fun loadForumThreads(tab: Int) {
        if (!container.settingsRepository().hasKey) return
        viewModelScope.launch {
            try {
                val threads = if (tab == 0) {
                    forumRepo.getLatestThreads(limit = 10)
                } else {
                    // Tab values are category IDs (tab 0 = the "Latest" feed).
                    forumRepo.getCategoryThreads(categoryIds = tab.toString(), limit = 10)
                }
                // Newest first, by creation date.
                _state.update {
                    it.copy(
                        forumThreads = threads.sortedByDescending { t -> t.firstPostTime ?: 0L },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Forum load failure is non-fatal — show an empty list.
                _state.update { it.copy(forumThreads = emptyList()) }
            }
        }
    }

    // --- Thread reader (floating window) ---------------------------------------

    /** Open a thread in the floating reader window (page 1). */
    fun openForumThread(threadId: Long) {
        if (!container.settingsRepository().hasKey) return
        _state.update {
            it.copy(
                selectedForumThread = threadId,
                forumReader = ForumReaderState(threadId = threadId),
            )
        }
        loadReaderPage(threadId, page = 0)
    }

    /**
     * Load page [page] (0-based) of the thread: the topic post plus the
     * replies for that page, oldest first. stripTags=true — we render plain
     * text (no HTML rendering in v1).
     */
    private fun loadReaderPage(threadId: Long, page: Int) {
        viewModelScope.launch {
            try {
                val batch = forumRepo.getThreadWithPosts(
                    threadId,
                    offset = page * PAGE_SIZE,
                    limit = PAGE_SIZE,
                    stripTags = true,
                )
                val topic = batch.posts.firstOrNull { it.isTopic == true }
                val replies = batch.posts.filter { it.isTopic != true }
                val posts = if (topic != null) listOf(topic) + replies else replies
                // The topic post occupies one slot in the first batch, so the
                // thread holds 1 + replyCount posts, PAGE_SIZE per page.
                val replyCount = batch.thread?.replyCount ?: 0
                val pageCount = (replyCount + 1 + PAGE_SIZE - 1) / PAGE_SIZE
                _state.update { cur ->
                    cur.copy(
                        forumReader = cur.forumReader?.let {
                            it.copy(
                                loading = false,
                                thread = batch.thread ?: it.thread,
                                posts = posts,
                                page = page,
                                pageCount = pageCount,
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

    /** Jump to the first page (topic post). */
    fun goReaderToTop() {
        val reader = _state.value.forumReader ?: return
        if (reader.page == 0) return
        jumpReaderPage(0)
    }

    /** Jump to the last page (most recent replies). */
    fun goReaderToBottom() {
        val reader = _state.value.forumReader ?: return
        val last = (reader.pageCount - 1).coerceAtLeast(0)
        if (reader.page == last) return
        jumpReaderPage(last)
    }

    /** Next page of replies. */
    fun readerNextPage() {
        val reader = _state.value.forumReader ?: return
        if (reader.page + 1 < reader.pageCount) jumpReaderPage(reader.page + 1)
    }

    /** Previous page of replies. */
    fun readerPrevPage() {
        val reader = _state.value.forumReader ?: return
        if (reader.page > 0) jumpReaderPage(reader.page - 1)
    }

    private fun jumpReaderPage(page: Int) {
        val reader = _state.value.forumReader ?: return
        val threadId = reader.threadId
        _state.update { s ->
            s.copy(forumReader = s.forumReader?.copy(loading = true, error = null))
        }
        loadReaderPage(threadId, page)
    }

    /** Close the floating reader window and forget its state. */
    fun closeForumThread() {
        _state.update { it.copy(selectedForumThread = null, forumReader = null) }
    }

    companion object {
        const val PAGE_SIZE = 20
    }
}
