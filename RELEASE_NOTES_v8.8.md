# Aether Launcher v8.8

## Fixes and improvements

- Improve vertical scrolling in Widgets by bridging nested scroll between Android app widgets and the Compose list. Widget layout and controls remain intact.
- Extract article image URLs from RSS media metadata and article descriptions, then show available thumbnails in the News Feed.
- Cache app icon drawables and rendered bitmaps across drawer openings so icons return immediately after their first load.
- Use “Apps” consistently across app drawer layouts and remove the in-drawer AI Sort shortcut.
- Save and restore the scroll location separately for each Settings category.
- Revert the 90 ms scribble delay so strokes capture immediately and do not leak into page swipes.
- Extend the unlock ripple and add a third softer color halo.
- Remove the Play Store update flow and point the About page to GitHub Releases for manual downloads.

