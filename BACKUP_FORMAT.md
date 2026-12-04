# AMAN MUSIC backup format (version 1)

UTF-8 JSON, written through Android's file picker, never uploaded. It contains NO audio.

```json
{
  "format": "aman-music-backup",
  "version": 1,
  "createdAt": 1733100000000,
  "includes": ["library", "favorites", "playlists"],
  "songs": [
    { "id": 12, "uri": "content://...", "title": "…", "artist": "…", "album": "…", "albumArtist": "…",
      "durationMs": 215000,
      "addedAt": 1730000000000, "lastPlayedAt": 1732000000000, "playCount": 4,   // only when "library" is included
      "favorite": true }                                                         // only when "favorites" is included
  ],
  "playlists": [ { "name": "Gym", "songIds": [12, 7, 30] } ]   // ids refer to "songs[].id"; order = play order
}
```
Validation before anything is imported: valid JSON; `format` matches; `version` is 1..supported (newer is refused);
every song has an id (unique) and a title; every playlist has a name and only references songs in the file.
A bad file is rejected with a plain-language reason and nothing is changed.

Restore rules (merge, never overwrite): a song matches an existing one by file location, otherwise by title+artist+album
(+ duration within 2 s). Matched songs keep their data; favorites are only ever turned ON; play counts take the higher value.
Unmatched songs are added marked "file missing". Playlists with the same name (ignoring case) are merged, others created;
songs already in a playlist are skipped. No music file is read, changed or deleted.

Limitation: `uri` values are Android storage-access links. They normally stop working on another phone or after reinstalling,
so restored songs show "file missing" until relinked (Library tools > Relink, or Relink from a folder).
