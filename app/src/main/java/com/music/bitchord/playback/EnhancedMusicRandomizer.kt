package com.music.bitchord.playback

import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.stats.ListeningStats
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.math.ln
import kotlin.random.Random

/**
 * Spotify-style smart infinite track selection for AutoPlay / infinite radio.
 *
 * Instead of appending YouTube Music's deterministic top-N watch-next list as-is,
 * this blends multi-seed session context with local listening tastes, recency
 * cooldowns, clean-version hygiene, and Maximal Marginal Relevance (MMR)
 * diversity-aware stochastic sampling so the infinite stream feels cohesive,
 * varied, and tailored like Spotify Autoplay.
 */
internal object EnhancedMusicRandomizer {

    private const val SECONDARY_TIMEOUT_MS = 2_500L
    private const val DISCOVERY_HOP_TIMEOUT_MS = 2_000L
    private const val TWO_HOURS_MS = 2L * 60 * 60 * 1000
    private const val TWELVE_HOURS_MS = 12L * 60 * 60 * 1000
    private const val TWO_DAYS_MS = 48L * 60 * 60 * 1000

    private data class CandidateSignal(
        val song: Song,
        var primaryRank: Int = Int.MAX_VALUE,
        var secondaryRank: Int = Int.MAX_VALUE,
        var discoveryRank: Int = Int.MAX_VALUE,
    ) {
        val poolCount: Int
            get() = (if (primaryRank != Int.MAX_VALUE) 1 else 0) +
                (if (secondaryRank != Int.MAX_VALUE) 1 else 0) +
                (if (discoveryRank != Int.MAX_VALUE) 1 else 0)
    }

    suspend fun selectTracks(
        existing: List<Song>,
        seedSong: Song,
        primarySeedId: String,
        limit: Int,
        preferVideos: Boolean,
        random: Random = Random.Default,
    ): Result<List<Song>> = coroutineScope {
        if (limit <= 0) return@coroutineScope Result.success(emptyList())

        val seedArtists = QueueBuilder.artistSet(seedSong.artist)
        // Find a recent distinct-artist song from the active queue/session to anchor the
        // multi-seed vibe trajectory (like Spotify's recent-context radio fusion).
        val secondaryAnchor = existing.asReversed()
            .asSequence()
            .filter { !QueueBuilder.isSameRecording(it, seedSong) }
            .firstOrNull { candidate ->
                val artists = QueueBuilder.artistSet(candidate.artist)
                artists.isNotEmpty() && artists.none { it in seedArtists }
            }

        val primaryDeferred = async {
            YtMusicRepository.radio(primarySeedId, preferVideo = preferVideos)
        }
        val secondaryDeferred = async {
            if (secondaryAnchor == null) return@async emptyList<Song>()
            withTimeoutOrNull(SECONDARY_TIMEOUT_MS) {
                val secondarySeedId = youtubeSeedFor(secondaryAnchor) ?: return@withTimeoutOrNull emptyList()
                if (secondarySeedId == primarySeedId) return@withTimeoutOrNull emptyList()
                YtMusicRepository.radio(secondarySeedId, preferVideo = preferVideos).getOrNull().orEmpty()
            }.orEmpty()
        }

        val primaryTracks = primaryDeferred.await().getOrElse { return@coroutineScope Result.failure(it) }
        val secondaryTracks = secondaryDeferred.await()

        val filteredPrimary = filterVideoPreference(primaryTracks, preferVideos)
        val filteredSecondary = filterVideoPreference(secondaryTracks, preferVideos)

        val signals = LinkedHashMap<String, CandidateSignal>()
        fun absorb(list: List<Song>, source: Int) {
            list.forEachIndexed { idx, song ->
                if (existing.any { QueueBuilder.isSameRecording(it, song) }) return@forEachIndexed
                val dedupKey = recordingKey(song)
                val existingEntry = signals[dedupKey]
                if (existingEntry == null) {
                    val entry = CandidateSignal(song)
                    when (source) {
                        0 -> entry.primaryRank = idx
                        1 -> entry.secondaryRank = idx
                        else -> entry.discoveryRank = idx
                    }
                    signals[dedupKey] = entry
                } else {
                    when (source) {
                        0 -> existingEntry.primaryRank = minOf(existingEntry.primaryRank, idx)
                        1 -> existingEntry.secondaryRank = minOf(existingEntry.secondaryRank, idx)
                        else -> existingEntry.discoveryRank = minOf(existingEntry.discoveryRank, idx)
                    }
                }
            }
        }

        absorb(filteredPrimary, source = 0)
        absorb(filteredSecondary, source = 1)

        // If the pool is thin (e.g. long listening session with many already-heard tracks),
        // expand one hop from a fresh mid-rank primary candidate for deeper discovery.
        if (signals.size < limit + 6 && filteredPrimary.size >= 4) {
            val hopSong = filteredPrimary
                .drop(2)
                .firstOrNull { cand ->
                    val artists = QueueBuilder.artistSet(cand.artist)
                    artists.none { it in seedArtists } && !QueueBuilder.isSameRecording(cand, seedSong)
                }
            if (hopSong != null) {
                val hopTracks = withTimeoutOrNull(DISCOVERY_HOP_TIMEOUT_MS) {
                    val hopId = youtubeSeedFor(hopSong) ?: return@withTimeoutOrNull emptyList()
                    YtMusicRepository.radio(hopId, preferVideo = preferVideos).getOrNull().orEmpty()
                }.orEmpty()
                absorb(filterVideoPreference(hopTracks, preferVideos), source = 2)
            }
        }

        if (signals.isEmpty()) {
            return@coroutineScope Result.success(
                QueueBuilder.extend(existing, primaryTracks, limit, preferVideos = preferVideos),
            )
        }

        val taste = ListeningStats.tasteSnapshot()
        val nowMs = System.currentTimeMillis()
        val seedDurationSec = parseDurationSeconds(seedSong.durationText)
        val seedAllowsNoisyVariants = NOISY_VARIANT_RE.containsMatchIn(seedSong.title)

        // Recent artist window from the tail of the current queue so we never repeat an artist right away.
        val recentQueueArtists = existing.takeLast(5).map { QueueBuilder.artistSet(it.artist) }
        val lastQueueArtists = existing.lastOrNull()?.let { QueueBuilder.artistSet(it.artist) }.orEmpty()
        val lastQueueAlbum = existing.lastOrNull()?.albumId?.takeIf { it.isNotBlank() }

        // Precompute static base utility score per candidate.
        val remaining = signals.values.map { sig ->
            val song = sig.song
            val artists = QueueBuilder.artistSet(song.artist)
            var score = 0.0

            // 1. Relevance from primary & secondary radio rank (smooth reciprocal decay).
            if (sig.primaryRank != Int.MAX_VALUE) {
                score += 1.45 / (1.0 + 0.075 * sig.primaryRank)
            }
            if (sig.secondaryRank != Int.MAX_VALUE) {
                score += 1.05 / (1.0 + 0.085 * sig.secondaryRank)
            }
            if (sig.discoveryRank != Int.MAX_VALUE) {
                score += 0.65 / (1.0 + 0.10 * sig.discoveryRank)
            }

            // 2. Cross-seed collaborative bridge bonus (strong Spotify-like vibe cohesion).
            if (sig.poolCount >= 2) {
                score += 1.35 * (sig.poolCount - 1)
            }

            // 3. Personal taste affinity (comfort) + discovery balance (freshness).
            val bestArtistAffinity = artists.maxOfOrNull { taste.artistAffinity[it] ?: 0f } ?: 0f
            score += 0.55 * bestArtistAffinity

            val plays = taste.trackPlays[song.videoId] ?: 0
            score += when {
                plays == 0 -> 0.45 // Fresh discovery boost
                plays in 1..3 -> 0.22 // Light familiarity sweet spot
                plays in 4..8 -> 0.0
                else -> -0.35 // Avoid overplaying the same top tracks
            }

            // 4. Recency cooldown decay.
            val lastPlayed = taste.recentTrackLastMs[song.videoId] ?: 0L
            if (lastPlayed > 0L) {
                val ageMs = (nowMs - lastPlayed).coerceAtLeast(0L)
                score -= when {
                    ageMs < TWO_HOURS_MS -> 2.40
                    ageMs < TWELVE_HOURS_MS -> 1.25
                    ageMs < TWO_DAYS_MS -> 0.55
                    else -> 0.0
                }
            }

            // 5. Duration & clean-track hygiene.
            val durSec = parseDurationSeconds(song.durationText)
            if (durSec != null) {
                val longSeed = (seedDurationSec ?: 0) > 720
                score += when {
                    durSec in 80..450 -> 0.20
                    durSec < 65 -> -0.85
                    durSec > 720 && !longSeed -> -0.95
                    else -> 0.0
                }
            }
            if (!seedAllowsNoisyVariants && NOISY_VARIANT_RE.containsMatchIn(song.title)) {
                score -= 0.55
            }

            // 6. Mild penalty for artists already saturated in the recent queue tail.
            val recentHits = recentQueueArtists.count { qArtists -> artists.any { it in qArtists } }
            if (recentHits > 0) {
                score -= 0.45 * recentHits
            }

            ScoredCandidate(
                song = song,
                artists = artists,
                baseScore = score,
            )
        }.toMutableList()

        // Iterative MMR + Gumbel-Max stochastic selection:
        // Pick one track at a time, updating dynamic artist/album cooldowns after every pick.
        val picked = ArrayList<Song>(limit)
        val pickedArtistCounts = HashMap<String, Int>()
        val recentPickedArtists = ArrayDeque<Set<String>>()
        if (lastQueueArtists.isNotEmpty()) recentPickedArtists.addLast(lastQueueArtists)
        var previousAlbumId = lastQueueAlbum

        val richPool = remaining.size >= limit * 2
        val perArtistHardCap = if (richPool) 1 else QueueBuilder.PER_ARTIST_LIMIT
        val seedArtistHardCap = 2

        for (slot in 0 until limit) {
            if (remaining.isEmpty()) break

            // Slot 0 (immediate Next Up) is tighter for a seamless sonic transition;
            // later slots increase serendipity slightly so infinite playback keeps evolving.
            val temperature = if (slot == 0) 0.28 else 0.48

            var bestIdx = -1
            var bestValue = Double.NEGATIVE_INFINITY

            for (i in remaining.indices) {
                val cand = remaining[i]
                val leadKey = cand.artists.minOrNull()
                if (leadKey != null) {
                    val isSeedArtist = cand.artists.any { it in seedArtists }
                    val cap = if (isSeedArtist) seedArtistHardCap else perArtistHardCap
                    val count = pickedArtistCounts[leadKey] ?: 0
                    // Enforce strict cap whenever we still have alternative candidates.
                    if (count >= cap && remaining.size > (limit - slot)) continue
                }

                var dynamicPenalty = 0.0

                // Prevent back-to-back or tightly clustered same-artist tracks.
                val prevArtists = recentPickedArtists.lastOrNull()
                if (prevArtists != null && cand.artists.any { it in prevArtists }) {
                    dynamicPenalty += 3.50
                } else {
                    val nearbyHits = recentPickedArtists.count { rArtists -> cand.artists.any { it in rArtists } }
                    if (nearbyHits > 0) dynamicPenalty += 1.65 * nearbyHits
                }

                // Avoid playing two tracks from the exact same album consecutively.
                val albumId = cand.song.albumId?.takeIf { it.isNotBlank() }
                if (albumId != null && albumId == previousAlbumId) {
                    dynamicPenalty += 0.85
                }

                // Gumbel-Max noise for calibrated probabilistic sampling (never deterministic loop).
                val u = random.nextDouble().coerceIn(1e-7, 1.0 - 1e-7)
                val gumbel = -ln(-ln(u)) * temperature
                val total = cand.baseScore - dynamicPenalty + gumbel

                if (total > bestValue) {
                    bestValue = total
                    bestIdx = i
                }
            }

            if (bestIdx < 0) {
                // Fallback if every remaining candidate hit the soft cap.
                bestIdx = remaining.indices.maxByOrNull { remaining[it].baseScore } ?: break
            }

            val chosen = remaining.removeAt(bestIdx)
            picked.add(chosen.song)

            chosen.artists.minOrNull()?.let { key ->
                pickedArtistCounts[key] = (pickedArtistCounts[key] ?: 0) + 1
            }
            if (chosen.artists.isNotEmpty()) {
                recentPickedArtists.addLast(chosen.artists)
                while (recentPickedArtists.size > 4) recentPickedArtists.removeFirst()
            }
            previousAlbumId = chosen.song.albumId?.takeIf { it.isNotBlank() }
        }

        Result.success(picked)
    }

    private data class ScoredCandidate(
        val song: Song,
        val artists: Set<String>,
        val baseScore: Double,
    )

    private fun filterVideoPreference(candidates: List<Song>, preferVideos: Boolean): List<Song> {
        val songsOnly = candidates.filterNot { it.isVideo }
        val videosOnly = candidates.filter { it.isVideo }
        return when {
            preferVideos && videosOnly.size >= QueueBuilder.MIN_VIDEO_STATION -> videosOnly
            preferVideos -> candidates
            else -> songsOnly.ifEmpty { candidates }
        }
    }

    private fun recordingKey(song: Song): String {
        val normTitle = QueueBuilder.normalisedTitle(song.title)
        if (normTitle.isEmpty()) return song.videoId
        val leadArtist = QueueBuilder.artistSet(song.artist).minOrNull().orEmpty()
        return "$normTitle|$leadArtist"
    }

    private fun parseDurationSeconds(text: String?): Int? {
        if (text.isNullOrBlank()) return null
        val parts = text.trim().split(':').mapNotNull { it.trim().toIntOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> null
        }
    }

    private val NOISY_VARIANT_RE = Regex(
        """\b(?:sped\s*up|slowed|reverb|nightcore|8d\s*audio|karaoke|instrumental|live\s+at|concert\s+version)\b""",
        RegexOption.IGNORE_CASE,
    )
}
