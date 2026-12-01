# Phone icon source

`foreground.png` is the Mimi phone app's launcher icon picture (its adaptive-icon foreground,
`mipmap-xxxhdpi/ic_launcher_foreground`, 432 × 432 px = 108 dp), converted to PNG without changes.
The phone draws it over a plain `#0A1328` background and shows the middle 72 dp in its icon shape.

`./gradlew renderIcon` (see `src/main/kotlin/com/example/a2desktop/IconRenderer.kt`) turns it into the
desktop icons, so the PC app has the same icon as the phone:

- `src/main/resources/icon.png`: the window and taskbar icon (256 px)
- `packaging/a2-desktop.ico`: the `.exe`, Start menu and shortcut icon (16 to 256 px)

If the phone icon changes, copy its new foreground here and run `renderIcon` again.
