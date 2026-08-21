# Remote control keymaps

How Android key events reach the web app in each branch of this repo.

All strategies live (or lived) in `MainActivity.dispatchKeyEvent`. The web
app itself does its own keycode routing via the TAL device config's `input`
map (served per user-agent, e.g. `166`→BACK, `415`→PLAY, `402`→PLAY_PAUSE),
so the native side only decides *how* raw keys are delivered to the page.

## 1. BACK remap — current (`exoplayer-as-firetv-mibox`, `exoplayer-as-firetv`, `mse-iplayer`)

```kotlin
override fun dispatchKeyEvent(event: KeyEvent): Boolean {
    val keyEvent = when (event.keyCode) {
        KeyEvent.KEYCODE_BACK -> convertToNavigateBack(event)
        else -> event
    }
    return webview.dispatchKeyEvent(keyEvent)
}
```

- All keys pass through untouched except `KEYCODE_BACK`
- BACK is rewritten as `KEYCODE_NAVIGATE_PREVIOUS` so the WebView doesn't
  consume it for browser history navigation; the page's TAL router sees it
  and walks its own internal history stack, showing the exit dialog at root

## 2. Pure pass-through (`origin/channel/3`, `origin/channel/4`)

```kotlin
override fun dispatchKeyEvent(event: KeyEvent): Boolean {
    return webview.dispatchKeyEvent(event)
}
```

- No mapping at all; the WebView handles keys natively (including using
  BACK for its own history navigation)

## 3. Synthetic key injection (`channel/1`)

For devices whose WebView does not deliver hardware key events to the page:

```kotlin
val mappedKey = when(event.keyCode) {
    KeyEvent.KEYCODE_DPAD_UP    -> 19
    KeyEvent.KEYCODE_DPAD_DOWN  -> 20
    KeyEvent.KEYCODE_DPAD_LEFT  -> 21
    KeyEvent.KEYCODE_DPAD_RIGHT -> 22
    KeyEvent.KEYCODE_ENTER      -> 23
    KeyEvent.KEYCODE_DEL        -> 4   // back
    else                        -> 0
}
```

- The Android KeyEvent is never forwarded; instead a JS snippet is
  `evaluateJavascript`ed that synthesises `keydown`/`keyup` DOM events on
  `document` with matching `which`/`keyCode`
- Always returns `true` (consumes everything natively)
- Unmapped keys dispatch code 0 (page ignores them)

## Notes for porting

- Strategy 3 is the most robust for stubborn WebViews but bypasses WebView
  focus/D-pad handling entirely
- Any new keymap work should preserve strategy 1's exit path contract:
  BACK must reach the page as something the TAL input map treats as BACK,
  or the window.close()/exobridge exit flow won't trigger
