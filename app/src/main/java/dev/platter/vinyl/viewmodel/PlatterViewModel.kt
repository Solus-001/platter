package dev.platter.vinyl.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.platter.vinyl.data.EmbeddedLyricsExtractor
import dev.platter.vinyl.data.LibraryScanBundle
import dev.platter.vinyl.data.LibrarySorter
import dev.platter.vinyl.data.ListeningEventEntity
import dev.platter.vinyl.data.ListeningSessionEntity
import dev.platter.vinyl.data.ListeningStatsCalculator
import dev.platter.vinyl.data.LocalMusicRepository
import dev.platter.vinyl.data.LrcParser
import dev.platter.vinyl.data.OnlineArtworkFetcher
import dev.platter.vinyl.data.OnlineLyricsFetcher
import dev.platter.vinyl.data.PlatterDatabase
import dev.platter.vinyl.data.SettingsStore
import dev.platter.vinyl.model.AlbumCrate
import dev.platter.vinyl.model.DemoCrateData
import dev.platter.vinyl.model.EqPreset
import dev.platter.vinyl.model.EqState
import dev.platter.vinyl.model.LibraryState
import dev.platter.vinyl.model.ListeningStatsState
import dev.platter.vinyl.model.PlaybackState
import dev.platter.vinyl.model.PlatterActions
import dev.platter.vinyl.model.SortOption
import dev.platter.vinyl.model.Track
import dev.platter.vinyl.model.TurntableSettings
import dev.platter.vinyl.model.UserCrate
import dev.platter.vinyl.model.defaultEqBands
import dev.platter.vinyl.player.TurntablePlayerController
import dev.platter.vinyl.widget.PlatterWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

/**
 * Primary state holder wiring Platter's local MediaStore library, Room persistence,
 * DataStore preferences, online missing-artwork local cache fetcher, synced `.lrc` lyrics engine,
 * and Media3 turntable playback controller into unidirectional UI state flows.
 */
class PlatterViewModel(application: Application) : AndroidViewModel(application) {

    private val database = PlatterDatabase.getInstance(application)
    private val settingsStore = SettingsStore(application)
    private val artworkFetcher = OnlineArtworkFetcher(application, database.artworkFetchCacheDao())
    private val lyricsFetcher = OnlineLyricsFetcher(application, database.lyricsCacheDao())
    private val repository = LocalMusicRepository(
        context = application,
        colorCacheDao = database.albumColorCacheDao(),
        artworkFetcher = artworkFetcher
    )

    private val _libraryState = MutableStateFlow(
        LibraryState(hasAudioPermission = repository.hasAudioPermission())
    )
    val libraryState: StateFlow<LibraryState> = _libraryState.asStateFlow()

    private val _settings = MutableStateFlow(TurntableSettings())
    val settings: StateFlow<TurntableSettings> = _settings.asStateFlow()

    private val _eqState = MutableStateFlow(EqState())
    val eqState: StateFlow<EqState> = _eqState.asStateFlow()

    private val _listeningStats = MutableStateFlow(ListeningStatsState())
    val listeningStats: StateFlow<ListeningStatsState> = _listeningStats.asStateFlow()

    private val playerController = TurntablePlayerController(
        context = application,
        onTrackChanged = ::handleTrackChanged,
        onTrackStartedPlaying = ::handleTrackStartedPlaying,
        onListenTick = ::handleListenTick
    )

    val playbackState: StateFlow<PlaybackState> = playerController.playbackState
    val playbackPositionMs: StateFlow<Long> = playerController.playbackPositionMs

    private var favoriteIdsCache: Set<Long> = emptySet()
    private var playCountsCache: Map<Long, Int> = emptyMap()
    private var recentTrackIdsCache: List<Long> = emptyList()
    private var activeListenEventId: Long? = null
    private var activeListenSessionId: Long? = null
    private val listenDbMutex = Mutex()
    private var artworkSweepJob: Job? = null
    private var lyricsFetchJob: Job? = null

    val actions: PlatterActions = PlatterActions(
        // Playback transport
        onPlayPause = { handlePlayPause() },
        onPlayTrack = { track, queue, startIndex -> handlePlayTrack(track, queue, startIndex) },
        onPlayOrdered = { tracks, startIndex -> handlePlayOrdered(tracks, startIndex) },
        onPlayShuffled = { tracks -> handlePlayShuffled(tracks) },
        onPlayAlbum = { album, startIndex -> handlePlayQueue(album.tracks, startIndex) },
        onPlayNext = { playerController.playNext() },
        onPlayPrevious = { playerController.playPrevious() },
        onSeekTo = { playerController.seekTo(it) },
        onScrubPreview = { playerController.scrubPreview(it) },
        onToggleShuffle = { playerController.toggleShuffle() },
        onCycleRepeatMode = { playerController.cycleRepeatMode() },
        onSetRpmSpeed = { playerController.setRpmSpeed(it) },
        onSetPitchPercent = { playerController.setPitchPercent(it) },
        onResetPitch = { playerController.resetPitch() },
        onSetSleepTimer = { playerController.setSleepTimer(it) },

        // Tactile vinyl scratching / cueing
        onScratchStart = { playerController.onScratchStart() },
        onScratchDelta = { playerController.onScratchDelta(it) },
        onScratchEnd = { playerController.onScratchEnd(it) },

        // Queue management
        onAddToQueue = { track ->
            viewModelScope.launch {
                playerController.addToQueue(repository.ensurePlayableTrackUri(track))
            }
        },
        onPlayTrackNext = { track ->
            viewModelScope.launch {
                playerController.playTrackNext(repository.ensurePlayableTrackUri(track))
            }
        },
        onRemoveFromQueue = { playerController.removeFromQueue(it) },
        onMoveQueueItem = { from, to -> playerController.moveQueueItem(from, to) },
        onClearQueue = { playerController.clearQueue() },
        onJumpToQueueIndex = { playerController.jumpToQueueIndex(it) },

        // Library, search, sort, favorites, and crates
        onSearchQueryChange = { query ->
            _libraryState.update { it.copy(searchQuery = query) }
        },
        onSetSortOption = { option -> applySortOption(option) },
        onToggleSortDirection = { applySortOption(_libraryState.value.sortOption.toggledDirection()) },
        onRescanLibrary = { rescanLibrary() },
        onToggleFavorite = { trackId -> toggleFavorite(trackId) },
        onCreateCrate = { name, description -> createCrate(name, description) },
        onRenameCrate = { id, name, description -> renameCrate(id, name, description) },
        onDeleteCrate = { id -> deleteCrate(id) },
        onAddTrackToCrate = { crateId, trackId -> addTrackToCrate(crateId, trackId) },
        onRemoveTrackFromCrate = { crateId, trackId -> removeTrackFromCrate(crateId, trackId) },
        onPlayCrate = { crate, startIndex ->
            val trackById = _libraryState.value.tracks.associateBy { it.id }
            val tracks = crate.trackIds.mapNotNull { trackById[it] }
            if (tracks.isNotEmpty()) handlePlayQueue(tracks, startIndex)
        },

        // Permissions & demo crate mode
        onPermissionResult = { granted -> onPermissionResult(granted) },
        onToggleDemoCrates = { enabled ->
            if (enabled) loadDemoCrates() else rescanLibrary(fallbackToDemoIfEmpty = false)
        },
        onLoadDemoCrates = { loadDemoCrates() },

        // Appearance & turntable settings
        onSetThemeSource = { updateSettings { copy(themeSource = it) } },
        onSetDarkMode = { updateSettings { copy(darkMode = it) } },
        onSetVinylMaterial = { updateSettings { copy(vinylMaterial = it) } },
        onSetPlinthStyle = { updateSettings { copy(plinthStyle = it) } },
        onSetPixelStyle = { updateSettings { copy(pixelStyle = it) } },
        onSetAutoFetchMissingArtwork = { enabled ->
            updateSettings { copy(autoFetchMissingArtwork = enabled) }
            if (enabled) fetchMissingArtworkInBackground(forceRetryMisses = false)
        },
        onSetAutoFetchMissingLyrics = { enabled ->
            updateSettings { copy(autoFetchMissingLyrics = enabled) }
            val current = playbackState.value.currentTrack
            if (enabled && current != null && !current.isDemo && playbackState.value.lyrics.isEmpty()) {
                fetchLyricsOnlineForTrack(current, forceRetryMiss = false)
            }
        },
        onFetchLyricsForCurrentTrack = {
            val current = playbackState.value.currentTrack
            if (current != null && !current.isDemo) {
                fetchLyricsOnlineForTrack(current, forceRetryMiss = true)
            }
        },
        onFetchMissingArtwork = { fetchMissingArtworkInBackground(forceRetryMisses = true) },
        onFetchArtworkForAlbum = { album -> fetchArtworkForAlbum(album, forceRetryMiss = true) },
        onSetVinylCrackleEnabled = { updateSettings { copy(vinylCrackleEnabled = it) } },
        onSetVinylCrackleLevel = { updateSettings { copy(vinylCrackleLevel = it.coerceIn(0f, 1f)) } },
        onSetGaplessEnabled = { updateSettings { copy(gaplessEnabled = it) } },
        onSetCrossfadeSeconds = { updateSettings { copy(crossfadeSeconds = it.coerceIn(0, 12)) } },
        onSetHapticsEnabled = { updateSettings { copy(hapticsEnabled = it) } },
        onSetReducedMotion = { updateSettings { copy(reducedMotion = it) } },
        onSetShowStrobeDots = { updateSettings { copy(showStrobeDots = it) } },
        onSetShowAudioBadges = { updateSettings { copy(showAudioBadges = it) } },

        // Audio / EQ settings
        onSetEqEnabled = { enabled -> updateEq { copy(enabled = enabled) } },
        onSelectEqPreset = { preset ->
            updateEq {
                if (preset == EqPreset.CUSTOM) {
                    copy(preset = EqPreset.CUSTOM)
                } else {
                    copy(preset = preset, bands = defaultEqBands(preset))
                }
            }
        },
        onSetEqBandLevel = { bandIndex, levelDb ->
            updateEq {
                val updatedBands = bands.map { band ->
                    if (band.index == bandIndex) {
                        band.copy(levelDb = levelDb.coerceIn(-12f, 12f))
                    } else band
                }
                copy(preset = EqPreset.CUSTOM, bands = updatedBands)
            }
        },
        onSetBassBoostStrength = { strength ->
            updateEq { copy(bassBoostStrength = strength.coerceIn(0f, 1f)) }
        }
    )

    init {
        observePreferences()
        observeDatabase()

        if (repository.hasAudioPermission()) {
            rescanLibrary(fallbackToDemoIfEmpty = true)
        } else {
            _libraryState.update { it.copy(hasAudioPermission = false, isUsingDemoCrates = false) }
        }

        observeWidgetSync()
    }

    private data class WidgetSyncKey(
        val trackId: Long?,
        val title: String?,
        val artist: String?,
        val artUri: String?,
        val isPlaying: Boolean,
        val seedColorArgb: Int?,
        val themeSource: dev.platter.vinyl.model.ThemeSource,
        val darkMode: dev.platter.vinyl.model.DarkModePreference,
        val vinylMaterial: dev.platter.vinyl.model.VinylMaterial,
        val pixelStyle: dev.platter.vinyl.model.PixelStyle
    )

    private fun observeWidgetSync() {
        viewModelScope.launch {
            combine(playbackState, settings) { pb, cfg ->
                WidgetSyncKey(
                    trackId = pb.currentTrack?.id,
                    title = pb.currentTrack?.title,
                    artist = pb.currentTrack?.artist,
                    artUri = pb.currentTrack?.displayArtUri,
                    isPlaying = pb.isPlaying,
                    seedColorArgb = pb.activeArtworkSeedColorArgb,
                    themeSource = cfg.themeSource,
                    darkMode = cfg.darkMode,
                    vinylMaterial = cfg.vinylMaterial,
                    pixelStyle = cfg.pixelStyle
                )
            }.distinctUntilChanged()
                .collectLatest {
                    val pb = playbackState.value
                    val cfg = settings.value
                    withContext(Dispatchers.Default) {
                        PlatterWidgetUpdater.saveAndUpdate(
                            context = getApplication(),
                            track = pb.currentTrack,
                            isPlaying = pb.isPlaying,
                            seedColorArgb = pb.activeArtworkSeedColorArgb,
                            settings = cfg
                        )
                    }
                }
        }
    }

    private fun observePreferences() {
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { loaded ->
                val sortChanged = loaded.sortOption != _settings.value.sortOption
                _settings.value = loaded
                playerController.updateSettings(loaded)
                if (sortChanged || _libraryState.value.sortOption != loaded.sortOption) {
                    applySortedSnapshot(loaded.sortOption)
                }
            }
        }
        viewModelScope.launch {
            settingsStore.eqStateFlow.collect { loaded ->
                _eqState.value = loaded
                playerController.applyEqState(loaded)
            }
        }
    }

    private fun observeDatabase() {
        viewModelScope.launch {
            database.favoriteDao().observeFavoriteTrackIds().collect { ids ->
                val idSet = ids.toSet()
                favoriteIdsCache = idSet
                applyFavoriteFlags(idSet)
            }
        }

        viewModelScope.launch {
            combine(
                database.userCrateDao().observeAllCrates(),
                database.userCrateDao().observeAllCrossRefs()
            ) { entities, refs ->
                val refsByCrate = refs.groupBy { it.crateId }
                val trackArtById = _libraryState.value.tracks.associate { it.id to it.displayArtUri }
                entities.map { entity ->
                    val trackIds = refsByCrate[entity.id].orEmpty()
                        .sortedBy { it.position }
                        .map { it.trackId }
                    UserCrate(
                        id = entity.id,
                        name = entity.name,
                        description = entity.description,
                        trackIds = trackIds,
                        coverArtUri = entity.coverArtUri
                            ?: trackIds.firstNotNullOfOrNull { trackArtById[it] },
                        createdAtMs = entity.createdAtMs
                    )
                }
            }.collect { crates ->
                _libraryState.update { state ->
                    val trackMap = state.tracks.associateBy { it.id }
                    val raw = if (state.isUsingDemoCrates && crates.isEmpty()) {
                        DemoCrateData.userCrates
                    } else crates
                    state.copy(
                        userCrates = LibrarySorter.sortUserCrates(raw, trackMap, state.sortOption)
                    )
                }
            }
        }

        viewModelScope.launch {
            database.playHistoryDao().observeRecent(40).collect { history ->
                recentTrackIdsCache = history.map { it.trackId }
                rebuildRecentTracks()
            }
        }

        viewModelScope.launch {
            database.listeningStatsDao().observePlayCounts().collect { tuples ->
                val counts = tuples.associate { it.trackId to it.playCount }
                playCountsCache = counts
                applyPlayCounts(counts)
            }
        }

        viewModelScope.launch {
            val statsRelevantLibrary = _libraryState
                .map { lib ->
                    Triple(lib.isUsingDemoCrates, lib.favoriteTrackIds, lib.tracks.size to lib.albums.size)
                }
                .distinctUntilChanged()

            combine(
                database.listeningStatsDao().observeAllEvents(),
                statsRelevantLibrary
            ) { events, _ ->
                events
            }.collectLatest { events ->
                val lib = _libraryState.value
                if (lib.isUsingDemoCrates && events.isEmpty()) {
                    _listeningStats.value = DemoCrateData.demoListeningStats
                } else {
                    val computed = withContext(Dispatchers.Default) {
                        ListeningStatsCalculator.compute(
                            events = events,
                            tracksById = lib.tracks.associateBy { it.id },
                            albumsById = lib.albums.associateBy { it.albumId },
                            favoriteIds = lib.favoriteTrackIds
                        )
                    }
                    _listeningStats.value = computed
                }
            }
        }
    }

    private fun onPermissionResult(granted: Boolean) {
        val hasPerm = granted || repository.hasAudioPermission()
        _libraryState.update { it.copy(hasAudioPermission = hasPerm) }
        if (hasPerm) {
            rescanLibrary(fallbackToDemoIfEmpty = true)
        }
    }

    private fun rescanLibrary(fallbackToDemoIfEmpty: Boolean = true) {
        if (!repository.hasAudioPermission()) {
            _libraryState.update { it.copy(hasAudioPermission = false, isScanning = false) }
            return
        }

        viewModelScope.launch {
            _libraryState.update { it.copy(isScanning = true, hasAudioPermission = true) }
            val scan = repository.scanLocalLibrary(favoriteIdsCache, playCountsCache)
            if (scan.tracks.isEmpty() && fallbackToDemoIfEmpty) {
                val demo = repository.loadDemoCrates(favoriteIdsCache)
                applyLibraryBundle(demo)
            } else {
                applyLibraryBundle(scan)
                if (_settings.value.autoFetchMissingArtwork) {
                    fetchMissingArtworkInBackground(forceRetryMisses = false)
                }
            }
        }
    }

    private fun loadDemoCrates() {
        artworkSweepJob?.cancel()
        viewModelScope.launch {
            _libraryState.update { it.copy(isScanning = true) }
            val demo = repository.loadDemoCrates(favoriteIdsCache)
            applyLibraryBundle(demo)
            val firstAlbum = demo.albums.firstOrNull()
            val firstTrack = firstAlbum?.tracks?.firstOrNull()
            if (firstTrack != null) {
                playerController.seedInitialPreviewState(
                    track = firstTrack,
                    queue = firstAlbum.tracks,
                    seedColorArgb = firstAlbum.vibrantColorArgb ?: firstAlbum.dominantColorArgb
                )
            }
        }
    }

    private fun applyLibraryBundle(bundle: LibraryScanBundle) {
        viewModelScope.launch {
            val activeSort = _settings.value.sortOption
            val sortedBundle = withContext(Dispatchers.Default) {
                val tracks = LibrarySorter.sortTracks(bundle.tracks, activeSort)
                val albums = LibrarySorter.sortAlbums(bundle.albums, activeSort)
                val artists = LibrarySorter.sortArtists(bundle.artists, activeSort)
                val folders = LibrarySorter.sortFolders(bundle.folders, activeSort)
                val trackMap = tracks.associateBy { it.id }
                val rawCrates = if (bundle.isDemo && _libraryState.value.userCrates.isEmpty()) {
                    DemoCrateData.userCrates
                } else _libraryState.value.userCrates
                val sortedCrates = LibrarySorter.sortUserCrates(rawCrates, trackMap, activeSort)
                Triple(
                    LibraryScanBundle(tracks, albums, artists, folders, bundle.isDemo),
                    sortedCrates,
                    trackMap
                )
            }
            val (sorted, sortedCrates, tracksById) = sortedBundle
            _libraryState.update { state ->
                val recent = if (sorted.isDemo && recentTrackIdsCache.isEmpty()) {
                    DemoCrateData.tracks.take(6).mapNotNull { tracksById[it.id] }
                } else {
                    recentTrackIdsCache.mapNotNull { tracksById[it] }
                }
                state.copy(
                    tracks = sorted.tracks,
                    albums = sorted.albums,
                    artists = sorted.artists,
                    folders = sorted.folders,
                    userCrates = sortedCrates,
                    recentTracks = recent,
                    favoriteTrackIds = if (sorted.isDemo && favoriteIdsCache.isEmpty()) {
                        DemoCrateData.favoriteIds
                    } else favoriteIdsCache,
                    isScanning = false,
                    hasAudioPermission = repository.hasAudioPermission(),
                    isUsingDemoCrates = sorted.isDemo,
                    sortOption = activeSort
                )
            }
            playerController.refreshTrackFavoritesAndArt(tracksById)
        }
    }

    private fun applySortOption(option: SortOption) {
        updateSettings { copy(sortOption = option) }
        applySortedSnapshot(option)
    }

    private fun applySortedSnapshot(option: SortOption) {
        viewModelScope.launch(Dispatchers.Default) {
            val current = _libraryState.value
            val tracks = LibrarySorter.sortTracks(current.tracks, option)
            val trackMap = tracks.associateBy { it.id }
            val albums = LibrarySorter.sortAlbums(current.albums, option)
            val artists = LibrarySorter.sortArtists(current.artists, option)
            val folders = LibrarySorter.sortFolders(current.folders, option)
            val crates = LibrarySorter.sortUserCrates(current.userCrates, trackMap, option)
            _libraryState.update { state ->
                state.copy(
                    tracks = tracks,
                    albums = albums,
                    artists = artists,
                    folders = folders,
                    userCrates = crates,
                    sortOption = option
                )
            }
        }
    }

    private fun applyPlayCounts(counts: Map<Long, Int>) {
        if (counts.isEmpty()) return
        viewModelScope.launch(Dispatchers.Default) {
            _libraryState.update { state ->
                if (state.isUsingDemoCrates) return@update state
                val updatedTracks = state.tracks.map { it.copy(playCount = counts[it.id] ?: it.playCount) }
                val trackMap = updatedTracks.associateBy { it.id }
                state.copy(
                    tracks = updatedTracks,
                    albums = state.albums.map { a ->
                        a.copy(tracks = a.tracks.map { trackMap[it.id] ?: it })
                    },
                    artists = state.artists.map { ar ->
                        ar.copy(tracks = ar.tracks.map { trackMap[it.id] ?: it })
                    },
                    folders = state.folders.map { f ->
                        f.copy(tracks = f.tracks.map { trackMap[it.id] ?: it })
                    },
                    recentTracks = state.recentTracks.map { trackMap[it.id] ?: it }
                )
            }
        }
    }

    private fun handlePlayPause() {
        val current = playbackState.value.currentTrack
        if (current != null && current.isDemo && !current.contentUri.startsWith("file://")) {
            viewModelScope.launch {
                val playable = repository.ensurePlayableTrackUri(current)
                playerController.updateCurrentTrackMetadata(playable)
                playerController.togglePlayPause()
            }
        } else {
            playerController.togglePlayPause()
        }
    }

    private fun handlePlayTrack(track: Track, queue: List<Track>, startIndex: Int) {
        val resolvedQueue = if (queue.isNotEmpty()) queue else listOf(track)
        val idx = startIndex.coerceIn(0, resolvedQueue.lastIndex)
        handlePlayQueue(resolvedQueue, idx)
    }

    private fun handlePlayOrdered(queue: List<Track>, startIndex: Int) {
        if (queue.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, queue.lastIndex)
        viewModelScope.launch {
            val startTrack = queue[safeIdx]
            val playableStart = if (startTrack.isDemo) {
                repository.ensurePlayableTrackUri(startTrack)
            } else startTrack
            val initialQueue = queue.mapIndexed { idx, item ->
                if (idx == safeIdx) playableStart else item
            }
            playerController.playQueueOrdered(initialQueue, safeIdx)
            prewarmRemainingDemoTracks(queue, excludeIndex = safeIdx)
        }
    }

    private fun handlePlayShuffled(queue: List<Track>) {
        if (queue.isEmpty()) return
        val shuffled = if (queue.size > 1) queue.shuffled() else queue
        viewModelScope.launch {
            val startTrack = shuffled.first()
            val playableStart = if (startTrack.isDemo) {
                repository.ensurePlayableTrackUri(startTrack)
            } else startTrack
            val initialQueue = shuffled.mapIndexed { idx, item ->
                if (idx == 0) playableStart else item
            }
            playerController.playQueueShuffled(
                queue = initialQueue,
                alreadyShuffled = true,
                originalQueue = queue
            )
            prewarmRemainingDemoTracks(shuffled, excludeIndex = 0)
        }
    }

    private fun handlePlayQueue(queue: List<Track>, startIndex: Int) {
        if (queue.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, queue.lastIndex)
        viewModelScope.launch {
            val startTrack = queue[safeIdx]
            val playableStart = if (startTrack.isDemo) {
                repository.ensurePlayableTrackUri(startTrack)
            } else startTrack
            val initialQueue = queue.mapIndexed { idx, item ->
                if (idx == safeIdx) playableStart else item
            }
            playerController.playQueue(initialQueue, safeIdx)
            prewarmRemainingDemoTracks(queue, excludeIndex = safeIdx)
        }
    }

    private fun prewarmRemainingDemoTracks(queue: List<Track>, excludeIndex: Int) {
        if (queue.any { it.isDemo && !it.contentUri.startsWith("file://") }) {
            viewModelScope.launch(Dispatchers.IO) {
                queue.forEachIndexed { idx, item ->
                    if (idx != excludeIndex && item.isDemo && !item.contentUri.startsWith("file://")) {
                        val playable = repository.ensurePlayableTrackUri(item)
                        playerController.replaceQueueItemMediaUri(playable)
                        updateTrackInState(playable)
                    }
                }
            }
        }
    }

    private fun handleTrackChanged(track: Track) {
        // 1. Resolve lyrics: Demo -> Downloaded cache -> Local .lrc/.txt -> Embedded -> Online fetch.
        lyricsFetchJob?.cancel()
        lyricsFetchJob = viewModelScope.launch(Dispatchers.IO) {
            if (track.isDemo) {
                playerController.setLyrics(
                    lyrics = DemoCrateData.lyricsForTrack(track.id),
                    forTrackId = track.id,
                    source = "Demo"
                )
                return@launch
            }

            // (a) Already-downloaded local cache file (zero network!)
            lyricsFetcher.getCachedLyrics(track.artist, track.title, track.album)?.let { cached ->
                val (lines, _) = LrcParser.parseAuto(cached.content)
                if (lines.isNotEmpty()) {
                    playerController.setLyrics(lines, track.id, source = cached.source)
                    return@launch
                }
            }

            // (b) Local .lrc / .txt file (sibling, ./Lyrics/, or /storage/emulated/0/Lyrics/)
            val (localLines, localSource) = LrcParser.loadLocalLyrics(
                audioFilePath = track.filePath,
                artist = track.artist,
                title = track.title
            )
            if (localLines.isNotEmpty()) {
                playerController.setLyrics(localLines, track.id, source = localSource)
                return@launch
            }

            // (c) Embedded ID3v2 USLT / FLAC Vorbis Comment / MP4 ©lyr tag
            val embeddedRaw = EmbeddedLyricsExtractor.extract(
                context = getApplication(),
                contentUri = track.contentUri,
                mimeType = track.mimeType,
                filePath = track.filePath
            )
            if (!embeddedRaw.isNullOrBlank()) {
                val (embeddedLines, _) = LrcParser.parseAuto(embeddedRaw)
                if (embeddedLines.isNotEmpty()) {
                    playerController.setLyrics(embeddedLines, track.id, source = "Embedded")
                    return@launch
                }
            }

            playerController.setLyrics(emptyList(), track.id, source = "")

            // (d) Online lookup & permanent local download when enabled
            if (_settings.value.autoFetchMissingLyrics) {
                fetchLyricsOnlineInternal(track, forceRetryMiss = false)
            }
        }

        // 2. Immediately apply cached album seed color, then compute via Palette if missing.
        val cachedAlbum = _libraryState.value.albums.firstOrNull { it.albumId == track.albumId }
        val instantColor = cachedAlbum?.vibrantColorArgb ?: cachedAlbum?.dominantColorArgb
        if (instantColor != null) {
            playerController.setArtworkSeedColor(instantColor, track.id)
        } else {
            viewModelScope.launch {
                val colors = repository.extractAlbumColors(
                    albumId = track.albumId,
                    artworkUri = track.displayArtUri
                )
                val seed = colors.vibrantColorArgb ?: colors.dominantColorArgb
                if (seed != null) {
                    applyAlbumColorsToLibrary(track.albumId, colors.dominantColorArgb, colors.vibrantColorArgb)
                    playerController.setArtworkSeedColor(seed, track.id)
                }
            }
        }

        // 3. Lazily enrich exact bitrate/sample rate/bit depth via MediaMetadataRetriever.
        if (!track.isDemo) {
            viewModelScope.launch {
                val tech = repository.loadTrackTechInfo(track)
                if (tech != null) {
                    val enriched = track.copy(
                        bitrateKbps = tech.bitrateKbps,
                        sampleRateHz = tech.sampleRateHz,
                        bitDepth = tech.bitDepth,
                        genre = tech.genre.ifBlank { track.genre }
                    )
                    updateTrackInState(enriched)
                }
            }
        }

        // 4. If cover is missing on a real local track and auto-fetch is enabled, fetch immediately.
        if (!track.isDemo && _settings.value.autoFetchMissingArtwork) {
            viewModelScope.launch {
                if (!repository.hasReadableLocalArtwork(track.displayArtUri)) {
                    val album = cachedAlbum ?: AlbumCrate(
                        albumId = track.albumId,
                        title = track.album,
                        artist = track.artist,
                        tracks = listOf(track)
                    )
                    fetchAndApplyAlbumArtwork(album, forceRetryMiss = false)
                }
            }
        }
    }

    private fun handleTrackStartedPlaying(track: Track) {
        viewModelScope.launch(Dispatchers.IO) {
            database.playHistoryDao().recordPlay(track.id)
        }
    }

    private fun handleListenTick(track: Track, deltaMs: Long, isNewStart: Boolean) {
        if (deltaMs <= 0L || track.isDemo) return
        val nowMs = System.currentTimeMillis()
        viewModelScope.launch(Dispatchers.IO) {
            listenDbMutex.withLock {
                val statsDao = database.listeningStatsDao()
                if (isNewStart || activeListenEventId == null) {
                    val latestSession = statsDao.getLatestSession()
                    val sessionId = if (latestSession != null &&
                        (nowMs - latestSession.endedAtMs) <= ListeningStatsCalculator.MAX_SESSION_GAP_MS
                    ) {
                        statsDao.updateSession(
                            sessionId = latestSession.sessionId,
                            endedAtMs = nowMs,
                            deltaMs = deltaMs,
                            trackDelta = 1
                        )
                        latestSession.sessionId
                    } else {
                        statsDao.insertSession(
                            ListeningSessionEntity(
                                startedAtMs = (nowMs - deltaMs).coerceAtLeast(0L),
                                endedAtMs = nowMs,
                                totalListenMs = deltaMs,
                                trackCount = 1
                            )
                        )
                    }
                    activeListenSessionId = sessionId

                    val startedMs = (nowMs - deltaMs).coerceAtLeast(0L)
                    val zoned = Instant.ofEpochMilli(startedMs).atZone(ZoneId.systemDefault())
                    val eventId = statsDao.insertEvent(
                        ListeningEventEntity(
                            trackId = track.id,
                            title = track.title,
                            artist = track.artist,
                            album = track.album,
                            genre = track.genre,
                            startedAtMs = startedMs,
                            durationListenedMs = deltaMs,
                            dayOfWeek = zoned.dayOfWeek.value, // 1=Mon..7=Sun
                            hourOfDay = zoned.hour, // 0..23
                            epochDay = zoned.toLocalDate().toEpochDay(),
                            sessionId = sessionId
                        )
                    )
                    activeListenEventId = eventId
                } else {
                    val eventId = activeListenEventId ?: return@withLock
                    statsDao.addEventDuration(eventId, deltaMs)
                    val sessionId = activeListenSessionId
                    if (sessionId != null) {
                        statsDao.updateSession(
                            sessionId = sessionId,
                            endedAtMs = nowMs,
                            deltaMs = deltaMs,
                            trackDelta = 0
                        )
                    }
                }
            }
        }
    }

    private fun fetchMissingArtworkInBackground(forceRetryMisses: Boolean) {
        if (_libraryState.value.isUsingDemoCrates) return
        artworkSweepJob?.cancel()
        artworkSweepJob = viewModelScope.launch(Dispatchers.IO) {
            if (forceRetryMisses) {
                artworkFetcher.clearNegativeCache()
            }
            val albums = _libraryState.value.albums.filter { album ->
                album.tracks.none { it.isDemo }
            }
            for (album in albums) {
                if (repository.hasReadableLocalArtwork(album.displayArtUri)) continue
                fetchAndApplyAlbumArtwork(album, forceRetryMiss = forceRetryMisses)
            }
        }
    }

    private fun fetchArtworkForAlbum(album: AlbumCrate, forceRetryMiss: Boolean) {
        if (album.tracks.all { it.isDemo }) return
        viewModelScope.launch(Dispatchers.IO) {
            fetchAndApplyAlbumArtwork(album, forceRetryMiss = forceRetryMiss)
        }
    }

    private suspend fun fetchAndApplyAlbumArtwork(album: AlbumCrate, forceRetryMiss: Boolean) {
        val sampleTrack = album.tracks.firstOrNull() ?: return
        val localUri = artworkFetcher.fetchAndCacheArtwork(
            artist = album.artist,
            album = album.title,
            trackTitle = sampleTrack.title,
            forceRetryMiss = forceRetryMiss
        ) ?: return
        val localPath = localUri.removePrefix("file://")

        val colors = repository.extractAlbumColors(
            albumId = album.albumId,
            artworkUri = localUri,
            forceRecompute = true
        )

        _libraryState.update { state ->
            val updatedTracks = state.tracks.map { t ->
                if (t.albumId == album.albumId) t.copy(resolvedArtPath = localPath) else t
            }
            val updatedAlbums = state.albums.map { a ->
                if (a.albumId == album.albumId) {
                    a.copy(
                        resolvedArtPath = localPath,
                        dominantColorArgb = colors.dominantColorArgb ?: a.dominantColorArgb,
                        vibrantColorArgb = colors.vibrantColorArgb ?: a.vibrantColorArgb,
                        tracks = a.tracks.map { t -> t.copy(resolvedArtPath = localPath) }
                    )
                } else a
            }
            val updatedArtists = state.artists.map { artist ->
                val updated = artist.tracks.map { t ->
                    if (t.albumId == album.albumId) t.copy(resolvedArtPath = localPath) else t
                }
                artist.copy(
                    tracks = updated,
                    coverArtUri = if (artist.tracks.any { it.albumId == album.albumId }) {
                        localUri
                    } else artist.coverArtUri
                )
            }
            val updatedFolders = state.folders.map { folder ->
                val updated = folder.tracks.map { t ->
                    if (t.albumId == album.albumId) t.copy(resolvedArtPath = localPath) else t
                }
                folder.copy(
                    tracks = updated,
                    coverArtUri = if (folder.tracks.any { it.albumId == album.albumId }) {
                        localUri
                    } else folder.coverArtUri
                )
            }
            val trackMap = updatedTracks.associateBy { it.id }
            state.copy(
                tracks = updatedTracks,
                albums = updatedAlbums,
                artists = updatedArtists,
                folders = updatedFolders,
                recentTracks = state.recentTracks.map { trackMap[it.id] ?: it }
            )
        }

        val currentTrack = playbackState.value.currentTrack
        val allTracksMap = _libraryState.value.tracks.associateBy { it.id }
        playerController.refreshTrackFavoritesAndArt(allTracksMap)

        if (currentTrack?.albumId == album.albumId) {
            val seed = colors.vibrantColorArgb ?: colors.dominantColorArgb
            if (seed != null) {
                playerController.setArtworkSeedColor(seed, currentTrack.id)
            }
        }
    }

    private fun applyAlbumColorsToLibrary(albumId: Long, dominant: Int?, vibrant: Int?) {
        _libraryState.update { state ->
            state.copy(
                albums = state.albums.map { album ->
                    if (album.albumId == albumId) {
                        album.copy(
                            dominantColorArgb = dominant ?: album.dominantColorArgb,
                            vibrantColorArgb = vibrant ?: album.vibrantColorArgb
                        )
                    } else album
                }
            )
        }
    }

    private fun updateTrackInState(updatedTrack: Track) {
        _libraryState.update { state ->
            val updatedTracks = state.tracks.map { if (it.id == updatedTrack.id) updatedTrack else it }
            val updatedAlbums = state.albums.map { album ->
                if (album.albumId == updatedTrack.albumId) {
                    album.copy(tracks = album.tracks.map { if (it.id == updatedTrack.id) updatedTrack else it })
                } else album
            }
            state.copy(
                tracks = updatedTracks,
                albums = updatedAlbums,
                recentTracks = state.recentTracks.map { if (it.id == updatedTrack.id) updatedTrack else it }
            )
        }
        playerController.updateCurrentTrackMetadata(updatedTrack)
    }

    private fun applyFavoriteFlags(favIds: Set<Long>) {
        _libraryState.update { state ->
            val updatedTracks = state.tracks.map { it.copy(isFavorite = it.id in favIds) }
            val trackMap = updatedTracks.associateBy { it.id }
            state.copy(
                tracks = updatedTracks,
                albums = state.albums.map { a ->
                    a.copy(tracks = a.tracks.map { trackMap[it.id] ?: it.copy(isFavorite = it.id in favIds) })
                },
                artists = state.artists.map { ar ->
                    ar.copy(tracks = ar.tracks.map { trackMap[it.id] ?: it.copy(isFavorite = it.id in favIds) })
                },
                folders = state.folders.map { f ->
                    f.copy(tracks = f.tracks.map { trackMap[it.id] ?: it.copy(isFavorite = it.id in favIds) })
                },
                recentTracks = state.recentTracks.map { trackMap[it.id] ?: it.copy(isFavorite = it.id in favIds) },
                favoriteTrackIds = favIds
            )
        }
        val trackMap = _libraryState.value.tracks.associateBy { it.id }
        playerController.refreshTrackFavoritesAndArt(trackMap)
    }

    private fun rebuildRecentTracks() {
        _libraryState.update { state ->
            val trackMap = state.tracks.associateBy { it.id }
            val mapped = recentTrackIdsCache.mapNotNull { trackMap[it] }
            state.copy(recentTracks = mapped)
        }
    }

    private fun toggleFavorite(trackId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            database.favoriteDao().toggleFavorite(trackId)
        }
    }

    private fun createCrate(name: String, description: String) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            database.userCrateDao().insertCrate(
                dev.platter.vinyl.data.UserCrateEntity(
                    name = cleanName,
                    description = description.trim()
                )
            )
        }
    }

    private fun renameCrate(crateId: Long, name: String, description: String) {
        val cleanName = name.trim()
        if (cleanName.isBlank() || crateId < 0L) return
        viewModelScope.launch(Dispatchers.IO) {
            database.userCrateDao().updateCrateDetails(crateId, cleanName, description.trim())
        }
    }

    private fun deleteCrate(crateId: Long) {
        if (crateId < 0L) return
        viewModelScope.launch(Dispatchers.IO) {
            database.userCrateDao().deleteCrateById(crateId)
        }
    }

    private fun addTrackToCrate(crateId: Long, trackId: Long) {
        if (crateId < 0L) return
        viewModelScope.launch(Dispatchers.IO) {
            val nextPos = database.userCrateDao().getNextPosition(crateId)
            database.userCrateDao().insertTrackRef(
                dev.platter.vinyl.data.CrateTrackCrossRef(
                    crateId = crateId,
                    trackId = trackId,
                    position = nextPos
                )
            )
            val art = _libraryState.value.tracks.firstOrNull { it.id == trackId }?.displayArtUri
            if (!art.isNullOrBlank()) {
                database.userCrateDao().updateCrateCover(crateId, art)
            }
        }
    }

    private fun removeTrackFromCrate(crateId: Long, trackId: Long) {
        if (crateId < 0L) return
        viewModelScope.launch(Dispatchers.IO) {
            database.userCrateDao().removeTrackFromCrate(crateId, trackId)
        }
    }

    private fun updateSettings(transform: TurntableSettings.() -> TurntableSettings) {
        val next = _settings.value.transform()
        _settings.value = next
        playerController.updateSettings(next)
        viewModelScope.launch {
            settingsStore.saveSettings(next)
        }
    }

    private fun updateEq(transform: EqState.() -> EqState) {
        val next = _eqState.value.transform()
        _eqState.value = next
        playerController.applyEqState(next)
        viewModelScope.launch {
            settingsStore.saveEqState(next)
        }
    }

    private fun fetchLyricsOnlineForTrack(track: Track, forceRetryMiss: Boolean) {
        lyricsFetchJob?.cancel()
        lyricsFetchJob = viewModelScope.launch(Dispatchers.IO) {
            fetchLyricsOnlineInternal(track, forceRetryMiss = forceRetryMiss)
        }
    }

    private suspend fun fetchLyricsOnlineInternal(track: Track, forceRetryMiss: Boolean) {
        playerController.setLyricsFetching(isFetching = true, forTrackId = track.id)
        val result = lyricsFetcher.fetchAndSaveLyrics(
            artist = track.artist,
            title = track.title,
            album = track.album,
            durationMs = track.durationMs,
            forceRetryMiss = forceRetryMiss
        )
        if (result != null) {
            val (lines, _) = LrcParser.parseAuto(result.content)
            playerController.setLyrics(lines, track.id, source = result.source)
        } else {
            playerController.setLyricsFetching(isFetching = false, forTrackId = track.id)
        }
    }

    override fun onCleared() {
        artworkSweepJob?.cancel()
        lyricsFetchJob?.cancel()
        playerController.release()
        super.onCleared()
    }
}
