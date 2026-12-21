# Vellum Design System

Look things up here before building new UI. Everything is in `com.aryan.reader.designsystem`.
The components were moved here **unchanged** from the screens that first used them.

## Tokens (`VellumTokens.kt`)
| Name | What |
|---|---|
| `VellumColors` | `Rating` (star gold), `OnRating`, `CoverBadge` (dark badge scrim). Everything else: `MaterialTheme.colorScheme`. |
| `VellumShapes` | `Small` 12, `Medium` 16, `Large` 24, `ExtraLarge` 28, `Cover` 16, `Pill`. Cards use `Large`/`ExtraLarge`. |
| `VellumSpacing` | `Xs` 4, `S` 8, `M` 12, `L` 16, `Xl` 24, `Xxl` 32. |
| `VellumTypography` | `CardTitle`, `Overline`, `Caption`, `SectionTitle`, `Hero`, built on the Material typography. |
| `VellumMotion` | `bouncy()` (springs in), `gentle()`, `fade()`, `progress()` (900 ms), `Emphasized` easing. |

## Cards and blocks (`VellumCards.kt`)
- `VellumTagCard` – tonal card with round tinted icon, title, detail lines and a trailing slot. Shrinks with a spring while pressed. Used for tags, Bewertungen, tracking settings.
- `VellumPill` – small outlined pill for facts ("★ 3.5 Schnitt", "12 Bücher").
- `VellumChip` – filled tertiary pill, used for release dates.
- `VellumCoverFan` – up to three covers that fan out with a spring when they appear (ranking, series).

## Content components (`VellumComponents.kt`)
- `VellumBookCard` – cover left, text right; the cover grows in with a spring. Used in the RanobeDB hub.
- `VellumSeriesCard` – fanned covers, name, count, optional extras and progress.
- `VellumProgressIndicator` – rounded bar that animates to its value.
- `VellumSectionHeader` – title with optional count and action.
- `VellumEmptyState` – icon in a circle that pops in, title and message.
- `VellumBottomSheet` – modal sheet with large top corners and standard padding.

## Ratings and effects (`VellumEffects.kt`)
- `StarRating` (`StarRating.kt`) – the rating star: ten steps (half star = right half broken off), colours from the theme like the app icon (`rememberStarColors`, `starAccent`). Ratings are stored as half stars 0..10.
- `VellumStarRow` – tappable `StarRating` taking half stars.
- `VellumPartialStars` – read-only `StarRating` (3.7 shows 3½).
- `VellumStarBadge` – star glyph + "4,5" on a cover corner (bottom left; the finished check is bottom right).
- `VellumCheckBadge` – circle with a check mark that draws itself (`progress` 0..1).
- `VellumGlowHalo` – soft halo behind a cover that fades in and breathes (finished screen).

## Rules
- Take colours from the theme, sizes from `VellumSpacing`/`VellumShapes`, motion from `VellumMotion`.
- Reduce motion: screens skip these animations when the app's animation setting is off.
- New reusable piece? Add it here with a short note in this list.

## Code layout (what lives where)
- `designsystem/` – tokens, cards, effects. No business logic.
- `ranobe/` – everything about RanobeDB (see its README).
- Next steps for the module split, one at a time with a green build in between: `core:common`, `core:files`, then the `feature:` modules.
