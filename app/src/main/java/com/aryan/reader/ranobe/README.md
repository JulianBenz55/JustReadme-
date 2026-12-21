# Package `ranobe`

| File | Responsibility |
|---|---|
| `RanobeApi.kt` | HTTP calls to ranobedb.org, volume parsing, matching of your volumes with the site's (SP volumes are numbered separately). |
| `RanobeSyncSection.kt` | The RanobeDB card in the series view settings: connect, language, auto sync, series info, manual sync. |
| `RanobeAutoSync.kt` | Sends a finished volume without a dialog; writes the last result for the card. |
| `RanobeStore.kt` | Local record store (`ranobedb_cache.json`): one record per stable id, content hash, atomic write. |
| `RanobeSyncEngine.kt` | Incremental sync: fetch, compare by hash, write only new/changed records, confirmed deletions only, one run at a time, report. |
| `RanobeHubData.kt` | Models, `buildHub` (screen data from saved records, no network), background worker. |
| `RanobeHub.kt` | The area itself: drawer entry, bottom navigation, overview, series detail, calendar, new. |
| `RanobeLogo.kt` | Vector icons for the area. |

Rules: UI files do not call the network; the loader in `RanobeHubData.kt` does. Shared look comes from `designsystem`.
Data rules: the screen is always built from the store; the sync only changes records. Released volumes are never asked again; series are refreshed after 12 h (manual: 30 min). Offline stops the run early and keeps everything.
