# Euphonia — Architecture Notes

Living map of the codebase Euphonia is built on (LastWave 5.3.0, GPL-3.0).
Written before any Euphonia change, to keep our additions isolated.

## 1. Modules

| Module | Package | Role |
|---|---|---|
| `:app` | `com.lastwave.app` (namespace kept; `applicationId` is now `com.euphonia.music`) | The Android app: Compose UI, playback service, InnerTube client, Room/DataStore, widgets, native audio. |
| `:audio:decent-usb-audio-driver` | `com.decent.usbaudio` | C++/CMake USB Audio Class driver used for bit-perfect exclusive output. |

Build facts: AGP 9.1.1, Kotlin 2.4.10, Gradle 9.3.1, `compileSdk 37`,
`minSdk 29` (optional `-PminSdk=24`), `targetSdk 35`, JVM 17, KSP + Hilt,
R8 + resource shrinking in `release` (a `rawRelease` variant disables both).
Native: `app/src/main/cpp` (Oboe, SoXR, DSP/EQ, direct output) and the USB
driver, both with 16 KB page alignment.

## 2. Source map (`app/src/main/java/com/lastwave/app`)

- **Entry**: `LastWaveApplication` (Hilt, Coil image loader, diagnostics,
  locale wrap). `MainActivity.kt` → `MainShellActivity` → `LastWaveNavHost`
  (`ui/navigation/NavGraph.kt`, routes in `ui/navigation/Screen.kt`) inside
  `PlayerHost`. `MainShell` hosts a 3-tab pager: Feed, Stats, Library
  (playlists).
- **data/** — repositories and domain logic:
  - `music/` — local InnerTube client (`InnerTubeMusicApi`,
    `InnerTubeMusicApiParsers`, `InnerTubeMusicApiStreamResolver`), InnerTubeX
    reflection adapter (`InnerTubeXStreamExtractor`), NewPipe fallback,
    stream URL/cipher helpers.
  - `local/` — DataStore preferences (`SettingsPreferences`,
    `ThemePreferences`), Room entities/DAOs (`local/db/`).
  - `playlist/` — `PlaylistRepository`, `LikedSongsManager`, importers
    (Spotify, Apple Music, CSV/M3U/text), `PlaylistImportManager`, export.
  - `spotify/` — Spotify OAuth/session, Web Player API, recommendations.
  - `ytmusic/` — YouTube Music account sync (browse ids, edit, likes).
  - `lyrics/` — LRCLIB, Apple Music, Kugou, Musixmatch, etc. + sanitizing.
  - `download/`, `localmusic/`, `lossless/`, `addon/`, `autoeq/`, `canvas/`,
    `backup/`, `update/`, `jam/`, `scrobbler/`, `podcast/`, `video/`.
- **playback/** — `MusicPlaybackService` (`MediaBrowserServiceCompat`,
  `MediaSessionCompat`, notification, Android Auto), the singleton
  `MusicPlayer` (ExoPlayer Media3 1.9 + native DSP + USB), `resolve/`
  (generation-guarded stream resolver + prefetch + cache), `MusicPlayerQueue`,
  `MusicPlayerUsb`, `NativeProcessingAudioSink`, `UsbBitPerfectOutput`,
  `OriginOsMusicCard` (vivo/iQOO lockscreen card + Origin Island lyrics).
- **ui/** — feature packages (`feed`, `home`, `playlist`, `player`, `search`,
  `settings`, `theme`, `common`, `shell`, album/artist, auth, download,
  discover, genres, jam, podcast, stats, update).
- **di/**, **widget/** (Glance + RemoteViews), **presence/** (Discord),
  **diagnostics/** (log/tombstone recorder).

## 3. Playback pipeline

1. UI asks `MusicPlayer.play(tracks, startIndex)` (singleton owned by
   `MusicPlaybackService`). A `PlayableTrack` carries the YouTube video id,
   title/artist/album, artwork and optional local/addon URL.
2. `MusicPlayer` resolves the stream through `StreamResolveCoordinator`
   → `PlaybackResolver` (token/generation guarded, one user selection wins)
   → `StreamExtraction` → `YouTubeStreamExtractor` (local InnerTube player
   request) with `InnerTubeXStreamExtractor` (reflection) and NewPipe fallback.
   Shorts/URLs are fetched in bounded ranges (`ChunkedRangeDataSource`).
3. The resolved URL is handed to Media3 ExoPlayer (OkHttp data source, HLS,
   DASH, FFmpeg audio decoder). Quality/lossless upgrades swap the media item
   without losing position.
4. Audio leaves ExoPlayer either through the platform `AudioSink` or through
   `NativeProcessingAudioSink` → Oboe/AudioTrack or the exclusive USB driver.
   The C++ `DspProcessor`/`ParametricEq` apply EQ, AutoEQ, loudness and
   automix before output; the native bridge validates the caller package
   against an allowlist (`SecretsBridge.cpp`).
5. `MusicPlaybackService` publishes `MediaSessionCompat` metadata/state,
   builds the MediaStyle notification (system MediaStyle is forced on
   Chinese OEM skins including vivo/OriginOS), and feeds
   `OriginOsMusicCard` when the manufacturer is vivo/iQOO.

Search → play data flow:
`SearchViewModel` → `InnerTubeMusicApi.searchSongs()` → `YouTubeMusicTrack`
→ `PlayableTrack` → `MusicPlayer.play()` → resolver → ExoPlayer → audio sink.

## 4. Playlist storage

- Room DB `AppDatabase` v15, table `saved_playlists`
  (`SavedPlaylistEntity`): `id`, `title`, `subtitle`, `mode`, `tracksJson`
  (serialized `GeneratedTrack` list, chunked reads for >2 MB rows),
  `createdAtMillis`, `discoverSignature`, `customCoverUri`, `isPinned`.
- `PlaylistRepository` is the only writer (`save`, `getAll`,
  `ensureLikedSongs`, compare-and-swap sync helpers). Queue/position
  persistence lives in `MusicPlayer` (JSON snapshot), not in this table.
- YouTube Music mirrors are represented by a remote playlist id on
  `SavedPlaylist`; all writes go through `MusicPlayer`/`ytmusic` sync code.

## 5. Liquid Glass UI structure

- `ui/theme/LiquidGlass.kt` — the single glass engine:
  - `LiquidGlassSurface` / `Modifier.liquidGlassChrome` / `liquidGlass(...)`
  - `LiquidGlassPreset` (BottomNavigation, MiniPlayer, PlayerControls,
    FloatingControls, Header, ModalSheet, ContextMenu, Overlay, Card)
  - `LocalLiquidGlass`, `LocalLiquidGlassBackdrop`, `rememberLayerBackdrop`,
    `liquidGlassSource`, `isLiquidGlassBackdropSupported()`
  - Uses Kyant `backdrop` (blur/lens/color controls) and FletchMcKee `liquid`
    on Android 13+; requires API 31+ and a hardware-accelerated, non-low-RAM
    device, otherwise callers fall back to tinted surfaces. There is no AGSL
    `RuntimeShader` in this path.
- `ui/common/GlassHeaderLayout.kt` — header floats over scrollable content and
  refracts it; `ExpressiveHeader` draws the glass header.
- `ui/theme/Theme.kt`, `Md3SchemeBuilder.kt`, `Shape.kt`, `Type.kt`,
  `ExpressiveMotion.kt` — Monet/dynamic color, 19 palettes, Light/Dark/Pure
  Black, Material 3 Expressive shapes and springs.
- Existing screens (e.g. `ExternalPlaylistImportScreen`) already use
  `GlassHeaderLayout` + `ExpressiveHeader`, so new Euphonia screens reuse the
  same pattern and components without altering them.

## 6. Existing playlist import / export

- **Link import**: `ui/settings/ExternalPlaylistImportScreen.kt` +
  `ExternalPlaylistImportViewModel.kt`; provider detection in
  `data/playlist/ExternalPlaylistModels.kt` (`ExternalPlaylistLink`).
  `SpotifyPlaylistImporter` scrapes public Spotify pages / uses the connected
  Spotify session; `AppleMusicPlaylistImporter` reads public Apple Music
  pages. `PlaylistImportManager.importExternalPlaylist()` matches rows and
  saves a `custom` playlist.
- **File import**: `data/playlist/CsvPlaylistImporter.kt` already parses CSV
  (Exportify, generic headers, quoted/multiline repair), M3U/M3U8 and plain
  `Artist - Title` text, matches via `InnerTubeMusicApi.searchSongs`
  (concurrency-limited), and returns `CsvImportResult` with `matchedCount`.
- **Account imports**: Spotify account playlists/liked songs
  (`SpotifyPlaylistImporter`), YouTube Music playlists/likes
  (`YouTubePlaylistImportScreen`, `PlaylistImportManager`).
- **Export**: `ui/playlist/PlaylistExportSheet.kt` (CSV + M3U save/share),
  `util/FileExportHelper.kt`; library backup in `data/backup/`.

## 7. Facts that constrain Euphonia work

- `applicationId` is switching to `com.euphonia.music`. Native code checks the
  caller package (`SecretsBridge.cpp`) — the new id must be added there or
  lossless addon playback fails. The vivo Origin build keeps
  `com.tencent.qqmusic` behind `-PvivoOrigin=true`.
- `targetSdk 35`; foreground media playback service and
  `POST_NOTIFICATIONS` are already declared. WorkManager is present
  transitively (Glance) but its boot receiver is deliberately removed, so
  large import jobs need an explicit foreground service/notification and must
  not rely on boot rescheduling.
- Upstream already handles `onTaskRemoved`, restores a persisted queue, uses
  MediaStyle on vivo/OriginOS and speaks to the OriginOS music card. Euphonia
  adds guidance, health checks and perf options around this, not a parallel
  player stack.
- Tests: JUnit 4 + Truth + MockK + Robolectric under
  `app/src/test/java/com/lastwave/app`; instrumented tests under
  `app/src/androidTest`.
