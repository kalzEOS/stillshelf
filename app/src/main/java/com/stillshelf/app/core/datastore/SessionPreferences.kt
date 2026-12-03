package com.stillshelf.app.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.stillshelf.app.core.model.BackendProvider
import com.stillshelf.app.core.model.AppThemePreset
import com.stillshelf.app.core.model.AppThemeSelection
import com.stillshelf.app.core.model.NAVIDROME_EQUALIZER_MAX_DB
import com.stillshelf.app.core.model.NAVIDROME_EQUALIZER_MIN_DB
import com.stillshelf.app.core.model.NavidromeServer
import com.stillshelf.app.core.model.NavidromeEqualizerProfile
import com.stillshelf.app.core.model.NavidromeLyricsSource
import com.stillshelf.app.core.model.NavidromeCacheSizeOption
import com.stillshelf.app.core.model.NavidromeTrack
import com.stillshelf.app.core.model.NavidromeContinuousPlaybackMode
import com.stillshelf.app.core.model.flatNavidromeEqualizerBandLevels
import com.stillshelf.app.core.model.ServerConnectionMode
import com.stillshelf.app.core.model.ServerEndpointSwitchingConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import org.json.JSONArray
import org.json.JSONObject

private const val DEFAULT_NAVIDROME_LYRICS_SOURCE_ID = "default-lrclib"
private const val MAX_SYNCED_PLAYBACK_CHECKPOINTS = 200

@Singleton
class SessionPreferences @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val activeServerIdKey = stringPreferencesKey("active_server_id")
    private val activeLibraryIdKey = stringPreferencesKey("active_library_id")
    private val selectedBackendKey = stringPreferencesKey("selected_backend")
    private val navidromeServersPayloadKey = stringPreferencesKey("navidrome_servers_payload")
    private val navidromeLyricsSourcesPayloadKey = stringPreferencesKey("navidrome_lyrics_sources_payload")
    private val activeNavidromeLyricsSourceIdKey = stringPreferencesKey("active_navidrome_lyrics_source_id")
    private val navidromeLyricsSourcesSeededKey = booleanPreferencesKey("navidrome_lyrics_sources_seeded")
    private val navidromeDirectEqualizerGainMigratedKey = booleanPreferencesKey("navidrome_direct_equalizer_gain_migrated")
    private val navidromeLegacySessionMigratedKey = booleanPreferencesKey("navidrome_legacy_session_migrated")
    private val activeNavidromeServerIdKey = stringPreferencesKey("active_navidrome_server_id")
    private val navidromeActiveLibraryIdsKey = stringPreferencesKey("navidrome_active_library_ids")
    private val navidromeServerNameKey = stringPreferencesKey("navidrome_server_name")
    private val navidromeBaseUrlKey = stringPreferencesKey("navidrome_base_url")
    private val navidromeUsernameKey = stringPreferencesKey("navidrome_username")
    private val navidromeHiddenBrowseSectionsKey = stringPreferencesKey("navidrome_hidden_browse_sections")
    private val navidromeHiddenHomeSectionsKey = stringPreferencesKey("navidrome_hidden_home_sections")
    private val navidromeBrowseSectionOrderKey = stringPreferencesKey("navidrome_browse_section_order")
    private val navidromeHomeSectionOrderKey = stringPreferencesKey("navidrome_home_section_order")
    private val navidromeArtistLayoutModeKey = stringPreferencesKey("navidrome_artist_layout_mode")
    private val navidromeArtistSortKey = stringPreferencesKey("navidrome_artist_sort")
    private val navidromeAlbumLayoutModeKey = stringPreferencesKey("navidrome_album_layout_mode")
    private val navidromeDownloadedLayoutModeKey = stringPreferencesKey("navidrome_downloaded_layout_mode")
    private val navidromeSongSortKey = stringPreferencesKey("navidrome_song_sort")
    private val navidromePlaylistSortKey = stringPreferencesKey("navidrome_playlist_sort")
    private val navidromeFavoriteTracksPayloadKey = stringPreferencesKey("navidrome_favorite_tracks_payload")
    private val navidromeEqualizerEnabledKey = booleanPreferencesKey("navidrome_equalizer_enabled")
    private val navidromeEqualizerActiveProfileIdKey = stringPreferencesKey("navidrome_equalizer_active_profile_id")
    private val navidromeEqualizerProfilesKey = stringPreferencesKey("navidrome_equalizer_profiles")
    private val navidromeEqualizerPreampLevelKey = floatPreferencesKey("navidrome_equalizer_preamp_level")
    private val navidromeThemeModeKey = stringPreferencesKey("navidrome_theme_mode")
    private val navidromeMaterialDesignEnabledKey = booleanPreferencesKey("navidrome_material_design_enabled")
    private val navidromeImmersivePlayerEnabledKey = booleanPreferencesKey("navidrome_immersive_player_enabled")
    private val navidromeKeepScreenOnForLyricsKey = booleanPreferencesKey("navidrome_keep_screen_on_for_lyrics")
    private val navidromeContinuousPlaybackEnabledKey = booleanPreferencesKey("navidrome_continuous_playback_enabled")
    private val navidromeContinuousPlaybackModeKey = stringPreferencesKey("navidrome_continuous_playback_mode")
    private val cachedNavidromeHomeSessionKey = stringPreferencesKey("cached_navidrome_home_session")
    private val cachedNavidromeHomePayloadKey = stringPreferencesKey("cached_navidrome_home_payload")
    private val cachedNavidromeHomeSavedAtKey = longPreferencesKey("cached_navidrome_home_saved_at")
    private val cachedNavidromePlaybackSessionKey = stringPreferencesKey("cached_navidrome_playback_session_key")
    private val cachedNavidromePlaybackPayloadKey = stringPreferencesKey("cached_navidrome_playback_payload")
    private val cachedNavidromePlaybackSavedAtKey = longPreferencesKey("cached_navidrome_playback_saved_at")
    private val cachedNavidromeLyricsPayloadKey = stringPreferencesKey("cached_navidrome_lyrics_payload")
    private val requiresLibrarySelectionKey = booleanPreferencesKey("requires_library_selection")
    private val lastPlayedBookIdKey = stringPreferencesKey("last_played_book_id")
    private val hiddenBrowseSectionsKey = stringPreferencesKey("hidden_browse_sections")
    private val hiddenHomeSectionsKey = stringPreferencesKey("hidden_home_sections")
    private val browseSectionOrderKey = stringPreferencesKey("browse_section_order")
    private val homeSectionOrderKey = stringPreferencesKey("home_section_order")
    private val booksLayoutModeKey = stringPreferencesKey("books_layout_mode")
    private val booksStatusFilterKey = stringPreferencesKey("books_status_filter")
    private val booksSortKey = stringPreferencesKey("books_sort_key")
    private val booksCollapseSeriesKey = booleanPreferencesKey("books_collapse_series")
    private val authorLayoutModeKey = stringPreferencesKey("author_layout_mode")
    private val authorCollapseSeriesKey = booleanPreferencesKey("author_collapse_series")
    private val seriesBrowseGridModeKey = booleanPreferencesKey("series_browse_grid_mode")
    private val collectionsBrowseGridModeKey = booleanPreferencesKey("collections_browse_grid_mode")
    private val playlistsBrowseGridModeKey = booleanPreferencesKey("playlists_browse_grid_mode")
    private val seriesDetailListModeKey = booleanPreferencesKey("series_detail_list_mode")
    private val seriesDetailCollapseSubseriesKey = booleanPreferencesKey("series_detail_collapse_subseries")
    private val collectionDetailListModeKey = booleanPreferencesKey("collection_detail_list_mode")
    private val playlistDetailListModeKey = booleanPreferencesKey("playlist_detail_list_mode")
    private val downloadedListModeKey = booleanPreferencesKey("downloaded_list_mode")
    private val immersivePlayerEnabledKey = booleanPreferencesKey("immersive_player_enabled")
    private val appThemeModeKey = stringPreferencesKey("app_theme_mode")
    private val materialDesignEnabledKey = booleanPreferencesKey("material_design_enabled")
    private val appThemePresetKey = stringPreferencesKey("app_theme_preset")
    private val appThemeColorSourceKey = stringPreferencesKey("app_theme_color_source")
    private val navidromeThemePresetKey = stringPreferencesKey("navidrome_theme_preset")
    private val navidromeThemeColorSourceKey = stringPreferencesKey("navidrome_theme_color_source")
    private val appThemeCustomColorsKey = stringPreferencesKey("app_theme_custom_colors")
    private val navidromeThemeCustomColorsKey = stringPreferencesKey("navidrome_theme_custom_colors")
    private val appFrostStrengthKey = floatPreferencesKey("app_frost_strength")
    private val navidromeFrostStrengthKey = floatPreferencesKey("navidrome_frost_strength")
    private val appOpaqueFrostKey = booleanPreferencesKey("app_opaque_frost")
    private val navidromeOpaqueFrostKey = booleanPreferencesKey("navidrome_opaque_frost")
    private val navidromeFrostQueueSurfacesKey = booleanPreferencesKey("navidrome_frost_queue_surfaces")
    private val appFrostChapterSurfacesKey = booleanPreferencesKey("app_frost_chapter_surfaces")
    private val playerBottomToolsStyleKey = stringPreferencesKey("player_bottom_tools_style")
    private val skipForwardSecondsKey = intPreferencesKey("skip_forward_seconds")
    private val skipBackwardSecondsKey = intPreferencesKey("skip_backward_seconds")
    private val navidromeSkipForwardSecondsKey = intPreferencesKey("navidrome_skip_forward_seconds")
    private val navidromeSkipBackwardSecondsKey = intPreferencesKey("navidrome_skip_backward_seconds")
    private val softToneLevelKey = floatPreferencesKey("soft_tone_level")
    private val boostLevelKey = floatPreferencesKey("boost_level")
    private val lockScreenControlModeKey = stringPreferencesKey("lock_screen_control_mode")
    private val lastBookDetailTabKey = stringPreferencesKey("last_book_detail_tab")
    private val downloadedBookIdsKey = stringPreferencesKey("downloaded_book_ids")
    private val serverEndpointSwitchingConfigsKey = stringPreferencesKey("server_endpoint_switching_configs")
    private val cachedHomeFeedServerIdKey = stringPreferencesKey("cached_home_feed_server_id")
    private val cachedHomeFeedLibraryIdKey = stringPreferencesKey("cached_home_feed_library_id")
    private val cachedHomeFeedPayloadKey = stringPreferencesKey("cached_home_feed_payload")
    private val cachedHomeFeedSavedAtKey = longPreferencesKey("cached_home_feed_saved_at")
    private val lastLibrarySyncAtMsKey = longPreferencesKey("last_library_sync_at_ms")
    private val updateCheckOnStartupKey = booleanPreferencesKey("update_check_on_startup")
    private val updateIncludePrereleasesKey = booleanPreferencesKey("update_include_prereleases")
    private val diagnosticLoggingEnabledKey = booleanPreferencesKey("diagnostic_logging_enabled")
    private val pendingUpdateApkPathKey = stringPreferencesKey("pending_update_apk_path")
    private val pendingUpdateVersionNameKey = stringPreferencesKey("pending_update_version_name")
    private val acknowledgedUpgradeNoticeVersionKey = stringPreferencesKey("acknowledged_upgrade_notice_version")
    private val pendingFinishedRestoreSnapshotKey = stringPreferencesKey("pending_finished_restore_snapshot")
    private val playbackCheckpointSnapshotKey = stringPreferencesKey("playback_checkpoint_snapshot")
    private val pendingBookmarkCreatesKey = stringPreferencesKey("pending_bookmark_creates")
    private val recentSearchTermsKey = stringPreferencesKey("recent_search_terms")
    private val navidromeRecentSearchTermsKey = stringPreferencesKey("navidrome_recent_search_terms")
    private val navidromeCacheSizeLimitKey = stringPreferencesKey("navidrome_cache_size_limit")
    private val podcastLibraryIdsKey = stringPreferencesKey("podcast_library_ids")
    private val podcastLastPlayedByShowKey = stringPreferencesKey("podcast_last_played_by_show")
    private val podcastDownloadLocalKey = booleanPreferencesKey("podcast_download_local")
    private val podcastShowsLayoutModeKey = stringPreferencesKey("podcast_shows_layout_mode")
    private val podcastEpisodeStatusFilterKey = stringPreferencesKey("podcast_episode_status_filter")
    private val podcastEpisodeSortOrderKey = stringPreferencesKey("podcast_episode_sort_order")

    val state: Flow<SessionPreferenceState> = dataStore.data
        .map { prefs -> prefs.toSessionPreferenceState() }
        .shareIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            replay = 1
        )

    init {
        scope.launch {
            ensureDefaultNavidromeLyricsSourceSeeded()
            ensureNavidromeDirectEqualizerGainMigrated()
        }
    }

    suspend fun setActiveServerId(serverId: String?) {
        dataStore.edit { prefs ->
            if (serverId == null) {
                prefs.remove(activeServerIdKey)
            } else {
                prefs[activeServerIdKey] = serverId
            }
        }
    }

    suspend fun setActiveLibraryId(libraryId: String?) {
        dataStore.edit { prefs ->
            if (libraryId == null) {
                prefs.remove(activeLibraryIdKey)
            } else {
                prefs[activeLibraryIdKey] = libraryId
            }
        }
    }

    suspend fun setSelectedBackend(provider: BackendProvider?) {
        dataStore.edit { prefs ->
            if (provider == null) {
                prefs.remove(selectedBackendKey)
            } else {
                prefs[selectedBackendKey] = provider.storageValue
            }
        }
    }

    suspend fun setNavidromeServers(servers: List<NavidromeServer>) {
        dataStore.edit { prefs ->
            prefs[navidromeLegacySessionMigratedKey] = true
            if (servers.isEmpty()) {
                prefs.remove(navidromeServersPayloadKey)
            } else {
                prefs[navidromeServersPayloadKey] = encodeNavidromeServers(servers)
            }
        }
    }

    suspend fun isNavidromeLegacySessionMigrated(): Boolean {
        return dataStore.data.first()[navidromeLegacySessionMigratedKey] == true
    }

    suspend fun setNavidromeLegacySessionMigrated(migrated: Boolean) {
        dataStore.edit { prefs ->
            prefs[navidromeLegacySessionMigratedKey] = migrated
        }
    }

    suspend fun setNavidromeLyricsSources(sources: List<NavidromeLyricsSource>) {
        dataStore.edit { prefs ->
            if (sources.isEmpty()) {
                prefs.remove(navidromeLyricsSourcesPayloadKey)
            } else {
                prefs[navidromeLyricsSourcesPayloadKey] = encodeNavidromeLyricsSources(sources)
            }
        }
    }

    suspend fun setActiveNavidromeLyricsSourceId(sourceId: String?) {
        dataStore.edit { prefs ->
            if (sourceId.isNullOrBlank()) {
                prefs.remove(activeNavidromeLyricsSourceIdKey)
            } else {
                prefs[activeNavidromeLyricsSourceIdKey] = sourceId.trim()
            }
        }
    }

    suspend fun ensureDefaultNavidromeLyricsSourceSeeded() {
        dataStore.edit { prefs ->
            if (prefs[navidromeLyricsSourcesSeededKey] == true) return@edit

            val existingSources = parseNavidromeLyricsSources(prefs[navidromeLyricsSourcesPayloadKey])
            if (existingSources.isEmpty()) {
                val defaultSource = NavidromeLyricsSource(
                    id = DEFAULT_NAVIDROME_LYRICS_SOURCE_ID,
                    name = "LRCLIB",
                    baseUrl = "https://lrclib.net",
                    createdAt = 0L
                )
                prefs[navidromeLyricsSourcesPayloadKey] = encodeNavidromeLyricsSources(listOf(defaultSource))
                if (prefs[activeNavidromeLyricsSourceIdKey].isNullOrBlank()) {
                    prefs[activeNavidromeLyricsSourceIdKey] = defaultSource.id
                }
            }

            prefs[navidromeLyricsSourcesSeededKey] = true
        }
    }

    suspend fun ensureNavidromeDirectEqualizerGainMigrated() {
        dataStore.edit { prefs ->
            if (prefs[navidromeDirectEqualizerGainMigratedKey] == true) return@edit

            prefs.remove(navidromeEqualizerPreampLevelKey)
            prefs[navidromeDirectEqualizerGainMigratedKey] = true
        }
    }

    suspend fun setActiveNavidromeServerId(serverId: String?) {
        dataStore.edit { prefs ->
            if (serverId.isNullOrBlank()) {
                prefs.remove(activeNavidromeServerIdKey)
            } else {
                prefs[activeNavidromeServerIdKey] = serverId.trim()
            }
        }
    }

    suspend fun setActiveNavidromeLibraryId(serverId: String, libraryId: String?) {
        val normalizedServerId = serverId.trim()
        if (normalizedServerId.isBlank()) return
        dataStore.edit { prefs ->
            val current = parseStringMap(prefs[navidromeActiveLibraryIdsKey]).toMutableMap()
            val normalizedLibraryId = libraryId?.trim().orEmpty()
            if (normalizedLibraryId.isBlank()) {
                current.remove(normalizedServerId)
            } else {
                current[normalizedServerId] = normalizedLibraryId
            }
            if (current.isEmpty()) {
                prefs.remove(navidromeActiveLibraryIdsKey)
            } else {
                prefs[navidromeActiveLibraryIdsKey] = encodeStringMap(current)
            }
        }
    }

    suspend fun removeActiveNavidromeLibraryId(serverId: String) {
        val normalizedServerId = serverId.trim()
        if (normalizedServerId.isBlank()) return
        dataStore.edit { prefs ->
            val current = parseStringMap(prefs[navidromeActiveLibraryIdsKey]).toMutableMap()
            current.remove(normalizedServerId)
            if (current.isEmpty()) {
                prefs.remove(navidromeActiveLibraryIdsKey)
            } else {
                prefs[navidromeActiveLibraryIdsKey] = encodeStringMap(current)
            }
        }
    }

    suspend fun setPodcastLibraryId(serverId: String, libraryId: String?) {
        val normalizedServerId = serverId.trim()
        if (normalizedServerId.isBlank()) return
        dataStore.edit { prefs ->
            val current = parseStringMap(prefs[podcastLibraryIdsKey]).toMutableMap()
            val normalizedLibraryId = libraryId?.trim().orEmpty()
            if (normalizedLibraryId.isBlank()) {
                current.remove(normalizedServerId)
            } else {
                current[normalizedServerId] = normalizedLibraryId
            }
            if (current.isEmpty()) {
                prefs.remove(podcastLibraryIdsKey)
            } else {
                prefs[podcastLibraryIdsKey] = encodeStringMap(current)
            }
        }
    }

    fun getPodcastLibraryIds(): Flow<Map<String, String>> =
        dataStore.data.map { prefs -> parseStringMap(prefs[podcastLibraryIdsKey]) }

    suspend fun setPodcastLastPlayedEpisode(showId: String, episodeId: String) {
        val normalizedShowId = showId.trim()
        val normalizedEpisodeId = episodeId.trim()
        if (normalizedShowId.isBlank() || normalizedEpisodeId.isBlank()) return
        dataStore.edit { prefs ->
            val current = parseStringMap(prefs[podcastLastPlayedByShowKey]).toMutableMap()
            current[normalizedShowId] = normalizedEpisodeId
            prefs[podcastLastPlayedByShowKey] = encodeStringMap(current)
        }
    }

    suspend fun setPodcastDownloadLocal(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[podcastDownloadLocalKey] = enabled }
    }

    suspend fun setPodcastShowsLayoutMode(layoutMode: String) {
        dataStore.edit { prefs ->
            if (layoutMode.isBlank()) {
                prefs.remove(podcastShowsLayoutModeKey)
            } else {
                prefs[podcastShowsLayoutModeKey] = layoutMode
            }
        }
    }

    suspend fun setPodcastEpisodeStatusFilter(filter: String) {
        dataStore.edit { prefs ->
            if (filter.isBlank()) {
                prefs.remove(podcastEpisodeStatusFilterKey)
            } else {
                prefs[podcastEpisodeStatusFilterKey] = filter
            }
        }
    }

    suspend fun setPodcastEpisodeSortOrder(sortOrder: String) {
        dataStore.edit { prefs ->
            if (sortOrder.isBlank()) {
                prefs.remove(podcastEpisodeSortOrderKey)
            } else {
                prefs[podcastEpisodeSortOrderKey] = sortOrder
            }
        }
    }

    suspend fun setNavidromeSession(serverName: String?, baseUrl: String, username: String) {
        dataStore.edit { prefs ->
            serverName?.trim()?.takeIf { it.isNotBlank() }?.let {
                prefs[navidromeServerNameKey] = it
            } ?: prefs.remove(navidromeServerNameKey)
            prefs[navidromeBaseUrlKey] = baseUrl.trim().removeSuffix("/")
            prefs[navidromeUsernameKey] = username.trim()
        }
    }

    suspend fun clearNavidromeSession() {
        dataStore.edit { prefs ->
            prefs.remove(navidromeServerNameKey)
            prefs.remove(navidromeBaseUrlKey)
            prefs.remove(navidromeUsernameKey)
        }
    }

    suspend fun getCachedNavidromeHome(): CachedNavidromeHomePayload? {
        val prefs = dataStore.data.first()
        val sessionKey = prefs[cachedNavidromeHomeSessionKey] ?: return null
        val payload = prefs[cachedNavidromeHomePayloadKey] ?: return null
        val savedAtMs = prefs[cachedNavidromeHomeSavedAtKey] ?: 0L
        return CachedNavidromeHomePayload(
            sessionKey = sessionKey,
            payload = payload,
            savedAtMs = savedAtMs
        )
    }

    suspend fun setCachedNavidromeHome(
        sessionKey: String,
        payload: String,
        savedAtMs: Long
    ) {
        dataStore.edit { prefs ->
            prefs[cachedNavidromeHomeSessionKey] = sessionKey
            prefs[cachedNavidromeHomePayloadKey] = payload
            prefs[cachedNavidromeHomeSavedAtKey] = savedAtMs
        }
    }

    suspend fun clearCachedNavidromeHome() {
        dataStore.edit { prefs ->
            prefs.remove(cachedNavidromeHomeSessionKey)
            prefs.remove(cachedNavidromeHomePayloadKey)
            prefs.remove(cachedNavidromeHomeSavedAtKey)
        }
    }

    suspend fun getCachedNavidromePlayback(): CachedNavidromePlaybackSnapshot? {
        val prefs = dataStore.data.first()
        val payload = prefs[cachedNavidromePlaybackPayloadKey] ?: return null
        val savedAtMs = prefs[cachedNavidromePlaybackSavedAtKey] ?: 0L
        val sessionKey = prefs[cachedNavidromePlaybackSessionKey]
        return CachedNavidromePlaybackSnapshot(
            sessionKey = sessionKey,
            payload = payload,
            savedAtMs = savedAtMs
        )
    }

    suspend fun setCachedNavidromePlayback(sessionKey: String?, payload: String, savedAtMs: Long) {
        dataStore.edit { prefs ->
            if (sessionKey.isNullOrBlank()) {
                prefs.remove(cachedNavidromePlaybackSessionKey)
            } else {
                prefs[cachedNavidromePlaybackSessionKey] = sessionKey
            }
            prefs[cachedNavidromePlaybackPayloadKey] = payload
            prefs[cachedNavidromePlaybackSavedAtKey] = savedAtMs
        }
    }

    suspend fun clearCachedNavidromePlayback() {
        dataStore.edit { prefs ->
            prefs.remove(cachedNavidromePlaybackSessionKey)
            prefs.remove(cachedNavidromePlaybackPayloadKey)
            prefs.remove(cachedNavidromePlaybackSavedAtKey)
        }
    }

    suspend fun getCachedNavidromeLyrics(cacheKey: String): CachedNavidromeLyricsPayload? {
        val normalizedCacheKey = cacheKey.trim()
        if (normalizedCacheKey.isBlank()) return null
        val prefs = dataStore.data.first()
        val entries = parseCachedNavidromeLyricsEntries(prefs[cachedNavidromeLyricsPayloadKey])
        return entries[normalizedCacheKey]
    }

    suspend fun setCachedNavidromeLyrics(cacheKey: String, payload: String, savedAtMs: Long) {
        val normalizedCacheKey = cacheKey.trim()
        if (normalizedCacheKey.isBlank() || payload.isBlank()) return
        dataStore.edit { prefs ->
            val current = parseCachedNavidromeLyricsEntries(prefs[cachedNavidromeLyricsPayloadKey]).toMutableMap()
            current[normalizedCacheKey] = CachedNavidromeLyricsPayload(
                cacheKey = normalizedCacheKey,
                payload = payload,
                savedAtMs = savedAtMs
            )
            prefs[cachedNavidromeLyricsPayloadKey] = encodeCachedNavidromeLyricsEntries(current)
        }
    }

    suspend fun clearCachedNavidromeLyrics(cacheKey: String? = null) {
        val normalizedCacheKey = cacheKey?.trim()
        dataStore.edit { prefs ->
            if (normalizedCacheKey.isNullOrBlank()) {
                prefs.remove(cachedNavidromeLyricsPayloadKey)
                return@edit
            }
            val current = parseCachedNavidromeLyricsEntries(prefs[cachedNavidromeLyricsPayloadKey]).toMutableMap()
            current.remove(normalizedCacheKey)
            if (current.isEmpty()) {
                prefs.remove(cachedNavidromeLyricsPayloadKey)
            } else {
                prefs[cachedNavidromeLyricsPayloadKey] = encodeCachedNavidromeLyricsEntries(current)
            }
        }
    }

    suspend fun clearCachedNavidromeLyricsByPrefix(cacheKeyPrefix: String) {
        val normalizedPrefix = cacheKeyPrefix.trim()
        if (normalizedPrefix.isBlank()) return
        dataStore.edit { prefs ->
            val current = parseCachedNavidromeLyricsEntries(prefs[cachedNavidromeLyricsPayloadKey])
            val remaining = removeCachedNavidromeLyricsEntriesByPrefix(
                values = current,
                cacheKeyPrefix = normalizedPrefix
            )
            if (remaining.isEmpty()) {
                prefs.remove(cachedNavidromeLyricsPayloadKey)
            } else {
                prefs[cachedNavidromeLyricsPayloadKey] = encodeCachedNavidromeLyricsEntries(remaining)
            }
        }
    }

    fun observeCachedNavidromeLyricsSizeBytes(): Flow<Long> {
        return dataStore.data.map { prefs ->
            calculateCachedNavidromeLyricsSizeBytes(prefs[cachedNavidromeLyricsPayloadKey])
        }
    }

    suspend fun getCachedNavidromeLyricsSizeBytes(): Long {
        val prefs = dataStore.data.first()
        return calculateCachedNavidromeLyricsSizeBytes(prefs[cachedNavidromeLyricsPayloadKey])
    }

    suspend fun setNavidromeHiddenBrowseSectionIds(ids: Set<String>) {
        dataStore.edit { prefs ->
            if (ids.isEmpty()) {
                prefs.remove(navidromeHiddenBrowseSectionsKey)
            } else {
                prefs[navidromeHiddenBrowseSectionsKey] = ids.sorted().joinToString(",")
            }
        }
    }

    suspend fun setNavidromeHiddenHomeSectionIds(ids: Set<String>) {
        dataStore.edit { prefs ->
            if (ids.isEmpty()) {
                prefs.remove(navidromeHiddenHomeSectionsKey)
            } else {
                prefs[navidromeHiddenHomeSectionsKey] = ids.sorted().joinToString(",")
            }
        }
    }

    suspend fun setNavidromeBrowseSectionOrder(ids: List<String>) {
        dataStore.edit { prefs ->
            if (ids.isEmpty()) {
                prefs.remove(navidromeBrowseSectionOrderKey)
            } else {
                prefs[navidromeBrowseSectionOrderKey] = ids.joinToString(",")
            }
        }
    }

    suspend fun setNavidromeHomeSectionOrder(ids: List<String>) {
        dataStore.edit { prefs ->
            if (ids.isEmpty()) {
                prefs.remove(navidromeHomeSectionOrderKey)
            } else {
                prefs[navidromeHomeSectionOrderKey] = ids.joinToString(",")
            }
        }
    }

    suspend fun setNavidromeArtistLayoutMode(mode: String) {
        dataStore.edit { prefs ->
            if (mode.isBlank()) {
                prefs.remove(navidromeArtistLayoutModeKey)
            } else {
                prefs[navidromeArtistLayoutModeKey] = mode
            }
        }
    }

    suspend fun setNavidromeArtistSort(mode: String) {
        dataStore.edit { prefs ->
            if (mode.isBlank()) {
                prefs.remove(navidromeArtistSortKey)
            } else {
                prefs[navidromeArtistSortKey] = mode
            }
        }
    }

    suspend fun setNavidromeAlbumLayoutMode(mode: String) {
        dataStore.edit { prefs ->
            if (mode.isBlank()) {
                prefs.remove(navidromeAlbumLayoutModeKey)
            } else {
                prefs[navidromeAlbumLayoutModeKey] = mode
            }
        }
    }

    suspend fun setNavidromeDownloadedLayoutMode(mode: String) {
        dataStore.edit { prefs ->
            if (mode.isBlank()) {
                prefs.remove(navidromeDownloadedLayoutModeKey)
            } else {
                prefs[navidromeDownloadedLayoutModeKey] = mode
            }
        }
    }

    suspend fun setNavidromeSongSort(mode: String) {
        dataStore.edit { prefs ->
            if (mode.isBlank()) {
                prefs.remove(navidromeSongSortKey)
            } else {
                prefs[navidromeSongSortKey] = mode
            }
        }
    }

    suspend fun setNavidromePlaylistSort(mode: String) {
        dataStore.edit { prefs ->
            if (mode.isBlank()) {
                prefs.remove(navidromePlaylistSortKey)
            } else {
                prefs[navidromePlaylistSortKey] = mode
            }
        }
    }

    suspend fun toggleNavidromeFavoriteTrack(sessionKey: String, track: NavidromeTrack): Boolean {
        val normalizedSessionKey = sessionKey.trim()
        val normalizedTrackId = track.id.trim()
        if (normalizedSessionKey.isBlank() || normalizedTrackId.isBlank()) return false
        var nowFavorite = false
        dataStore.edit { prefs ->
            val current = parseNavidromeFavoriteTracksBySession(
                prefs[navidromeFavoriteTracksPayloadKey]
            ).toMutableMap()
            val updatedTracks = current[normalizedSessionKey].orEmpty()
                .filterNot { it.id == normalizedTrackId }
                .toMutableList()
            nowFavorite = updatedTracks.size == current[normalizedSessionKey].orEmpty().size
            if (nowFavorite) {
                updatedTracks.add(0, track.copy(id = normalizedTrackId))
            }
            if (updatedTracks.isEmpty()) {
                current.remove(normalizedSessionKey)
            } else {
                current[normalizedSessionKey] = updatedTracks
            }
            if (current.isEmpty()) {
                prefs.remove(navidromeFavoriteTracksPayloadKey)
            } else {
                prefs[navidromeFavoriteTracksPayloadKey] = encodeNavidromeFavoriteTracksBySession(current)
            }
        }
        return nowFavorite
    }

    suspend fun removeNavidromeFavoriteTrack(sessionKey: String, trackId: String) {
        val normalizedSessionKey = sessionKey.trim()
        val normalizedTrackId = trackId.trim()
        if (normalizedSessionKey.isBlank() || normalizedTrackId.isBlank()) return
        dataStore.edit { prefs ->
            val current = parseNavidromeFavoriteTracksBySession(
                prefs[navidromeFavoriteTracksPayloadKey]
            ).toMutableMap()
            val updatedTracks = current[normalizedSessionKey].orEmpty()
                .filterNot { it.id == normalizedTrackId }
            if (updatedTracks.isEmpty()) {
                current.remove(normalizedSessionKey)
            } else {
                current[normalizedSessionKey] = updatedTracks
            }
            if (current.isEmpty()) {
                prefs.remove(navidromeFavoriteTracksPayloadKey)
            } else {
                prefs[navidromeFavoriteTracksPayloadKey] = encodeNavidromeFavoriteTracksBySession(current)
            }
        }
    }

    suspend fun clearNavidromeFavoriteTracks(sessionKey: String) {
        val normalizedSessionKey = sessionKey.trim()
        if (normalizedSessionKey.isBlank()) return
        dataStore.edit { prefs ->
            val current = parseNavidromeFavoriteTracksBySession(
                prefs[navidromeFavoriteTracksPayloadKey]
            ).toMutableMap()
            current.remove(normalizedSessionKey)
            if (current.isEmpty()) {
                prefs.remove(navidromeFavoriteTracksPayloadKey)
            } else {
                prefs[navidromeFavoriteTracksPayloadKey] = encodeNavidromeFavoriteTracksBySession(current)
            }
        }
    }

    suspend fun setNavidromeThemeMode(mode: String) {
        dataStore.edit { prefs ->
            if (mode.isBlank()) {
                prefs.remove(navidromeThemeModeKey)
            } else {
                prefs[navidromeThemeModeKey] = mode
            }
        }
    }

    suspend fun setNavidromeMaterialDesignEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[navidromeMaterialDesignEnabledKey] = enabled
            val selection = AppThemeSelection.legacy(enabled)
            prefs[navidromeThemePresetKey] = selection.preset.key
            prefs[navidromeThemeColorSourceKey] = selection.colorSource.key
        }
    }

    suspend fun setNavidromeImmersivePlayerEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[navidromeImmersivePlayerEnabledKey] = enabled
        }
    }

    suspend fun setNavidromeKeepScreenOnForLyrics(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[navidromeKeepScreenOnForLyricsKey] = enabled
        }
    }

    suspend fun setNavidromeContinuousPlaybackEnabled(enabled: Boolean) {
        dataStore.edit { it[navidromeContinuousPlaybackEnabledKey] = enabled }
    }

    suspend fun setNavidromeContinuousPlaybackMode(mode: NavidromeContinuousPlaybackMode) {
        dataStore.edit { it[navidromeContinuousPlaybackModeKey] = mode.key }
    }

    suspend fun setNavidromeEqualizerEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[navidromeEqualizerEnabledKey] = enabled
        }
    }

    suspend fun setNavidromeEqualizerActiveProfileId(profileId: String?) {
        dataStore.edit { prefs ->
            if (profileId.isNullOrBlank()) {
                prefs.remove(navidromeEqualizerActiveProfileIdKey)
            } else {
                prefs[navidromeEqualizerActiveProfileIdKey] = profileId.trim()
            }
        }
    }

    suspend fun setNavidromeEqualizerProfiles(profiles: List<NavidromeEqualizerProfile>) {
        dataStore.edit { prefs ->
            if (profiles.isEmpty()) {
                prefs.remove(navidromeEqualizerProfilesKey)
            } else {
                prefs[navidromeEqualizerProfilesKey] = encodeNavidromeEqualizerProfiles(profiles)
            }

            val activeId = prefs[navidromeEqualizerActiveProfileIdKey]
            if (!activeId.isNullOrBlank() && profiles.none { it.id == activeId }) {
                prefs.remove(navidromeEqualizerActiveProfileIdKey)
            }
        }
    }

    suspend fun setNavidromeEqualizerPreampLevel(level: Float) {
        dataStore.edit { prefs ->
            prefs[navidromeEqualizerPreampLevelKey] = level.coerceIn(0f, 1f)
        }
    }

    suspend fun setRequiresLibrarySelection(required: Boolean) {
        dataStore.edit { prefs ->
            prefs[requiresLibrarySelectionKey] = required
        }
    }

    suspend fun setActiveSelectionState(
        serverId: String?,
        libraryId: String?,
        requiresLibrarySelection: Boolean
    ) {
        dataStore.edit { prefs ->
            if (serverId == null) {
                prefs.remove(activeServerIdKey)
            } else {
                prefs[activeServerIdKey] = serverId
            }
            if (libraryId == null) {
                prefs.remove(activeLibraryIdKey)
            } else {
                prefs[activeLibraryIdKey] = libraryId
            }
            prefs[requiresLibrarySelectionKey] = requiresLibrarySelection
        }
    }

    suspend fun setActiveSelection(serverId: String?, libraryId: String?) {
        dataStore.edit { prefs ->
            if (serverId == null) {
                prefs.remove(activeServerIdKey)
            } else {
                prefs[activeServerIdKey] = serverId
            }
            if (libraryId == null) {
                prefs.remove(activeLibraryIdKey)
            } else {
                prefs[activeLibraryIdKey] = libraryId
            }
        }
    }

    suspend fun setLastPlayedBookId(bookId: String?) {
        dataStore.edit { prefs ->
            if (bookId.isNullOrBlank()) {
                prefs.remove(lastPlayedBookIdKey)
            } else {
                prefs[lastPlayedBookIdKey] = bookId
            }
        }
    }

    suspend fun setHiddenBrowseSectionIds(ids: Set<String>) {
        dataStore.edit { prefs ->
            if (ids.isEmpty()) {
                prefs.remove(hiddenBrowseSectionsKey)
            } else {
                prefs[hiddenBrowseSectionsKey] = ids.sorted().joinToString(",")
            }
        }
    }

    suspend fun setHiddenHomeSectionIds(ids: Set<String>) {
        dataStore.edit { prefs ->
            if (ids.isEmpty()) {
                prefs.remove(hiddenHomeSectionsKey)
            } else {
                prefs[hiddenHomeSectionsKey] = ids.sorted().joinToString(",")
            }
        }
    }

    suspend fun setBrowseSectionOrder(ids: List<String>) {
        dataStore.edit { prefs ->
            if (ids.isEmpty()) {
                prefs.remove(browseSectionOrderKey)
            } else {
                prefs[browseSectionOrderKey] = ids.joinToString(",")
            }
        }
    }

    suspend fun setHomeSectionOrder(ids: List<String>) {
        dataStore.edit { prefs ->
            if (ids.isEmpty()) {
                prefs.remove(homeSectionOrderKey)
            } else {
                prefs[homeSectionOrderKey] = ids.joinToString(",")
            }
        }
    }

    suspend fun setBooksLayoutMode(mode: String) {
        dataStore.edit { prefs ->
            if (mode.isBlank()) {
                prefs.remove(booksLayoutModeKey)
            } else {
                prefs[booksLayoutModeKey] = mode
            }
        }
    }

    suspend fun setBooksStatusFilter(filter: String) {
        dataStore.edit { prefs ->
            if (filter.isBlank()) {
                prefs.remove(booksStatusFilterKey)
            } else {
                prefs[booksStatusFilterKey] = filter
            }
        }
    }

    suspend fun setBooksSortKey(sortKey: String) {
        dataStore.edit { prefs ->
            if (sortKey.isBlank()) {
                prefs.remove(booksSortKey)
            } else {
                prefs[booksSortKey] = sortKey
            }
        }
    }

    suspend fun setBooksCollapseSeries(collapse: Boolean) {
        dataStore.edit { prefs ->
            prefs[booksCollapseSeriesKey] = collapse
        }
    }

    suspend fun setAuthorLayoutMode(mode: String) {
        dataStore.edit { prefs ->
            if (mode.isBlank()) {
                prefs.remove(authorLayoutModeKey)
            } else {
                prefs[authorLayoutModeKey] = mode
            }
        }
    }

    suspend fun setAuthorCollapseSeries(collapse: Boolean) {
        dataStore.edit { prefs ->
            prefs[authorCollapseSeriesKey] = collapse
        }
    }

    suspend fun setSeriesBrowseGridMode(gridMode: Boolean) {
        dataStore.edit { prefs ->
            prefs[seriesBrowseGridModeKey] = gridMode
        }
    }

    suspend fun setCollectionsBrowseGridMode(gridMode: Boolean) {
        dataStore.edit { prefs ->
            prefs[collectionsBrowseGridModeKey] = gridMode
        }
    }

    suspend fun setPlaylistsBrowseGridMode(gridMode: Boolean) {
        dataStore.edit { prefs ->
            prefs[playlistsBrowseGridModeKey] = gridMode
        }
    }

    suspend fun setSeriesDetailListMode(listMode: Boolean) {
        dataStore.edit { prefs ->
            prefs[seriesDetailListModeKey] = listMode
        }
    }

    suspend fun setSeriesDetailCollapseSubseries(collapse: Boolean) {
        dataStore.edit { prefs ->
            prefs[seriesDetailCollapseSubseriesKey] = collapse
        }
    }

    suspend fun setCollectionDetailListMode(listMode: Boolean) {
        dataStore.edit { prefs ->
            prefs[collectionDetailListModeKey] = listMode
        }
    }

    suspend fun setPlaylistDetailListMode(listMode: Boolean) {
        dataStore.edit { prefs ->
            prefs[playlistDetailListModeKey] = listMode
        }
    }

    suspend fun setDownloadedListMode(listMode: Boolean) {
        dataStore.edit { prefs ->
            prefs[downloadedListModeKey] = listMode
        }
    }

    suspend fun setImmersivePlayerEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[immersivePlayerEnabledKey] = enabled
        }
    }

    suspend fun setAppThemeMode(mode: String) {
        dataStore.edit { prefs ->
            if (mode.isBlank()) {
                prefs.remove(appThemeModeKey)
            } else {
                prefs[appThemeModeKey] = mode
            }
        }
    }

    suspend fun setMaterialDesignEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[materialDesignEnabledKey] = enabled
            val selection = AppThemeSelection.legacy(enabled)
            prefs[appThemePresetKey] = selection.preset.key
            prefs[appThemeColorSourceKey] = selection.colorSource.key
        }
    }

    suspend fun setThemeSelection(backend: BackendProvider, selection: AppThemeSelection) {
        updateThemeSelection(backend) { selection }
    }

    suspend fun updateThemeSelection(backend: BackendProvider, update: (AppThemeSelection) -> AppThemeSelection) {
        dataStore.edit { prefs ->
            val navidrome = backend == BackendProvider.NAVIDROME
            val presetKey = if (navidrome) navidromeThemePresetKey else appThemePresetKey
            val sourceKey = if (navidrome) navidromeThemeColorSourceKey else appThemeColorSourceKey
            val legacyKey = if (navidrome) navidromeMaterialDesignEnabledKey else materialDesignEnabledKey
            val customKey = if (navidrome) navidromeThemeCustomColorsKey else appThemeCustomColorsKey
            val frostKey = if (navidrome) navidromeFrostStrengthKey else appFrostStrengthKey
            val opaqueFrostKey = if (navidrome) navidromeOpaqueFrostKey else appOpaqueFrostKey
            val selection = update(AppThemeSelection.fromPreferences(
                prefs[presetKey], prefs[sourceKey], prefs[legacyKey] ?: false, prefs[customKey], prefs[frostKey],
                prefs[opaqueFrostKey] ?: false,
                prefs[if (navidrome) navidromeFrostQueueSurfacesKey else appFrostChapterSurfacesKey] ?: false
            ))
            prefs[if (navidrome) navidromeThemePresetKey else appThemePresetKey] = selection.preset.key
            prefs[if (navidrome) navidromeThemeColorSourceKey else appThemeColorSourceKey] = selection.colorSource.key
            prefs[customKey] = selection.customColors.toStorage()
            prefs[frostKey] = AppThemeSelection.normalizeFrostStrength(selection.frostStrength)
            prefs[opaqueFrostKey] = selection.opaqueFrost
            prefs[if (navidrome) navidromeFrostQueueSurfacesKey else appFrostChapterSurfacesKey] = selection.frostQueueSurfaces
            // Existing Settings controls still read the legacy style flag during staged migration.
            prefs[if (navidrome) navidromeMaterialDesignEnabledKey else materialDesignEnabledKey] =
                selection.preset == AppThemePreset.Material
        }
    }

    suspend fun setPlayerBottomToolsStyle(style: String) {
        dataStore.edit { prefs ->
            prefs[playerBottomToolsStyleKey] = style.ifBlank { "dock" }
        }
    }

    suspend fun setSkipForwardSeconds(seconds: Int) {
        dataStore.edit { prefs ->
            prefs[skipForwardSecondsKey] = seconds.coerceIn(5, 600)
        }
    }

    suspend fun setSkipBackwardSeconds(seconds: Int) {
        dataStore.edit { prefs ->
            prefs[skipBackwardSecondsKey] = seconds.coerceIn(5, 600)
        }
    }

    suspend fun setNavidromeSkipForwardSeconds(seconds: Int) {
        dataStore.edit { prefs ->
            prefs[navidromeSkipForwardSecondsKey] = seconds.coerceIn(10, 60)
        }
    }

    suspend fun setNavidromeSkipBackwardSeconds(seconds: Int) {
        dataStore.edit { prefs ->
            prefs[navidromeSkipBackwardSecondsKey] = seconds.coerceIn(10, 60)
        }
    }

    suspend fun setSoftToneLevel(level: Float) {
        dataStore.edit { prefs ->
            prefs[softToneLevelKey] = level.coerceIn(0f, 1f)
        }
    }

    suspend fun setBoostLevel(level: Float) {
        dataStore.edit { prefs ->
            prefs[boostLevelKey] = level.coerceIn(0f, 1f)
        }
    }

    suspend fun setLockScreenControlMode(mode: String) {
        dataStore.edit { prefs ->
            prefs[lockScreenControlModeKey] = mode.ifBlank { "skip" }
        }
    }

    suspend fun setLastBookDetailTab(tab: String) {
        dataStore.edit { prefs ->
            prefs[lastBookDetailTabKey] = tab.ifBlank { "About" }
        }
    }

    suspend fun setLastLibrarySyncAtMs(timestampMs: Long?) {
        dataStore.edit { prefs ->
            if (timestampMs == null) {
                prefs.remove(lastLibrarySyncAtMsKey)
            } else {
                prefs[lastLibrarySyncAtMsKey] = timestampMs.coerceAtLeast(0L)
            }
        }
    }

    suspend fun setUpdateCheckOnStartup(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[updateCheckOnStartupKey] = enabled
        }
    }

    suspend fun setUpdateIncludePrereleases(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[updateIncludePrereleasesKey] = enabled
        }
    }

    suspend fun setDiagnosticLoggingEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[diagnosticLoggingEnabledKey] = enabled
        }
    }

    suspend fun setPendingUpdateInstall(apkPath: String?, versionName: String?) {
        dataStore.edit { prefs ->
            if (apkPath.isNullOrBlank()) {
                prefs.remove(pendingUpdateApkPathKey)
            } else {
                prefs[pendingUpdateApkPathKey] = apkPath.trim()
            }
            if (versionName.isNullOrBlank()) {
                prefs.remove(pendingUpdateVersionNameKey)
            } else {
                prefs[pendingUpdateVersionNameKey] = versionName.trim()
            }
        }
    }

    suspend fun getAcknowledgedUpgradeNoticeVersion(): String? {
        val prefs = dataStore.data.first()
        return prefs[acknowledgedUpgradeNoticeVersionKey]
    }

    suspend fun setAcknowledgedUpgradeNoticeVersion(versionName: String?) {
        dataStore.edit { prefs ->
            if (versionName.isNullOrBlank()) {
                prefs.remove(acknowledgedUpgradeNoticeVersionKey)
            } else {
                prefs[acknowledgedUpgradeNoticeVersionKey] = versionName.trim()
            }
        }
    }

    suspend fun getPendingFinishedRestoreSnapshot(): PendingFinishedRestoreSnapshot? {
        val raw = dataStore.data.first()[pendingFinishedRestoreSnapshotKey] ?: return null
        return runCatching {
            val node = JSONObject(raw)
            PendingFinishedRestoreSnapshot(
                bookId = node.optString("bookId").trim(),
                currentTimeSeconds = node.optDouble("currentTimeSeconds").coerceAtLeast(0.0),
                durationSeconds = node.takeIf { it.has("durationSeconds") }
                    ?.optDouble("durationSeconds")
                    ?.takeIf { it > 0.0 },
                wasFinished = node.optBoolean("wasFinished"),
                progressPercent = node.takeIf { it.has("progressPercent") }
                    ?.optDouble("progressPercent")
                    ?.coerceIn(0.0, 1.0)
            ).takeIf { it.bookId.isNotBlank() }
        }.getOrNull()
    }

    suspend fun setPendingFinishedRestoreSnapshot(snapshot: PendingFinishedRestoreSnapshot?) {
        dataStore.edit { prefs ->
            if (snapshot == null || snapshot.bookId.isBlank()) {
                prefs.remove(pendingFinishedRestoreSnapshotKey)
            } else {
                val node = JSONObject()
                    .put("bookId", snapshot.bookId)
                    .put("currentTimeSeconds", snapshot.currentTimeSeconds.coerceAtLeast(0.0))
                    .put("wasFinished", snapshot.wasFinished)
                snapshot.durationSeconds?.takeIf { it > 0.0 }?.let { node.put("durationSeconds", it) }
                snapshot.progressPercent?.coerceIn(0.0, 1.0)?.let { node.put("progressPercent", it) }
                prefs[pendingFinishedRestoreSnapshotKey] = node.toString()
            }
        }
    }

    suspend fun getPlaybackCheckpoint(serverId: String?, bookId: String): PlaybackCheckpointSnapshot? {
        val normalizedBookId = bookId.trim()
        if (normalizedBookId.isBlank()) return null
        val normalizedServerId = serverId?.trim().takeIf { !it.isNullOrBlank() }
        return getPlaybackCheckpoints().firstOrNull { checkpoint ->
            checkpoint.bookId == normalizedBookId && checkpoint.serverId == normalizedServerId
        }
    }

    suspend fun getPendingPlaybackCheckpoints(): List<PlaybackCheckpointSnapshot> {
        return getPlaybackCheckpoints().filter { it.pendingSync }
    }

    suspend fun getPlaybackCheckpoints(): List<PlaybackCheckpointSnapshot> {
        val raw = dataStore.data.first()[playbackCheckpointSnapshotKey] ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val node = array.optJSONObject(index) ?: continue
                    val checkpoint = PlaybackCheckpointSnapshot(
                        serverId = node.optString("serverId").trim().takeIf { it.isNotBlank() },
                        bookId = node.optString("bookId").trim(),
                        currentTimeSeconds = node.optDouble("currentTimeSeconds").coerceAtLeast(0.0),
                        durationSeconds = node.takeIf { it.has("durationSeconds") }
                            ?.optDouble("durationSeconds")
                            ?.takeIf { it > 0.0 },
                        isFinished = node.optBoolean("isFinished"),
                        savedAtMs = node.optLong("savedAtMs").coerceAtLeast(0L),
                        pendingSync = node.optBoolean("pendingSync", true)
                    )
                    if (checkpoint.bookId.isNotBlank()) {
                        add(checkpoint)
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun setPlaybackCheckpoint(snapshot: PlaybackCheckpointSnapshot?) {
        dataStore.edit { prefs ->
            val current = parsePlaybackCheckpoints(prefs[playbackCheckpointSnapshotKey]).toMutableList()
            if (snapshot == null || snapshot.bookId.isBlank()) {
                if (current.isEmpty()) {
                    prefs.remove(playbackCheckpointSnapshotKey)
                } else {
                    prefs[playbackCheckpointSnapshotKey] = encodePlaybackCheckpoints(current)
                }
                return@edit
            }
            val normalizedServerId = snapshot.serverId?.trim().takeIf { !it.isNullOrBlank() }
            val normalizedBookId = snapshot.bookId.trim()
            val updated = current
                .filterNot { it.bookId == normalizedBookId && it.serverId == normalizedServerId }
                .toMutableList()
            updated.add(
                snapshot.copy(
                    serverId = normalizedServerId,
                    bookId = normalizedBookId
                )
            )
            prefs[playbackCheckpointSnapshotKey] = encodePlaybackCheckpoints(
                prunePlaybackCheckpoints(
                    values = updated,
                    pinnedBookIds = pinnedPlaybackCheckpointBookIds(prefs)
                )
            )
        }
    }

    suspend fun markPlaybackCheckpointSynced(serverId: String?, bookId: String, savedAtMs: Long? = null) {
        val normalizedBookId = bookId.trim()
        if (normalizedBookId.isBlank()) return
        val normalizedServerId = serverId?.trim().takeIf { !it.isNullOrBlank() }
        dataStore.edit { prefs ->
            val updated = parsePlaybackCheckpoints(prefs[playbackCheckpointSnapshotKey]).map { checkpoint ->
                val isTarget = checkpoint.bookId == normalizedBookId &&
                    checkpoint.serverId == normalizedServerId &&
                    (savedAtMs == null || checkpoint.savedAtMs == savedAtMs)
                if (isTarget) {
                    checkpoint.copy(pendingSync = false)
                } else {
                    checkpoint
                }
            }
            if (updated.isEmpty()) {
                prefs.remove(playbackCheckpointSnapshotKey)
            } else {
                prefs[playbackCheckpointSnapshotKey] = encodePlaybackCheckpoints(
                    prunePlaybackCheckpoints(
                        values = updated,
                        pinnedBookIds = pinnedPlaybackCheckpointBookIds(prefs)
                    )
                )
            }
        }
    }

    suspend fun clearPlaybackCheckpoint(serverId: String?, bookId: String) {
        val normalizedBookId = bookId.trim()
        if (normalizedBookId.isBlank()) return
        val normalizedServerId = serverId?.trim().takeIf { !it.isNullOrBlank() }
        dataStore.edit { prefs ->
            val updated = parsePlaybackCheckpoints(prefs[playbackCheckpointSnapshotKey])
                .filterNot { it.bookId == normalizedBookId && it.serverId == normalizedServerId }
            if (updated.isEmpty()) {
                prefs.remove(playbackCheckpointSnapshotKey)
            } else {
                prefs[playbackCheckpointSnapshotKey] = encodePlaybackCheckpoints(updated)
            }
        }
    }

    suspend fun getPendingBookmarkCreates(): List<PendingBookmarkCreateSnapshot> {
        val raw = dataStore.data.first()[pendingBookmarkCreatesKey] ?: return emptyList()
        return parsePendingBookmarkCreates(raw)
    }

    suspend fun addPendingBookmarkCreate(snapshot: PendingBookmarkCreateSnapshot) {
        dataStore.edit { prefs ->
            val updated = parsePendingBookmarkCreates(prefs[pendingBookmarkCreatesKey])
                .filterNot { existing -> existing.localBookmarkId == snapshot.localBookmarkId }
                .plus(snapshot)
            prefs[pendingBookmarkCreatesKey] = encodePendingBookmarkCreates(updated)
        }
    }

    suspend fun removePendingBookmarkCreate(localBookmarkId: String) {
        val normalized = localBookmarkId.trim()
        if (normalized.isBlank()) return
        dataStore.edit { prefs ->
            val updated = parsePendingBookmarkCreates(prefs[pendingBookmarkCreatesKey])
                .filterNot { snapshot -> snapshot.localBookmarkId == normalized }
            if (updated.isEmpty()) {
                prefs.remove(pendingBookmarkCreatesKey)
            } else {
                prefs[pendingBookmarkCreatesKey] = encodePendingBookmarkCreates(updated)
            }
        }
    }

    suspend fun setDownloadedBookIds(ids: Set<String>) {
        dataStore.edit { prefs ->
            if (ids.isEmpty()) {
                prefs.remove(downloadedBookIdsKey)
            } else {
                prefs[downloadedBookIdsKey] = ids.sorted().joinToString(",")
            }
        }
    }

    suspend fun setServerEndpointSwitchingConfig(
        serverId: String,
        config: ServerEndpointSwitchingConfig?
    ) {
        val normalizedServerId = serverId.trim()
        if (normalizedServerId.isBlank()) return
        dataStore.edit { prefs ->
            val current = parseServerEndpointSwitchingConfigs(
                prefs[serverEndpointSwitchingConfigsKey]
            ).toMutableMap()
            if (config == null || !config.enabled && config.lanBaseUrl.isNullOrBlank() && config.wanBaseUrl.isNullOrBlank()) {
                current.remove(normalizedServerId)
            } else {
                current[normalizedServerId] = config.copy(
                    lanBaseUrl = config.lanBaseUrl?.trim()?.takeIf { it.isNotBlank() },
                    wanBaseUrl = config.wanBaseUrl?.trim()?.takeIf { it.isNotBlank() }
                )
            }
            if (current.isEmpty()) {
                prefs.remove(serverEndpointSwitchingConfigsKey)
            } else {
                prefs[serverEndpointSwitchingConfigsKey] = encodeServerEndpointSwitchingConfigs(current)
            }
        }
    }

    suspend fun removeServerEndpointSwitchingConfig(serverId: String) {
        val normalizedServerId = serverId.trim()
        if (normalizedServerId.isBlank()) return
        dataStore.edit { prefs ->
            val current = parseServerEndpointSwitchingConfigs(
                prefs[serverEndpointSwitchingConfigsKey]
            ).toMutableMap()
            current.remove(normalizedServerId)
            if (current.isEmpty()) {
                prefs.remove(serverEndpointSwitchingConfigsKey)
            } else {
                prefs[serverEndpointSwitchingConfigsKey] = encodeServerEndpointSwitchingConfigs(current)
            }
        }
    }

    suspend fun toggleDownloadedBookId(bookId: String): Boolean {
        val trimmedId = bookId.trim()
        if (trimmedId.isEmpty()) return false
        var nowDownloaded = false
        dataStore.edit { prefs ->
            val current = parseCsv(prefs[downloadedBookIdsKey]).toMutableSet()
            if (current.contains(trimmedId)) {
                current.remove(trimmedId)
                nowDownloaded = false
            } else {
                current.add(trimmedId)
                nowDownloaded = true
            }
            if (current.isEmpty()) {
                prefs.remove(downloadedBookIdsKey)
            } else {
                prefs[downloadedBookIdsKey] = current.sorted().joinToString(",")
            }
        }
        return nowDownloaded
    }

    suspend fun getCachedHomeFeed(): CachedHomeFeedPayload? {
        val prefs = dataStore.data.first()
        val serverId = prefs[cachedHomeFeedServerIdKey]
        val libraryId = prefs[cachedHomeFeedLibraryIdKey] ?: return null
        val payload = prefs[cachedHomeFeedPayloadKey] ?: return null
        val savedAtMs = prefs[cachedHomeFeedSavedAtKey] ?: 0L
        return CachedHomeFeedPayload(
            serverId = serverId,
            libraryId = libraryId,
            payload = payload,
            savedAtMs = savedAtMs
        )
    }

    suspend fun setCachedHomeFeed(
        serverId: String,
        libraryId: String,
        payload: String,
        savedAtMs: Long
    ) {
        dataStore.edit { prefs ->
            prefs[cachedHomeFeedServerIdKey] = serverId
            prefs[cachedHomeFeedLibraryIdKey] = libraryId
            prefs[cachedHomeFeedPayloadKey] = payload
            prefs[cachedHomeFeedSavedAtKey] = savedAtMs
        }
    }

    suspend fun clearCachedHomeFeed() {
        dataStore.edit { prefs ->
            prefs.remove(cachedHomeFeedServerIdKey)
            prefs.remove(cachedHomeFeedLibraryIdKey)
            prefs.remove(cachedHomeFeedPayloadKey)
            prefs.remove(cachedHomeFeedSavedAtKey)
        }
    }

    suspend fun addRecentSearchTerm(term: String, maxItems: Int = 10) {
        val normalizedTerm = term.trim()
        if (normalizedTerm.isBlank()) return
        dataStore.edit { prefs ->
            val updated = buildList {
                add(normalizedTerm)
                parseStringArray(prefs[recentSearchTermsKey])
                    .filterNot { it.equals(normalizedTerm, ignoreCase = true) }
                    .take(maxItems.coerceAtLeast(1) - 1)
                    .forEach(::add)
            }
            prefs[recentSearchTermsKey] = encodeStringArray(updated)
        }
    }

    suspend fun clearRecentSearchTerms() {
        dataStore.edit { prefs ->
            prefs.remove(recentSearchTermsKey)
        }
    }

    suspend fun addNavidromeRecentSearchTerm(term: String, maxItems: Int = 10) {
        val normalizedTerm = term.trim()
        if (normalizedTerm.isBlank()) return
        dataStore.edit { prefs ->
            val updated = buildList {
                add(normalizedTerm)
                parseStringArray(prefs[navidromeRecentSearchTermsKey])
                    .filterNot { it.equals(normalizedTerm, ignoreCase = true) }
                    .take(maxItems.coerceAtLeast(1) - 1)
                    .forEach(::add)
            }
            prefs[navidromeRecentSearchTermsKey] = encodeStringArray(updated)
        }
    }

    suspend fun clearNavidromeRecentSearchTerms() {
        dataStore.edit { prefs ->
            prefs.remove(navidromeRecentSearchTermsKey)
        }
    }

    suspend fun setNavidromeCacheSizeLimit(option: String) {
        dataStore.edit { prefs ->
            prefs[navidromeCacheSizeLimitKey] = option
        }
    }

    private fun parseCsv(csv: String?): Set<String> {
        if (csv.isNullOrBlank()) return emptySet()
        return csv.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()
    }

    private fun parseList(csv: String?): List<String> {
        if (csv.isNullOrBlank()) return emptyList()
        return csv.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

    private fun parseStringArray(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val source = JSONArray(raw)
            buildList {
                for (index in 0 until source.length()) {
                    val value = source.optString(index).trim()
                    if (value.isNotBlank()) add(value)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun parseStringMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next().trim()
                    val value = root.optString(key).trim()
                    if (key.isNotBlank() && value.isNotBlank()) {
                        put(key, value)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun parseNavidromeServers(raw: String?): List<NavidromeServer> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val source = JSONArray(raw)
            buildList {
                for (index in 0 until source.length()) {
                    val item = source.optJSONObject(index) ?: continue
                    val id = item.optString("id").trim()
                    val name = item.optString("name").trim()
                    val baseUrl = item.optString("baseUrl").trim().removeSuffix("/")
                    val username = item.optString("username").trim()
                    if (id.isBlank() || name.isBlank() || baseUrl.isBlank() || username.isBlank()) continue
                    add(
                        NavidromeServer(
                            id = id,
                            name = name,
                            baseUrl = baseUrl,
                            username = username,
                            createdAt = item.optLong("createdAt").coerceAtLeast(0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun parseNavidromeLyricsSources(raw: String?): List<NavidromeLyricsSource> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val source = JSONArray(raw)
            buildList {
                for (index in 0 until source.length()) {
                    val item = source.optJSONObject(index) ?: continue
                    val id = item.optString("id").trim()
                    val name = item.optString("name").trim()
                    val baseUrl = item.optString("baseUrl").trim().removeSuffix("/")
                    if (id.isBlank() || name.isBlank() || baseUrl.isBlank()) continue
                    add(
                        NavidromeLyricsSource(
                            id = id,
                            name = name,
                            baseUrl = baseUrl,
                            createdAt = item.optLong("createdAt").coerceAtLeast(0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun parseNavidromeFavoriteTracksBySession(
        raw: String?
    ): Map<String, List<NavidromeTrack>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val sessionKey = keys.next().trim()
                    if (sessionKey.isBlank()) continue
                    val array = root.optJSONArray(sessionKey) ?: continue
                    val tracks = buildList {
                        for (index in 0 until array.length()) {
                            val item = array.optJSONObject(index) ?: continue
                            val trackId = item.optString("id").trim()
                            val title = item.optString("title").trim()
                            val streamUrl = item.optString("streamUrl").trim()
                            if (trackId.isBlank() || title.isBlank() || streamUrl.isBlank()) continue
                            add(
                                NavidromeTrack(
                                    id = trackId,
                                    title = title.normalizeNavidromeText(),
                                    artistName = item.optString("artistName").normalizeNavidromeText().ifBlank { "Unknown artist" },
                                    albumName = item.optString("albumName").normalizeNavidromeText().ifBlank { "Unknown album" },
                                    albumId = item.optString("albumId").ifBlank { null },
                                    artistId = item.optString("artistId").ifBlank { null },
                                    trackNumber = item.takeIf { it.has("trackNumber") }?.optInt("trackNumber"),
                                    durationSeconds = item.takeIf { it.has("durationSeconds") }?.optInt("durationSeconds"),
                                    coverUrl = item.optString("coverUrl").ifBlank { null },
                                    streamUrl = streamUrl,
                                    formatLabel = item.optString("formatLabel").ifBlank { null },
                                    bitRateKbps = item.takeIf { it.has("bitRateKbps") }?.optInt("bitRateKbps"),
                                    sizeBytes = item.takeIf { it.has("sizeBytes") }?.optLong("sizeBytes"),
                                    musicBrainzId = item.optString("musicBrainzId").takeUnless { it.isBlank() || it == "null" },
                                    genres = item.optJSONArray("genres")?.let { a -> (0 until a.length()).mapNotNull { a.optString(it).takeIf(String::isNotBlank) } }.orEmpty(),
                                    releaseYear = item.optInt("releaseYear").takeIf { it > 0 }
                                )
                            )
                        }
                    }
                    if (tracks.isNotEmpty()) {
                        put(sessionKey, tracks)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun encodeNavidromeServers(values: List<NavidromeServer>): String {
        return JSONArray().apply {
            values.forEach { server ->
                val id = server.id.trim()
                val name = server.name.trim()
                val baseUrl = server.baseUrl.trim().removeSuffix("/")
                val username = server.username.trim()
                if (id.isBlank() || name.isBlank() || baseUrl.isBlank() || username.isBlank()) {
                    return@forEach
                }
                put(
                    JSONObject()
                        .put("id", id)
                        .put("name", name)
                        .put("baseUrl", baseUrl)
                        .put("username", username)
                        .put("createdAt", server.createdAt.coerceAtLeast(0L))
                )
            }
        }.toString()
    }

    private fun encodeNavidromeLyricsSources(values: List<NavidromeLyricsSource>): String {
        return values.mapNotNull { source ->
            val id = source.id.trim()
            val name = source.name.trim()
            val baseUrl = source.baseUrl.trim().removeSuffix("/")
            if (id.isBlank() || name.isBlank() || baseUrl.isBlank()) {
                null
            } else {
                """{"id":"${escapeJsonString(id)}","name":"${escapeJsonString(name)}","baseUrl":"${escapeJsonString(baseUrl)}","createdAt":${source.createdAt.coerceAtLeast(0L)}}"""
            }
        }.joinToString(prefix = "[", postfix = "]")
    }

    private fun escapeJsonString(value: String): String {
        return buildString(value.length + 8) {
            value.forEach { char ->
                when (char) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\b' -> append("\\b")
                    '\u000C' -> append("\\f")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> {
                        if (char.code < 0x20) {
                            append("\\u")
                            append(char.code.toString(16).padStart(4, '0'))
                        } else {
                            append(char)
                        }
                    }
                }
            }
        }
    }

    private fun encodeNavidromeFavoriteTracksBySession(
        values: Map<String, List<NavidromeTrack>>
    ): String {
        val root = JSONObject()
        values.forEach { (sessionKey, tracks) ->
            val normalizedSessionKey = sessionKey.trim()
            if (normalizedSessionKey.isBlank()) return@forEach
            val array = JSONArray()
            tracks.forEach { track ->
                val normalizedTrackId = track.id.trim()
                val normalizedTitle = track.title.trim()
                val normalizedStreamUrl = track.streamUrl.trim()
                if (normalizedTrackId.isBlank() || normalizedTitle.isBlank() || normalizedStreamUrl.isBlank()) {
                    return@forEach
                }
                array.put(
                    JSONObject()
                        .put("id", normalizedTrackId)
                        .put("title", normalizedTitle)
                        .put("artistName", track.artistName)
                        .put("albumName", track.albumName)
                        .put("albumId", track.albumId)
                        .put("artistId", track.artistId)
                        .put("trackNumber", track.trackNumber)
                        .put("durationSeconds", track.durationSeconds)
                        .put("coverUrl", track.coverUrl)
                        .put("streamUrl", normalizedStreamUrl)
                        .put("formatLabel", track.formatLabel)
                        .put("bitRateKbps", track.bitRateKbps)
                        .put("sizeBytes", track.sizeBytes)
                        .put("musicBrainzId", track.musicBrainzId)
                        .put("genres", JSONArray(track.genres))
                        .put("releaseYear", track.releaseYear)
                )
            }
            if (array.length() > 0) {
                root.put(normalizedSessionKey, array)
            }
        }
        return root.toString()
    }

    private fun parseServerEndpointSwitchingConfigs(raw: String?): Map<String, ServerEndpointSwitchingConfig> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val serverId = keys.next().trim()
                    if (serverId.isBlank()) continue
                    val node = root.optJSONObject(serverId) ?: continue
                    val mode = when (node.optString("mode").trim().lowercase()) {
                        "local" -> ServerConnectionMode.Local
                        "remote" -> ServerConnectionMode.Remote
                        else -> ServerConnectionMode.Auto
                    }
                    put(
                        serverId,
                        ServerEndpointSwitchingConfig(
                            enabled = node.optBoolean("enabled"),
                            lanBaseUrl = node.optString("lanBaseUrl").trim().takeIf { it.isNotBlank() },
                            wanBaseUrl = node.optString("wanBaseUrl").trim().takeIf { it.isNotBlank() },
                            connectionMode = mode
                        )
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun parseNavidromeEqualizerProfiles(raw: String?): List<NavidromeEqualizerProfile> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val node = array.optJSONObject(index) ?: continue
                    val id = node.optString("id").trim()
                    val name = node.optString("name").trim()
                    if (id.isBlank() || name.isBlank()) continue
                    val rawLevels = node.optJSONArray("bandLevelsDb")
                    val levels = buildList {
                        val defaultLevels = flatNavidromeEqualizerBandLevels()
                        defaultLevels.indices.forEach { bandIndex ->
                            val parsedLevel = when (val rawLevel = rawLevels?.opt(bandIndex)) {
                                is Number -> rawLevel.toFloat()
                                is String -> rawLevel.toFloatOrNull()
                                else -> null
                            }
                            add(
                                parsedLevel
                                    ?.takeIf { it.isFinite() }
                                    ?.coerceIn(NAVIDROME_EQUALIZER_MIN_DB, NAVIDROME_EQUALIZER_MAX_DB)
                                    ?: defaultLevels[bandIndex]
                            )
                        }
                    }
                    add(
                        NavidromeEqualizerProfile(
                            id = id,
                            name = name,
                            bandLevelsDb = levels
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeStringArray(values: List<String>): String {
        return JSONArray().apply {
            values.forEach { value ->
                val normalizedValue = value.trim()
                if (normalizedValue.isNotBlank()) {
                    put(normalizedValue)
                }
            }
        }.toString()
    }

    private fun encodeNavidromeEqualizerProfiles(values: List<NavidromeEqualizerProfile>): String {
        return JSONArray().apply {
            values.forEach { profile ->
                val id = profile.id.trim()
                val name = profile.name.trim()
                if (id.isBlank() || name.isBlank()) return@forEach
                put(
                    JSONObject()
                        .put("id", id)
                        .put("name", name)
                        .put(
                            "bandLevelsDb",
                            JSONArray().apply {
                                profile.normalizedBandLevelsDb().forEach { put(it.toDouble()) }
                            }
                        )
                )
            }
        }.toString()
    }

    private fun encodeServerEndpointSwitchingConfigs(
        values: Map<String, ServerEndpointSwitchingConfig>
    ): String {
        val root = JSONObject()
        values.forEach { (serverId, config) ->
            val normalizedServerId = serverId.trim()
            if (normalizedServerId.isBlank()) return@forEach
            root.put(
                normalizedServerId,
                JSONObject()
                    .put("enabled", config.enabled)
                    .put(
                        "mode",
                        when (config.connectionMode) {
                            ServerConnectionMode.Auto -> "auto"
                            ServerConnectionMode.Local -> "local"
                            ServerConnectionMode.Remote -> "remote"
                        }
                    )
                    .apply {
                        config.lanBaseUrl?.trim()?.takeIf { it.isNotBlank() }?.let { put("lanBaseUrl", it) }
                        config.wanBaseUrl?.trim()?.takeIf { it.isNotBlank() }?.let { put("wanBaseUrl", it) }
                    }
            )
        }
        return root.toString()
    }

    private fun parsePlaybackCheckpoints(raw: String?): List<PlaybackCheckpointSnapshot> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val node = array.optJSONObject(index) ?: continue
                    val checkpoint = PlaybackCheckpointSnapshot(
                        serverId = node.optString("serverId").trim().takeIf { it.isNotBlank() },
                        bookId = node.optString("bookId").trim(),
                        currentTimeSeconds = node.optDouble("currentTimeSeconds").coerceAtLeast(0.0),
                        durationSeconds = node.takeIf { it.has("durationSeconds") }
                            ?.optDouble("durationSeconds")
                            ?.takeIf { it > 0.0 },
                        isFinished = node.optBoolean("isFinished"),
                        savedAtMs = node.optLong("savedAtMs").coerceAtLeast(0L),
                        pendingSync = node.optBoolean("pendingSync", true)
                    )
                    if (checkpoint.bookId.isNotBlank()) {
                        add(checkpoint)
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun parsePendingBookmarkCreates(raw: String?): List<PendingBookmarkCreateSnapshot> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val node = array.optJSONObject(index) ?: continue
                    val snapshot = PendingBookmarkCreateSnapshot(
                        serverId = node.optString("serverId").trim(),
                        libraryId = node.optString("libraryId").trim(),
                        bookId = node.optString("bookId").trim(),
                        localBookmarkId = node.optString("localBookmarkId").trim(),
                        timeSeconds = node.optDouble("timeSeconds").coerceAtLeast(0.0),
                        title = node.optString("title").ifBlank { null },
                        createdAtMs = node.optLong("createdAtMs").coerceAtLeast(0L)
                    )
                    if (
                        snapshot.serverId.isNotBlank() &&
                        snapshot.libraryId.isNotBlank() &&
                        snapshot.bookId.isNotBlank() &&
                        snapshot.localBookmarkId.isNotBlank()
                    ) {
                        add(snapshot)
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodePlaybackCheckpoints(values: List<PlaybackCheckpointSnapshot>): String {
        return JSONArray().apply {
            values.forEach { checkpoint ->
                val normalizedBookId = checkpoint.bookId.trim()
                if (normalizedBookId.isBlank()) return@forEach
                put(
                    JSONObject()
                        .put("bookId", normalizedBookId)
                        .put("currentTimeSeconds", checkpoint.currentTimeSeconds.coerceAtLeast(0.0))
                        .put("isFinished", checkpoint.isFinished)
                        .put("savedAtMs", checkpoint.savedAtMs.coerceAtLeast(0L))
                        .put("pendingSync", checkpoint.pendingSync)
                        .apply {
                            checkpoint.serverId?.trim()?.takeIf { it.isNotBlank() }?.let { put("serverId", it) }
                            checkpoint.durationSeconds?.takeIf { it > 0.0 }?.let { put("durationSeconds", it) }
                        }
                )
            }
        }.toString()
    }

    private fun pinnedPlaybackCheckpointBookIds(prefs: Preferences): Set<String> {
        val downloadedBookIds = parseCsv(prefs[downloadedBookIdsKey])
            .map(String::trim)
            .filter(String::isNotBlank)
            .toSet()
        val lastPlayedBookId = prefs[lastPlayedBookIdKey]
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        return if (lastPlayedBookId == null) {
            downloadedBookIds
        } else {
            downloadedBookIds + lastPlayedBookId
        }
    }

    private fun prunePlaybackCheckpoints(
        values: List<PlaybackCheckpointSnapshot>,
        pinnedBookIds: Set<String>
    ): List<PlaybackCheckpointSnapshot> {
        if (values.isEmpty()) return emptyList()
        val pending = values
            .filter { it.pendingSync }
            .sortedByDescending { it.savedAtMs }
        val pinnedSynced = values
            .filterNot { it.pendingSync }
            .filter { it.bookId in pinnedBookIds }
            .sortedByDescending { it.savedAtMs }
        val synced = values
            .filterNot { it.pendingSync }
            .filterNot { it.bookId in pinnedBookIds }
            .sortedByDescending { it.savedAtMs }
            .take(MAX_SYNCED_PLAYBACK_CHECKPOINTS)
        return (pending + pinnedSynced + synced)
            .sortedByDescending { it.savedAtMs }
    }

    private fun encodePendingBookmarkCreates(values: List<PendingBookmarkCreateSnapshot>): String {
        return JSONArray().apply {
            values.forEach { snapshot ->
                if (
                    snapshot.serverId.isBlank() ||
                    snapshot.libraryId.isBlank() ||
                    snapshot.bookId.isBlank() ||
                    snapshot.localBookmarkId.isBlank()
                ) {
                    return@forEach
                }
                put(
                    JSONObject()
                        .put("serverId", snapshot.serverId)
                        .put("libraryId", snapshot.libraryId)
                        .put("bookId", snapshot.bookId)
                        .put("localBookmarkId", snapshot.localBookmarkId)
                        .put("timeSeconds", snapshot.timeSeconds.coerceAtLeast(0.0))
                        .put("createdAtMs", snapshot.createdAtMs.coerceAtLeast(0L))
                        .apply {
                            snapshot.title?.trim()?.takeIf { it.isNotBlank() }?.let { put("title", it) }
                        }
                )
            }
        }.toString()
    }

    private fun encodeStringMap(values: Map<String, String>): String {
        val root = JSONObject()
        values.forEach { (key, value) ->
            val normalizedKey = key.trim()
            val normalizedValue = value.trim()
            if (normalizedKey.isNotBlank() && normalizedValue.isNotBlank()) {
                root.put(normalizedKey, normalizedValue)
            }
        }
        return root.toString()
    }

    private fun parseCachedNavidromeLyricsEntries(
        raw: String?
    ): Map<String, CachedNavidromeLyricsPayload> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                root.keys().forEach { key ->
                    val normalizedKey = key.trim()
                    if (normalizedKey.isBlank()) return@forEach
                    val node = root.optJSONObject(key) ?: return@forEach
                    val payload = node.optString("payload").trim()
                    if (payload.isBlank()) return@forEach
                    put(
                        normalizedKey,
                        CachedNavidromeLyricsPayload(
                            cacheKey = normalizedKey,
                            payload = payload,
                            savedAtMs = node.optLong("savedAtMs").coerceAtLeast(0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun encodeCachedNavidromeLyricsEntries(
        values: Map<String, CachedNavidromeLyricsPayload>
    ): String {
        val root = JSONObject()
        values.forEach { (key, value) ->
            val normalizedKey = key.trim()
            val normalizedPayload = value.payload.trim()
            if (normalizedKey.isBlank() || normalizedPayload.isBlank()) return@forEach
            root.put(
                normalizedKey,
                JSONObject()
                    .put("payload", normalizedPayload)
                    .put("savedAtMs", value.savedAtMs.coerceAtLeast(0L))
            )
        }
        return root.toString()
    }

    internal fun removeCachedNavidromeLyricsEntriesByPrefix(
        values: Map<String, CachedNavidromeLyricsPayload>,
        cacheKeyPrefix: String
    ): Map<String, CachedNavidromeLyricsPayload> {
        val normalizedPrefix = cacheKeyPrefix.trim()
        if (normalizedPrefix.isBlank()) return values
        return values.filterKeys { key -> !key.startsWith(normalizedPrefix) }
    }

    internal fun calculateCachedNavidromeLyricsSizeBytes(raw: String?): Long {
        if (raw.isNullOrEmpty()) return 0L
        return raw.toByteArray(Charsets.UTF_8).size.toLong()
    }

    private fun Preferences.toSessionPreferenceState(): SessionPreferenceState {
        return SessionPreferenceState(
            activeServerId = this[activeServerIdKey],
            activeLibraryId = this[activeLibraryIdKey],
            selectedBackend = BackendProvider.fromStorageValue(this[selectedBackendKey]),
            navidromeServers = parseNavidromeServers(this[navidromeServersPayloadKey]),
            navidromeLyricsSources = parseNavidromeLyricsSources(this[navidromeLyricsSourcesPayloadKey]),
            activeNavidromeLyricsSourceId = this[activeNavidromeLyricsSourceIdKey],
            activeNavidromeServerId = this[activeNavidromeServerIdKey],
            navidromeActiveLibraryIds = parseStringMap(this[navidromeActiveLibraryIdsKey]),
            navidromeServerName = this[navidromeServerNameKey],
            navidromeBaseUrl = this[navidromeBaseUrlKey],
            navidromeUsername = this[navidromeUsernameKey],
            navidromeHiddenBrowseSectionIds = parseCsv(this[navidromeHiddenBrowseSectionsKey]),
            navidromeHiddenHomeSectionIds = parseCsv(this[navidromeHiddenHomeSectionsKey]),
            navidromeBrowseSectionOrder = parseList(this[navidromeBrowseSectionOrderKey]),
            navidromeHomeSectionOrder = parseList(this[navidromeHomeSectionOrderKey]),
            navidromeArtistLayoutMode = this[navidromeArtistLayoutModeKey],
            navidromeArtistSort = this[navidromeArtistSortKey],
            navidromeAlbumLayoutMode = this[navidromeAlbumLayoutModeKey],
            navidromeDownloadedLayoutMode = this[navidromeDownloadedLayoutModeKey],
            navidromeSongSort = this[navidromeSongSortKey],
            navidromePlaylistSort = this[navidromePlaylistSortKey],
            navidromeFavoriteTracksBySession = parseNavidromeFavoriteTracksBySession(
                this[navidromeFavoriteTracksPayloadKey]
            ),
            navidromeEqualizerEnabled = this[navidromeEqualizerEnabledKey] ?: false,
            navidromeEqualizerActiveProfileId = this[navidromeEqualizerActiveProfileIdKey],
            navidromeEqualizerProfiles = parseNavidromeEqualizerProfiles(
                this[navidromeEqualizerProfilesKey]
            ),
            navidromeEqualizerPreampLevel = if (this[navidromeDirectEqualizerGainMigratedKey] == true) {
                (this[navidromeEqualizerPreampLevelKey] ?: 0f).coerceIn(0f, 1f)
            } else {
                0f
            },
            navidromeThemeMode = this[navidromeThemeModeKey] ?: "follow_system",
            navidromeMaterialDesignEnabled = this[navidromeMaterialDesignEnabledKey] ?: false,
            navidromeThemeSelection = AppThemeSelection.fromPreferences(
                this[navidromeThemePresetKey], this[navidromeThemeColorSourceKey],
                this[navidromeMaterialDesignEnabledKey] ?: false, this[navidromeThemeCustomColorsKey],
                this[navidromeFrostStrengthKey], this[navidromeOpaqueFrostKey] ?: false,
                this[navidromeFrostQueueSurfacesKey] ?: false
            ),
            navidromeImmersivePlayerEnabled = this[navidromeImmersivePlayerEnabledKey] ?: false,
            navidromeKeepScreenOnForLyrics = this[navidromeKeepScreenOnForLyricsKey] ?: false,
            navidromeContinuousPlaybackEnabled = this[navidromeContinuousPlaybackEnabledKey] ?: false,
            navidromeContinuousPlaybackMode = NavidromeContinuousPlaybackMode.fromKey(this[navidromeContinuousPlaybackModeKey]),
            requiresLibrarySelection = this[requiresLibrarySelectionKey] ?: false,
            lastPlayedBookId = this[lastPlayedBookIdKey],
            hiddenBrowseSectionIds = parseCsv(this[hiddenBrowseSectionsKey]),
            hiddenHomeSectionIds = parseCsv(this[hiddenHomeSectionsKey]),
            browseSectionOrder = parseList(this[browseSectionOrderKey]),
            homeSectionOrder = parseList(this[homeSectionOrderKey]),
            booksLayoutMode = this[booksLayoutModeKey],
            booksStatusFilter = this[booksStatusFilterKey],
            booksSortKey = this[booksSortKey],
            booksCollapseSeries = this[booksCollapseSeriesKey] ?: true,
            authorLayoutMode = this[authorLayoutModeKey],
            authorCollapseSeries = this[authorCollapseSeriesKey] ?: true,
            seriesBrowseGridMode = this[seriesBrowseGridModeKey] ?: true,
            collectionsBrowseGridMode = this[collectionsBrowseGridModeKey] ?: true,
            playlistsBrowseGridMode = this[playlistsBrowseGridModeKey] ?: true,
            seriesDetailListMode = this[seriesDetailListModeKey] ?: true,
            seriesDetailCollapseSubseries = this[seriesDetailCollapseSubseriesKey] ?: true,
            collectionDetailListMode = this[collectionDetailListModeKey] ?: true,
            playlistDetailListMode = this[playlistDetailListModeKey] ?: true,
            downloadedListMode = this[downloadedListModeKey] ?: true,
            immersivePlayerEnabled = this[immersivePlayerEnabledKey] ?: false,
            appThemeMode = this[appThemeModeKey] ?: "follow_system",
            materialDesignEnabled = this[materialDesignEnabledKey] ?: false,
            appThemeSelection = AppThemeSelection.fromPreferences(
                this[appThemePresetKey], this[appThemeColorSourceKey], this[materialDesignEnabledKey] ?: false,
                this[appThemeCustomColorsKey], this[appFrostStrengthKey], this[appOpaqueFrostKey] ?: false,
                this[appFrostChapterSurfacesKey] ?: false
            ),
            playerBottomToolsStyle = this[playerBottomToolsStyleKey] ?: "dock",
            skipForwardSeconds = (this[skipForwardSecondsKey] ?: 15).coerceIn(5, 600),
            skipBackwardSeconds = (this[skipBackwardSecondsKey] ?: 15).coerceIn(5, 600),
            softToneLevel = (this[softToneLevelKey] ?: 0f).coerceIn(0f, 1f),
            boostLevel = (this[boostLevelKey] ?: 0f).coerceIn(0f, 1f),
            lockScreenControlMode = this[lockScreenControlModeKey] ?: "skip",
            lastBookDetailTab = this[lastBookDetailTabKey] ?: "About",
            downloadedBookIds = parseCsv(this[downloadedBookIdsKey]),
            serverEndpointSwitchingConfigs = parseServerEndpointSwitchingConfigs(
                this[serverEndpointSwitchingConfigsKey]
            ),
            lastLibrarySyncAtMs = this[lastLibrarySyncAtMsKey],
            updateCheckOnStartup = this[updateCheckOnStartupKey] ?: true,
            updateIncludePrereleases = this[updateIncludePrereleasesKey] ?: false,
            diagnosticLoggingEnabled = this[diagnosticLoggingEnabledKey] ?: false,
            pendingUpdateApkPath = this[pendingUpdateApkPathKey],
            pendingUpdateVersionName = this[pendingUpdateVersionNameKey],
            recentSearchTerms = parseStringArray(this[recentSearchTermsKey]),
            navidromeRecentSearchTerms = parseStringArray(this[navidromeRecentSearchTermsKey]),
            navidromeCacheSizeLimit = this[navidromeCacheSizeLimitKey] ?: NavidromeCacheSizeOption.default,
            navidromeSkipForwardSeconds = (this[navidromeSkipForwardSecondsKey] ?: 15).coerceIn(10, 60),
            navidromeSkipBackwardSeconds = (this[navidromeSkipBackwardSecondsKey] ?: 15).coerceIn(10, 60),
            podcastLibraryIds = parseStringMap(this[podcastLibraryIdsKey]),
            podcastLastPlayedByShow = parseStringMap(this[podcastLastPlayedByShowKey]),
            podcastDownloadLocal = this[podcastDownloadLocalKey] ?: false,
            podcastShowsLayoutMode = this[podcastShowsLayoutModeKey],
            podcastEpisodeStatusFilter = this[podcastEpisodeStatusFilterKey],
            podcastEpisodeSortOrder = this[podcastEpisodeSortOrderKey]
        )
    }
}

data class SessionPreferenceState(
    val activeServerId: String?,
    val activeLibraryId: String?,
    val selectedBackend: BackendProvider? = null,
    val navidromeServers: List<NavidromeServer> = emptyList(),
    val navidromeLyricsSources: List<NavidromeLyricsSource> = emptyList(),
    val activeNavidromeLyricsSourceId: String? = null,
    val activeNavidromeServerId: String? = null,
    val navidromeActiveLibraryIds: Map<String, String> = emptyMap(),
    val navidromeServerName: String? = null,
    val navidromeBaseUrl: String? = null,
    val navidromeUsername: String? = null,
    val navidromeHiddenBrowseSectionIds: Set<String> = emptySet(),
    val navidromeHiddenHomeSectionIds: Set<String> = emptySet(),
    val navidromeBrowseSectionOrder: List<String> = emptyList(),
    val navidromeHomeSectionOrder: List<String> = emptyList(),
    val navidromeArtistLayoutMode: String? = null,
    val navidromeArtistSort: String? = null,
    val navidromeAlbumLayoutMode: String? = null,
    val navidromeDownloadedLayoutMode: String? = null,
    val navidromeSongSort: String? = null,
    val navidromePlaylistSort: String? = null,
    val navidromeFavoriteTracksBySession: Map<String, List<NavidromeTrack>> = emptyMap(),
    val navidromeEqualizerEnabled: Boolean = false,
    val navidromeEqualizerActiveProfileId: String? = null,
    val navidromeEqualizerProfiles: List<NavidromeEqualizerProfile> = emptyList(),
    val navidromeEqualizerPreampLevel: Float = 0f,
    val navidromeThemeMode: String = "follow_system",
    val navidromeMaterialDesignEnabled: Boolean = false,
    val navidromeImmersivePlayerEnabled: Boolean = false,
    val navidromeKeepScreenOnForLyrics: Boolean = false,
    val navidromeContinuousPlaybackEnabled: Boolean = false,
    val navidromeContinuousPlaybackMode: NavidromeContinuousPlaybackMode = NavidromeContinuousPlaybackMode.SAME_ARTIST,
    val requiresLibrarySelection: Boolean = false,
    val lastPlayedBookId: String? = null,
    val hiddenBrowseSectionIds: Set<String> = emptySet(),
    val hiddenHomeSectionIds: Set<String> = emptySet(),
    val browseSectionOrder: List<String> = emptyList(),
    val homeSectionOrder: List<String> = emptyList(),
    val booksLayoutMode: String? = null,
    val booksStatusFilter: String? = null,
    val booksSortKey: String? = null,
    val booksCollapseSeries: Boolean = true,
    val authorLayoutMode: String? = null,
    val authorCollapseSeries: Boolean = true,
    val seriesBrowseGridMode: Boolean = true,
    val collectionsBrowseGridMode: Boolean = true,
    val playlistsBrowseGridMode: Boolean = true,
    val seriesDetailListMode: Boolean = true,
    val seriesDetailCollapseSubseries: Boolean = true,
    val collectionDetailListMode: Boolean = true,
    val playlistDetailListMode: Boolean = true,
    val downloadedListMode: Boolean = true,
    val immersivePlayerEnabled: Boolean = false,
    val appThemeMode: String = "follow_system",
    val materialDesignEnabled: Boolean = false,
    val appThemeSelection: AppThemeSelection = AppThemeSelection(),
    val navidromeThemeSelection: AppThemeSelection = AppThemeSelection(),
    val playerBottomToolsStyle: String = "dock",
    val skipForwardSeconds: Int = 15,
    val skipBackwardSeconds: Int = 15,
    val softToneLevel: Float = 0f,
    val boostLevel: Float = 0f,
    val lockScreenControlMode: String = "skip",
    val lastBookDetailTab: String = "About",
    val downloadedBookIds: Set<String> = emptySet(),
    val serverEndpointSwitchingConfigs: Map<String, ServerEndpointSwitchingConfig> = emptyMap(),
    val lastLibrarySyncAtMs: Long? = null,
    val updateCheckOnStartup: Boolean = true,
    val updateIncludePrereleases: Boolean = false,
    val diagnosticLoggingEnabled: Boolean = false,
    val pendingUpdateApkPath: String? = null,
    val pendingUpdateVersionName: String? = null,
    val recentSearchTerms: List<String> = emptyList(),
    val navidromeRecentSearchTerms: List<String> = emptyList(),
    val navidromeCacheSizeLimit: String = NavidromeCacheSizeOption.default,
    val navidromeSkipForwardSeconds: Int = 15,
    val navidromeSkipBackwardSeconds: Int = 15,
    val podcastLibraryIds: Map<String, String> = emptyMap(),
    val podcastLastPlayedByShow: Map<String, String> = emptyMap(),
    val podcastDownloadLocal: Boolean = false,
    val podcastShowsLayoutMode: String? = null,
    val podcastEpisodeStatusFilter: String? = null,
    val podcastEpisodeSortOrder: String? = null
)

data class CachedHomeFeedPayload(
    val serverId: String?,
    val libraryId: String,
    val payload: String,
    val savedAtMs: Long
)

data class CachedNavidromeHomePayload(
    val sessionKey: String,
    val payload: String,
    val savedAtMs: Long
)

data class CachedNavidromePlaybackSnapshot(
    val sessionKey: String?,
    val payload: String,
    val savedAtMs: Long
)

data class CachedNavidromeLyricsPayload(
    val cacheKey: String,
    val payload: String,
    val savedAtMs: Long
)

private fun String.normalizeNavidromeText(): String {
    return trim()
        .replace("Â’", "'")
        .replace("Â'", "'")
        .replace("â€™", "'")
        .replace("â€˜", "'")
        .replace("â€œ", "\"")
        .replace("â€�", "\"")
        .replace("Â\"", "\"")
        .replace('\u0091', '\'')
        .replace('\u0092', '\'')
        .replace('\u0093', '"')
        .replace('\u0094', '"')
        .replace(Regex("(?<=[\\p{L}\\p{N}])\uFFFD(?=[\\p{L}\\p{N}])"), "'")
        .replace(Regex("\\s+"), " ")
        .trim()
}

data class PendingFinishedRestoreSnapshot(
    val bookId: String,
    val currentTimeSeconds: Double,
    val durationSeconds: Double?,
    val wasFinished: Boolean,
    val progressPercent: Double?
)

data class PlaybackCheckpointSnapshot(
    val serverId: String?,
    val bookId: String,
    val currentTimeSeconds: Double,
    val durationSeconds: Double?,
    val isFinished: Boolean,
    val savedAtMs: Long,
    val pendingSync: Boolean = true
)

data class PendingBookmarkCreateSnapshot(
    val serverId: String,
    val libraryId: String,
    val bookId: String,
    val localBookmarkId: String,
    val timeSeconds: Double,
    val title: String?,
    val createdAtMs: Long
)
