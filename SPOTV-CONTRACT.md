# Spotv lyrics integration

Nocturne can render genuine timing when an active media app publishes the metadata described below. Spotv and SpotifyTablet have internal MobileLyrics adapters for line and word data. The Spotv manifest inspected exposed a launcher activity and no lyrics service. Spotv lyrics require a cooperating provider change. Nocturne has no connection to the internal adapters.

## Active media session metadata v1

A player may opt in by publishing a JSON string in Android MediaMetadata under `com.almog.nocturnetv.lyrics.v1`. Only publish lyrics the player and user have permitted to appear in session metadata. Other authorized Android media clients can also read that metadata. Keep lyrics that require caller-level privacy in a separate private provider.

Set Android MEDIA_ID to an opaque, nonempty ID that changes with the track. Supply the song duration in Android MediaMetadata and real playback positions in PlaybackState. Set or clear the lyrics key alongside MEDIA_ID in the same metadata publication. For an unavailable lyric, clear the key. Keep track IDs tied to the timing of the recording, including its edit or version.

| Field | Value |
|---|---|
| schema | Integer 1 |
| mediaId | Exact match to the active session’s Android MEDIA_ID, at most 512 UTF-16 code units |
| durationMs | Optional integer equal to Android’s current track duration |
| lines | Ordered array of 1–256 line objects |

Each line has plain `text` up to 512 UTF-16 code units, inclusive `startMs`, and exclusive `endMs`. Timing must come from the provider. Lines can overlap. The most recently started active line is shown. A line may optionally provide `words`, `characters`, or both. Each array contains ordered records with integer `from` and `to` offsets into the line text, in UTF-16 code units with an exclusive end. Each record also has genuine integer `startMs` and `endMs` within the line interval. Ranges in one array must advance through both text and time without overlap. Text ranges must align with Unicode code point boundaries. Omit absent detail. Nocturne displays the active character when supplied and falls back to a timed word or line.

Keep the JSON under 48 KiB UTF-8. Lines use one visual row or wrap in the Lyrics view. Publishers need to omit control characters and HTML markup. Nocturne displays plain text and holds the data in memory only. It reads lyrics from the authorized active session and exposes the Lyrics button when the track matches and playback position is available. Playback position, seeks and session changes come from Android. If the player does not publish matching timing, the artwork view stays available.

## Optional private provider design

Implement an optional bound service in Spotv with an explicit component agreed by both apps. Require a signature permission if signing identities match. Otherwise require a certificate-pinned caller allowlist, user approval in Spotv and a revocation screen. Resolve the calling UID to the allowed package and signing certificate on every binder transaction. The client must verify the provider certificate before binding. No broadcast payloads, credentials or account identifiers.

## Private provider messages

- negotiate requests an integer major version. Reply with version 1 and actual capabilities from position, lines, words and characters. Reject unsupported majors.
- snapshot returns an opaque session-scoped trackId, increasing revision, playback state, positionMs, durationMs if known, elapsedRealtimeMs of the position sample, speed and lyrics status. Allowed statuses are unavailable, restricted, plain, lines, words and characters.
- page takes trackId, revision and a cursor. Return ordered line records and next cursor or end. Each record has text, optional genuine startMs and endMs plus optional nested word and character records of the same shape. Bound each reply to 64 KiB and 100 lines. Plain text has no timestamps.
- Register one invalidation callback while visible. Invalidate on track, seek, playback state, lyrics or permission changes. Drop old revisions and clear on disconnect, timeout, track change, revocation or exit. Keep text in memory only.

Reject invalid durations, out-of-range positions, non-finite speeds, stale IDs, malformed arrays and non-monotonic start times within a voice. Allow overlapping vocal lines. Advance from monotonic sample time only during playback. Never derive missing word or character times. Fall back to source line timing, plain text or album art. Do not enable a lyrics button until negotiation and track matching succeed. Test with synthetic fixtures and obtain separate authorization before changing Spotv.