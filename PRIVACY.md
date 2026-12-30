# VGLeadSheets Privacy Policy

The app counts how many sheets the user has seen and keeps track of which ones, to recommend sheets.
That history is stored on the device and is not sent as a whole to any server. It may be deleted at any
time from the settings menu. Opening a song, game or composer can be reported as it happens, as described
below.

The published apps, on Android and the desktop, can report how they are used through **Telemetry**, which is the app's
own. It includes the public names of the songs, games and composers you open. Settings turns it off. There are no
advertising or third-party analytics SDKs. [Earlier Android versions](#earlier-android-versions) included Firebase, from
Google.

# Telemetry

## Which builds send it

Only a release or a nightly sends Telemetry, and only when it was given a server to send to. Development
builds never send any. The address and its write token are supplied when a release or a nightly is built, and
are not in the source code. Any other build sends no Telemetry: one you make yourself from the source or a
fork, or a release made without them. It makes no request and keeps no list of unsent Events. On Android,
`debug` and `benchmark` builds never send any.

## Turning it off

Telemetry is on until you turn it off in **Settings → Privacy → Share usage and crash data**. From then on
nothing new is recorded, and what was still waiting is deleted instead of sent. Later launches send
nothing, until you turn it on again.

## What is sent

Each Event has a name, a time, a severity (always `INFO`) and a few fields:

| Event | When | Fields |
| --- | --- | --- |
| `app_open` | The app starts, or Android starts it in the background to check for new sheets | none |
| `screen_view` | A screen is open for half a second or more, and it is a different kind of screen from the last one sent | `screen`: its type, such as `Home`, `SongDetail` or `SetlistDetail`. Never which setlist, tag or other item it shows |
| `song_view` | You open a song's page | `song_id`, `song_name` and `game_name`, as in the public catalog, and `part`: the part you read, such as `Bb` |
| `game_view` | You open a game's page | `game_id` and `game_name`, as in the public catalog |
| `composer_view` | You open a composer's page | `composer_id` and `composer_name`, as in the public catalog |
| `search_performed` | A search has finished, whether it found anything or not | `result_count`: how many results, and `screen`: `Search`. Never what you searched for |
| `action` | You do one of the things listed below | `action`: its name. For some, `detail`: one value from a fixed list |
| `error` | The app logs an error. Once for each part of the app that logs one, and only a limited number each time the app runs | `operation`: the name of that part of the app, such as `ImageLoading`. Never the error's text |
| `crash` | The app crashed. Sent the next time the app starts | The kind of error, the thread it happened on, where in the code it happened, and the names of the parts of the app that had just logged an error. Not the error's message |

Android 11 and later also sends crashes in native code and "app not responding" stops as `crash` Events,
with the same fields.

The actions are:

| `action` | `detail` |
| --- | --- |
| `favorite_toggled`, `offline_toggled` | Whether it was a song, a game or a composer, and on or off, such as `song=on`. The Event doesn't say which one |
| `setlist_created` | `with_song=on` if it was made to hold a song, or `with_song=off` |
| `setlist_song_added`, `setlist_reordered`, `setlist_entry_removed`, `setlist_read`, `setlist_sheet_skipped` | none |
| `setlist_download_started`, `setlist_download_cancelled`, `setlist_download_resumed`, `setlist_download_stopped` | none |
| `setting_changed` | The setting and its new value: `theme`, `sheet_colors`, `keep_screen_on`, `scroll_freely` or `part`, such as `theme=dark` |

Every Event also says which app and device it comes from:

- the app's name, `vgls-app`;
- a random Install id, made at the first start of a build that sends Telemetry;
- a random id for this run of the app;
- the app's version, version code and branch (or the start of its commit id), and whether it is a release or
  a development build;
- Android or desktop, the operating system's version and the processor type, and on Android the device's
  model name. What the platform doesn't tell the app is sent as `unknown`;
- the version of this list of fields, now `1`, and the name of the code library that sends it.

## What is never sent

- What you type: searches and setlist names.
- Your setlists: no Event says which ones you have or which songs are in them. A song you open from a setlist
  is sent like any other only if you open its page.
- A list of your favorites, or of what you keep offline. The Event for marking something doesn't say what it
  was. The order of Events can still suggest it: if you open a song's page and then mark it as a favorite, keep
  it offline or add it to a setlist, a `song_view` with its name comes just before. The same goes for games and
  composers.
- The history the app keeps of the sheets you have read.
- Error messages.

There is one exception, for crashes. A piece of an error message that looks exactly like a line of code, or a
single word used as an error's name, can't always be told apart from the real thing and may be included.

Like any request, sending Telemetry shows your network address to the server that receives it. The app itself
adds only the build's write token, which is the same for everyone. It puts no address or location in an Event.

## What stays on your device

- **Unsent Events** wait in a file in the app's own storage, usually for up to a minute.
- **Crash reports**, with the full error message, are kept in the app's own storage: the last 20, in every
  build. They are never sent as they are; only the fields above are.
- **The Install id and your choice** are kept with the app's settings. To get a new Install id, clear the
  app's data on Android, or delete the app's settings on the desktop.

Android doesn't back the app up. If you move to a new device by copying from the old one, on Android 12 or
later, the app's settings can go with it: the new device then has the same Install id and the same choice.
Unsent Events and crash reports don't.

# Earlier Android versions

Android releases up to 2.3.2 included Firebase, from Google, and have no setting that turns it off. Later versions don't
include it: updating the app stops what is described here. The desktop app and nightlies never included it. In those
earlier releases:

- When the user visits a screen, information about that visit is sent to Firebase Analytics, including the number of the
  song, game or composer it shows. So are the names of the songs, games and composers the user opens, the part they read,
  the kinds of action they take, such as opening a song, and errors, with their messages. What the user types is not sent.
  This collection is governed by
  [Google's Privacy Policy](https://support.google.com/analytics/answer/7318509?hl=en).
- If the user crashes, information about that crash is sent to Crashlytics. This collection is governed by
  [Crashlytics' Privacy Policy](https://firebase.google.com/support/privacy).
- Firebase Performance Monitoring measures how long the app takes to start and to load its screens, and the address, size
  and duration of its network requests. This collection is governed by
  [Firebase's Privacy Policy](https://firebase.google.com/support/privacy).
