# Package `ranobe`

| File | Responsibility |
|---|---|
| `RanobeApi.kt` | HTTP calls to ranobedb.org, volume parsing, matching of your volumes with the site's (SP volumes are numbered separately). |
| `RanobeSyncSection.kt` | The RanobeDB card in the series view settings: connect, language, auto sync, series info, manual sync. |
| `RanobeAutoSync.kt` | Sends a finished volume without a dialog; writes the last result for the card. |
| `RanobeHubData.kt` | Models, saved data (`ranobedb_cache.json`), comparison with the site, background worker. |
| `RanobeHub.kt` | The area itself: drawer entry, bottom navigation, overview, series detail, calendar, new. |
| `RanobeLogo.kt` | Vector icons for the area. |

Rules: UI files do not call the network; the loader in `RanobeHubData.kt` does. Shared look comes from `designsystem`.
Data rules: released volumes are never asked again; series are refreshed after 12 h (manual refresh: 30 min); offline the saved data stays visible.
