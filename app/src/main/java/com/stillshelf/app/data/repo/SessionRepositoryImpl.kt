package com.stillshelf.app.data.repo

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import com.stillshelf.app.core.database.LibraryDao
import com.stillshelf.app.core.database.LibraryEntity
import com.stillshelf.app.core.database.AppDatabase
import com.stillshelf.app.core.database.BookBookmarkEntity
import com.stillshelf.app.core.database.BookChapterEntity
import com.stillshelf.app.core.database.BookDetailEntity
import com.stillshelf.app.core.database.BookSummaryEntity
import com.stillshelf.app.core.database.DetailCacheDao
import com.stillshelf.app.core.database.DetailSyncStateEntity
import com.stillshelf.app.core.database.ServerDao
import com.stillshelf.app.core.database.ServerEntity
import com.stillshelf.app.core.database.SeriesMembershipEntity
import com.stillshelf.app.core.database.SeriesSummaryEntity
import com.stillshelf.app.core.model.BookSummary
import com.stillshelf.app.core.model.BookDetail
import com.stillshelf.app.core.model.BookChapter
import com.stillshelf.app.core.model.BookBookmark
import com.stillshelf.app.core.model.BookProgressMutation
import com.stillshelf.app.core.model.BookmarkEntry
import com.stillshelf.app.core.model.ContinueListeningItem
import com.stillshelf.app.core.model.HomeFeed
import com.stillshelf.app.core.model.NamedEntitySummary
import com.stillshelf.app.core.model.ActiveServerDataState
import com.stillshelf.app.core.model.SeriesStackSummary
import com.stillshelf.app.core.model.PlaybackSource
import com.stillshelf.app.core.model.PlaybackProgress
import com.stillshelf.app.core.model.PlaybackTrack
import com.stillshelf.app.core.model.RealtimeInvalidation
import com.stillshelf.app.core.model.SearchResults
import com.stillshelf.app.core.model.SeriesDetailEntry
import com.stillshelf.app.core.datastore.SecureTokenStorage
import com.stillshelf.app.core.datastore.PendingBookmarkCreateSnapshot
import com.stillshelf.app.core.datastore.SessionPreferences
import com.stillshelf.app.core.diagnostics.DiagnosticLogManager
import com.stillshelf.app.core.model.ActiveServerConnectionStatus
import com.stillshelf.app.core.model.Library
import com.stillshelf.app.core.model.ServerConnectionMode
import com.stillshelf.app.core.model.ServerConnectionRoute
import com.stillshelf.app.core.model.ServerEndpointSwitchingConfig
import com.stillshelf.app.core.model.Server
import com.stillshelf.app.core.model.SessionState
import com.stillshelf.app.core.network.ActiveServerEndpointResolver
import com.stillshelf.app.core.util.AppResult
import com.stillshelf.app.core.util.UnfinishedProgressState
import com.stillshelf.app.core.util.resolveUnfinishedProgressState
import com.stillshelf.app.data.api.AudiobookshelfApi
import com.stillshelf.app.data.api.AudiobookshelfLibraryDto
import com.stillshelf.app.data.api.AudiobookshelfLibraryItemDto
import com.stillshelf.app.data.api.AudiobookshelfMediaProgressDto
import com.stillshelf.app.data.api.AudiobookshelfBookDetailDto
import com.stillshelf.app.data.api.AudiobookshelfBookmarkDto
import com.stillshelf.app.data.api.AudiobookshelfNamedEntityDto
import com.stillshelf.app.data.mapper.toModel
import com.stillshelf.app.data.realtime.AudiobookshelfRealtimeClient
import java.net.URI
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import androidx.room.withTransaction
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

internal class DetailRefreshDeduper {
    private val refreshJobMutex = Mutex()
    private val inFlightDetailRefreshes = mutableMapOf<String, Deferred<AppResult<Unit>>>()

    suspend fun runDeduped(
        key: String,
        block: suspend () -> AppResult<Unit>
    ): AppResult<Unit> = coroutineScope {
        val deferred = refreshJobMutex.withLock {
            inFlightDetailRefreshes[key] ?: async {
                try {
                    block()
                } finally {
                    refreshJobMutex.withLock {
                        if (inFlightDetailRefreshes[key] === this@async) {
                            inFlightDetailRefreshes.remove(key)
                        }
                    }
                }
            }.also { created ->
                inFlightDetailRefreshes[key] = created
            }
        }
        deferred.await()
    }
}

internal fun selectLocalProgressOverride(
    mutation: BookProgressMutation?,
    fetchedProgressPercent: Double?,
    fetchedCurrentTimeSeconds: Double?,
    fetchedDurationSeconds: Double?,
    fetchedIsFinished: Boolean,
    progressEpsilon: Double,
    timeEpsilonSeconds: Double
): BookProgressMutation? {
    mutation ?: return null
    return if (
        progressMatchesMutationInternal(
            mutation = mutation,
            fetchedProgressPercent = fetchedProgressPercent,
            fetchedCurrentTimeSeconds = fetchedCurrentTimeSeconds,
            fetchedDurationSeconds = fetchedDurationSeconds,
            fetchedIsFinished = fetchedIsFinished,
            progressEpsilon = progressEpsilon,
            timeEpsilonSeconds = timeEpsilonSeconds
        )
    ) {
        null
    } else {
        mutation
    }
}

private fun progressMatchesMutationInternal(
    mutation: BookProgressMutation,
    fetchedProgressPercent: Double?,
    fetchedCurrentTimeSeconds: Double?,
    fetchedDurationSeconds: Double?,
    fetchedIsFinished: Boolean,
    progressEpsilon: Double,
    timeEpsilonSeconds: Double
): Boolean {
    return mutation.isFinished == fetchedIsFinished &&
        approxEqualsInternal(mutation.progressPercent, fetchedProgressPercent, progressEpsilon) &&
        approxEqualsInternal(mutation.currentTimeSeconds, fetchedCurrentTimeSeconds, timeEpsilonSeconds) &&
        approxEqualsInternal(mutation.durationSeconds, fetchedDurationSeconds, timeEpsilonSeconds)
}

private fun approxEqualsInternal(left: Double?, right: Double?, epsilon: Double): Boolean {
    if (left == null && right == null) return true
    if (left == null || right == null) return false
    return kotlin.math.abs(left - right) <= epsilon
}

internal suspend fun retryResolvedServerRefresh(
    maxAttempts: Int,
    retryDelayMs: Long,
    block: suspend () -> AppResult<Unit>
): AppResult<Unit> {
    require(maxAttempts > 0) { "maxAttempts must be greater than zero." }
    var lastResult: AppResult<Unit> = AppResult.Error("Unable to refresh libraries.")
    repeat(maxAttempts) { attempt ->
        lastResult = block()
        if (lastResult is AppResult.Success) {
            return lastResult
        }
        if (attempt < maxAttempts - 1) {
            delay(retryDelayMs)
        }
    }
    return lastResult
}

internal fun didResolvedActiveConnectionRequireRefresh(
    previous: ActiveServerConnectionStatus?,
    current: ActiveServerConnectionStatus
): Boolean {
    return previous?.serverId == current.serverId &&
        (previous.effectiveBaseUrl != current.effectiveBaseUrl ||
            previous.route != current.route ||
            previous.connectionMode != current.connectionMode ||
            previous.switchingEnabled != current.switchingEnabled ||
            previous.lanFallbackToRemote != current.lanFallbackToRemote)
}

internal fun resolveResolvedActiveConnectionStatusToRefresh(
    previousApplied: ActiveServerConnectionStatus?,
    latestObserved: ActiveServerConnectionStatus?
): ActiveServerConnectionStatus? {
    val observed = latestObserved ?: return null
    return observed.takeIf { didResolvedActiveConnectionRequireRefresh(previousApplied, observed) }
}

@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class SessionRepositoryImpl @Inject constructor(
    private val appDatabase: AppDatabase,
    private val serverDao: ServerDao,
    private val libraryDao: LibraryDao,
    private val detailCacheDao: DetailCacheDao,
    private val sessionPreferences: SessionPreferences,
    private val secureTokenStorage: SecureTokenStorage,
    private val audiobookshelfApi: AudiobookshelfApi,
    private val realtimeClient: AudiobookshelfRealtimeClient,
    private val activeServerEndpointResolver: ActiveServerEndpointResolver,
    private val diagnosticLogManager: DiagnosticLogManager
) : SessionRepository {
    companion object {
        private const val HOME_FEED_CACHE_MAX_AGE_MS: Long = 10 * 60 * 1000L
        private const val CONTENT_CACHE_MAX_AGE_MS: Long = 20 * 60 * 1000L
        private const val DETAIL_CACHE_MAX_AGE_MS: Long = 30 * 60 * 1000L
        private const val LOCAL_PROGRESS_OVERRIDE_MAX_AGE_MS: Long = 60 * 1000L
        private const val PROGRESS_MATCH_EPSILON: Double = 0.005
        private const val TIME_MATCH_EPSILON_SECONDS: Double = 1.0
        private const val DETAIL_RESOURCE_BOOK = "book"
        private const val DETAIL_RESOURCE_SERIES = "series"
        private const val DETAIL_RESOURCE_VARIANT_DEFAULT = ""
        private const val SERIES_ENTRY_TYPE_BOOK = "book"
        private const val SERIES_ENTRY_TYPE_SUBSERIES = "subseries"
        private const val ROUTE_REFRESH_RETRY_DELAY_MS = 1_000L
        private const val ROUTE_REFRESH_MAX_ATTEMPTS = 3
    }

    private data class TimedCacheEntry<T>(
        val value: T,
        val savedAtMs: Long
    )

    private data class ActiveConnection(
        val server: ServerEntity,
        val token: String,
        val library: LibraryEntity?
    )

    private data class FinishedProgressSnapshot(
        val currentTimeSeconds: Double,
        val durationSeconds: Double?,
        val progressPercent: Double
    )

    private data class LocalBookProgressOverride(
        val mutation: BookProgressMutation,
        val savedAtMs: Long = System.currentTimeMillis()
    )

    private val cacheMutex = Mutex()
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val finishedProgressSnapshots = mutableMapOf<String, FinishedProgressSnapshot>()
    private val mutableBookProgressMutations = MutableSharedFlow<BookProgressMutation>(extraBufferCapacity = 32)
    private val mutableServerConnectionMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    private val mutableServerDataStates = MutableStateFlow<Map<String, ActiveServerDataState>>(emptyMap())
    private val localBookProgressOverrides = mutableMapOf<String, LocalBookProgressOverride>()
    private val booksCache = mutableMapOf<String, TimedCacheEntry<List<BookSummary>>>()
    private val authorsCache = mutableMapOf<String, TimedCacheEntry<List<NamedEntitySummary>>>()
    private val narratorsCache = mutableMapOf<String, TimedCacheEntry<List<NamedEntitySummary>>>()
    private val seriesCache = mutableMapOf<String, TimedCacheEntry<List<NamedEntitySummary>>>()
    private val collectionsCache = mutableMapOf<String, TimedCacheEntry<List<NamedEntitySummary>>>()
    private val playlistsCache = mutableMapOf<String, TimedCacheEntry<List<NamedEntitySummary>>>()
    private val refreshDeduper = DetailRefreshDeduper()
    private val resolvedActiveConnectionRefreshMutex = Mutex()
    @Volatile
    private var lastObservedActiveConnectionStatus: ActiveServerConnectionStatus? = null
    @Volatile
    private var lastAppliedActiveConnectionStatus: ActiveServerConnectionStatus? = null
    @Volatile
    private var hasObservedInitialActiveConnectionStatus = false

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_START) {
                    repositoryScope.launch {
                        applyLatestObservedResolvedActiveConnectionStatusIfNeeded()
                    }
                }
            }
        )
        repositoryScope.launch {
            recoverPendingLibrarySelectionIfNeeded()
        }
        repositoryScope.launch {
            activeServerEndpointResolver.observeActiveConnectionStatus().collect { status ->
                if (!hasObservedInitialActiveConnectionStatus) {
                    hasObservedInitialActiveConnectionStatus = true
                    lastObservedActiveConnectionStatus = status
                    lastAppliedActiveConnectionStatus = status
                    return@collect
                }
                lastObservedActiveConnectionStatus = status
                if (status == null) {
                    lastAppliedActiveConnectionStatus = null
                    return@collect
                }
                if (!shouldApplyResolvedActiveConnectionStatus()) {
                    return@collect
                }
                applyLatestObservedResolvedActiveConnectionStatusIfNeeded()
            }
        }
    }

    private suspend fun recoverPendingLibrarySelectionIfNeeded() {
        val session = sessionPreferences.state.first()
        val activeServerId = session.activeServerId ?: return
        if (!session.requiresLibrarySelection) return

        val token = secureTokenStorage.getToken(activeServerId) ?: return
        val server = serverDao.getById(activeServerId) ?: return
        val activeLibraryId = session.activeLibraryId

        if (activeLibraryId.isNullOrBlank()) {
            activateServerWithDefaultLibrary(activeServerId)
            return
        }

        val library = libraryDao.getByServerAndId(activeServerId, activeLibraryId)
        if (library == null) {
            activateServerWithDefaultLibrary(activeServerId)
            return
        }

        val resolvedStatus = activeServerEndpointResolver.resolveForServer(server)
        val resolvedServer = server.copy(baseUrl = resolvedStatus.effectiveBaseUrl)

        val homeFeedResult = try {
            fetchHomeFeedForConnection(
                connection = ActiveConnection(
                    server = resolvedServer,
                    token = token,
                    library = library
                ),
                continueLimit = 10,
                recentlyAddedLimit = 120,
                forceRefreshDerivedContent = true
            )
        } catch (t: Throwable) {
            AppResult.Error(
                message = t.message ?: "Unable to restore the selected library.",
                cause = t
            )
        }

        if (!isPendingLibraryRecoveryStillCurrent(activeServerId, activeLibraryId)) {
            return
        }

        when (homeFeedResult) {
            is AppResult.Success -> {
                sessionPreferences.setRequiresLibrarySelection(false)
            }

            is AppResult.Error -> {
                markServerDataStale(activeServerId, homeFeedResult.message)
                val hasCompatibleCachedHomeFeed = when (
                    val cachedHomeFeed = fetchCachedHomeFeed(maxAgeMs = Long.MAX_VALUE)
                ) {
                    is AppResult.Success -> cachedHomeFeed.value != null
                    is AppResult.Error -> false
                }
                if (hasCompatibleCachedHomeFeed) {
                    sessionPreferences.setRequiresLibrarySelection(false)
                }
            }
        }
    }

    private suspend fun applyLatestObservedResolvedActiveConnectionStatusIfNeeded() {
        if (!shouldApplyResolvedActiveConnectionStatus()) return

        resolvedActiveConnectionRefreshMutex.withLock {
            val latestObservedStatus = lastObservedActiveConnectionStatus
            val statusToRefresh = resolveResolvedActiveConnectionStatusToRefresh(
                previousApplied = lastAppliedActiveConnectionStatus,
                latestObserved = latestObservedStatus
            )
            if (statusToRefresh == null) {
                lastAppliedActiveConnectionStatus = latestObservedStatus
                return
            }

            applyResolvedActiveConnectionStatus(statusToRefresh)
            lastAppliedActiveConnectionStatus = latestObservedStatus
        }
    }

    override fun observeSessionState(): Flow<SessionState> = sessionPreferences.state
        .map { prefState ->
            SessionState(
                activeServerId = prefState.activeServerId,
                activeLibraryId = prefState.activeLibraryId,
                requiresLibrarySelection = prefState.requiresLibrarySelection
            )
        }
        .distinctUntilChanged()

    override fun observeBookProgressMutations(): Flow<BookProgressMutation> = mutableBookProgressMutations.asSharedFlow()

    override fun observeRealtimeInvalidations(): Flow<RealtimeInvalidation> = realtimeClient.invalidations

    override fun observeServerConnectionMessages(): Flow<String> = mutableServerConnectionMessages.asSharedFlow()

    override fun observeActiveServerConnectionStatus(): Flow<ActiveServerConnectionStatus?> =
        activeServerEndpointResolver.observeActiveConnectionStatus()

    override fun observeActiveServerDataState(): Flow<ActiveServerDataState?> =
        combine(
            sessionPreferences.state.map { it.activeServerId }.distinctUntilChanged(),
            mutableServerDataStates.asStateFlow()
        ) { activeServerId, serverStates ->
            activeServerId?.let(serverStates::get)
        }

    override fun observeServers(): Flow<List<Server>> = serverDao.observeServers().map { servers ->
        servers.map { it.toModel() }
    }

    override suspend fun updateServer(
        serverId: String,
        name: String,
        baseUrl: String
    ): AppResult<Unit> {
        if (name.isBlank()) return AppResult.Error("Server name is required.")
        if (!isHttpUrl(baseUrl)) return AppResult.Error("Base URL must use http or https.")
        val existing = serverDao.getById(serverId) ?: return AppResult.Error("Server not found.")
        val normalizedBaseUrl = normalizedBaseUrl(baseUrl)
        val duplicate = serverDao.getAll().firstOrNull { server ->
            server.id != existing.id &&
                normalizedBaseUrl(server.baseUrl).equals(normalizedBaseUrl, ignoreCase = true)
        }
        if (duplicate != null) {
            return AppResult.Error("A server with this base URL already exists.")
        }
        return try {
            val updatedRows = serverDao.update(
                serverId = existing.id,
                name = name.trim(),
                baseUrl = normalizedBaseUrl
            )
            if (updatedRows <= 0) {
                AppResult.Error("Unable to update server.")
            } else {
                clearContentCaches()
                AppResult.Success(Unit)
            }
        } catch (t: Throwable) {
            AppResult.Error("Unable to update server.", t)
        }
    }

    override suspend fun deleteServer(serverId: String): AppResult<Unit> {
        val existing = serverDao.getById(serverId) ?: return AppResult.Error("Server not found.")
        return try {
            val nextServer = serverDao.getAll().firstOrNull { it.id != existing.id }
            val session = sessionPreferences.state.first()
            val isDeletingActiveServer = session.activeServerId == existing.id
            if (isDeletingActiveServer) {
                sessionPreferences.setLastPlayedBookId(null)
                clearHomeFeedCache("delete_active_server")
                prepareFallbackSelectionIfPossible(nextServer?.id)
            }
            secureTokenStorage.clearToken(existing.id)
            appDatabase.withTransaction {
                libraryDao.deleteByServerId(existing.id)
                serverDao.deleteById(existing.id)
                deletePersistedDetailCacheForServer(existing.id)
            }
            sessionPreferences.removeServerEndpointSwitchingConfig(existing.id)
            clearServerDataState(existing.id)
            clearContentCaches()
            if (isDeletingActiveServer) {
                activateNextServerOrClearSelection(nextServer?.id)
            }
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Error("Unable to delete server.", t)
        }
    }

    override suspend fun updateServerEndpointSwitchingConfig(
        serverId: String,
        config: ServerEndpointSwitchingConfig
    ): AppResult<Unit> {
        serverDao.getById(serverId) ?: return AppResult.Error("Server not found.")
        val normalizedLanBaseUrl = config.lanBaseUrl?.trim()?.takeIf { it.isNotBlank() }
            ?.let(::normalizedBaseUrl)
        val normalizedWanBaseUrl = config.wanBaseUrl?.trim()?.takeIf { it.isNotBlank() }
            ?.let(::normalizedBaseUrl)
        if (!normalizedLanBaseUrl.isNullOrBlank() && !isHttpUrl(normalizedLanBaseUrl)) {
            return AppResult.Error("LAN server URL must use http or https.")
        }
        if (!normalizedWanBaseUrl.isNullOrBlank() && !isHttpUrl(normalizedWanBaseUrl)) {
            return AppResult.Error("WAN server URL must use http or https.")
        }
        if (config.enabled && normalizedWanBaseUrl.isNullOrBlank()) {
            return AppResult.Error("Set the remote server URL before enabling automatic routing.")
        }
        if (config.enabled && normalizedLanBaseUrl.isNullOrBlank()) {
            return AppResult.Error("Set the local server URL before enabling automatic routing.")
        }
        if (config.connectionMode == ServerConnectionMode.Local && normalizedLanBaseUrl.isNullOrBlank()) {
            return AppResult.Error("Set the LAN server URL before using Local mode.")
        }
        if (config.connectionMode == ServerConnectionMode.Remote && normalizedWanBaseUrl.isNullOrBlank()) {
            return AppResult.Error("Set the WAN server URL before using Remote mode.")
        }
        val sanitizedConfig = config.copy(
            lanBaseUrl = normalizedLanBaseUrl,
            wanBaseUrl = normalizedWanBaseUrl
        )
        return try {
            sessionPreferences.setServerEndpointSwitchingConfig(serverId, sanitizedConfig)
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Error("Unable to save advanced server settings.", t)
        }
    }

    override suspend fun setServerEndpointConnectionMode(
        serverId: String,
        connectionMode: ServerConnectionMode
    ): AppResult<Unit> {
        val currentConfig = sessionPreferences.state.first()
            .serverEndpointSwitchingConfigs[serverId]
            ?: ServerEndpointSwitchingConfig(enabled = false)
        return updateServerEndpointSwitchingConfig(
            serverId = serverId,
            config = currentConfig.copy(connectionMode = connectionMode)
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeLibrariesForActiveServer(): Flow<List<Library>> {
        return sessionPreferences.state
            .map { it.activeServerId }
            .distinctUntilChanged()
            .flatMapLatest { serverId ->
                if (serverId.isNullOrBlank()) {
                    flowOf(emptyList())
                } else {
                    libraryDao.observeLibraries(serverId).map { libraries ->
                        libraries.map { it.toModel() }
                    }
                }
            }
    }

    override suspend fun setActiveServer(serverId: String): AppResult<Unit> {
        val server = serverDao.getById(serverId)
            ?: return AppResult.Error("Server not found.")

        val token = secureTokenStorage.getToken(server.id)
            ?: return AppResult.Error("No saved session for this server. Please log in again.")

        val resolvedStatus = activeServerEndpointResolver.resolveForServer(server)
        val resolvedServer = server.copy(baseUrl = resolvedStatus.effectiveBaseUrl)

        when (val syncResult = refreshLibrariesFromServer(resolvedServer, token)) {
            is AppResult.Success -> Unit
            is AppResult.Error -> return syncResult
        }

        diagnosticLogManager.logLifecycle("Session", "active_server_changed")
        return activateServerWithDefaultLibrary(server.id)
    }

    override suspend fun setActiveLibrary(libraryId: String): AppResult<Unit> {
        val activeServerId = sessionPreferences.state.first().activeServerId
            ?: return AppResult.Error("No active server selected.")
        val library = libraryDao.getByServerAndId(activeServerId, libraryId)
            ?: return AppResult.Error("Library not found.")

        sessionPreferences.setActiveLibraryId(library.id)
        sessionPreferences.setRequiresLibrarySelection(false)
        diagnosticLogManager.logLifecycle("Session", "active_library_changed")
        return AppResult.Success(Unit)
    }

    override suspend fun setActiveLibraryAndPrimeHomeFeed(
        libraryId: String,
        continueLimit: Int,
        recentlyAddedLimit: Int,
        forceRefreshDerivedContent: Boolean
    ): AppResult<Unit> {
        val activeServerId = sessionPreferences.state.first().activeServerId
            ?: return AppResult.Error("No active server selected.")
        val library = libraryDao.getByServerAndId(activeServerId, libraryId)
            ?: return AppResult.Error("Library not found.")

        clearHomeFeedCache("prepare_library_selection")
        sessionPreferences.setRequiresLibrarySelection(true)
        sessionPreferences.setActiveLibraryId(library.id)
        diagnosticLogManager.logLifecycle("Session", "active_library_primed")

        val homeFeedResult = fetchHomeFeed(
            continueLimit = continueLimit,
            recentlyAddedLimit = recentlyAddedLimit,
            forceRefreshDerivedContent = forceRefreshDerivedContent
        )

        return when (homeFeedResult) {
            is AppResult.Success -> {
                sessionPreferences.setRequiresLibrarySelection(false)
                AppResult.Success(Unit)
            }

            is AppResult.Error -> {
                sessionPreferences.setActiveLibraryId(null)
                AppResult.Error(homeFeedResult.message, homeFeedResult.cause)
            }
        }
    }

    private suspend fun activateServerWithDefaultLibrary(serverId: String): AppResult<Unit> {
        val defaultLibraryId = libraryDao.getLibraries(serverId).firstOrNull()?.id
            ?: return AppResult.Error("No libraries were returned for this server.")

        sessionPreferences.setLastPlayedBookId(null)
        clearHomeFeedCache("initialize_active_server")
        sessionPreferences.setActiveSelectionState(
            serverId = serverId,
            libraryId = defaultLibraryId,
            requiresLibrarySelection = false
        )
        diagnosticLogManager.logLifecycle("Session", "active_server_initialized")
        clearContentCaches()
        return AppResult.Success(Unit)
    }

    private suspend fun activateNextServerOrClearSelection(nextServerId: String?) {
        if (nextServerId.isNullOrBlank()) {
            sessionPreferences.setActiveSelectionState(
                serverId = null,
                libraryId = null,
                requiresLibrarySelection = false
            )
            return
        }

        prepareFallbackSelectionIfPossible(nextServerId)

        when (setActiveServer(nextServerId)) {
            is AppResult.Success -> Unit
            is AppResult.Error -> {
                sessionPreferences.setActiveSelectionState(
                    serverId = null,
                    libraryId = null,
                    requiresLibrarySelection = false
                )
            }
        }
    }

    private suspend fun prepareFallbackSelectionIfPossible(nextServerId: String?) {
        if (nextServerId.isNullOrBlank()) return

        val cachedDefaultLibraryId = libraryDao.getLibraries(nextServerId).firstOrNull()?.id
        val hasSavedSession = !secureTokenStorage.getToken(nextServerId).isNullOrBlank()
        if (!cachedDefaultLibraryId.isNullOrBlank() && hasSavedSession) {
            sessionPreferences.setActiveSelectionState(
                serverId = nextServerId,
                libraryId = cachedDefaultLibraryId,
                requiresLibrarySelection = false
            )
        }
    }

    override suspend fun signOutActiveSession(): AppResult<Unit> {
        return try {
            val session = sessionPreferences.state.first()
            val activeServerId = session.activeServerId
                ?: return AppResult.Error("No active server selected.")
            val nextServer = serverDao.getAll().firstOrNull { it.id != activeServerId }
            sessionPreferences.setLastPlayedBookId(null)
            clearHomeFeedCache("sign_out")
            prepareFallbackSelectionIfPossible(nextServer?.id)

            runCatching { secureTokenStorage.clearToken(activeServerId) }
            appDatabase.withTransaction {
                runCatching { libraryDao.deleteByServerId(activeServerId) }
                serverDao.deleteById(activeServerId)
                deletePersistedDetailCacheForServer(activeServerId)
            }
            sessionPreferences.removeServerEndpointSwitchingConfig(activeServerId)
            clearServerDataState(activeServerId)
            activateNextServerOrClearSelection(nextServer?.id)
            clearContentCaches()
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Error("Unable to sign out.", t)
        }
    }

    override suspend fun refreshLibrariesForActiveServer(): AppResult<Unit> {
        val connection = when (val result = getActiveConnection(requireLibrary = false)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        return refreshLibrariesFromServer(connection.server, connection.token)
    }

    override suspend fun addServerAndLogin(
        serverName: String,
        baseUrl: String,
        username: String,
        password: String,
        persistenceMode: LoginPersistenceMode
    ): AppResult<Unit> {
        if (serverName.isBlank()) {
            return AppResult.Error("Server name is required.")
        }
        if (!isHttpUrl(baseUrl)) {
            return AppResult.Error("Base URL must use http or https.")
        }
        if (username.isBlank() || password.isBlank()) {
            return AppResult.Error("Username and password are required.")
        }

        val normalizedBaseUrl = normalizedBaseUrl(baseUrl)
        val existingServer = serverDao.getAll().firstOrNull { server ->
            normalizedBaseUrl(server.baseUrl).equals(normalizedBaseUrl, ignoreCase = true)
        }
        if (existingServer != null && !secureTokenStorage.getToken(existingServer.id).isNullOrBlank()) {
            return AppResult.Error("This server already exists. Use the existing entry instead.")
        }

        val loginResult = audiobookshelfApi.login(
            baseUrl = normalizedBaseUrl,
            username = username.trim(),
            password = password
        )
        if (loginResult.isFailure) {
            return AppResult.Error(
                message = loginResult.exceptionOrNull()?.message ?: "Unable to login.",
                cause = loginResult.exceptionOrNull()
            )
        }

        val token = loginResult.getOrThrow()
        val librariesResult = audiobookshelfApi.getLibraries(
            baseUrl = normalizedBaseUrl,
            authToken = token
        )
        if (librariesResult.isFailure) {
            return AppResult.Error(
                message = librariesResult.exceptionOrNull()?.message ?: "Unable to fetch libraries.",
                cause = librariesResult.exceptionOrNull()
            )
        }

        val libraries = librariesResult.getOrThrow()
        if (libraries.isEmpty()) {
            return AppResult.Error("No libraries were returned for this account.")
        }

        val matchingServers = serverDao.getAll().filter { server ->
            normalizedBaseUrl(server.baseUrl).equals(normalizedBaseUrl, ignoreCase = true)
        }
        val matchingExistingServer = matchingServers.firstOrNull()
        val serverId = matchingExistingServer?.id ?: UUID.randomUUID().toString()
        return try {
            val serverEntity = (matchingExistingServer ?: ServerEntity(
                id = serverId,
                name = serverName.trim(),
                baseUrl = normalizedBaseUrl,
                createdAt = System.currentTimeMillis()
            )).copy(
                name = serverName.trim(),
                baseUrl = normalizedBaseUrl
            )

            appDatabase.withTransaction {
                serverDao.insert(serverEntity)
                replaceLibrariesForServer(
                    serverId = serverId,
                    libraries = libraries,
                    serverFallback = serverEntity
                )
                matchingServers
                    .asSequence()
                    .filter { it.id != serverId }
                    .forEach { duplicate ->
                        libraryDao.deleteByServerId(duplicate.id)
                        serverDao.deleteById(duplicate.id)
                        deletePersistedDetailCacheForServer(duplicate.id)
                        sessionPreferences.removeServerEndpointSwitchingConfig(duplicate.id)
                    }
            }

            matchingServers
                .asSequence()
                .filter { it.id != serverId }
                .forEach { duplicate ->
                    runCatching { secureTokenStorage.clearToken(duplicate.id) }
                }

            when (persistenceMode) {
                LoginPersistenceMode.PersistentSecureOnly -> {
                    secureTokenStorage.saveToken(
                        serverId = serverId,
                        token = token
                    )
                }

                LoginPersistenceMode.PersistentAllowInsecureFallback -> {
                    secureTokenStorage.saveToken(
                        serverId = serverId,
                        token = token,
                        allowInsecureStorage = true
                    )
                }

                LoginPersistenceMode.SessionOnly -> {
                    secureTokenStorage.saveToken(
                        serverId = serverId,
                        token = token,
                        persistAcrossRestarts = false
                    )
                }
            }
            activateServerWithDefaultLibrary(serverId)
        } catch (t: Throwable) {
            if (matchingExistingServer == null) {
                rollbackFailedServerSetup(serverId)
            }
            AppResult.Error("Unable to save server session.", t)
        }
    }

    override suspend fun testServerConnection(baseUrl: String): AppResult<String> {
        if (!isHttpUrl(baseUrl)) {
            return AppResult.Error("Base URL must use http or https.")
        }

        val normalizedBaseUrl = normalizedBaseUrl(baseUrl)
        val result = audiobookshelfApi.getServerStatus(normalizedBaseUrl)
        if (result.isFailure) {
            return AppResult.Error(
                message = result.exceptionOrNull()?.message ?: "Unable to reach server.",
                cause = result.exceptionOrNull()
            )
        }

        val status = result.getOrThrow()
        if (!status.app.equals("audiobookshelf", ignoreCase = true)) {
            return AppResult.Error("Connected, but this is not an Audiobookshelf server.")
        }

        val versionSuffix = status.serverVersion?.let { " ($it)" }.orEmpty()
        return AppResult.Success("Connected to Audiobookshelf$versionSuffix")
    }

    override suspend fun fetchBooksForActiveLibrary(
        limit: Int,
        page: Int,
        forceRefresh: Boolean
    ): AppResult<List<BookSummary>> {
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }

        val library = connection.library ?: return AppResult.Error("No active library selected.")
        syncPendingBookmarkCreates(connection)
        val cacheKey = contentCacheKey(
            serverId = connection.server.id,
            libraryId = library.id,
            suffix = "books:$limit:$page"
        )
        if (!forceRefresh) {
            getFreshCache(booksCache, cacheKey, CONTENT_CACHE_MAX_AGE_MS)?.let { cached ->
                return AppResult.Success(cached)
            }
        }
        val staleCache = if (forceRefresh) null else getAnyCache(booksCache, cacheKey)

        val itemsResult = audiobookshelfApi.getLibraryItems(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            libraryId = library.id,
            limit = limit,
            page = page,
            sortBy = "media.metadata.title",
            desc = false
        )

        if (itemsResult.isFailure) {
            if (!staleCache.isNullOrEmpty()) {
                return AppResult.Success(staleCache)
            }
            val persisted = readPersistedBookSummaries(
                serverId = connection.server.id,
                libraryId = library.id
            )
            if (persisted.isNotEmpty() || page > 0) {
                val offset = (page.coerceAtLeast(0) * limit.coerceAtLeast(0)).coerceAtLeast(0)
                val paged = persisted.drop(offset).let { books ->
                    if (limit > 0) books.take(limit) else books
                }
                return AppResult.Success(paged)
            }
            return AppResult.Error(
                message = itemsResult.exceptionOrNull()?.message ?: "Unable to load books.",
                cause = itemsResult.exceptionOrNull()
            )
        }

        val items = itemsResult.getOrThrow()
        val mediaProgressByItemId = if (items.isEmpty()) {
            emptyMap()
        } else {
            audiobookshelfApi.getMediaProgress(
                baseUrl = connection.server.baseUrl,
                authToken = connection.token
            ).getOrNull()
                ?.associateBy { it.libraryItemId }
                .orEmpty()
        }
        val books = items.map { item ->
            item.toBookSummary(
                baseUrl = connection.server.baseUrl,
                authToken = connection.token
            ).withResolvedProgress(mediaProgressByItemId[item.id])
                .withLocalProgressOverride(connection.server.id)
        }
        putCache(booksCache, cacheKey, books)
        detailCacheDao.upsertBookSummaries(
            books.map { book ->
                book.toEntity(
                    serverId = connection.server.id,
                    updatedAtMs = System.currentTimeMillis()
                )
            }
        )
        clearServerDataState(connection.server.id)

        return AppResult.Success(books)
    }

    override suspend fun fetchAuthorsForActiveLibrary(
        limit: Int,
        page: Int,
        forceRefresh: Boolean
    ): AppResult<List<NamedEntitySummary>> {
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val library = connection.library ?: return AppResult.Error("No active library selected.")
        syncPendingBookmarkCreates(connection)
        val cacheKey = contentCacheKey(
            serverId = connection.server.id,
            libraryId = library.id,
            suffix = "authors:$limit:$page"
        )
        if (!forceRefresh) {
            getFreshCache(authorsCache, cacheKey, CONTENT_CACHE_MAX_AGE_MS)?.let { cached ->
                return AppResult.Success(cached)
            }
        }
        val staleCache = if (forceRefresh) null else getAnyCache(authorsCache, cacheKey)

        val result = audiobookshelfApi.getAuthors(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            libraryId = library.id,
            limit = limit,
            page = page
        )
        if (result.isFailure) {
            if (!staleCache.isNullOrEmpty()) {
                return AppResult.Success(staleCache)
            }
            val derivedAuthors = buildAuthorSummariesFromBooks(
                readPersistedBookSummaries(
                    serverId = connection.server.id,
                    libraryId = library.id
                )
            )
            if (derivedAuthors.isNotEmpty()) {
                return AppResult.Success(derivedAuthors)
            }
            return AppResult.Error(
                message = result.exceptionOrNull()?.message ?: "Unable to load authors.",
                cause = result.exceptionOrNull()
            )
        }

        val authors = result.getOrThrow().map {
            it.toModel(
                baseUrl = connection.server.baseUrl,
                authToken = connection.token,
                includeAuthorImage = true
            )
        }
        putCache(authorsCache, cacheKey, authors)
        clearServerDataState(connection.server.id)
        return AppResult.Success(authors)
    }

    override suspend fun fetchNarratorsForActiveLibrary(
        forceRefresh: Boolean
    ): AppResult<List<NamedEntitySummary>> {
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val library = connection.library ?: return AppResult.Error("No active library selected.")
        syncPendingBookmarkCreates(connection)
        val cacheKey = contentCacheKey(
            serverId = connection.server.id,
            libraryId = library.id,
            suffix = "narrators"
        )
        if (!forceRefresh) {
            getFreshCache(narratorsCache, cacheKey, CONTENT_CACHE_MAX_AGE_MS)?.let { cached ->
                return AppResult.Success(cached)
            }
        }
        val staleCache = if (forceRefresh) null else getAnyCache(narratorsCache, cacheKey)
        val derivedNarrators = when (val booksResult = fetchAllBooksForActiveLibrary(forceRefresh = forceRefresh)) {
            is AppResult.Success -> buildNarratorSummariesFromBooks(booksResult.value)
            is AppResult.Error -> emptyList()
        }
        val narrators = if (derivedNarrators.isNotEmpty()) {
            derivedNarrators
        } else {
            val result = audiobookshelfApi.getNarrators(
                baseUrl = connection.server.baseUrl,
                authToken = connection.token,
                libraryId = library.id
            )
            if (result.isFailure) {
                if (!staleCache.isNullOrEmpty()) {
                    return AppResult.Success(staleCache)
                }
                if (derivedNarrators.isNotEmpty()) {
                    return AppResult.Success(derivedNarrators)
                }
                return AppResult.Error(
                    message = result.exceptionOrNull()?.message ?: "Unable to load narrators.",
                    cause = result.exceptionOrNull()
                )
            }

            result.getOrThrow().map {
                it.toModel(
                    baseUrl = connection.server.baseUrl,
                    authToken = connection.token
                )
            }
        }
        putCache(narratorsCache, cacheKey, narrators)
        clearServerDataState(connection.server.id)
        return AppResult.Success(narrators)
    }

    override suspend fun fetchSeriesForActiveLibrary(
        limit: Int,
        page: Int,
        forceRefresh: Boolean
    ): AppResult<List<NamedEntitySummary>> {
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        return fetchSeriesForConnection(
            connection = connection,
            limit = limit,
            page = page,
            forceRefresh = forceRefresh
        )
    }

    private suspend fun fetchSeriesForConnection(
        connection: ActiveConnection,
        limit: Int,
        page: Int,
        forceRefresh: Boolean
    ): AppResult<List<NamedEntitySummary>> {
        val library = connection.library ?: return AppResult.Error("No active library selected.")
        syncPendingBookmarkCreates(connection)
        val cacheKey = contentCacheKey(
            serverId = connection.server.id,
            libraryId = library.id,
            suffix = "series:$limit:$page"
        )
        if (!forceRefresh) {
            getFreshCache(seriesCache, cacheKey, CONTENT_CACHE_MAX_AGE_MS)?.let { cached ->
                return AppResult.Success(cached)
            }
        }
        val staleCache = if (forceRefresh) null else getAnyCache(seriesCache, cacheKey)

        val result = audiobookshelfApi.getSeries(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            libraryId = library.id,
            limit = limit,
            page = page
        )
        if (result.isFailure) {
            if (!staleCache.isNullOrEmpty()) {
                return AppResult.Success(staleCache)
            }
            val persistedSeries = readPersistedSeriesSummaries(
                serverId = connection.server.id,
                libraryId = library.id
            )
            if (persistedSeries.isNotEmpty() || page > 0) {
                val offset = (page.coerceAtLeast(0) * limit.coerceAtLeast(0)).coerceAtLeast(0)
                val paged = persistedSeries.drop(offset).let { entries ->
                    if (limit > 0) entries.take(limit) else entries
                }
                return AppResult.Success(paged)
            }
            val derivedSeries = buildSeriesSummariesFromBooks(
                readPersistedBookSummaries(
                    serverId = connection.server.id,
                    libraryId = library.id
                )
            )
            if (derivedSeries.isNotEmpty()) {
                val offset = (page.coerceAtLeast(0) * limit.coerceAtLeast(0)).coerceAtLeast(0)
                val paged = derivedSeries.drop(offset).let { entries ->
                    if (limit > 0) entries.take(limit) else entries
                }
                return AppResult.Success(paged)
            }
            return AppResult.Error(
                message = result.exceptionOrNull()?.message ?: "Unable to load series.",
                cause = result.exceptionOrNull()
            )
        }

        val series = result.getOrThrow().map {
            it.toModel(
                baseUrl = connection.server.baseUrl,
                authToken = connection.token
            )
        }
        persistSeriesSummaries(
            serverId = connection.server.id,
            libraryId = library.id,
            series = series
        )
        putCache(seriesCache, cacheKey, series)
        clearServerDataState(connection.server.id)
        return AppResult.Success(series)
    }

    override suspend fun fetchSeriesContentsForActiveLibrary(
        seriesId: String,
        collapseSubseries: Boolean,
        forceRefresh: Boolean
    ): AppResult<List<SeriesDetailEntry>> {
        if (seriesId.isBlank()) return AppResult.Error("Series not found.")

        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        return fetchSeriesContentsForConnection(
            connection = connection,
            seriesId = seriesId,
            collapseSubseries = collapseSubseries,
            forceRefresh = forceRefresh
        )
    }

    private suspend fun fetchSeriesContentsForConnection(
        connection: ActiveConnection,
        seriesId: String,
        collapseSubseries: Boolean,
        forceRefresh: Boolean
    ): AppResult<List<SeriesDetailEntry>> {
        val library = connection.library ?: return AppResult.Error("No active library selected.")
        val normalizedSeriesId = seriesId.trim()
        val persistedLocal = if (forceRefresh) {
            null
        } else {
            readPersistedRawSeriesContents(
                serverId = connection.server.id,
                libraryId = library.id,
                seriesId = normalizedSeriesId
            )
        }
        val syncState = detailCacheDao.getDetailSyncState(
            serverId = connection.server.id,
            libraryId = library.id,
            resourceType = DETAIL_RESOURCE_SERIES,
            resourceId = normalizedSeriesId,
            resourceVariant = DETAIL_RESOURCE_VARIANT_DEFAULT
        )
        val shouldRefresh = shouldRefreshDetail(
            policy = if (forceRefresh) DetailRefreshPolicy.Force else DetailRefreshPolicy.IfStale,
            localExists = persistedLocal != null,
            lastSuccessfulSyncAtMs = syncState?.lastSuccessfulSyncAtMs,
            maxAgeMs = CONTENT_CACHE_MAX_AGE_MS
        )
        if (!shouldRefresh && persistedLocal != null) {
            return AppResult.Success(
                presentPersistedSeriesContents(
                    serverId = connection.server.id,
                    libraryId = library.id,
                    seriesId = normalizedSeriesId,
                    collapseSubseries = collapseSubseries,
                    rawEntries = persistedLocal
                )
            )
        }
        val staleCache = if (forceRefresh) null else persistedLocal
        val refreshKey = contentCacheKey(
            serverId = connection.server.id,
            libraryId = library.id,
            suffix = "seriesContents:$normalizedSeriesId"
        )
        return when (
            val refreshResult = runDedupedDetailRefresh("seriesContents:$refreshKey") {
                refreshPersistedSeriesContents(
                    connection = connection,
                    libraryId = library.id,
                    seriesId = normalizedSeriesId
                )
            }
        ) {
            is AppResult.Success -> {
                val cached = readPersistedRawSeriesContents(
                    serverId = connection.server.id,
                    libraryId = library.id,
                    seriesId = normalizedSeriesId
                )
                if (cached != null) {
                    AppResult.Success(
                        presentPersistedSeriesContents(
                            serverId = connection.server.id,
                            libraryId = library.id,
                            seriesId = normalizedSeriesId,
                            collapseSubseries = collapseSubseries,
                            rawEntries = cached
                        )
                    )
                } else if (!staleCache.isNullOrEmpty()) {
                    AppResult.Success(
                        presentPersistedSeriesContents(
                            serverId = connection.server.id,
                            libraryId = library.id,
                            seriesId = normalizedSeriesId,
                            collapseSubseries = collapseSubseries,
                            rawEntries = staleCache
                        )
                    )
                } else {
                    AppResult.Error("Unable to load series.")
                }
            }

            is AppResult.Error -> {
                if (!staleCache.isNullOrEmpty()) {
                    AppResult.Success(
                        presentPersistedSeriesContents(
                            serverId = connection.server.id,
                            libraryId = library.id,
                            seriesId = normalizedSeriesId,
                            collapseSubseries = collapseSubseries,
                            rawEntries = staleCache
                        )
                    )
                } else {
                    refreshResult
                }
            }
        }
    }

    override fun observeSeriesDetail(
        seriesId: String,
        collapseSubseries: Boolean
    ): Flow<List<SeriesDetailEntry>> {
        val normalizedSeriesId = seriesId.trim()
        if (normalizedSeriesId.isBlank()) return flowOf(emptyList())
        return sessionPreferences.state
            .map { state ->
                val serverId = state.activeServerId?.trim().orEmpty()
                val libraryId = state.activeLibraryId?.trim().orEmpty()
                if (serverId.isBlank() || libraryId.isBlank()) {
                    null
                } else {
                    serverId to libraryId
                }
            }
            .distinctUntilChanged()
            .flatMapLatest { ids ->
                if (ids == null) {
                    flowOf(emptyList())
                } else {
                    val (serverId, libraryId) = ids
                    combine(
                        detailCacheDao.observeSeriesMemberships(
                            serverId = serverId,
                            libraryId = libraryId,
                            seriesId = normalizedSeriesId,
                            collapseSubseries = false
                        ),
                        detailCacheDao.observeSeriesSummary(serverId, libraryId, normalizedSeriesId),
                        detailCacheDao.observeSeriesMemberships(
                            serverId = serverId,
                            libraryId = libraryId,
                            seriesId = normalizedSeriesId,
                            collapseSubseries = true
                        )
                    ) { rawMemberships, summaryEntity, legacyCollapsedMemberships ->
                        val rawEntries = rawMemberships.toSeriesDetailEntries(
                            serverId = serverId,
                            libraryId = libraryId
                        )
                        if (rawEntries.isNotEmpty()) {
                            presentPersistedSeriesContents(
                                serverId = serverId,
                                libraryId = libraryId,
                                seriesId = normalizedSeriesId,
                                collapseSubseries = collapseSubseries,
                                rawEntries = rawEntries,
                                seriesNameOverride = summaryEntity?.name
                            )
                        } else if (collapseSubseries) {
                            legacyCollapsedMemberships.toSeriesDetailEntries(
                                serverId = serverId,
                                libraryId = libraryId
                            )
                        } else {
                            emptyList()
                        }
                    }
                }
            }
    }

    override fun observeSeriesSummary(seriesId: String): Flow<NamedEntitySummary?> {
        val normalizedSeriesId = seriesId.trim()
        if (normalizedSeriesId.isBlank()) return flowOf(null)
        return sessionPreferences.state
            .map { state ->
                val serverId = state.activeServerId?.trim().orEmpty()
                val libraryId = state.activeLibraryId?.trim().orEmpty()
                if (serverId.isBlank() || libraryId.isBlank()) {
                    null
                } else {
                    serverId to libraryId
                }
            }
            .distinctUntilChanged()
            .flatMapLatest { ids ->
                if (ids == null) {
                    flowOf(null)
                } else {
                    val (serverId, libraryId) = ids
                    detailCacheDao.observeSeriesSummary(serverId, libraryId, normalizedSeriesId)
                        .map { entity -> entity?.toModel() }
                }
            }
    }

    override suspend fun resolveCachedSeriesIdForActiveLibrary(seriesName: String): String? {
        val normalizedSeriesName = seriesName.trim()
        if (normalizedSeriesName.isBlank()) return null
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return null
        }
        val library = connection.library ?: return null
        return resolveCachedSeriesId(
            serverId = connection.server.id,
            libraryId = library.id,
            seriesName = normalizedSeriesName
        )
    }

    override suspend fun resolveSeriesIdForActiveLibrary(seriesName: String): String? {
        val normalizedSeriesName = seriesName.trim()
        if (normalizedSeriesName.isBlank()) return null
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return null
        }
        val library = connection.library ?: return null
        resolveCachedSeriesId(
            serverId = connection.server.id,
            libraryId = library.id,
            seriesName = normalizedSeriesName
        )?.let { return it }

        val normalizedSeriesKey = normalizeSeriesKey(normalizedSeriesName)
        val fetchedSeries = when (
            val result = fetchSeriesForActiveLibrary(
                limit = SERVER_LIBRARY_PAGE_SIZE,
                page = 0,
                forceRefresh = false
            )
        ) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return null
        }
        return fetchedSeries.firstOrNull { series ->
            normalizeSeriesKey(series.name) == normalizedSeriesKey
        }?.id?.trim()?.takeIf { it.isNotBlank() }
    }

    override suspend fun peekSeriesDetail(
        seriesId: String,
        collapseSubseries: Boolean
    ): List<SeriesDetailEntry>? {
        val normalizedSeriesId = seriesId.trim()
        if (normalizedSeriesId.isBlank()) return null
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return null
        }
        val library = connection.library ?: return null
        val rawEntries = readPersistedRawSeriesContents(
            serverId = connection.server.id,
            libraryId = library.id,
            seriesId = normalizedSeriesId
        )
        if (rawEntries != null) {
            return presentPersistedSeriesContents(
                serverId = connection.server.id,
                libraryId = library.id,
                seriesId = normalizedSeriesId,
                collapseSubseries = collapseSubseries,
                rawEntries = rawEntries
            )
        }
        return if (collapseSubseries) {
            readPersistedLegacyCollapsedSeriesContents(
                serverId = connection.server.id,
                libraryId = library.id,
                seriesId = normalizedSeriesId
            )
        } else {
            null
        }
    }

    override suspend fun refreshSeriesDetail(
        seriesId: String,
        collapseSubseries: Boolean,
        policy: DetailRefreshPolicy
    ): AppResult<Unit> {
        val normalizedSeriesId = seriesId.trim()
        if (normalizedSeriesId.isBlank()) {
            return AppResult.Error("Series not found.")
        }
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val library = connection.library ?: return AppResult.Error("No active library selected.")
        val persistedLocal = readPersistedRawSeriesContents(
            serverId = connection.server.id,
            libraryId = library.id,
            seriesId = normalizedSeriesId
        )
        val syncState = detailCacheDao.getDetailSyncState(
            serverId = connection.server.id,
            libraryId = library.id,
            resourceType = DETAIL_RESOURCE_SERIES,
            resourceId = normalizedSeriesId,
            resourceVariant = DETAIL_RESOURCE_VARIANT_DEFAULT
        )
        val shouldRefresh = shouldRefreshDetail(
            policy = policy,
            localExists = persistedLocal != null,
            lastSuccessfulSyncAtMs = syncState?.lastSuccessfulSyncAtMs,
            maxAgeMs = CONTENT_CACHE_MAX_AGE_MS
        )
        if (!shouldRefresh) return AppResult.Success(Unit)
        val refreshKey = contentCacheKey(
            serverId = connection.server.id,
            libraryId = library.id,
            suffix = "seriesContents:$normalizedSeriesId"
        )
        return runDedupedDetailRefresh(
            key = "seriesContents:$refreshKey"
        ) {
            refreshPersistedSeriesContents(
                connection = connection,
                libraryId = library.id,
                seriesId = normalizedSeriesId
            )
        }
    }

    override suspend fun cacheSeriesDetail(
        seriesId: String,
        collapseSubseries: Boolean,
        entries: List<SeriesDetailEntry>
    ): AppResult<Unit> {
        val normalizedSeriesId = seriesId.trim()
        if (normalizedSeriesId.isBlank()) {
            return AppResult.Error("Series not found.")
        }
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val library = connection.library ?: return AppResult.Error("No active library selected.")
        val rawEntries = if (entries.isEmpty()) {
            emptyList()
        } else {
            entries.filterIsInstance<SeriesDetailEntry.BookItem>()
        }
        if (entries.isNotEmpty() && rawEntries.isEmpty()) return AppResult.Success(Unit)
        return try {
            persistSeriesContentsSnapshot(
                serverId = connection.server.id,
                libraryId = library.id,
                seriesId = normalizedSeriesId,
                entries = rawEntries
            )
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Error("Unable to cache series.", t)
        }
    }

    override suspend fun fetchCollectionsForActiveLibrary(
        forceRefresh: Boolean
    ): AppResult<List<NamedEntitySummary>> {
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val library = connection.library ?: return AppResult.Error("No active library selected.")
        val cacheKey = contentCacheKey(
            serverId = connection.server.id,
            libraryId = library.id,
            suffix = "collections"
        )
        if (!forceRefresh) {
            getFreshCache(collectionsCache, cacheKey, CONTENT_CACHE_MAX_AGE_MS)?.let { cached ->
                return AppResult.Success(cached)
            }
        }
        val staleCache = if (forceRefresh) null else getAnyCache(collectionsCache, cacheKey)

        val result = audiobookshelfApi.getCollections(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            libraryId = library.id
        )
        if (result.isFailure) {
            if (!staleCache.isNullOrEmpty()) {
                return AppResult.Success(staleCache)
            }
            return AppResult.Error(
                message = result.exceptionOrNull()?.message ?: "Unable to load collections.",
                cause = result.exceptionOrNull()
            )
        }

        val collections = coroutineScope {
            result.getOrThrow()
                .asSequence()
                .filterNot { it.name.startsWith("StillShelf Probe", ignoreCase = true) }
                .map { collection ->
                    async {
                        val resolvedCount = collection.itemCount ?: audiobookshelfApi.getCollectionBookIds(
                            baseUrl = connection.server.baseUrl,
                            authToken = connection.token,
                            collectionId = collection.id
                        ).getOrNull()?.size ?: 0
                        NamedEntitySummary(
                            id = collection.id,
                            name = collection.name,
                            subtitle = "$resolvedCount books"
                        )
                    }
                }
                .toList()
                .awaitAll()
        }
        putCache(collectionsCache, cacheKey, collections)
        clearServerDataState(connection.server.id)
        return AppResult.Success(collections)
    }

    override suspend fun fetchPlaylistsForActiveLibrary(
        forceRefresh: Boolean
    ): AppResult<List<NamedEntitySummary>> {
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val library = connection.library ?: return AppResult.Error("No active library selected.")
        val cacheKey = contentCacheKey(
            serverId = connection.server.id,
            libraryId = library.id,
            suffix = "playlists"
        )
        if (!forceRefresh) {
            getFreshCache(playlistsCache, cacheKey, CONTENT_CACHE_MAX_AGE_MS)?.let { cached ->
                return AppResult.Success(cached)
            }
        }
        val staleCache = if (forceRefresh) null else getAnyCache(playlistsCache, cacheKey)

        val result = audiobookshelfApi.getPlaylists(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            libraryId = library.id
        )
        if (result.isFailure) {
            if (!staleCache.isNullOrEmpty()) {
                return AppResult.Success(staleCache)
            }
            return AppResult.Error(
                message = result.exceptionOrNull()?.message ?: "Unable to load playlists.",
                cause = result.exceptionOrNull()
            )
        }

        val playlists = coroutineScope {
            result.getOrThrow().map { playlist ->
                async {
                    val resolvedCount = playlist.itemCount ?: audiobookshelfApi.getPlaylistBookIds(
                        baseUrl = connection.server.baseUrl,
                        authToken = connection.token,
                        playlistId = playlist.id
                    ).getOrNull()?.size
                    NamedEntitySummary(
                        id = playlist.id,
                        name = playlist.name,
                        subtitle = resolvedCount?.let { count -> "$count books" }
                    )
                }
            }.awaitAll()
        }
        putCache(playlistsCache, cacheKey, playlists)
        clearServerDataState(connection.server.id)
        return AppResult.Success(playlists)
    }

    override suspend fun fetchCollectionBooks(
        collectionId: String,
        forceRefresh: Boolean
    ): AppResult<List<BookSummary>> {
        if (collectionId.isBlank()) return AppResult.Error("Invalid collection id.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }

        val bookIds = audiobookshelfApi.getCollectionBookIds(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            collectionId = collectionId
        ).getOrElse { throwable ->
            return AppResult.Error(
                message = throwable.message ?: "Unable to load collection items.",
                cause = throwable
            )
        }
        if (bookIds.isEmpty()) {
            return AppResult.Success(emptyList())
        }

        return when (val booksResult = fetchAllBooksForActiveLibrary(forceRefresh = forceRefresh)) {
            is AppResult.Success -> {
                val normalizedIds = bookIds
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .toSet()
                val books = booksResult.value
                    .filter { book ->
                        val id = book.id.trim()
                        id in normalizedIds ||
                            normalizedIds.any { candidate ->
                                candidate.equals(id, ignoreCase = true) ||
                                    candidate.endsWith(id, ignoreCase = true) ||
                                    id.endsWith(candidate, ignoreCase = true)
                            }
                    }
                    .sortedWith(compareBy { it.title.lowercase() })
                AppResult.Success(books)
            }
            is AppResult.Error -> booksResult
        }
    }

    override suspend fun fetchPlaylistBooks(
        playlistId: String,
        forceRefresh: Boolean
    ): AppResult<List<BookSummary>> {
        if (playlistId.isBlank()) return AppResult.Error("Invalid playlist id.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }

        val bookIds = audiobookshelfApi.getPlaylistBookIds(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            playlistId = playlistId
        ).getOrElse { throwable ->
            return AppResult.Error(
                message = throwable.message ?: "Unable to load playlist items.",
                cause = throwable
            )
        }
        if (bookIds.isEmpty()) {
            return AppResult.Success(emptyList())
        }

        return when (val booksResult = fetchAllBooksForActiveLibrary(forceRefresh = forceRefresh)) {
            is AppResult.Success -> {
                val normalizedIds = bookIds
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .toSet()
                val books = booksResult.value
                    .filter { book ->
                        val id = book.id.trim()
                        id in normalizedIds ||
                            normalizedIds.any { candidate ->
                                candidate.equals(id, ignoreCase = true) ||
                                    candidate.endsWith(id, ignoreCase = true) ||
                                    id.endsWith(candidate, ignoreCase = true)
                            }
                    }
                    .sortedWith(compareBy { it.title.lowercase() })
                AppResult.Success(books)
            }
            is AppResult.Error -> booksResult
        }
    }

    override suspend fun fetchAllBooksForActiveLibrary(
        forceRefresh: Boolean
    ): AppResult<List<BookSummary>> {
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        return fetchAllBooksForConnection(
            connection = connection,
            forceRefresh = forceRefresh
        )
    }

    private suspend fun fetchAllBooksForConnection(
        connection: ActiveConnection,
        forceRefresh: Boolean
    ): AppResult<List<BookSummary>> {
        val library = connection.library ?: return AppResult.Error("No active library selected.")
        syncPendingBookmarkCreates(connection)
        val cacheKey = contentCacheKey(
            serverId = connection.server.id,
            libraryId = library.id,
            suffix = "books:all"
        )
        if (!forceRefresh) {
            getFreshCache(booksCache, cacheKey, CONTENT_CACHE_MAX_AGE_MS)?.let { cached ->
                return AppResult.Success(cached)
            }
        }
        val staleCache = if (forceRefresh) null else getAnyCache(booksCache, cacheKey)

        val items = mutableListOf<AudiobookshelfLibraryItemDto>()
        var page = 0
        while (true) {
            val itemsResult = audiobookshelfApi.getLibraryItems(
                baseUrl = connection.server.baseUrl,
                authToken = connection.token,
                libraryId = library.id,
                limit = SERVER_LIBRARY_PAGE_SIZE,
                page = page,
                sortBy = "media.metadata.title",
                desc = false
            )
            if (itemsResult.isFailure) {
                if (!staleCache.isNullOrEmpty()) {
                    return AppResult.Success(staleCache)
                }
                val persisted = readPersistedBookSummaries(
                    serverId = connection.server.id,
                    libraryId = library.id
                )
                if (persisted.isNotEmpty()) {
                    return AppResult.Success(persisted)
                }
                val throwable = itemsResult.exceptionOrNull()
                return AppResult.Error(
                    message = throwable?.message ?: "Unable to load books.",
                    cause = throwable
                )
            }

            val batch = itemsResult.getOrThrow()
                .filter { it.libraryId == library.id }
            if (batch.isEmpty()) {
                break
            }
            items += batch
            if (batch.size < SERVER_LIBRARY_PAGE_SIZE) {
                break
            }
            page += 1
        }

        val mediaProgressByItemId = if (items.isEmpty()) {
            emptyMap()
        } else {
            audiobookshelfApi.getMediaProgress(
                baseUrl = connection.server.baseUrl,
                authToken = connection.token
            ).getOrNull()
                ?.associateBy { it.libraryItemId }
                .orEmpty()
        }
        val books = items
            .distinctBy { it.id.trim() }
            .map { item ->
                item.toBookSummary(
                    baseUrl = connection.server.baseUrl,
                    authToken = connection.token
                ).withResolvedProgress(mediaProgressByItemId[item.id])
                    .withLocalProgressOverride(connection.server.id)
            }
        putCache(booksCache, cacheKey, books)
        detailCacheDao.upsertBookSummaries(
            books.map { book ->
                book.toEntity(
                    serverId = connection.server.id,
                    updatedAtMs = System.currentTimeMillis()
                )
            }
        )
        clearServerDataState(connection.server.id)
        return AppResult.Success(books)
    }

    override suspend fun createCollection(name: String): AppResult<NamedEntitySummary> {
        val normalized = name.trim()
        if (normalized.isBlank()) return AppResult.Error("Collection name is required.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val library = connection.library ?: return AppResult.Error("No active library selected.")
        val result = audiobookshelfApi.createCollection(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            libraryId = library.id,
            name = normalized
        )
        val created = if (result.isSuccess) {
            result.getOrThrow()
        } else {
            val createError = result.exceptionOrNull()
            val errorTrace = buildString {
                var cursor: Throwable? = createError
                while (cursor != null) {
                    val text = cursor.message.orEmpty()
                    if (text.isNotBlank()) {
                        if (isNotEmpty()) append(" | ")
                        append(text)
                    }
                    cursor = cursor.cause
                }
            }
            val needsSeedBook = errorTrace.contains("no books", ignoreCase = true) ||
                errorTrace.contains("invalid collection data", ignoreCase = true)
            if (!needsSeedBook) {
                return AppResult.Error(
                    message = createError?.message ?: "Unable to create collection.",
                    cause = createError
                )
            }

            val seedBookId = audiobookshelfApi.getLibraryItems(
                baseUrl = connection.server.baseUrl,
                authToken = connection.token,
                libraryId = library.id,
                limit = 1,
                page = 0,
                sortBy = "media.metadata.title",
                desc = false
            ).getOrNull()?.firstOrNull()?.id

            if (seedBookId.isNullOrBlank()) {
                return AppResult.Error(
                    message = createError?.message ?: "Unable to create collection.",
                    cause = createError
                )
            }

            val seededCreate = audiobookshelfApi.createCollectionWithBook(
                baseUrl = connection.server.baseUrl,
                authToken = connection.token,
                libraryId = library.id,
                name = normalized,
                bookId = seedBookId
            )
            if (seededCreate.isFailure) {
                return AppResult.Error(
                    message = seededCreate.exceptionOrNull()?.message
                        ?: createError?.message
                        ?: "Unable to create collection.",
                    cause = seededCreate.exceptionOrNull() ?: createError
                )
            }
            val seededCollection = seededCreate.getOrThrow()
            // Best effort: keep UX as empty collection if server allows removing the seed item.
            runCatching {
                audiobookshelfApi.removeBookFromCollection(
                    baseUrl = connection.server.baseUrl,
                    authToken = connection.token,
                    collectionId = seededCollection.id,
                    bookId = seedBookId
                )
            }
            seededCollection
        }

        clearContentCaches()
        return AppResult.Success(
            NamedEntitySummary(
                id = created.id,
                name = created.name.ifBlank { normalized }
            )
        )
    }

    override suspend fun renameCollection(collectionId: String, name: String): AppResult<Unit> {
        val normalizedId = collectionId.trim()
        val normalizedName = name.trim()
        if (normalizedId.isBlank()) return AppResult.Error("Invalid collection id.")
        if (normalizedName.isBlank()) return AppResult.Error("Collection name is required.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val result = audiobookshelfApi.renameCollection(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            collectionId = normalizedId,
            name = normalizedName
        )
        if (result.isFailure) {
            return AppResult.Error(
                message = result.exceptionOrNull()?.message ?: "Unable to rename collection.",
                cause = result.exceptionOrNull()
            )
        }
        clearContentCaches()
        return AppResult.Success(Unit)
    }

    override suspend fun renamePlaylist(playlistId: String, name: String): AppResult<Unit> {
        val normalizedId = playlistId.trim()
        val normalizedName = name.trim()
        if (normalizedId.isBlank()) return AppResult.Error("Invalid playlist id.")
        if (normalizedName.isBlank()) return AppResult.Error("Playlist name is required.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val result = audiobookshelfApi.renamePlaylist(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            playlistId = normalizedId,
            name = normalizedName
        )
        if (result.isFailure) {
            return AppResult.Error(
                message = result.exceptionOrNull()?.message ?: "Unable to rename playlist.",
                cause = result.exceptionOrNull()
            )
        }
        clearContentCaches()
        return AppResult.Success(Unit)
    }

    override suspend fun createCollectionWithBook(
        name: String,
        bookId: String
    ): AppResult<NamedEntitySummary> {
        val normalizedName = name.trim()
        val normalizedBookId = bookId.trim()
        if (normalizedName.isBlank()) return AppResult.Error("Collection name is required.")
        if (normalizedBookId.isBlank()) return AppResult.Error("Invalid book id.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val library = connection.library ?: return AppResult.Error("No active library selected.")
        val createResult = audiobookshelfApi.createCollectionWithBook(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            libraryId = library.id,
            name = normalizedName,
            bookId = normalizedBookId
        )
        if (createResult.isFailure) {
            return AppResult.Error(
                message = createResult.exceptionOrNull()?.message ?: "Unable to create collection.",
                cause = createResult.exceptionOrNull()
            )
        }
        clearContentCaches()
        val created = createResult.getOrThrow()
        return AppResult.Success(
            NamedEntitySummary(
                id = created.id,
                name = created.name.ifBlank { normalizedName }
            )
        )
    }

    override suspend fun createPlaylist(name: String): AppResult<NamedEntitySummary> {
        val normalized = name.trim()
        if (normalized.isBlank()) return AppResult.Error("Playlist name is required.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val library = connection.library ?: return AppResult.Error("No active library selected.")
        val result = audiobookshelfApi.createPlaylist(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            libraryId = library.id,
            name = normalized
        )
        if (result.isFailure) {
            return AppResult.Error(
                message = result.exceptionOrNull()?.message ?: "Unable to create playlist.",
                cause = result.exceptionOrNull()
            )
        }
        clearContentCaches()
        val created = result.getOrThrow()
        return AppResult.Success(
            NamedEntitySummary(
                id = created.id,
                name = created.name.ifBlank { normalized }
            )
        )
    }

    override suspend fun createPlaylistWithBook(
        name: String,
        bookId: String
    ): AppResult<NamedEntitySummary> {
        val normalizedName = name.trim()
        val normalizedBookId = bookId.trim()
        if (normalizedName.isBlank()) return AppResult.Error("Playlist name is required.")
        if (normalizedBookId.isBlank()) return AppResult.Error("Invalid book id.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val library = connection.library ?: return AppResult.Error("No active library selected.")
        val createResult = audiobookshelfApi.createPlaylistWithBook(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            libraryId = library.id,
            name = normalizedName,
            bookId = normalizedBookId
        )
        if (createResult.isFailure) {
            return AppResult.Error(
                message = createResult.exceptionOrNull()?.message ?: "Unable to create playlist.",
                cause = createResult.exceptionOrNull()
            )
        }
        clearContentCaches()
        val created = createResult.getOrThrow()
        return AppResult.Success(
            NamedEntitySummary(
                id = created.id,
                name = created.name.ifBlank { normalizedName }
            )
        )
    }

    override suspend fun deleteCollection(collectionId: String): AppResult<Unit> {
        val normalizedId = collectionId.trim()
        if (normalizedId.isBlank()) return AppResult.Error("Invalid collection id.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val result = audiobookshelfApi.deleteCollection(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            collectionId = normalizedId,
            libraryId = connection.library?.id
        )
        if (result.isFailure) {
            return AppResult.Error(
                message = result.exceptionOrNull()?.message ?: "Unable to delete collection.",
                cause = result.exceptionOrNull()
            )
        }
        clearContentCaches()
        return AppResult.Success(Unit)
    }

    override suspend fun deletePlaylist(playlistId: String): AppResult<Unit> {
        val normalizedId = playlistId.trim()
        if (normalizedId.isBlank()) return AppResult.Error("Invalid playlist id.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val result = audiobookshelfApi.deletePlaylist(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            playlistId = normalizedId,
            libraryId = connection.library?.id
        )
        if (result.isFailure) {
            return AppResult.Error(
                message = result.exceptionOrNull()?.message ?: "Unable to delete playlist.",
                cause = result.exceptionOrNull()
            )
        }
        clearContentCaches()
        return AppResult.Success(Unit)
    }

    override suspend fun addBookToCollection(collectionId: String, bookId: String): AppResult<Unit> {
        val normalizedCollectionId = collectionId.trim()
        val normalizedBookId = bookId.trim()
        if (normalizedCollectionId.isBlank()) return AppResult.Error("Invalid collection id.")
        if (normalizedBookId.isBlank()) return AppResult.Error("Invalid book id.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val addResult = audiobookshelfApi.addBookToCollection(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            collectionId = normalizedCollectionId,
            bookId = normalizedBookId
        )
        if (addResult.isFailure) {
            return AppResult.Error(
                message = addResult.exceptionOrNull()?.message ?: "Unable to add book to collection.",
                cause = addResult.exceptionOrNull()
            )
        }
        clearContentCaches()
        return AppResult.Success(Unit)
    }

    override suspend fun addBookToPlaylist(playlistId: String, bookId: String): AppResult<Unit> {
        val normalizedPlaylistId = playlistId.trim()
        val normalizedBookId = bookId.trim()
        if (normalizedPlaylistId.isBlank()) return AppResult.Error("Invalid playlist id.")
        if (normalizedBookId.isBlank()) return AppResult.Error("Invalid book id.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val addResult = audiobookshelfApi.addBookToPlaylist(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            playlistId = normalizedPlaylistId,
            bookId = normalizedBookId
        )
        if (addResult.isFailure) {
            return AppResult.Error(
                message = addResult.exceptionOrNull()?.message ?: "Unable to add book to playlist.",
                cause = addResult.exceptionOrNull()
            )
        }
        clearContentCaches()
        return AppResult.Success(Unit)
    }

    override suspend fun removeBookFromCollection(collectionId: String, bookId: String): AppResult<Unit> {
        val normalizedCollectionId = collectionId.trim()
        val normalizedBookId = bookId.trim()
        if (normalizedCollectionId.isBlank()) return AppResult.Error("Invalid collection id.")
        if (normalizedBookId.isBlank()) return AppResult.Error("Invalid book id.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val removeResult = audiobookshelfApi.removeBookFromCollection(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            collectionId = normalizedCollectionId,
            bookId = normalizedBookId
        )
        if (removeResult.isFailure) {
            return AppResult.Error(
                message = removeResult.exceptionOrNull()?.message ?: "Unable to remove book from collection.",
                cause = removeResult.exceptionOrNull()
            )
        }
        clearContentCaches()
        return AppResult.Success(Unit)
    }

    override suspend fun removeBookFromPlaylist(playlistId: String, bookId: String): AppResult<Unit> {
        val normalizedPlaylistId = playlistId.trim()
        val normalizedBookId = bookId.trim()
        if (normalizedPlaylistId.isBlank()) return AppResult.Error("Invalid playlist id.")
        if (normalizedBookId.isBlank()) return AppResult.Error("Invalid book id.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val activeLibrary = connection.library ?: return AppResult.Error("No active library selected.")
        val existingPlaylistName = audiobookshelfApi.getPlaylists(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            libraryId = activeLibrary.id
        ).getOrNull()?.firstOrNull { playlist ->
            playlist.id.trim().equals(normalizedPlaylistId, ignoreCase = true)
        }?.name
        val removeResult = audiobookshelfApi.removeBookFromPlaylist(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            playlistId = normalizedPlaylistId,
            bookId = normalizedBookId
        )
        if (removeResult.isFailure) {
            return AppResult.Error(
                message = removeResult.exceptionOrNull()?.message ?: "Unable to remove book from playlist.",
                cause = removeResult.exceptionOrNull()
            )
        }
        val verifyResult = audiobookshelfApi.getPlaylistBookIds(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            playlistId = normalizedPlaylistId
        )
        if (verifyResult.isSuccess) {
            val remainingIds = verifyResult.getOrThrow()
            if (containsLikelyMatchingId(remainingIds, normalizedBookId)) {
                return AppResult.Error("Unable to remove book from playlist.")
            }
        } else {
            val verifyError = verifyResult.exceptionOrNull()
            val verifyMessage = verifyError?.message.orEmpty()
            val playlistWasRemoved = verifyMessage.contains("404")
            if (playlistWasRemoved && !existingPlaylistName.isNullOrBlank()) {
                val recreateResult = audiobookshelfApi.createPlaylist(
                    baseUrl = connection.server.baseUrl,
                    authToken = connection.token,
                    libraryId = activeLibrary.id,
                    name = existingPlaylistName
                )
                if (recreateResult.isFailure) {
                    return AppResult.Error(
                        message = recreateResult.exceptionOrNull()?.message
                            ?: "Removed book but failed to recreate empty playlist.",
                        cause = recreateResult.exceptionOrNull()
                    )
                }
            } else if (!playlistWasRemoved) {
                return AppResult.Error(
                    message = verifyError?.message ?: "Unable to verify playlist update.",
                    cause = verifyError
                )
            }
        }
        clearContentCaches()
        return AppResult.Success(Unit)
    }

    override suspend fun fetchBookDetail(
        bookId: String,
        forceRefresh: Boolean
    ): AppResult<BookDetail> {
        if (bookId.isBlank()) {
            return AppResult.Error("Invalid book id.")
        }
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        return fetchBookDetailForConnection(
            connection = connection,
            bookId = bookId,
            forceRefresh = forceRefresh
        )
    }

    private suspend fun fetchBookDetailForConnection(
        connection: ActiveConnection,
        bookId: String,
        forceRefresh: Boolean
    ): AppResult<BookDetail> {
        val library = connection.library ?: return AppResult.Error("No active library selected.")
        syncPendingBookmarkCreates(connection)
        val persistedLocal = if (forceRefresh) {
            null
        } else {
            readPersistedBookDetail(
                serverId = connection.server.id,
                libraryId = library.id,
                bookId = bookId
            )
        }
        val syncState = detailCacheDao.getDetailSyncState(
            serverId = connection.server.id,
            libraryId = library.id,
            resourceType = DETAIL_RESOURCE_BOOK,
            resourceId = bookId,
            resourceVariant = DETAIL_RESOURCE_VARIANT_DEFAULT
        )
        val shouldRefresh = shouldRefreshDetail(
            policy = if (forceRefresh) DetailRefreshPolicy.Force else DetailRefreshPolicy.IfStale,
            localExists = persistedLocal != null,
            lastSuccessfulSyncAtMs = syncState?.lastSuccessfulSyncAtMs,
            maxAgeMs = DETAIL_CACHE_MAX_AGE_MS
        )
        if (!shouldRefresh && persistedLocal != null) {
            return AppResult.Success(persistedLocal)
        }
        val staleCache = if (forceRefresh) null else persistedLocal

        val refreshKey = contentCacheKey(
            serverId = connection.server.id,
            libraryId = library.id,
            suffix = "bookDetail:$bookId"
        )
        return when (
            val refreshResult = runDedupedDetailRefresh("bookDetail:$refreshKey") {
                refreshPersistedBookDetail(
                    connection = connection,
                    libraryId = library.id,
                    bookId = bookId
                )
            }
        ) {
            is AppResult.Success -> {
                val cached = readPersistedBookDetail(
                    serverId = connection.server.id,
                    libraryId = library.id,
                    bookId = bookId
                )
                if (cached != null) {
                    AppResult.Success(cached)
                } else if (staleCache != null) {
                    AppResult.Success(staleCache)
                } else {
                    AppResult.Error("Unable to load book detail.")
                }
            }

            is AppResult.Error -> {
                if (staleCache != null) {
                    AppResult.Success(staleCache)
                } else {
                    refreshResult
                }
            }
        }
    }

    override fun observeBookDetail(bookId: String): Flow<BookDetail?> {
        val normalizedBookId = bookId.trim()
        if (normalizedBookId.isBlank()) return flowOf(null)
        return sessionPreferences.state
            .map { state ->
                val serverId = state.activeServerId?.trim().orEmpty()
                val libraryId = state.activeLibraryId?.trim().orEmpty()
                if (serverId.isBlank() || libraryId.isBlank()) {
                    null
                } else {
                    serverId to libraryId
                }
            }
            .distinctUntilChanged()
            .flatMapLatest { ids ->
                if (ids == null) {
                    flowOf(null)
                } else {
                    val (serverId, libraryId) = ids
                    combine(
                        detailCacheDao.observeBookSummary(serverId, libraryId, normalizedBookId),
                        detailCacheDao.observeBookDetail(serverId, libraryId, normalizedBookId),
                        detailCacheDao.observeBookChapters(serverId, libraryId, normalizedBookId),
                        detailCacheDao.observeBookBookmarks(serverId, libraryId, normalizedBookId)
                    ) { summary, detail, chapters, bookmarks ->
                        if (summary == null) {
                            null
                        } else {
                            BookDetail(
                                book = summary.toModel(),
                                description = detail?.description,
                                publishedYear = detail?.publishedYear ?: summary.publishedYear,
                                sizeBytes = detail?.sizeBytes,
                                chapters = chapters.map { chapter ->
                                    BookChapter(
                                        title = chapter.title,
                                        startSeconds = chapter.startSeconds,
                                        endSeconds = chapter.endSeconds
                                    )
                                },
                                bookmarks = bookmarks.map { bookmark ->
                                    BookBookmark(
                                        id = bookmark.id,
                                        libraryItemId = normalizedBookId,
                                        title = bookmark.title,
                                        timeSeconds = bookmark.timeSeconds,
                                        createdAtMs = bookmark.createdAtMs
                                    )
                                }
                            )
                        }
                    }
                }
            }
    }

    override suspend fun refreshBookDetail(
        bookId: String,
        policy: DetailRefreshPolicy
    ): AppResult<Unit> {
        if (bookId.isBlank()) {
            return AppResult.Error("Invalid book id.")
        }
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val library = connection.library ?: return AppResult.Error("No active library selected.")
        syncPendingBookmarkCreates(connection)
        val persistedLocal = readPersistedBookDetail(
            serverId = connection.server.id,
            libraryId = library.id,
            bookId = bookId
        )
        val syncState = detailCacheDao.getDetailSyncState(
            serverId = connection.server.id,
            libraryId = library.id,
            resourceType = DETAIL_RESOURCE_BOOK,
            resourceId = bookId,
            resourceVariant = DETAIL_RESOURCE_VARIANT_DEFAULT
        )
        val shouldRefresh = shouldRefreshDetail(
            policy = policy,
            localExists = persistedLocal != null,
            lastSuccessfulSyncAtMs = syncState?.lastSuccessfulSyncAtMs,
            maxAgeMs = DETAIL_CACHE_MAX_AGE_MS
        )
        if (!shouldRefresh) return AppResult.Success(Unit)
        val refreshKey = contentCacheKey(
            serverId = connection.server.id,
            libraryId = library.id,
            suffix = "bookDetail:$bookId"
        )
        return runDedupedDetailRefresh(
            key = "bookDetail:$refreshKey"
        ) {
            refreshPersistedBookDetail(
                connection = connection,
                libraryId = library.id,
                bookId = bookId
            )
        }
    }

    override suspend fun fetchPlaybackSource(bookId: String): AppResult<PlaybackSource> {
        if (bookId.isBlank()) {
            return AppResult.Error("Invalid book id.")
        }
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }

        val detailResult = audiobookshelfApi.getItemDetail(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            itemId = bookId
        )
        if (detailResult.isFailure) {
            return AppResult.Error(
                message = detailResult.exceptionOrNull()?.message ?: "Unable to load playback stream.",
                cause = detailResult.exceptionOrNull()
            )
        }

        val detail = detailResult.getOrThrow()
        val playbackTracks = buildPlaybackTracks(detail) { streamPath ->
            audiobookshelfApi.buildPlaybackUrl(
                baseUrl = connection.server.baseUrl,
                streamPath = streamPath,
                authToken = connection.token
            )
        }
        val primaryStreamUrl = playbackTracks.firstOrNull()?.streamUrl
            ?: return AppResult.Error("This book does not expose a playable audio stream.")

        return AppResult.Success(
            PlaybackSource(
                book = detail.toBookSummary(
                    baseUrl = connection.server.baseUrl,
                    authToken = connection.token
                ),
                streamUrl = primaryStreamUrl,
                tracks = playbackTracks
            )
        )
    }

    override suspend fun fetchPlaybackProgress(bookId: String): AppResult<PlaybackProgress?> {
        if (bookId.isBlank()) return AppResult.Error("Invalid book id.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }

        val directResult = audiobookshelfApi.getMediaProgressForItem(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            itemId = bookId
        )
        if (directResult.isSuccess) {
            val progress = directResult.getOrThrow()
            if (progress != null) {
                return AppResult.Success(
                    PlaybackProgress(
                        progressPercent = progress.progressPercent,
                        currentTimeSeconds = progress.currentTimeSeconds,
                        durationSeconds = progress.durationSeconds,
                        updatedAtMs = progress.updatedAtMs
                    ).withLocalProgressOverride(connection.server.id, bookId)
                )
            }
        }

        val listResult = audiobookshelfApi.getMediaProgress(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token
        )
        if (listResult.isFailure) {
            return AppResult.Error(
                message = listResult.exceptionOrNull()?.message ?: "Unable to load playback progress.",
                cause = listResult.exceptionOrNull()
            )
        }
        val fallback = listResult.getOrThrow().firstOrNull { it.libraryItemId == bookId }
        return AppResult.Success(
            fallback?.let {
                PlaybackProgress(
                    progressPercent = it.progressPercent,
                    currentTimeSeconds = it.currentTimeSeconds,
                    durationSeconds = it.durationSeconds,
                    updatedAtMs = it.updatedAtMs
                )
            }.withLocalProgressOverride(connection.server.id, bookId)
        )
    }

    override suspend fun syncPlaybackProgress(
        bookId: String,
        currentTimeSeconds: Double,
        durationSeconds: Double?,
        isFinished: Boolean
    ): AppResult<Unit> {
        if (bookId.isBlank()) return AppResult.Error("Invalid book id.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        return syncPlaybackProgressWithConnection(
            connection = connection,
            bookId = bookId,
            currentTimeSeconds = currentTimeSeconds,
            durationSeconds = durationSeconds,
            isFinished = isFinished
        )
    }

    override suspend fun syncPlaybackProgressForServer(
        serverId: String,
        bookId: String,
        currentTimeSeconds: Double,
        durationSeconds: Double?,
        isFinished: Boolean
    ): AppResult<Unit> {
        if (serverId.isBlank()) return AppResult.Error("Invalid server id.")
        if (bookId.isBlank()) return AppResult.Error("Invalid book id.")
        val connection = when (val result = getConnectionForServer(serverId = serverId, requireLibrary = false)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        return syncPlaybackProgressWithConnection(
            connection = connection,
            bookId = bookId,
            currentTimeSeconds = currentTimeSeconds,
            durationSeconds = durationSeconds,
            isFinished = isFinished
        )
    }

    private suspend fun syncPlaybackProgressWithConnection(
        connection: ActiveConnection,
        bookId: String,
        currentTimeSeconds: Double,
        durationSeconds: Double?,
        isFinished: Boolean
    ): AppResult<Unit> {
        // Podcast episodes use compound IDs: "showId::episodeId"
        if (bookId.contains("::")) {
            val parts = bookId.split("::", limit = 2)
            val showId = parts[0]
            val episodeId = parts[1]
            val syncResult = audiobookshelfApi.updateEpisodeProgress(
                baseUrl = connection.server.baseUrl,
                authToken = connection.token,
                showId = showId,
                episodeId = episodeId,
                currentTimeSeconds = currentTimeSeconds.coerceAtLeast(0.0),
                durationSeconds = durationSeconds,
                isFinished = isFinished
            )
            return if (syncResult.isSuccess) {
                if (isFinished) {
                    clearHomeFeedCache("mark_podcast_progress_finished")
                    clearContentCaches()
                }
                putLocalProgressOverride(
                    serverId = connection.server.id,
                    mutation = BookProgressMutation(
                        bookId = bookId,
                        progressPercent = durationSeconds
                            ?.takeIf { it > 0.0 }
                            ?.let { duration -> (currentTimeSeconds.coerceAtLeast(0.0) / duration).coerceIn(0.0, 1.0) },
                        currentTimeSeconds = currentTimeSeconds.coerceAtLeast(0.0),
                        durationSeconds = durationSeconds,
                        isFinished = isFinished
                    )
                )
                AppResult.Success(Unit)
            } else {
                AppResult.Error(
                    message = syncResult.exceptionOrNull()?.message ?: "Unable to sync episode progress.",
                    cause = syncResult.exceptionOrNull()
                )
            }
        }

        val syncResult = audiobookshelfApi.updateMediaProgressForItem(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            itemId = bookId,
            currentTimeSeconds = currentTimeSeconds.coerceAtLeast(0.0),
            durationSeconds = durationSeconds,
            isFinished = isFinished
        )
        if (syncResult.isFailure) {
            return AppResult.Error(
                message = syncResult.exceptionOrNull()?.message ?: "Unable to sync playback progress.",
                cause = syncResult.exceptionOrNull()
            )
        }
        if (isFinished) {
            clearHomeFeedCache("mark_progress_finished")
            clearContentCaches()
        }
        putLocalProgressOverride(
            serverId = connection.server.id,
            mutation = BookProgressMutation(
                bookId = bookId,
                progressPercent = durationSeconds
                    ?.takeIf { it > 0.0 }
                    ?.let { duration -> (currentTimeSeconds.coerceAtLeast(0.0) / duration).coerceIn(0.0, 1.0) },
                currentTimeSeconds = currentTimeSeconds.coerceAtLeast(0.0),
                durationSeconds = durationSeconds,
                isFinished = isFinished
            )
        )
        return AppResult.Success(Unit)
    }

    override suspend fun createBookmark(
        bookId: String,
        timeSeconds: Double,
        title: String?
    ): AppResult<Unit> {
        if (bookId.isBlank()) return AppResult.Error("Invalid book id.")

        val isPodcastEpisode = bookId.contains("::")
        val itemId = if (isPodcastEpisode) bookId.substringBefore("::") else bookId

        if (isPodcastEpisode) {
            val connection = when (val result = getActiveConnection(requireLibrary = false)) {
                is AppResult.Success -> result.value
                is AppResult.Error -> return result
            }
            return audiobookshelfApi.createBookmark(
                baseUrl = connection.server.baseUrl,
                authToken = connection.token,
                itemId = itemId,
                timeSeconds = timeSeconds.coerceAtLeast(0.0),
                title = title
            ).fold(
                onSuccess = { AppResult.Success(Unit) },
                onFailure = { e -> AppResult.Error("Failed to save bookmark: ${e.message}", e) }
            )
        }

        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val library = connection.library ?: return AppResult.Error("No active library selected.")

        val createResult = audiobookshelfApi.createBookmark(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            itemId = itemId,
            timeSeconds = timeSeconds.coerceAtLeast(0.0),
            title = title
        )
        if (createResult.isFailure) {
            val persistedBook = detailCacheDao.getBookSummary(connection.server.id, library.id, bookId)
            if (persistedBook != null) {
                val localBookmarkId = "local-${UUID.randomUUID()}"
                val createdAtMs = System.currentTimeMillis()
                detailCacheDao.insertBookBookmarks(
                    listOf(
                        BookBookmarkEntity(
                            serverId = connection.server.id,
                            libraryId = library.id,
                            bookId = bookId,
                            id = localBookmarkId,
                            title = title,
                            timeSeconds = timeSeconds.coerceAtLeast(0.0),
                            createdAtMs = createdAtMs
                        )
                    )
                )
                sessionPreferences.addPendingBookmarkCreate(
                    PendingBookmarkCreateSnapshot(
                        serverId = connection.server.id,
                        libraryId = library.id,
                        bookId = bookId,
                        localBookmarkId = localBookmarkId,
                        timeSeconds = timeSeconds.coerceAtLeast(0.0),
                        title = title,
                        createdAtMs = createdAtMs
                    )
                )
                return AppResult.Success(Unit)
            }
            return AppResult.Error(
                message = createResult.exceptionOrNull()?.message ?: "Unable to add bookmark.",
                cause = createResult.exceptionOrNull()
            )
        }

        return AppResult.Success(Unit)
    }

    override suspend fun fetchBookmarksForActiveLibrary(
        forceRefresh: Boolean
    ): AppResult<List<BookmarkEntry>> {
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        syncPendingBookmarkCreates(connection)
        val library = connection.library ?: return AppResult.Error("No active library selected.")

        val books = when (val booksResult = fetchAllBooksForActiveLibrary(forceRefresh = forceRefresh)) {
            is AppResult.Success -> booksResult.value
            is AppResult.Error -> {
                val persistedEntries = readPersistedBookmarkEntries(
                    serverId = connection.server.id,
                    libraryId = library.id
                )
                if (persistedEntries.isNotEmpty()) {
                    return AppResult.Success(persistedEntries)
                }
                return AppResult.Error(
                    message = booksResult.message,
                    cause = booksResult.cause
                )
            }
        }

        val bookmarksResult = audiobookshelfApi.getBookmarks(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token
        )
        if (bookmarksResult.isFailure) {
            val persistedEntries = readPersistedBookmarkEntries(
                serverId = connection.server.id,
                libraryId = library.id
            )
            if (persistedEntries.isNotEmpty()) {
                return AppResult.Success(persistedEntries)
            }
            return AppResult.Error(
                message = bookmarksResult.exceptionOrNull()?.message ?: "Unable to load bookmarks.",
                cause = bookmarksResult.exceptionOrNull()
            )
        }

        val bookmarkEntries = bookmarksResult.getOrDefault(emptyList())
            .mapNotNull { rawBookmark ->
                val book = books.firstOrNull { book ->
                    rawBookmark.libraryItemId.matchesLibraryItemId(book.id)
                } ?: return@mapNotNull null
                BookmarkEntry(
                    book = book,
                    bookmark = rawBookmark.toModel()
                )
            }
            .sortedWith(
                compareByDescending<BookmarkEntry> { it.bookmark.createdAtMs ?: Long.MIN_VALUE }
                    .thenByDescending { it.bookmark.timeSeconds ?: Double.MIN_VALUE }
                    .thenBy { it.book.title.lowercase() }
            )

        clearServerDataState(connection.server.id)
        return AppResult.Success(bookmarkEntries)
    }

    private suspend fun syncPendingBookmarkCreates(connection: ActiveConnection) {
        val library = connection.library ?: return
        val pendingCreates = sessionPreferences.getPendingBookmarkCreates()
            .filter { snapshot ->
                snapshot.serverId == connection.server.id && snapshot.libraryId == library.id
            }
        if (pendingCreates.isEmpty()) return

        pendingCreates.forEach { snapshot ->
            val createResult = audiobookshelfApi.createBookmark(
                baseUrl = connection.server.baseUrl,
                authToken = connection.token,
                itemId = snapshot.bookId,
                timeSeconds = snapshot.timeSeconds.coerceAtLeast(0.0),
                title = snapshot.title
            )
            if (createResult.isFailure) {
                return@forEach
            }
            sessionPreferences.removePendingBookmarkCreate(snapshot.localBookmarkId)
            refreshPersistedBookDetail(
                connection = connection,
                libraryId = library.id,
                bookId = snapshot.bookId
            )
        }
    }

    override suspend fun updateBookmark(
        bookId: String,
        bookmark: BookBookmark,
        newTitle: String
    ): AppResult<Unit> {
        if (bookId.isBlank()) return AppResult.Error("Invalid book id.")
        val normalizedTitle = newTitle.trim()
        if (normalizedTitle.isBlank()) return AppResult.Error("Bookmark title can't be empty.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val library = connection.library ?: return AppResult.Error("No active library selected.")

        val updateResult = audiobookshelfApi.updateBookmark(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            itemId = bookId,
            bookmarkId = bookmark.id,
            timeSeconds = bookmark.timeSeconds,
            existingTitle = bookmark.title,
            newTitle = normalizedTitle
        )
        if (updateResult.isFailure) {
            return AppResult.Error(
                message = updateResult.exceptionOrNull()?.message ?: "Unable to edit bookmark.",
                cause = updateResult.exceptionOrNull()
            )
        }

        return AppResult.Success(Unit)
    }

    override suspend fun deleteBookmark(
        bookId: String,
        bookmark: BookBookmark
    ): AppResult<Unit> {
        if (bookId.isBlank()) return AppResult.Error("Invalid book id.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val library = connection.library ?: return AppResult.Error("No active library selected.")

        val deleteResult = audiobookshelfApi.deleteBookmark(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            itemId = bookId,
            bookmarkId = bookmark.id,
            timeSeconds = bookmark.timeSeconds,
            title = bookmark.title,
            createdAtMs = bookmark.createdAtMs
        )
        if (deleteResult.isFailure) {
            return AppResult.Error(
                message = deleteResult.exceptionOrNull()?.message ?: "Unable to delete bookmark.",
                cause = deleteResult.exceptionOrNull()
            )
        }

        return AppResult.Success(Unit)
    }

    override suspend fun markBookFinished(
        bookId: String,
        finished: Boolean,
        resetProgressWhenUnfinished: Boolean,
        preservedProgress: PlaybackProgress?
    ): AppResult<PlaybackProgress> {
        if (bookId.isBlank()) return AppResult.Error("Invalid book id.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val existingProgress = if (finished || resetProgressWhenUnfinished) {
            null
        } else {
            audiobookshelfApi.getMediaProgressForItem(
                baseUrl = connection.server.baseUrl,
                authToken = connection.token,
                itemId = bookId
            ).getOrNull()
        }
        val detailDuration = if (finished || !resetProgressWhenUnfinished) {
            audiobookshelfApi.getItemDetail(
                baseUrl = connection.server.baseUrl,
                authToken = connection.token,
                itemId = bookId
            ).getOrNull()?.durationSeconds?.coerceAtLeast(0.0)
        } else {
            null
        }
        if (finished) {
            val serverProgressBeforeFinish = if (preservedProgress == null) {
                audiobookshelfApi.getMediaProgressForItem(
                    baseUrl = connection.server.baseUrl,
                    authToken = connection.token,
                    itemId = bookId
                ).getOrNull()
            } else {
                null
            }
            val progressBeforeFinishCurrentTime = preservedProgress?.currentTimeSeconds
                ?: serverProgressBeforeFinish?.currentTimeSeconds
            val progressBeforeFinishDuration = preservedProgress?.durationSeconds
                ?: serverProgressBeforeFinish?.durationSeconds
                ?: detailDuration
            val progressBeforeFinishPercent = preservedProgress?.progressPercent
                ?: serverProgressBeforeFinish?.progressPercent
            val unfinishedState = resolveUnfinishedProgressState(
                currentTimeSeconds = progressBeforeFinishCurrentTime,
                durationSeconds = progressBeforeFinishDuration,
                progressPercent = progressBeforeFinishPercent
            )
            finishedProgressSnapshots[bookId] = FinishedProgressSnapshot(
                currentTimeSeconds = unfinishedState.currentTimeSeconds,
                durationSeconds = unfinishedState.durationSeconds,
                progressPercent = unfinishedState.progressPercent
            )
        }
        val storedFinishedSnapshot = if (!finished && !resetProgressWhenUnfinished) {
            finishedProgressSnapshots[bookId]
        } else {
            null
        }
        val targetDuration = if (finished) {
            val progressDuration = audiobookshelfApi.getMediaProgressForItem(
                baseUrl = connection.server.baseUrl,
                authToken = connection.token,
                itemId = bookId
            ).getOrNull()?.durationSeconds
            (detailDuration ?: progressDuration)?.coerceAtLeast(0.0)
        } else if (resetProgressWhenUnfinished) {
            null
        } else if (storedFinishedSnapshot != null) {
            storedFinishedSnapshot.durationSeconds
        } else {
            (existingProgress?.durationSeconds ?: detailDuration)?.coerceAtLeast(0.0)
        }
        val restoredUnfinishedState = when {
            finished || resetProgressWhenUnfinished -> null
            storedFinishedSnapshot != null -> UnfinishedProgressState(
                currentTimeSeconds = storedFinishedSnapshot.currentTimeSeconds,
                durationSeconds = storedFinishedSnapshot.durationSeconds,
                progressPercent = storedFinishedSnapshot.progressPercent
            )
            else -> UnfinishedProgressState(
                currentTimeSeconds = 0.0,
                durationSeconds = targetDuration,
                progressPercent = 0.0
            )
        }
        val targetCurrentTime = when {
            finished && targetDuration != null -> targetDuration
            finished -> 0.0
            resetProgressWhenUnfinished -> 0.0
            else -> restoredUnfinishedState?.currentTimeSeconds ?: 0.0
        }
        val result = audiobookshelfApi.updateMediaProgressForItem(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            itemId = bookId,
            currentTimeSeconds = targetCurrentTime,
            durationSeconds = targetDuration,
            isFinished = finished
        )
        if (result.isFailure) {
            return AppResult.Error(
                message = result.exceptionOrNull()?.message
                    ?: if (finished) "Unable to mark as finished." else "Unable to mark as unfinished.",
                cause = result.exceptionOrNull()
            )
        }
        if (!finished || resetProgressWhenUnfinished) {
            finishedProgressSnapshots.remove(bookId)
        }
        clearHomeFeedCache("mark_book_finished")
        clearContentCaches()
        val resolvedProgress = when {
            finished -> PlaybackProgress(
                progressPercent = 1.0,
                currentTimeSeconds = targetCurrentTime,
                durationSeconds = targetDuration
            )

            resetProgressWhenUnfinished -> PlaybackProgress(
                progressPercent = 0.0,
                currentTimeSeconds = 0.0,
                durationSeconds = targetDuration
            )

            else -> PlaybackProgress(
                progressPercent = restoredUnfinishedState?.progressPercent ?: 0.0,
                currentTimeSeconds = restoredUnfinishedState?.currentTimeSeconds ?: 0.0,
                durationSeconds = restoredUnfinishedState?.durationSeconds ?: targetDuration
            )
        }
        val mutation = BookProgressMutation(
            bookId = bookId,
            progressPercent = resolvedProgress.progressPercent,
            currentTimeSeconds = resolvedProgress.currentTimeSeconds,
            durationSeconds = resolvedProgress.durationSeconds,
            isFinished = finished
        )
        putLocalProgressOverride(connection.server.id, mutation)
        mutableBookProgressMutations.tryEmit(mutation)
        return AppResult.Success(resolvedProgress)
    }

    override suspend fun addBookToDefaultCollection(bookId: String): AppResult<String> {
        if (bookId.isBlank()) return AppResult.Error("Invalid book id.")
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val library = connection.library ?: return AppResult.Error("No active library selected.")
        val defaultCollectionName = "StillShelf Collection"
        val legacyCollectionName = "StillShelf Favorites"

        val collectionsResult = audiobookshelfApi.getCollections(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            libraryId = library.id
        )
        val existingCollection = collectionsResult.getOrDefault(emptyList())
            .firstOrNull {
                it.name.equals(defaultCollectionName, ignoreCase = true) ||
                    it.name.equals(legacyCollectionName, ignoreCase = true)
            }

        val collectionId = if (existingCollection != null) {
            existingCollection.id
        } else {
            val createdWithBook = audiobookshelfApi.createCollectionWithBook(
                baseUrl = connection.server.baseUrl,
                authToken = connection.token,
                libraryId = library.id,
                name = defaultCollectionName,
                bookId = bookId
            )
            if (createdWithBook.isSuccess) {
                val createdCollectionId = createdWithBook.getOrThrow().id
                val verifiedIds = audiobookshelfApi.getCollectionBookIds(
                    baseUrl = connection.server.baseUrl,
                    authToken = connection.token,
                    collectionId = createdCollectionId
                ).getOrNull()
                if (verifiedIds == null || verifiedIds.contains(bookId)) {
                    clearContentCaches()
                    return AppResult.Success("Collections")
                }
                createdCollectionId
            } else {
                val created = audiobookshelfApi.createCollection(
                    baseUrl = connection.server.baseUrl,
                    authToken = connection.token,
                    libraryId = library.id,
                    name = defaultCollectionName
                )
                if (created.isFailure) {
                    return AppResult.Error(
                        message = createdWithBook.exceptionOrNull()?.message
                            ?: created.exceptionOrNull()?.message
                            ?: "Unable to create collection.",
                        cause = createdWithBook.exceptionOrNull() ?: created.exceptionOrNull()
                    )
                }
                created.getOrThrow().id
            }
        }

        val addResult = audiobookshelfApi.addBookToCollection(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token,
            collectionId = collectionId,
            bookId = bookId
        )
        if (addResult.isFailure) {
            return AppResult.Error(
                message = addResult.exceptionOrNull()?.message ?: "Unable to add book to collection.",
                cause = addResult.exceptionOrNull()
            )
        }
        clearContentCaches()
        return AppResult.Success("Collections")
    }

    override suspend fun setLastPlayedBookId(bookId: String?): AppResult<Unit> {
        return try {
            sessionPreferences.setLastPlayedBookId(bookId)
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Error("Unable to save last played book.", t)
        }
    }

    override suspend fun searchActiveLibrary(
        query: String,
        limit: Int
    ): AppResult<SearchResults> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            return AppResult.Success(
                SearchResults(
                    books = emptyList(),
                    authors = emptyList(),
                    series = emptyList(),
                    narrators = emptyList()
                )
            )
        }
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val library = connection.library ?: return AppResult.Error("No active library selected.")

        return try {
            coroutineScope {
                val booksDeferred = async {
                    audiobookshelfApi.getLibraryItems(
                        baseUrl = connection.server.baseUrl,
                        authToken = connection.token,
                        libraryId = library.id,
                        limit = limit.coerceAtLeast(1),
                        page = 0,
                        searchQuery = trimmed
                    )
                }
                val progressDeferred = async {
                    audiobookshelfApi.getMediaProgress(
                        baseUrl = connection.server.baseUrl,
                        authToken = connection.token
                    )
                }
                val entitiesDeferred = async {
                    audiobookshelfApi.searchLibrary(
                        baseUrl = connection.server.baseUrl,
                        authToken = connection.token,
                        libraryId = library.id,
                        query = trimmed
                    )
                }

                val booksResult = booksDeferred.await()
                val progressResult = progressDeferred.await()
                val entitiesResult = entitiesDeferred.await()
                if (booksResult.isFailure) {
                    return@coroutineScope AppResult.Error(
                        message = booksResult.exceptionOrNull()?.message ?: "Unable to search books.",
                        cause = booksResult.exceptionOrNull()
                    )
                }
                if (progressResult.isFailure) {
                    return@coroutineScope AppResult.Error(
                        message = progressResult.exceptionOrNull()?.message ?: "Unable to load search progress.",
                        cause = progressResult.exceptionOrNull()
                    )
                }
                if (entitiesResult.isFailure) {
                    return@coroutineScope AppResult.Error(
                        message = entitiesResult.exceptionOrNull()?.message ?: "Unable to search entities.",
                        cause = entitiesResult.exceptionOrNull()
                    )
                }

                val progressByItemId = progressResult.getOrThrow().associateBy { it.libraryItemId }
                val books = booksResult.getOrThrow()
                    .map {
                        it.toBookSummary(
                            baseUrl = connection.server.baseUrl,
                            authToken = connection.token
                        ).withResolvedProgress(progressByItemId[it.id])
                            .withLocalProgressOverride(connection.server.id)
                    }
                val entities = entitiesResult.getOrThrow()

                AppResult.Success(
                    SearchResults(
                        books = books,
                        authors = entities.authors.map {
                            it.toModel(
                                baseUrl = connection.server.baseUrl,
                                authToken = connection.token
                            )
                        },
                        series = entities.series.map {
                            it.toModel(
                                baseUrl = connection.server.baseUrl,
                                authToken = connection.token
                            )
                        },
                        narrators = entities.narrators.map {
                            it.toModel(
                                baseUrl = connection.server.baseUrl,
                                authToken = connection.token
                            )
                        }
                    )
                )
            }
        } catch (t: Throwable) {
            AppResult.Error("Unable to search library.", t)
        }
    }

    override suspend fun fetchMiniPlayerItem(): AppResult<ContinueListeningItem?> {
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        val library = connection.library ?: return AppResult.Error("No active library selected.")
        val lastPlayedBookId = sessionPreferences.state.first().lastPlayedBookId

        val itemsResult = audiobookshelfApi.getItemsInProgress(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token
        )
        if (itemsResult.isFailure) {
            return AppResult.Error(
                message = itemsResult.exceptionOrNull()?.message ?: "Unable to load mini player item.",
                cause = itemsResult.exceptionOrNull()
            )
        }

        val progressResult = audiobookshelfApi.getMediaProgress(
            baseUrl = connection.server.baseUrl,
            authToken = connection.token
        )
        if (progressResult.isFailure) {
            return AppResult.Error(
                message = progressResult.exceptionOrNull()?.message ?: "Unable to load mini player progress.",
                cause = progressResult.exceptionOrNull()
            )
        }

        val progressByItemId = progressResult.getOrThrow().associateBy { it.libraryItemId }
        val inProgressItems = itemsResult.getOrThrow().filter { it.libraryId == library.id }
        val preferredItem = if (lastPlayedBookId.isNullOrBlank()) {
            null
        } else {
            inProgressItems.firstOrNull { it.id == lastPlayedBookId }
        }

        if (preferredItem != null) {
            val progress = progressByItemId[preferredItem.id]
            return AppResult.Success(
                ContinueListeningItem(
                    book = preferredItem.toBookSummary(
                        baseUrl = connection.server.baseUrl,
                        authToken = connection.token
                    ),
                    progressPercent = progress?.progressPercent,
                    currentTimeSeconds = progress?.currentTimeSeconds
                )
            )
        }

        if (!lastPlayedBookId.isNullOrBlank()) {
            val detailResult = audiobookshelfApi.getItemDetail(
                baseUrl = connection.server.baseUrl,
                authToken = connection.token,
                itemId = lastPlayedBookId
            )
            if (detailResult.isSuccess) {
                val detail = detailResult.getOrThrow()
                if (detail.libraryId == library.id) {
                    val progress = progressByItemId[detail.id]
                    return AppResult.Success(
                        ContinueListeningItem(
                            book = detail.toBookSummary(
                                baseUrl = connection.server.baseUrl,
                                authToken = connection.token
                            ),
                            progressPercent = progress?.progressPercent,
                            currentTimeSeconds = progress?.currentTimeSeconds
                        )
                    )
                }
            }
        }

        val fallbackItem = inProgressItems.firstOrNull()
        if (fallbackItem == null) {
            return AppResult.Success(null)
        }
        val progress = progressByItemId[fallbackItem.id]

        return AppResult.Success(
            ContinueListeningItem(
                book = fallbackItem.toBookSummary(
                    baseUrl = connection.server.baseUrl,
                    authToken = connection.token
                ),
                progressPercent = progress?.progressPercent,
                currentTimeSeconds = progress?.currentTimeSeconds
            )
        )
    }

    override suspend fun fetchCachedHomeFeed(maxAgeMs: Long?): AppResult<HomeFeed?> {
        val session = sessionPreferences.state.first()
        val activeServerId = session.activeServerId
            ?: return AppResult.Success(null)
        val activeLibraryId = session.activeLibraryId
            ?: return AppResult.Success(null)
        val cached = sessionPreferences.getCachedHomeFeed()
            ?: return AppResult.Success(null)
        if (
            !matchesCachedHomeFeedSelection(
                activeServerId = activeServerId,
                activeLibraryId = activeLibraryId,
                cachedServerId = cached.serverId,
                cachedLibraryId = cached.libraryId
            )
        ) {
            logCacheTrace("home_feed_cache_miss reason=selection_mismatch")
            return AppResult.Success(null)
        }
        val cacheAgeMs = (System.currentTimeMillis() - cached.savedAtMs).coerceAtLeast(0L)
        val effectiveMaxAgeMs = maxAgeMs ?: HOME_FEED_CACHE_MAX_AGE_MS
        if (cacheAgeMs > effectiveMaxAgeMs) {
            logCacheTrace(
                "home_feed_cache_miss reason=stale age_ms=$cacheAgeMs max_age_ms=$effectiveMaxAgeMs"
            )
            return AppResult.Success(null)
        }

        val parsed = runCatching { parseCachedHomeFeed(cached.payload) }.getOrNull()
            ?: run {
                logCacheTrace("home_feed_cache_miss reason=parse_failed")
                return AppResult.Success(null)
            }
        logCacheTrace("home_feed_cache_hit age_ms=$cacheAgeMs")
        return AppResult.Success(parsed)
    }

    override suspend fun fetchHomeFeed(
        continueLimit: Int,
        recentlyAddedLimit: Int,
        forceRefreshDerivedContent: Boolean
    ): AppResult<HomeFeed> {
        val connection = when (val result = getActiveConnection(requireLibrary = true)) {
            is AppResult.Success -> result.value
            is AppResult.Error -> return result
        }
        return fetchHomeFeedForConnection(
            connection = connection,
            continueLimit = continueLimit,
            recentlyAddedLimit = recentlyAddedLimit,
            forceRefreshDerivedContent = forceRefreshDerivedContent
        )
    }

    private suspend fun fetchHomeFeedForConnection(
        connection: ActiveConnection,
        continueLimit: Int,
        recentlyAddedLimit: Int,
        forceRefreshDerivedContent: Boolean
    ): AppResult<HomeFeed> {
        val library = connection.library ?: return AppResult.Error("No active library selected.")
        return try {
            coroutineScope {
                val inProgressDeferred = async {
                    audiobookshelfApi.getItemsInProgress(
                        baseUrl = connection.server.baseUrl,
                        authToken = connection.token
                    )
                }
                val mediaProgressDeferred = async {
                    audiobookshelfApi.getMediaProgress(
                        baseUrl = connection.server.baseUrl,
                        authToken = connection.token
                    )
                }
                val recentDeferred = async {
                    audiobookshelfApi.getLibraryItems(
                        baseUrl = connection.server.baseUrl,
                        authToken = connection.token,
                        libraryId = library.id,
                        limit = recentlyAddedLimit.coerceAtLeast(1),
                        page = 0,
                        sortBy = "addedAt",
                        desc = true
                    )
                }
                val allBooksDeferred = async {
                    fetchAllBooksForConnection(
                        connection = connection,
                        forceRefresh = forceRefreshDerivedContent
                    )
                }
                val authorsDeferred = async {
                    audiobookshelfApi.getAuthors(
                        baseUrl = connection.server.baseUrl,
                        authToken = connection.token,
                        libraryId = library.id,
                        limit = 300,
                        page = 0
                    )
                }

                val inProgressResult = inProgressDeferred.await()
                val mediaProgressResult = mediaProgressDeferred.await()
                val recentResult = recentDeferred.await()
                val allBooksResult = allBooksDeferred.await()
                val authorsResult = authorsDeferred.await()

                if (inProgressResult.isFailure) {
                    return@coroutineScope AppResult.Error(
                        message = inProgressResult.exceptionOrNull()?.message
                            ?: "Unable to load continue listening.",
                        cause = inProgressResult.exceptionOrNull()
                    )
                }
                if (mediaProgressResult.isFailure) {
                    return@coroutineScope AppResult.Error(
                        message = mediaProgressResult.exceptionOrNull()?.message
                            ?: "Unable to load playback progress.",
                        cause = mediaProgressResult.exceptionOrNull()
                    )
                }
                if (recentResult.isFailure) {
                    return@coroutineScope AppResult.Error(
                        message = recentResult.exceptionOrNull()?.message
                            ?: "Unable to load recently added books.",
                        cause = recentResult.exceptionOrNull()
                    )
                }

                val mediaProgressByItemId = mediaProgressResult.getOrThrow().associateBy { it.libraryItemId }

                val continueListening = inProgressResult.getOrThrow()
                    .asSequence()
                    .filter { it.libraryId == library.id }
                    .take(continueLimit.coerceAtLeast(1))
                    .map { item ->
                        val progress = mediaProgressByItemId[item.id]
                        ContinueListeningItem(
                            book = item.toBookSummary(
                                baseUrl = connection.server.baseUrl,
                                authToken = connection.token
                            ),
                            progressPercent = progress?.progressPercent,
                            currentTimeSeconds = progress?.currentTimeSeconds
                        )
                    }
                    .toList()

                val recentlyAdded = recentResult.getOrThrow()
                    .map { item ->
                        item.toBookSummary(
                            baseUrl = connection.server.baseUrl,
                            authToken = connection.token
                        ).withResolvedProgress(mediaProgressByItemId[item.id])
                            .withLocalProgressOverride(connection.server.id)
                    }
                val recentSeriesCandidates = enrichRecentBooksForSeriesMatching(
                    connection = connection,
                    recentlyAdded = recentlyAdded,
                    forceRefresh = forceRefreshDerivedContent
                )
                val allBooks = when (allBooksResult) {
                    is AppResult.Success -> allBooksResult.value
                    is AppResult.Error -> emptyList()
                }
                val recentBookIds = recentSeriesCandidates.map { it.id }.toSet()
                val detailCache = mutableMapOf<String, BookSummary?>()
                val listenAgain = allBooks
                    .asSequence()
                    .filter { it.isFinished }
                    .distinctBy { it.id }
                    .sortedWith(
                        compareByDescending<BookSummary> { it.addedAtMs ?: 0L }
                            .thenBy { it.title.lowercase() }
                    )
                    .take(40)
                    .toList()
                val seriesCountByKey = allBooks
                    .asSequence()
                    .flatMap { item -> seriesKeysForHome(item).asSequence() }
                    .groupingBy { it.first }
                    .fold(0) { acc, _ -> acc + 1 }
                val recentSeriesBooksByKey = linkedMapOf<String, Pair<String, MutableList<BookSummary>>>()
                recentSeriesCandidates.forEach { book ->
                    seriesKeysForHome(book).forEach { (key, displayName) ->
                        val existing = recentSeriesBooksByKey[key]
                        if (existing == null) {
                            recentSeriesBooksByKey[key] = displayName to mutableListOf(book)
                        } else {
                            existing.second += book
                        }
                    }
                }
                val recentSeries = recentSeriesBooksByKey
                    .mapNotNull { (key, value) ->
                        val (displayName, books) = value
                        val leadBook = books.firstOrNull() ?: return@mapNotNull null
                        val count = maxOf(seriesCountByKey[key] ?: 0, books.size)
                        if (count <= 1 || displayName.isBlank()) {
                            null
                        } else {
                            SeriesStackSummary(
                                seriesName = displayName,
                                leadBook = leadBook,
                                count = count,
                                coverUrls = books.mapNotNull { it.coverUrl }.take(3)
                            )
                        }
                    }
                    .toMutableList()
                if (recentBookIds.isNotEmpty()) {
                    val seriesSummaries = fetchAllSeriesForHome(
                        connection = connection,
                        forceRefresh = forceRefreshDerivedContent
                    )
                    val supplementalRecentSeries = resolveRecentSeriesFromSeriesSummaries(
                        connection = connection,
                        series = seriesSummaries,
                        allBooks = allBooks,
                        recentBookIds = recentBookIds,
                        forceRefresh = forceRefreshDerivedContent,
                        detailCache = detailCache
                    )
                    recentSeries += supplementalRecentSeries
                }
                val dedupedRecentSeries = recentSeries
                    .distinctBy { normalizeSeriesKey(it.seriesName) }
                    .sortedByDescending { it.leadBook.addedAtMs ?: 0L }
                    .take(20)
                val authorImageUrls = if (authorsResult.isSuccess) {
                    authorsResult.getOrThrow()
                        .asSequence()
                        .map { dto ->
                            dto.toModel(
                                baseUrl = connection.server.baseUrl,
                                authToken = connection.token,
                                includeAuthorImage = true
                            )
                        }
                        .filter { !it.imageUrl.isNullOrBlank() && it.name.isNotBlank() }
                        .associate { normalizeAuthorKey(it.name) to it.imageUrl.orEmpty() }
                } else {
                    emptyMap()
                }

                val feed = HomeFeed(
                    libraryName = library.name,
                    continueListening = continueListening,
                    recentlyAdded = recentlyAdded,
                    listenAgain = listenAgain,
                    recentSeries = dedupedRecentSeries,
                    authorImageUrls = authorImageUrls,
                    authorBookCounts = homeAuthorBookCounts(getAnyCache(booksCache, contentCacheKey(
                        serverId = connection.server.id, libraryId = library.id, suffix = "books:all"
                    )).orEmpty()) + authorsResult.getOrNull().orEmpty().mapNotNull { author ->
                        val count = author.subtitle?.substringBefore(' ')?.toIntOrNull()
                        count?.takeIf { it >= 0 }?.let { normalizeAuthorKey(author.name) to it }
                    }.toMap()
                )
                runCatching {
                    sessionPreferences.setCachedHomeFeed(
                        serverId = connection.server.id,
                        libraryId = library.id,
                        payload = serializeHomeFeed(feed),
                        savedAtMs = System.currentTimeMillis()
                    )
                }
                clearServerDataState(connection.server.id)
                AppResult.Success(feed)
            }
        } catch (t: Throwable) {
            AppResult.Error("Unable to load home feed.", t)
        }
    }

    private fun isHttpUrl(value: String): Boolean {
        val uri = runCatching { URI(value.trim()) }.getOrNull() ?: return false
        return uri.scheme == "http" || uri.scheme == "https"
    }

    private suspend fun refreshLibrariesFromServer(
        server: ServerEntity,
        token: String
    ): AppResult<Unit> {
        return try {
            val librariesResult = audiobookshelfApi.getLibraries(
                baseUrl = server.baseUrl,
                authToken = token
            )

            if (librariesResult.isFailure) {
                return AppResult.Error(
                    message = librariesResult.exceptionOrNull()?.message
                        ?: "Unable to refresh server libraries.",
                    cause = librariesResult.exceptionOrNull()
                )
            }

            val libraries = librariesResult.getOrThrow()
            if (libraries.isEmpty()) {
                return AppResult.Error("No libraries were returned for this server.")
            }

            appDatabase.withTransaction {
                replaceLibrariesForServer(
                    serverId = server.id,
                    libraries = libraries,
                    serverFallback = server
                )
                detailCacheDao.deleteDetailSyncStateForServer(server.id)
            }
            clearContentCachesForServer(server.id)
            clearServerDataState(server.id)
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Error("Unable to refresh server libraries.", t)
        }
    }

    private suspend fun replaceLibrariesForServer(
        serverId: String,
        libraries: List<AudiobookshelfLibraryDto>,
        serverFallback: ServerEntity? = null
    ) {
        val entities = libraries
            .asSequence()
            .map { dto ->
                Triple(
                    dto.id.trim(),
                    dto.name.trim(),
                    dto.mediaType?.trim()?.lowercase()?.ifBlank { null }
                )
            }
            .filter { (id, _, _) -> id.isNotEmpty() }
            .distinctBy { (id, _, _) -> id }
            .map { (id, name, mediaType) ->
                LibraryEntity(
                    id = id,
                    serverId = serverId,
                    name = name.ifBlank { "Unnamed library" },
                    mediaType = mediaType
                )
            }
            .toList()

        ensureServerExists(serverId = serverId, serverFallback = serverFallback)
        libraryDao.deleteByServerId(serverId)
        if (entities.isEmpty()) return

        runCatching {
            libraryDao.insertAll(entities)
        }.getOrElse {
            // Fallback path: re-ensure parent and insert one-by-one so one bad row can't crash login.
            ensureServerExists(serverId = serverId, serverFallback = serverFallback)
            libraryDao.deleteByServerId(serverId)

            var insertedCount = 0
            entities.forEach { entity ->
                runCatching {
                    libraryDao.insert(entity)
                    insertedCount += 1
                }
            }

            if (insertedCount <= 0) {
                throw IllegalStateException("Unable to persist libraries for server.")
            }
        }
    }

    private suspend fun ensureServerExists(
        serverId: String,
        serverFallback: ServerEntity?
    ) {
        if (serverDao.getById(serverId) != null) return
        if (serverFallback != null) {
            serverDao.insert(serverFallback)
        }
        if (serverDao.getById(serverId) == null) {
            throw IllegalStateException("Server row not found for libraries sync.")
        }
    }

    private suspend fun rollbackFailedServerSetup(serverId: String) {
        runCatching { secureTokenStorage.clearToken(serverId) }
        runCatching { libraryDao.deleteByServerId(serverId) }
        runCatching { serverDao.deleteById(serverId) }
        runCatching { deletePersistedDetailCacheForServer(serverId) }
        runCatching { sessionPreferences.removeServerEndpointSwitchingConfig(serverId) }
        clearContentCaches()
    }

    private suspend fun getActiveConnection(requireLibrary: Boolean): AppResult<ActiveConnection> {
        val session = sessionPreferences.state.first()
        val activeServerId = session.activeServerId
            ?: return AppResult.Error("No active server selected.")
        return getConnectionForServer(serverId = activeServerId, requireLibrary = requireLibrary)
    }

    private suspend fun getConnectionForServer(
        serverId: String,
        requireLibrary: Boolean
    ): AppResult<ActiveConnection> {
        val normalizedServerId = serverId.trim()
        if (normalizedServerId.isBlank()) return AppResult.Error("Invalid server id.")
        val server = serverDao.getById(normalizedServerId)
            ?: run {
                val session = sessionPreferences.state.first()
                if (session.activeServerId == normalizedServerId) {
                    sessionPreferences.setActiveSelection(serverId = null, libraryId = null)
                    sessionPreferences.setRequiresLibrarySelection(false)
                    return AppResult.Error("Active server not found.")
                }
                return AppResult.Error("Server not found.")
            }
        val token = secureTokenStorage.getToken(server.id)
            ?: run {
                val session = sessionPreferences.state.first()
                if (session.activeServerId == server.id) {
                    sessionPreferences.setActiveSelection(serverId = null, libraryId = null)
                    sessionPreferences.setRequiresLibrarySelection(false)
                    return AppResult.Error("No saved session for this server. Please log in again.")
                }
                return AppResult.Error("No saved session for this server.")
            }
        val resolvedStatus = activeServerEndpointResolver.resolveForServer(server)
        val resolvedServer = server.copy(baseUrl = resolvedStatus.effectiveBaseUrl)

        if (!requireLibrary) {
            return AppResult.Success(
                ActiveConnection(
                    server = resolvedServer,
                    token = token,
                    library = null
                )
            )
        }

        val session = sessionPreferences.state.first()
        val activeLibraryId = session.activeLibraryId
            ?: return AppResult.Error("No active library selected.")
        val library = libraryDao.getByServerAndId(server.id, activeLibraryId)
            ?: run {
                if (session.activeServerId == server.id) {
                    sessionPreferences.setActiveLibraryId(null)
                    sessionPreferences.setRequiresLibrarySelection(true)
                    return AppResult.Error("Active library not found.")
                }
                return AppResult.Error("Library not found.")
            }

        return AppResult.Success(
            ActiveConnection(
                server = resolvedServer,
                token = token,
                library = library
            )
        )
    }

    private suspend fun applyResolvedActiveConnectionStatus(status: ActiveServerConnectionStatus) {
        val session = sessionPreferences.state.first()
        if (session.activeServerId != status.serverId) return
        val server = serverDao.getById(status.serverId) ?: return
        val token = secureTokenStorage.getToken(server.id) ?: return
        val resolvedServer = server.copy(baseUrl = status.effectiveBaseUrl)
        when (refreshLibrariesForResolvedServerWithRetry(resolvedServer, token)) {
            is AppResult.Success -> {
                reconcileActiveLibraryAfterRefresh(
                    serverId = server.id,
                    activeLibraryId = session.activeLibraryId
                )
                clearHomeFeedCache("server_refresh_success")
                deletePersistedDetailCacheForServer(server.id)
                clearContentCachesForServer(server.id)
                clearServerDataState(server.id)
                if (status.switchingEnabled && shouldShowServerConnectionMessage()) {
                    mutableServerConnectionMessages.tryEmit(connectionStatusMessage(status))
                }
            }

            is AppResult.Error -> {
                clearHomeFeedCache("server_refresh_failed")
                deletePersistedDetailCacheForServer(server.id)
                clearContentCachesForServer(server.id)
                markServerDataStale(
                    serverId = server.id,
                    message = "Data may be out of date. Pull to refresh."
                )
                if (status.switchingEnabled && shouldShowServerConnectionMessage()) {
                    mutableServerConnectionMessages.tryEmit(
                        "Server connection changed, but data refresh failed. Pull to refresh."
                    )
                }
            }
        }
    }

    private suspend fun refreshLibrariesForResolvedServerWithRetry(
        server: ServerEntity,
        token: String
    ): AppResult<Unit> {
        return retryResolvedServerRefresh(
            maxAttempts = ROUTE_REFRESH_MAX_ATTEMPTS,
            retryDelayMs = ROUTE_REFRESH_RETRY_DELAY_MS
        ) {
            refreshLibrariesFromServer(server, token)
        }
    }

    private suspend fun reconcileActiveLibraryAfterRefresh(
        serverId: String,
        activeLibraryId: String?
    ) {
        val normalizedLibraryId = activeLibraryId?.trim().orEmpty()
        val preservedLibraryId = normalizedLibraryId.takeIf {
            it.isNotBlank() && libraryDao.getByServerAndId(serverId, it) != null
        }
        if (preservedLibraryId != null) {
            sessionPreferences.setActiveLibraryId(preservedLibraryId)
            sessionPreferences.setRequiresLibrarySelection(false)
        } else {
            sessionPreferences.setActiveLibraryId(null)
            sessionPreferences.setRequiresLibrarySelection(true)
        }
    }

    private fun connectionStatusMessage(status: ActiveServerConnectionStatus): String {
        return when {
            status.lanFallbackToRemote -> "Local server not reachable. Using remote server."
            status.route == ServerConnectionRoute.Local -> "Connected to local server"
            status.route == ServerConnectionRoute.Remote -> "Connected to remote server"
            else -> "Connected to server"
        }
    }

    private fun shouldShowServerConnectionMessage(): Boolean {
        return ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
    }

    private fun shouldApplyResolvedActiveConnectionStatus(): Boolean {
        return ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
    }

    private fun markServerDataStale(serverId: String, message: String) {
        mutableServerDataStates.value = mutableServerDataStates.value.toMutableMap().apply {
            this[serverId] = ActiveServerDataState(
                serverId = serverId,
                isStale = true,
                message = message,
                staleSinceMs = System.currentTimeMillis()
            )
        }
    }

    private fun clearServerDataState(serverId: String) {
        if (!mutableServerDataStates.value.containsKey(serverId)) return
        mutableServerDataStates.value = mutableServerDataStates.value.toMutableMap().apply {
            remove(serverId)
        }
    }

    private fun normalizedBaseUrl(value: String): String = value.trim().removeSuffix("/")

    private fun containsLikelyMatchingId(ids: Set<String>, targetId: String): Boolean {
        val normalizedTarget = targetId.trim()
        if (normalizedTarget.isBlank()) return false
        return ids.any { candidate ->
            val normalizedCandidate = candidate.trim()
            normalizedCandidate.equals(normalizedTarget, ignoreCase = true) ||
                normalizedCandidate.endsWith(normalizedTarget, ignoreCase = true) ||
                normalizedTarget.endsWith(normalizedCandidate, ignoreCase = true)
        }
    }

    private fun contentCacheKey(serverId: String, libraryId: String, suffix: String): String {
        return "$serverId|$libraryId|$suffix"
    }

    private fun bookProgressOverrideKey(serverId: String, bookId: String): String {
        return "$serverId|$bookId"
    }

    private suspend fun <T> getFreshCache(
        source: Map<String, TimedCacheEntry<T>>,
        key: String,
        maxAgeMs: Long
    ): T? = cacheMutex.withLock {
        val entry = source[key] ?: return@withLock null
        if ((System.currentTimeMillis() - entry.savedAtMs) <= maxAgeMs) {
            entry.value
        } else {
            null
        }
    }

    private suspend fun <T> getAnyCache(
        source: Map<String, TimedCacheEntry<T>>,
        key: String
    ): T? = cacheMutex.withLock {
        source[key]?.value
    }

    private suspend fun <T> putCache(
        destination: MutableMap<String, TimedCacheEntry<T>>,
        key: String,
        value: T
    ) {
        cacheMutex.withLock {
            destination[key] = TimedCacheEntry(
                value = value,
                savedAtMs = System.currentTimeMillis()
            )
        }
    }

    private suspend fun clearContentCaches() {
        cacheMutex.withLock {
            booksCache.clear()
            authorsCache.clear()
            narratorsCache.clear()
            seriesCache.clear()
            collectionsCache.clear()
            playlistsCache.clear()
        }
        logCacheTrace("content_cache_cleared scope=all")
    }

    private suspend fun clearContentCachesForServer(serverId: String) {
        val normalizedPrefix = "$serverId|"
        cacheMutex.withLock {
            booksCache.keys.removeAll { it.startsWith(normalizedPrefix) }
            authorsCache.keys.removeAll { it.startsWith(normalizedPrefix) }
            narratorsCache.keys.removeAll { it.startsWith(normalizedPrefix) }
            seriesCache.keys.removeAll { it.startsWith(normalizedPrefix) }
            collectionsCache.keys.removeAll { it.startsWith(normalizedPrefix) }
            playlistsCache.keys.removeAll { it.startsWith(normalizedPrefix) }
        }
        logCacheTrace("content_cache_cleared scope=server")
    }

    private suspend fun deletePersistedDetailCacheForServer(serverId: String) {
        detailCacheDao.deleteBookBookmarksForServer(serverId)
        detailCacheDao.deleteBookChaptersForServer(serverId)
        detailCacheDao.deleteBookDetailsForServer(serverId)
        detailCacheDao.deleteBookSummariesForServer(serverId)
        detailCacheDao.deleteSeriesMembershipsForServer(serverId)
        detailCacheDao.deleteSeriesSummariesForServer(serverId)
        detailCacheDao.deleteDetailSyncStateForServer(serverId)
        logCacheTrace("detail_cache_cleared scope=server")
    }

    private suspend fun clearHomeFeedCache(reason: String) {
        sessionPreferences.clearCachedHomeFeed()
        logCacheTrace("home_feed_cache_cleared reason=$reason")
    }

    private fun logCacheTrace(message: String) {
        diagnosticLogManager.logDiagnosticEvent("SessionCache", message)
    }

    private suspend fun runDedupedDetailRefresh(
        key: String,
        block: suspend () -> AppResult<Unit>
    ): AppResult<Unit> = refreshDeduper.runDeduped(key, block)

    private suspend fun refreshPersistedBookDetail(
        connection: ActiveConnection,
        libraryId: String,
        bookId: String
    ): AppResult<Unit> {
        return try {
            coroutineScope {
                val detailDeferred = async {
                    audiobookshelfApi.getItemDetail(
                        baseUrl = connection.server.baseUrl,
                        authToken = connection.token,
                        itemId = bookId
                    )
                }
                val mediaProgressDeferred = async {
                    audiobookshelfApi.getMediaProgressForItem(
                        baseUrl = connection.server.baseUrl,
                        authToken = connection.token,
                        itemId = bookId
                    ).getOrNull()
                }
                val bookmarksDeferred = async {
                    audiobookshelfApi.getBookmarks(
                        baseUrl = connection.server.baseUrl,
                        authToken = connection.token
                    )
                }

                val detailResult = detailDeferred.await()
                if (detailResult.isFailure) {
                    return@coroutineScope AppResult.Error(
                        message = detailResult.exceptionOrNull()?.message ?: "Unable to load book detail.",
                        cause = detailResult.exceptionOrNull()
                    )
                }

                val bookmarks = bookmarksDeferred.await()
                    .getOrDefault(emptyList())
                    .asSequence()
                    .filter { bookmark ->
                        bookmark.libraryItemId.matchesLibraryItemId(bookId)
                    }
                    .sortedBy { it.timeSeconds ?: Double.MAX_VALUE }
                    .map { it.toModel() }
                    .toList()

                val detail = detailResult.getOrThrow().toModel(
                    baseUrl = connection.server.baseUrl,
                    authToken = connection.token,
                    bookmarks = bookmarks
                ).let { parsed ->
                    parsed.copy(
                        book = parsed.book.withResolvedProgress(mediaProgressDeferred.await())
                            .withLocalProgressOverride(connection.server.id)
                    )
                }

                persistBookDetailSnapshot(
                    serverId = connection.server.id,
                    libraryId = libraryId,
                    detail = detail
                )
                clearServerDataState(connection.server.id)
                AppResult.Success(Unit)
            }
        } catch (t: Throwable) {
            AppResult.Error("Unable to load book detail.", t)
        }
    }

    private suspend fun refreshPersistedSeriesContents(
        connection: ActiveConnection,
        libraryId: String,
        seriesId: String
    ): AppResult<Unit> {
        return try {
            val items = mutableListOf<AudiobookshelfLibraryItemDto>()
            var page = 0
            while (true) {
                val itemsResult = audiobookshelfApi.getLibraryItems(
                    baseUrl = connection.server.baseUrl,
                    authToken = connection.token,
                    libraryId = libraryId,
                    limit = SERVER_LIBRARY_PAGE_SIZE,
                    page = page,
                    filter = "series.$seriesId",
                    collapseSeries = false
                )
                if (itemsResult.isFailure) {
                    return AppResult.Error(
                        message = itemsResult.exceptionOrNull()?.message ?: "Unable to load series.",
                        cause = itemsResult.exceptionOrNull()
                    )
                }

                val batch = itemsResult.getOrThrow()
                    .filter { it.libraryId == libraryId }
                if (batch.isEmpty()) break
                items += batch
                if (batch.size < SERVER_LIBRARY_PAGE_SIZE) break
                page += 1
            }

            val mediaProgressByItemId = if (items.isEmpty()) {
                emptyMap()
            } else {
                audiobookshelfApi.getMediaProgress(
                    baseUrl = connection.server.baseUrl,
                    authToken = connection.token
                ).getOrNull()
                    ?.associateBy { it.libraryItemId }
                    .orEmpty()
            }
            val entries = items.map { item ->
                item.toSeriesDetailEntry(
                    baseUrl = connection.server.baseUrl,
                    authToken = connection.token,
                    mediaProgress = mediaProgressByItemId[item.id],
                    serverId = connection.server.id
                )
            }

            if (entries.isEmpty()) {
                val existingEntries = readPersistedRawSeriesContents(
                    serverId = connection.server.id,
                    libraryId = libraryId,
                    seriesId = seriesId
                )
                if (!existingEntries.isNullOrEmpty()) {
                    return AppResult.Success(Unit)
                }
            }

            persistSeriesContentsSnapshot(
                serverId = connection.server.id,
                libraryId = libraryId,
                seriesId = seriesId,
                entries = entries
            )
            clearServerDataState(connection.server.id)
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Error("Unable to load series.", t)
        }
    }

    private suspend fun persistSeriesSummaries(
        serverId: String,
        libraryId: String,
        series: List<NamedEntitySummary>
    ) {
        val updatedAtMs = System.currentTimeMillis()
        detailCacheDao.upsertSeriesSummaries(
            series.map { item ->
                SeriesSummaryEntity(
                    serverId = serverId,
                    libraryId = libraryId,
                    id = item.id,
                    name = item.name,
                    subtitle = item.subtitle,
                    imageUrl = item.imageUrl,
                    description = item.description,
                    updatedAtMs = updatedAtMs
                )
            }
        )
    }

    private suspend fun persistBookDetailSnapshot(
        serverId: String,
        libraryId: String,
        detail: BookDetail
    ) {
        val syncedAtMs = System.currentTimeMillis()
        appDatabase.withTransaction {
            detailCacheDao.upsertBookSummary(
                detail.book.toEntity(
                    serverId = serverId,
                    updatedAtMs = syncedAtMs
                )
            )
            detailCacheDao.upsertBookDetail(
                BookDetailEntity(
                    serverId = serverId,
                    libraryId = libraryId,
                    bookId = detail.book.id,
                    description = detail.description,
                    publishedYear = detail.publishedYear,
                    sizeBytes = detail.sizeBytes,
                    updatedAtMs = syncedAtMs
                )
            )
            detailCacheDao.deleteBookChapters(serverId, libraryId, detail.book.id)
            if (detail.chapters.isNotEmpty()) {
                detailCacheDao.insertBookChapters(
                    detail.chapters.mapIndexed { index, chapter ->
                        BookChapterEntity(
                            serverId = serverId,
                            libraryId = libraryId,
                            bookId = detail.book.id,
                            chapterIndex = index,
                            title = chapter.title,
                            startSeconds = chapter.startSeconds,
                            endSeconds = chapter.endSeconds
                        )
                    }
                )
            }
            detailCacheDao.deleteBookBookmarks(serverId, libraryId, detail.book.id)
            if (detail.bookmarks.isNotEmpty()) {
                detailCacheDao.insertBookBookmarks(
                    detail.bookmarks.map { bookmark ->
                        BookBookmarkEntity(
                            serverId = serverId,
                            libraryId = libraryId,
                            bookId = detail.book.id,
                            id = bookmark.id,
                            title = bookmark.title,
                            timeSeconds = bookmark.timeSeconds,
                            createdAtMs = bookmark.createdAtMs
                        )
                    }
                )
            }
            detailCacheDao.upsertDetailSyncState(
                DetailSyncStateEntity(
                    serverId = serverId,
                    libraryId = libraryId,
                    resourceType = DETAIL_RESOURCE_BOOK,
                    resourceId = detail.book.id,
                    resourceVariant = DETAIL_RESOURCE_VARIANT_DEFAULT,
                    lastSuccessfulSyncAtMs = syncedAtMs,
                    lastAttemptedSyncAtMs = syncedAtMs
                )
            )
        }
    }

    private suspend fun persistSeriesContentsSnapshot(
        serverId: String,
        libraryId: String,
        seriesId: String,
        entries: List<SeriesDetailEntry>
    ) {
        val syncedAtMs = System.currentTimeMillis()
        appDatabase.withTransaction {
            val bookEntries = entries.mapNotNull { entry ->
                (entry as? SeriesDetailEntry.BookItem)?.book
            }
            if (bookEntries.isNotEmpty()) {
                detailCacheDao.upsertBookSummaries(
                    bookEntries.map { book ->
                        book.toEntity(
                            serverId = serverId,
                            updatedAtMs = syncedAtMs
                        )
                    }
                )
            }
            detailCacheDao.deleteSeriesMemberships(serverId, libraryId, seriesId, collapseSubseries = false)
            detailCacheDao.deleteSeriesMemberships(serverId, libraryId, seriesId, collapseSubseries = true)
            if (entries.isNotEmpty()) {
                detailCacheDao.upsertSeriesMemberships(
                    entries.mapIndexed { index, entry ->
                        when (entry) {
                            is SeriesDetailEntry.BookItem -> {
                                SeriesMembershipEntity(
                                    serverId = serverId,
                                    libraryId = libraryId,
                                    seriesId = seriesId,
                                    collapseSubseries = false,
                                    stableId = entry.stableId,
                                    position = index,
                                    entryType = SERIES_ENTRY_TYPE_BOOK,
                                    bookId = entry.book.id,
                                    subseriesId = null,
                                    displayName = null,
                                    bookCount = null,
                                    coverUrl = null,
                                    sequenceLabel = null,
                                    updatedAtMs = syncedAtMs
                                )
                            }

                            is SeriesDetailEntry.SubseriesItem -> {
                                SeriesMembershipEntity(
                                    serverId = serverId,
                                    libraryId = libraryId,
                                    seriesId = seriesId,
                                    collapseSubseries = false,
                                    stableId = entry.stableId,
                                    position = index,
                                    entryType = SERIES_ENTRY_TYPE_SUBSERIES,
                                    bookId = null,
                                    subseriesId = entry.id,
                                    displayName = entry.name,
                                    bookCount = entry.bookCount,
                                    coverUrl = entry.coverUrl,
                                    sequenceLabel = entry.sequenceLabel,
                                    updatedAtMs = syncedAtMs
                                )
                            }
                        }
                    }
                )
            }
            detailCacheDao.upsertDetailSyncState(
                DetailSyncStateEntity(
                    serverId = serverId,
                    libraryId = libraryId,
                    resourceType = DETAIL_RESOURCE_SERIES,
                    resourceId = seriesId,
                    resourceVariant = DETAIL_RESOURCE_VARIANT_DEFAULT,
                    lastSuccessfulSyncAtMs = syncedAtMs,
                    lastAttemptedSyncAtMs = syncedAtMs
                )
            )
        }
    }

    private suspend fun readPersistedBookDetail(
        serverId: String,
        libraryId: String,
        bookId: String
    ): BookDetail? {
        val summary = detailCacheDao.getBookSummary(serverId, libraryId, bookId) ?: return null
        val detail = detailCacheDao.getBookDetail(serverId, libraryId, bookId)
        val chapters = detailCacheDao.getBookChapters(serverId, libraryId, bookId)
        val bookmarks = detailCacheDao.getBookBookmarks(serverId, libraryId, bookId)
        return BookDetail(
            book = summary.toModel(),
            description = detail?.description,
            publishedYear = detail?.publishedYear ?: summary.publishedYear,
            sizeBytes = detail?.sizeBytes,
            chapters = chapters.map { chapter ->
                BookChapter(
                    title = chapter.title,
                    startSeconds = chapter.startSeconds,
                    endSeconds = chapter.endSeconds
                )
            },
            bookmarks = bookmarks.map { bookmark ->
                BookBookmark(
                    id = bookmark.id,
                    libraryItemId = bookId,
                    title = bookmark.title,
                    timeSeconds = bookmark.timeSeconds,
                    createdAtMs = bookmark.createdAtMs
                )
            }
        )
    }

    private suspend fun readPersistedRawSeriesContents(
        serverId: String,
        libraryId: String,
        seriesId: String
    ): List<SeriesDetailEntry>? {
        val memberships = detailCacheDao.getSeriesMemberships(
            serverId = serverId,
            libraryId = libraryId,
            seriesId = seriesId,
            collapseSubseries = false
        )
        if (memberships.isEmpty()) return null
        return memberships.toSeriesDetailEntries(serverId = serverId, libraryId = libraryId)
    }

    private suspend fun readPersistedLegacyCollapsedSeriesContents(
        serverId: String,
        libraryId: String,
        seriesId: String
    ): List<SeriesDetailEntry>? {
        val memberships = detailCacheDao.getSeriesMemberships(
            serverId = serverId,
            libraryId = libraryId,
            seriesId = seriesId,
            collapseSubseries = true
        )
        if (memberships.isEmpty()) return null
        return memberships.toSeriesDetailEntries(serverId = serverId, libraryId = libraryId)
    }

    private suspend fun List<SeriesMembershipEntity>.toSeriesDetailEntries(
        serverId: String,
        libraryId: String
    ): List<SeriesDetailEntry> {
        return mapNotNull { membership ->
            when (membership.entryType) {
                SERIES_ENTRY_TYPE_BOOK -> membership.bookId
                    ?.let { bookId -> detailCacheDao.getBookSummary(serverId, libraryId, bookId) }
                    ?.let { summary -> SeriesDetailEntry.BookItem(summary.toModel()) }

                SERIES_ENTRY_TYPE_SUBSERIES -> {
                    SeriesDetailEntry.SubseriesItem(
                        id = membership.subseriesId.orEmpty(),
                        name = membership.displayName.orEmpty(),
                        bookCount = membership.bookCount ?: 0,
                        coverUrl = membership.coverUrl,
                        sequenceLabel = membership.sequenceLabel
                    )
                }

                else -> null
            }
        }
    }

    private suspend fun presentPersistedSeriesContents(
        serverId: String,
        libraryId: String,
        seriesId: String,
        collapseSubseries: Boolean,
        rawEntries: List<SeriesDetailEntry>,
        seriesNameOverride: String? = null
    ): List<SeriesDetailEntry> {
        if (!collapseSubseries) return rawEntries
        val books = rawEntries.mapNotNull { (it as? SeriesDetailEntry.BookItem)?.book }
        if (books.isEmpty()) return emptyList()
        val seriesName = seriesNameOverride
            ?: detailCacheDao.getSeriesSummary(serverId, libraryId, seriesId)?.name
            ?: ""
        return buildCollapsedSeriesEntriesFromRaw(
            seriesId = seriesId,
            targetSeriesName = seriesName,
            books = books
        )
    }

    private fun buildCollapsedSeriesEntriesFromRaw(
        seriesId: String,
        targetSeriesName: String,
        books: List<BookSummary>
    ): List<SeriesDetailEntry> {
        val sortedBooks = sortSeriesBooksForRepository(
            books = books,
            targetSeriesName = targetSeriesName
        )
        if (sortedBooks.isEmpty()) return emptyList()
        val normalizedSeries = normalizeSeriesKeyForRepository(targetSeriesName)
        val childSeriesByBookId = sortedBooks.associate { book ->
            book.id to resolveChildSeriesCandidateForRepository(
                book = book,
                targetSeriesId = seriesId,
                normalizedSeries = normalizedSeries
            )
        }
        val childGroups = sortedBooks
            .mapNotNull { book ->
                val child = childSeriesByBookId[book.id] ?: return@mapNotNull null
                child to book
            }
            .groupBy(keySelector = { it.first.key }, valueTransform = { it.second })
        val collapsibleChildKeys = childGroups
            .filterValues { groupedBooks ->
                groupedBooks.isNotEmpty() && groupedBooks.size < sortedBooks.size
            }
            .keys

        val emittedChildKeys = mutableSetOf<String>()
        return buildList {
            sortedBooks.forEach { book ->
                val child = childSeriesByBookId[book.id]
                if (child == null || child.key !in collapsibleChildKeys) {
                    add(SeriesDetailEntry.BookItem(book))
                    return@forEach
                }
                if (!emittedChildKeys.add(child.key)) {
                    return@forEach
                }
                val groupedBooks = childGroups[child.key].orEmpty()
                add(
                    SeriesDetailEntry.SubseriesItem(
                        id = child.id.orEmpty(),
                        name = child.name,
                        bookCount = groupedBooks.size.coerceAtLeast(1),
                        coverUrl = groupedBooks.firstOrNull()?.coverUrl
                    )
                )
            }
        }
    }

    private data class RepositoryChildSeriesCandidate(
        val key: String,
        val id: String?,
        val name: String
    )

    private fun resolveChildSeriesCandidateForRepository(
        book: BookSummary,
        targetSeriesId: String,
        normalizedSeries: String
    ): RepositoryChildSeriesCandidate? {
        val candidateNames = if (book.seriesNames.isNotEmpty()) {
            book.seriesNames
        } else {
            listOfNotNull(book.seriesName)
        }
        return candidateNames.mapIndexedNotNull { index, name ->
            val trimmedName = name.trim()
            if (trimmedName.isBlank()) return@mapIndexedNotNull null
            val candidateId = book.seriesIds.getOrNull(index)?.trim()?.takeIf { it.isNotBlank() }
            val matchesTarget = (candidateId != null &&
                seriesIdsLikelyMatchForRepository(candidateId, targetSeriesId)) ||
                matchesSeriesNameForRepository(
                    normalizedSeries = normalizedSeries,
                    candidateSeriesNames = listOf(trimmedName)
                )
            if (matchesTarget) {
                null
            } else {
                RepositoryChildSeriesCandidate(
                    key = candidateId ?: "series:${normalizeSeriesKeyForRepository(trimmedName)}",
                    id = candidateId,
                    name = trimmedName
                )
            }
        }.firstOrNull()
    }

    private fun normalizeSeriesKeyForRepository(value: String): String {
        return value
            .trim()
            .replace(Regex("\\s*#\\d+.*$"), "")
            .replace(Regex("\\s+"), " ")
            .lowercase()
    }

    private fun matchesSeriesNameForRepository(
        normalizedSeries: String,
        candidateSeriesNames: List<String>
    ): Boolean {
        if (normalizedSeries.isBlank()) return false
        return candidateSeriesNames.any { candidateName ->
            val normalizedCandidate = normalizeSeriesKeyForRepository(candidateName)
            normalizedCandidate.isNotBlank() && normalizedCandidate == normalizedSeries
        }
    }

    private fun sortSeriesBooksForRepository(
        books: List<BookSummary>,
        targetSeriesName: String
    ): List<BookSummary> {
        val normalizedTargetSeries = normalizeSeriesKeyForRepository(targetSeriesName)
        return books.sortedWith(
            compareBy<BookSummary> { book ->
                val normalizedPrimarySeries = normalizeSeriesKeyForRepository(book.seriesName.orEmpty())
                if (
                    normalizedTargetSeries.isNotBlank() &&
                    normalizedPrimarySeries == normalizedTargetSeries
                ) {
                    0
                } else {
                    1
                }
            }
                .thenBy {
                    it.seriesName
                        ?.trim()
                        ?.replace(Regex("\\s*#\\d+.*$"), "")
                        ?.replace(Regex("\\s+"), " ")
                        ?.lowercase()
                        .orEmpty()
                }
                .thenBy { it.seriesSequence ?: Double.MAX_VALUE }
                .thenBy { it.title.lowercase() }
        )
    }

    private fun seriesIdsLikelyMatchForRepository(candidateId: String, targetId: String): Boolean {
        val normalizedCandidate = candidateId.trim()
        val normalizedTarget = targetId.trim()
        if (normalizedCandidate.isBlank() || normalizedTarget.isBlank()) return false
        return normalizedCandidate.equals(normalizedTarget, ignoreCase = true) ||
            normalizedCandidate.endsWith(normalizedTarget, ignoreCase = true) ||
            normalizedTarget.endsWith(normalizedCandidate, ignoreCase = true)
    }

    private suspend fun resolveCachedSeriesId(
        serverId: String,
        libraryId: String,
        seriesName: String
    ): String? {
        detailCacheDao.getSeriesSummaryByName(
            serverId = serverId,
            libraryId = libraryId,
            seriesName = seriesName
        )?.id?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
        return detailCacheDao.getFirstBookSummaryBySeriesName(
            serverId = serverId,
            libraryId = libraryId,
            seriesName = seriesName
        )?.toModel()
            ?.seriesIds
            ?.firstOrNull()
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }

    private fun BookSummary.toEntity(
        serverId: String,
        updatedAtMs: Long
    ): BookSummaryEntity {
        return BookSummaryEntity(
            serverId = serverId,
            libraryId = libraryId,
            id = id,
            title = title,
            authorName = authorName,
            narratorName = narratorName,
            durationSeconds = durationSeconds,
            coverUrl = coverUrl,
            seriesName = seriesName,
            seriesNamesJson = seriesNames.toJsonString(),
            seriesIdsJson = seriesIds.toJsonString(),
            seriesSequence = seriesSequence,
            genresJson = genres.toJsonString(),
            publishedYear = publishedYear,
            addedAtMs = addedAtMs,
            progressPercent = progressPercent,
            currentTimeSeconds = currentTimeSeconds,
            isFinished = isFinished,
            updatedAtMs = updatedAtMs
        )
    }

    private fun BookSummaryEntity.toModel(): BookSummary {
        return BookSummary(
            id = id,
            libraryId = libraryId,
            title = title,
            authorName = authorName,
            narratorName = narratorName,
            durationSeconds = durationSeconds,
            coverUrl = coverUrl,
            seriesName = seriesName,
            seriesNames = seriesNamesJson.toJsonStringList(),
            seriesIds = seriesIdsJson.toJsonStringList(),
            seriesSequence = seriesSequence,
            genres = genresJson.toJsonStringList(),
            publishedYear = publishedYear,
            addedAtMs = addedAtMs,
            authorIds = emptyList(),
            progressPercent = progressPercent,
            currentTimeSeconds = currentTimeSeconds,
            isFinished = isFinished
        )
    }

    private fun SeriesSummaryEntity.toModel(): NamedEntitySummary {
        return NamedEntitySummary(
            id = id,
            name = name,
            subtitle = subtitle,
            imageUrl = imageUrl,
            description = description
        )
    }

    private fun List<String>.toJsonString(): String = JSONArray(this).toString()

    private fun String?.toJsonStringList(): List<String> {
        val payload = this?.trim().orEmpty()
        if (payload.isBlank()) return emptyList()
        val array = runCatching { JSONArray(payload) }.getOrNull() ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val value = array.optString(index).trim()
                if (value.isNotBlank()) add(value)
            }
        }
    }

    private suspend fun readPersistedBookSummaries(
        serverId: String,
        libraryId: String
    ): List<BookSummary> {
        return buildList {
            detailCacheDao.getBookSummariesForLibrary(serverId, libraryId).forEach { entity ->
                add(entity.toModel().withLocalProgressOverride(serverId))
            }
        }
    }

    private suspend fun readPersistedSeriesSummaries(
        serverId: String,
        libraryId: String
    ): List<NamedEntitySummary> {
        return detailCacheDao.getSeriesSummariesForLibrary(serverId, libraryId)
            .map { entity -> entity.toModel() }
    }

    private suspend fun readPersistedBookmarkEntries(
        serverId: String,
        libraryId: String
    ): List<BookmarkEntry> {
        val booksById = detailCacheDao.getBookSummariesForLibrary(serverId, libraryId)
            .associateBy { summary -> summary.id }
        return buildList {
            detailCacheDao.getBookBookmarksForLibrary(serverId, libraryId).forEach { bookmark ->
                val bookEntity = booksById[bookmark.bookId] ?: return@forEach
                add(
                    BookmarkEntry(
                        book = bookEntity.toModel().withLocalProgressOverride(serverId),
                        bookmark = BookBookmark(
                            id = bookmark.id,
                            libraryItemId = bookmark.bookId,
                            title = bookmark.title,
                            timeSeconds = bookmark.timeSeconds,
                            createdAtMs = bookmark.createdAtMs
                        )
                    )
                )
            }
        }.sortedWith(
            compareByDescending<BookmarkEntry> { it.bookmark.createdAtMs ?: Long.MIN_VALUE }
                .thenByDescending { it.bookmark.timeSeconds ?: Double.MIN_VALUE }
                .thenBy { it.book.title.lowercase() }
        )
    }

    private fun seriesResourceVariant(collapseSubseries: Boolean): String {
        return "collapseSubseries=$collapseSubseries"
    }

    private fun normalizeAuthorKey(name: String): String = name.trim().lowercase()
    private fun normalizeSeriesKey(name: String): String {
        return name
            .trim()
            .replace(Regex("\\s*#\\d+.*$"), "")
            .replace(Regex("\\s+"), " ")
            .lowercase()
    }

    private fun buildNarratorSummariesFromBooks(books: List<BookSummary>): List<NamedEntitySummary> {
        val countsByKey = linkedMapOf<String, Triple<String, Int, String?>>()
        books.forEach { book ->
            narratorCandidatesForBook(book).forEach { narratorName ->
                val normalizedKey = narratorName.trim().lowercase()
                if (normalizedKey.isBlank()) return@forEach
                val existing = countsByKey[normalizedKey]
                countsByKey[normalizedKey] = if (existing == null) {
                    Triple(narratorName, 1, book.coverUrl)
                } else {
                    Triple(existing.first, existing.second + 1, existing.third ?: book.coverUrl)
                }
            }
        }
        return countsByKey.entries
            .map { (key, value) ->
                NamedEntitySummary(
                    id = key,
                    name = value.first,
                    subtitle = "${value.second} books",
                    imageUrl = value.third
                )
            }
            .sortedWith(compareBy<NamedEntitySummary> { it.name.lowercase() }.thenBy { it.id })
    }

    private fun buildAuthorSummariesFromBooks(books: List<BookSummary>): List<NamedEntitySummary> {
        val countsByKey = linkedMapOf<String, Pair<String, Int>>()
        books.forEach { book ->
            authorCandidatesForBook(book).forEach { authorName ->
                val normalizedKey = normalizeAuthorKey(authorName)
                if (normalizedKey.isBlank()) return@forEach
                val existing = countsByKey[normalizedKey]
                countsByKey[normalizedKey] = if (existing == null) {
                    authorName to 1
                } else {
                    existing.first to (existing.second + 1)
                }
            }
        }
        return countsByKey.entries
            .map { (key, value) ->
                NamedEntitySummary(
                    id = "offline-author:$key",
                    name = value.first,
                    subtitle = "${value.second} books"
                )
            }
            .sortedWith(compareBy<NamedEntitySummary> { it.name.lowercase() }.thenBy { it.id })
    }

    private fun authorCandidatesForBook(book: BookSummary): List<String> {
        return book.authorName
            .split(Regex("\\s*(?:,|&| and )\\s*", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
    }

    private fun buildSeriesSummariesFromBooks(books: List<BookSummary>): List<NamedEntitySummary> {
        val countsByKey = linkedMapOf<String, Pair<String, Int>>()
        books.forEach { book ->
            val seriesNames = buildList {
                book.seriesName?.trim()?.takeIf { it.isNotBlank() }?.let(::add)
                book.seriesNames.forEach { seriesName ->
                    seriesName.trim().takeIf { it.isNotBlank() }?.let(::add)
                }
            }.distinctBy { it.lowercase() }
            seriesNames.forEach { seriesName ->
                val normalizedKey = normalizeSeriesKey(seriesName)
                if (normalizedKey.isBlank()) return@forEach
                val existing = countsByKey[normalizedKey]
                countsByKey[normalizedKey] = if (existing == null) {
                    seriesName to 1
                } else {
                    existing.first to (existing.second + 1)
                }
            }
        }
        return countsByKey.entries
            .map { (key, value) ->
                NamedEntitySummary(
                    id = "offline-series:$key",
                    name = value.first,
                    subtitle = "${value.second} books"
                )
            }
            .sortedWith(compareBy<NamedEntitySummary> { it.name.lowercase() }.thenBy { it.id })
    }

    private fun narratorCandidatesForBook(book: BookSummary): List<String> {
        val directNames = buildList {
            book.narratorNames.forEach { narratorName ->
                narratorName.trim().takeIf { it.isNotBlank() }?.let(::add)
            }
            book.narratorName?.trim()?.takeIf { it.isNotBlank() }?.let(::add)
        }
        return directNames
            .flatMap { narratorName ->
                narratorName
                    .split(Regex("\\s*(?:,|&| and )\\s*", RegexOption.IGNORE_CASE))
                    .map { it.trim() }
            }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
    }

    private fun seriesKeysForHome(book: BookSummary): List<Pair<String, String>> {
        val seriesNames = buildList {
            book.seriesName?.trim()?.takeIf { it.isNotBlank() }?.let(::add)
            book.seriesNames.forEach { seriesName ->
                seriesName.trim().takeIf { it.isNotBlank() }?.let(::add)
            }
        }.distinctBy { it.lowercase() }
        return seriesNames.map { seriesName -> normalizeSeriesKey(seriesName) to seriesName }
    }

    private suspend fun enrichRecentBooksForSeriesMatching(
        connection: ActiveConnection,
        recentlyAdded: List<BookSummary>,
        forceRefresh: Boolean
    ): List<BookSummary> {
        return recentlyAdded.map { book ->
            if (book.seriesName != null || book.seriesNames.isNotEmpty() || book.seriesIds.isNotEmpty()) {
                book
            } else {
                when (
                    val detailResult = fetchBookDetailForConnection(
                        connection = connection,
                        bookId = book.id,
                        forceRefresh = forceRefresh
                    )
                ) {
                    is AppResult.Success -> {
                        val detailBook = detailResult.value.book
                        book.copy(
                            seriesName = detailBook.seriesName ?: book.seriesName,
                            seriesNames = if (detailBook.seriesNames.isNotEmpty()) detailBook.seriesNames else book.seriesNames,
                            seriesIds = if (detailBook.seriesIds.isNotEmpty()) detailBook.seriesIds else book.seriesIds,
                            seriesSequence = detailBook.seriesSequence ?: book.seriesSequence
                        )
                    }

                    is AppResult.Error -> book
                }
            }
        }
    }

    private suspend fun fetchAllSeriesForHome(
        connection: ActiveConnection,
        forceRefresh: Boolean
    ): List<NamedEntitySummary> {
        val series = mutableListOf<NamedEntitySummary>()
        var page = 0
        while (true) {
            when (
                val result = fetchSeriesForConnection(
                    connection = connection,
                    limit = SERVER_LIBRARY_PAGE_SIZE,
                    page = page,
                    forceRefresh = forceRefresh
                )
            ) {
                is AppResult.Success -> {
                    val batch = result.value
                    if (batch.isEmpty()) break
                    series += batch
                    if (batch.size < SERVER_LIBRARY_PAGE_SIZE) break
                    page += 1
                }

                is AppResult.Error -> break
            }
        }
        return series.distinctBy { it.id.ifBlank { it.name.lowercase() } }
    }

    private suspend fun resolveRecentSeriesFromSeriesSummaries(
        connection: ActiveConnection,
        series: List<NamedEntitySummary>,
        allBooks: List<BookSummary>,
        recentBookIds: Set<String>,
        forceRefresh: Boolean,
        detailCache: MutableMap<String, BookSummary?>
    ): List<SeriesStackSummary> {
        if (series.isEmpty() || recentBookIds.isEmpty() || allBooks.isEmpty()) return emptyList()
        val booksBySeries = mutableMapOf<String, MutableList<BookSummary>>()
        val booksBySeriesId = mutableMapOf<String, MutableList<BookSummary>>()
        allBooks.forEach { book ->
            seriesKeysForHome(book).forEach { (key, _) ->
                booksBySeries.getOrPut(key) { mutableListOf() }.add(book)
            }
            book.seriesIds.forEach { seriesId ->
                val normalizedId = seriesId.trim()
                if (normalizedId.isNotBlank()) {
                    booksBySeriesId.getOrPut(normalizedId) { mutableListOf() }.add(book)
                }
            }
        }
        return series.mapNotNull { seriesSummary ->
            val initialMatchedBooks = booksBySeries[normalizeSeriesKey(seriesSummary.name)].orEmpty()
                .ifEmpty { booksBySeriesId[seriesSummary.id].orEmpty() }
            val expectedCount = extractHomeEntityCount(seriesSummary.subtitle)
            val matchedBooks = if (
                initialMatchedBooks.isEmpty() ||
                (expectedCount != null && initialMatchedBooks.size < expectedCount)
            ) {
                resolveSeriesBooksForHome(
                    connection = connection,
                    series = seriesSummary,
                    books = allBooks,
                    initialMatchedBooks = initialMatchedBooks,
                    expectedCount = expectedCount,
                    forceRefresh = forceRefresh,
                    detailCache = detailCache
                )
            } else {
                initialMatchedBooks
            }
            val recentMatchedBooks = matchedBooks.filter { recentBookIds.contains(it.id) }
            val count = maxOf(expectedCount ?: 0, matchedBooks.size)
            val leadBook = recentMatchedBooks.maxByOrNull { it.addedAtMs ?: 0L }
                ?: matchedBooks.maxByOrNull { it.addedAtMs ?: 0L }
                ?: return@mapNotNull null
            if (recentMatchedBooks.isEmpty() || count <= 1) {
                null
            } else {
                SeriesStackSummary(
                    seriesName = seriesSummary.name,
                    leadBook = leadBook,
                    count = count,
                    coverUrls = buildList {
                        recentMatchedBooks.forEach { book ->
                            book.coverUrl?.trim()?.takeIf { it.isNotBlank() }?.let(::add)
                        }
                        matchedBooks.forEach { book ->
                            book.coverUrl?.trim()?.takeIf { it.isNotBlank() }?.let(::add)
                        }
                        seriesSummary.imageUrl?.trim()?.takeIf { it.isNotBlank() }?.let(::add)
                    }.distinctBy { it.lowercase() }.take(3)
                )
            }
        }
    }

    private suspend fun resolveSeriesBooksForHome(
        connection: ActiveConnection,
        series: NamedEntitySummary,
        books: List<BookSummary>,
        initialMatchedBooks: List<BookSummary>,
        expectedCount: Int?,
        forceRefresh: Boolean,
        detailCache: MutableMap<String, BookSummary?>
    ): List<BookSummary> {
        if (series.id.isBlank()) return initialMatchedBooks
        val resolvedFromContents = when (
            val result = fetchSeriesContentsForConnection(
                connection = connection,
                seriesId = series.id,
                collapseSubseries = false,
                forceRefresh = forceRefresh
            )
        ) {
            is AppResult.Success -> mergeHomeSeriesBooks(
                initialMatchedBooks = initialMatchedBooks,
                seriesEntries = result.value
            )
            is AppResult.Error -> initialMatchedBooks
        }
        if (expectedCount != null && resolvedFromContents.size >= expectedCount) {
            return resolvedFromContents
        }
        val resolved = LinkedHashMap<String, BookSummary>()
        resolvedFromContents.forEach { book -> resolved[book.id] = book }
        books.forEach { book ->
            if (expectedCount != null && expectedCount > 0 && resolved.size >= expectedCount) {
                return resolved.values.toList()
            }
            val detailBook = detailCache.getOrPut(book.id) {
                when (
                    val detailResult = fetchBookDetailForConnection(
                        connection = connection,
                        bookId = book.id,
                        forceRefresh = forceRefresh
                    )
                ) {
                    is AppResult.Success -> detailResult.value.book
                    is AppResult.Error -> null
                }
            } ?: return@forEach
            val matchesById = detailBook.seriesIds.any { candidateId ->
                seriesIdsLikelyMatchForHome(candidateId, series.id)
            }
            val matchesByName = seriesKeysForHome(detailBook).any { (key, _) ->
                key == normalizeSeriesKey(series.name)
            }
            if (matchesById || matchesByName) {
                resolved[book.id] = book.copy(
                    seriesName = detailBook.seriesName ?: book.seriesName,
                    seriesNames = if (detailBook.seriesNames.isNotEmpty()) detailBook.seriesNames else book.seriesNames,
                    seriesIds = if (detailBook.seriesIds.isNotEmpty()) detailBook.seriesIds else book.seriesIds,
                    seriesSequence = detailBook.seriesSequence ?: book.seriesSequence,
                    coverUrl = detailBook.coverUrl ?: book.coverUrl
                )
            }
        }
        return resolved.values.toList()
    }

    private fun mergeHomeSeriesBooks(
        initialMatchedBooks: List<BookSummary>,
        seriesEntries: List<SeriesDetailEntry>
    ): List<BookSummary> {
        val merged = LinkedHashMap<String, BookSummary>()
        initialMatchedBooks.forEach { book -> merged[book.id] = book }
        seriesEntries.forEach { entry ->
            val book = (entry as? SeriesDetailEntry.BookItem)?.book ?: return@forEach
            merged[book.id] = book
        }
        return merged.values.toList()
    }

    private fun extractHomeEntityCount(subtitle: String?): Int? {
        return subtitle?.trim().orEmpty().substringBefore(" ").toIntOrNull()?.takeIf { it >= 0 }
    }

    private fun seriesIdsLikelyMatchForHome(candidateId: String, targetId: String): Boolean {
        val normalizedCandidate = candidateId.trim()
        val normalizedTarget = targetId.trim()
        if (normalizedCandidate.isBlank() || normalizedTarget.isBlank()) return false
        return normalizedCandidate.equals(normalizedTarget, ignoreCase = true) ||
            normalizedCandidate.endsWith(normalizedTarget, ignoreCase = true) ||
            normalizedTarget.endsWith(normalizedCandidate, ignoreCase = true)
    }

    private fun serializeHomeFeed(feed: HomeFeed): String {
        val root = JSONObject()
        root.put("libraryName", feed.libraryName)
        root.put("authorBookCounts", JSONObject(feed.authorBookCounts))
        root.put(
            "authorImageUrls",
            JSONObject().apply {
                feed.authorImageUrls.forEach { (authorKey, imageUrl) ->
                    put(authorKey, imageUrl)
                }
            }
        )
        root.put(
            "continueListening",
            JSONArray().apply {
                feed.continueListening.forEach { item ->
                    put(
                        JSONObject()
                            .put("book", serializeBook(item.book))
                            .put("progressPercent", item.progressPercent)
                            .put("currentTimeSeconds", item.currentTimeSeconds)
                    )
                }
            }
        )
        root.put(
            "recentlyAdded",
            JSONArray().apply {
                feed.recentlyAdded.forEach { book ->
                    put(serializeBook(book))
                }
            }
        )
        root.put(
            "listenAgain",
            JSONArray().apply {
                feed.listenAgain.forEach { book ->
                    put(serializeBook(book))
                }
            }
        )
        root.put(
            "recentSeries",
            JSONArray().apply {
                feed.recentSeries.forEach { series ->
                    put(
                        JSONObject()
                            .put("seriesName", series.seriesName)
                            .put("count", series.count)
                            .put(
                                "coverUrls",
                                JSONArray().apply {
                                    series.coverUrls.forEach { coverUrl -> put(coverUrl) }
                                }
                            )
                            .put("leadBook", serializeBook(series.leadBook))
                    )
                }
            }
        )
        return root.toString()
    }

    private fun parseCachedHomeFeed(payload: String): HomeFeed {
        val root = JSONObject(payload)
        val continueItems = buildList {
            val source = root.optJSONArray("continueListening") ?: JSONArray()
            for (index in 0 until source.length()) {
                val item = source.optJSONObject(index) ?: continue
                val book = item.optJSONObject("book")?.let(::parseBook) ?: continue
                add(
                    ContinueListeningItem(
                        book = book,
                        progressPercent = item.optDoubleOrNull("progressPercent"),
                        currentTimeSeconds = item.optDoubleOrNull("currentTimeSeconds")
                    )
                )
            }
        }
        val recentItems = buildList {
            val source = root.optJSONArray("recentlyAdded") ?: JSONArray()
            for (index in 0 until source.length()) {
                val item = source.optJSONObject(index) ?: continue
                add(parseBook(item))
            }
        }
        val listenAgainItems = buildList {
            val source = root.optJSONArray("listenAgain") ?: JSONArray()
            for (index in 0 until source.length()) {
                val item = source.optJSONObject(index) ?: continue
                add(parseBook(item))
            }
        }
        val recentSeries = buildList {
            val source = root.optJSONArray("recentSeries") ?: JSONArray()
            for (index in 0 until source.length()) {
                val item = source.optJSONObject(index) ?: continue
                val seriesName = item.optString("seriesName").trim()
                val count = item.optInt("count")
                val coverUrls = buildList {
                    val sourceCovers = item.optJSONArray("coverUrls") ?: JSONArray()
                    for (coverIndex in 0 until sourceCovers.length()) {
                        val coverUrl = sourceCovers.optString(coverIndex).trim()
                        if (coverUrl.isNotBlank()) {
                            add(coverUrl)
                        }
                    }
                }
                val leadBook = item.optJSONObject("leadBook")?.let(::parseBook) ?: continue
                if (seriesName.isNotBlank() && count > 1) {
                    add(
                        SeriesStackSummary(
                            seriesName = seriesName,
                            leadBook = leadBook,
                            count = count,
                            coverUrls = coverUrls
                        )
                    )
                }
            }
        }
        return HomeFeed(
            libraryName = root.optString("libraryName").ifBlank { "Library" },
            continueListening = continueItems,
            recentlyAdded = recentItems,
            listenAgain = listenAgainItems,
            recentSeries = recentSeries,
            authorBookCounts = buildMap {
                val source = root.optJSONObject("authorBookCounts") ?: JSONObject()
                source.keys().forEach { key ->
                    val count = source.optInt(key, -1)
                    if (key.isNotBlank() && count >= 0) put(key.trim().lowercase(), count)
                }
            },
            authorImageUrls = buildMap {
                val source = root.optJSONObject("authorImageUrls") ?: JSONObject()
                val keys = source.keys()
                while (keys.hasNext()) {
                    val rawKey = keys.next().orEmpty()
                    val key = rawKey.trim().lowercase()
                    val value = source.optString(rawKey).ifBlank { null } ?: continue
                    if (key.isNotBlank()) {
                        put(key, value)
                    }
                }
            }
        )
    }

    private fun serializeBook(book: BookSummary): JSONObject {
        return JSONObject()
            .put("id", book.id)
            .put("libraryId", book.libraryId)
            .put("title", book.title)
            .put("authorName", book.authorName)
            .put("narratorName", book.narratorName)
            .put("narratorNames", JSONArray(book.narratorNames))
            .put("durationSeconds", book.durationSeconds)
            .put("coverUrl", book.coverUrl)
            .put("seriesName", book.seriesName)
            .put("seriesNames", JSONArray(book.seriesNames))
            .put("seriesIds", JSONArray(book.seriesIds))
            .put("seriesSequence", book.seriesSequence)
            .put("genres", JSONArray(book.genres))
            .put("publishedYear", book.publishedYear)
            .put("addedAtMs", book.addedAtMs)
            .put("progressPercent", book.progressPercent)
            .put("currentTimeSeconds", book.currentTimeSeconds)
            .put("isFinished", book.isFinished)
    }

    private fun parseBook(source: JSONObject): BookSummary {
        val genres = buildList {
            val array = source.optJSONArray("genres") ?: JSONArray()
            for (index in 0 until array.length()) {
                val value = array.optString(index)
                if (!value.isNullOrBlank()) add(value)
            }
        }
        return BookSummary(
            id = source.optString("id"),
            libraryId = source.optString("libraryId"),
            title = source.optString("title"),
            authorName = source.optString("authorName").ifBlank { "Unknown Author" },
            narratorName = source.optStringOrNull("narratorName"),
            narratorNames = source.optStringList("narratorNames"),
            durationSeconds = source.optDoubleOrNull("durationSeconds"),
            coverUrl = source.optStringOrNull("coverUrl"),
            seriesName = source.optStringOrNull("seriesName"),
            seriesNames = source.optStringList("seriesNames"),
            seriesIds = source.optStringList("seriesIds"),
            seriesSequence = source.optDoubleOrNull("seriesSequence"),
            genres = genres,
            publishedYear = source.optStringOrNull("publishedYear"),
            addedAtMs = source.optLongOrNull("addedAtMs"),
            progressPercent = source.optDoubleOrNull("progressPercent"),
            currentTimeSeconds = source.optDoubleOrNull("currentTimeSeconds"),
            isFinished = source.optBoolean("isFinished")
        )
    }

    private fun JSONObject.optStringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).ifBlank { null }
    }

    private fun JSONObject.optLongOrNull(key: String): Long? {
        if (!has(key) || isNull(key)) return null
        return optLong(key)
    }

    private fun JSONObject.optDoubleOrNull(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        return optDouble(key)
    }

    private fun JSONObject.optStringList(key: String): List<String> {
        if (!has(key) || isNull(key)) return emptyList()
        val array = optJSONArray(key) ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val value = array.optString(index).trim()
                if (value.isNotBlank()) add(value)
            }
        }
    }

    private fun AudiobookshelfLibraryItemDto.toBookSummary(
        baseUrl: String,
        authToken: String
    ): BookSummary {
        return BookSummary(
            id = id,
            libraryId = libraryId,
            title = title,
            authorName = authorName,
            narratorName = narratorName,
            narratorNames = narratorNames,
            durationSeconds = durationSeconds,
            coverUrl = audiobookshelfApi.buildCoverUrl(baseUrl, id, authToken),
            seriesName = seriesName,
            seriesNames = seriesNames,
            seriesIds = seriesIds,
            seriesSequence = seriesSequence,
            genres = genres,
            publishedYear = publishedYear,
            addedAtMs = addedAtMs,
            authorIds = authorIds,
            progressPercent = progressPercent,
            currentTimeSeconds = currentTimeSeconds,
            isFinished = isFinished
        )
    }

    private suspend fun AudiobookshelfLibraryItemDto.toSeriesDetailEntry(
        baseUrl: String,
        authToken: String,
        mediaProgress: AudiobookshelfMediaProgressDto?,
        serverId: String
    ): SeriesDetailEntry {
        val collapsed = collapsedSeries
        if (collapsed != null) {
            return SeriesDetailEntry.SubseriesItem(
                id = collapsed.id,
                name = collapsed.name,
                bookCount = collapsed.bookCount.coerceAtLeast(1),
                coverUrl = collapsed.libraryItemIds.firstOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?.let { libraryItemId ->
                        audiobookshelfApi.buildCoverUrl(baseUrl, libraryItemId, authToken)
                    }
                    ?: audiobookshelfApi.buildCoverUrl(baseUrl, id, authToken),
                sequenceLabel = collapsed.sequenceLabel
            )
        }

        val resolvedBook = toBookSummary(
            baseUrl = baseUrl,
            authToken = authToken
        ).withResolvedProgress(mediaProgress)
            .withLocalProgressOverride(serverId)
        return SeriesDetailEntry.BookItem(resolvedBook)
    }

    private fun BookSummary.withResolvedProgress(
        progress: AudiobookshelfMediaProgressDto?
    ): BookSummary {
        progress ?: return this
        val mergedCurrentTimeSeconds = progress.currentTimeSeconds?.coerceAtLeast(0.0) ?: currentTimeSeconds
        val progressFromApi = progress.progressPercent?.coerceIn(0.0, 1.0)
        val mergedDurationSeconds = progress.durationSeconds?.takeIf { it > 0.0 } ?: durationSeconds
        val derivedProgress = if (progressFromApi == null && mergedCurrentTimeSeconds != null && mergedDurationSeconds != null && mergedDurationSeconds > 0.0) {
            (mergedCurrentTimeSeconds / mergedDurationSeconds).coerceIn(0.0, 1.0)
        } else {
            null
        }
        val mergedProgressPercent = progressFromApi ?: derivedProgress ?: progressPercent
        val finishedFromProgress = (mergedProgressPercent ?: 0.0) >= 0.995
        return copy(
            durationSeconds = mergedDurationSeconds,
            progressPercent = mergedProgressPercent,
            currentTimeSeconds = mergedCurrentTimeSeconds,
            isFinished = isFinished || finishedFromProgress
        )
    }

    private suspend fun BookSummary.withLocalProgressOverride(serverId: String): BookSummary {
        val override = localBookProgressOverride(
            serverId = serverId,
            bookId = id,
            fetchedProgressPercent = progressPercent,
            fetchedCurrentTimeSeconds = currentTimeSeconds,
            fetchedDurationSeconds = durationSeconds,
            fetchedIsFinished = isFinished
        ) ?: return this
        return copy(
            durationSeconds = override.durationSeconds ?: durationSeconds,
            progressPercent = override.progressPercent,
            currentTimeSeconds = override.currentTimeSeconds,
            isFinished = override.isFinished
        )
    }

    private suspend fun PlaybackProgress?.withLocalProgressOverride(
        serverId: String,
        bookId: String
    ): PlaybackProgress? {
        val override = localBookProgressOverride(
            serverId = serverId,
            bookId = bookId,
            fetchedProgressPercent = this?.progressPercent,
            fetchedCurrentTimeSeconds = this?.currentTimeSeconds,
            fetchedDurationSeconds = this?.durationSeconds,
            fetchedIsFinished = this?.progressPercent?.let { it >= 0.995 } == true
        ) ?: return this
        return PlaybackProgress(
            progressPercent = override.progressPercent,
            currentTimeSeconds = override.currentTimeSeconds,
            durationSeconds = override.durationSeconds ?: this?.durationSeconds,
            updatedAtMs = this?.updatedAtMs
        )
    }

    private suspend fun putLocalProgressOverride(serverId: String, mutation: BookProgressMutation) {
        cacheMutex.withLock {
            localBookProgressOverrides[bookProgressOverrideKey(serverId, mutation.bookId)] =
                LocalBookProgressOverride(mutation = mutation)
        }
    }

    private suspend fun localBookProgressOverride(
        serverId: String,
        bookId: String,
        fetchedProgressPercent: Double?,
        fetchedCurrentTimeSeconds: Double?,
        fetchedDurationSeconds: Double?,
        fetchedIsFinished: Boolean
    ): BookProgressMutation? = cacheMutex.withLock {
        val key = bookProgressOverrideKey(serverId, bookId)
        val entry = localBookProgressOverrides[key] ?: return@withLock null
        if ((System.currentTimeMillis() - entry.savedAtMs) > LOCAL_PROGRESS_OVERRIDE_MAX_AGE_MS) {
            localBookProgressOverrides.remove(key)
            return@withLock null
        }
        val override = selectLocalProgressOverride(
            mutation = entry.mutation,
            fetchedProgressPercent = fetchedProgressPercent,
            fetchedCurrentTimeSeconds = fetchedCurrentTimeSeconds,
            fetchedDurationSeconds = fetchedDurationSeconds,
            fetchedIsFinished = fetchedIsFinished,
            progressEpsilon = PROGRESS_MATCH_EPSILON,
            timeEpsilonSeconds = TIME_MATCH_EPSILON_SECONDS
        )
        if (override == null) {
            localBookProgressOverrides.remove(key)
            return@withLock null
        }
        override
    }

    internal fun progressMatchesMutation(
        mutation: BookProgressMutation,
        fetchedProgressPercent: Double?,
        fetchedCurrentTimeSeconds: Double?,
        fetchedDurationSeconds: Double?,
        fetchedIsFinished: Boolean,
        progressEpsilon: Double = PROGRESS_MATCH_EPSILON,
        timeEpsilonSeconds: Double = TIME_MATCH_EPSILON_SECONDS
    ): Boolean {
        return progressMatchesMutationInternal(
            mutation = mutation,
            fetchedProgressPercent = fetchedProgressPercent,
            fetchedCurrentTimeSeconds = fetchedCurrentTimeSeconds,
            fetchedDurationSeconds = fetchedDurationSeconds,
            fetchedIsFinished = fetchedIsFinished,
            progressEpsilon = progressEpsilon,
            timeEpsilonSeconds = timeEpsilonSeconds
        )
    }

    private fun approxEquals(left: Double?, right: Double?, epsilon: Double): Boolean {
        return approxEqualsInternal(left, right, epsilon)
    }

    private fun AudiobookshelfNamedEntityDto.toModel(
        baseUrl: String,
        authToken: String,
        includeAuthorImage: Boolean = false
    ): NamedEntitySummary {
        return NamedEntitySummary(
            id = id,
            name = name,
            subtitle = subtitle,
            description = description,
            imageUrl = if (includeAuthorImage) {
                imagePath?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    ?: audiobookshelfApi.buildAuthorImageUrl(baseUrl, id, authToken)
            } else {
                imagePath?.let { audiobookshelfApi.buildImagePathUrl(baseUrl, it, authToken) }
            }
        )
    }

    private fun AudiobookshelfBookDetailDto.toModel(
        baseUrl: String,
        authToken: String,
        bookmarks: List<BookBookmark>
    ): BookDetail {
        val summary = BookSummary(
            id = id,
            libraryId = libraryId,
            title = title,
            authorName = authorName,
            narratorName = narratorName,
            narratorNames = narratorNames,
            durationSeconds = durationSeconds,
            coverUrl = audiobookshelfApi.buildCoverUrl(baseUrl, id, authToken),
            seriesName = seriesName,
            seriesNames = seriesNames,
            seriesIds = seriesIds,
            seriesSequence = seriesSequence,
            genres = genres,
            publishedYear = publishedYear
        )
        return BookDetail(
            book = summary,
            description = description,
            publishedYear = publishedYear,
            sizeBytes = sizeBytes,
            chapters = chapters.map {
                BookChapter(
                    title = it.title,
                    startSeconds = it.startSeconds,
                    endSeconds = it.endSeconds
                )
            },
            bookmarks = bookmarks
        )
    }

    private fun AudiobookshelfBookDetailDto.toBookSummary(
        baseUrl: String,
        authToken: String
    ): BookSummary {
        return BookSummary(
            id = id,
            libraryId = libraryId,
            title = title,
            authorName = authorName,
            narratorName = narratorName,
            narratorNames = narratorNames,
            durationSeconds = durationSeconds,
            coverUrl = audiobookshelfApi.buildCoverUrl(baseUrl, id, authToken),
            seriesName = seriesName,
            seriesNames = seriesNames,
            seriesIds = seriesIds,
            seriesSequence = seriesSequence,
            genres = genres,
            publishedYear = publishedYear
        )
    }

    private fun AudiobookshelfBookmarkDto.toModel(): BookBookmark {
        return BookBookmark(
            id = id,
            libraryItemId = libraryItemId,
            title = title,
            timeSeconds = timeSeconds,
            createdAtMs = createdAtMs
        )
    }

    private fun String.matchesLibraryItemId(targetItemId: String): Boolean {
        val normalizedSource = trim()
        val normalizedTarget = targetItemId.trim()
        if (normalizedSource.isBlank() || normalizedTarget.isBlank()) return false
        return normalizedSource.equals(normalizedTarget, ignoreCase = true) ||
            normalizedSource.endsWith(normalizedTarget, ignoreCase = true) ||
            normalizedTarget.endsWith(normalizedSource, ignoreCase = true)
    }

    private suspend fun isPendingLibraryRecoveryStillCurrent(
        activeServerId: String,
        activeLibraryId: String?
    ): Boolean {
        val currentSession = sessionPreferences.state.first()
        return currentSession.activeServerId == activeServerId &&
            currentSession.activeLibraryId == activeLibraryId &&
            currentSession.requiresLibrarySelection
    }
}

internal fun matchesCachedHomeFeedSelection(
    activeServerId: String,
    activeLibraryId: String,
    cachedServerId: String?,
    cachedLibraryId: String
): Boolean {
    if (cachedServerId.isNullOrBlank()) return false
    return cachedServerId == activeServerId && cachedLibraryId == activeLibraryId
}
