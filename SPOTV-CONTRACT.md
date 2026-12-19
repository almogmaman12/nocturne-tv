# Proposed Spotv lyrics contract v1

Status is design only. Nocturne 30 can launch Spotv and observe authorized Android media sessions. It cannot read Spotv lyrics. Inspection of Spotv and SpotifyTablet found internal MobileLyrics adapters for line and word data. The Spotv manifest inspected exposed a launcher activity and no lyrics service. Neither project was modified.

## Provider requirements

Implement an optional bound service in Spotv with an explicit component agreed by both apps. Require a signature permission if signing identities match. Otherwise require a certificate-pinned caller allowlist, user approval in Spotv and a revocation screen. Resolve the calling UID to the allowed package and signing certificate on every binder transaction. The client must verify the provider certificate before binding. No broadcast payloads, credentials or account identifiers.

## Messages

- negotiate requests an integer major version. Reply with version 1 and actual capabilities from position, lines, words and characters. Reject unsupported majors.
- snapshot returns an opaque session-scoped trackId, increasing revision, playback state, positionMs, durationMs if known, elapsedRealtimeMs of the position sample, speed and lyrics status. Allowed statuses are unavailable, restricted, plain, lines, words and characters.
- page takes trackId, revision and a cursor. Return ordered line records and next cursor or end. Each record has text, optional genuine startMs and endMs plus optional nested word and character records of the same shape. Bound each reply to 64 KiB and 100 lines. Plain text has no timestamps.
- Register one invalidation callback while visible. Invalidate on track, seek, playback state, lyrics or permission changes. Drop old revisions and clear on disconnect, timeout, track change, revocation or exit. Keep text in memory only.

Reject invalid durations, out-of-range positions, non-finite speeds, stale IDs, malformed arrays and non-monotonic start times within a voice. Allow overlapping vocal lines. Advance from monotonic sample time only during playback. Never derive missing word or character times. Fall back to source line timing, plain text or album art. Do not enable a lyrics button until negotiation and track matching succeed. Test with synthetic fixtures and obtain separate authorization before changing Spotv.