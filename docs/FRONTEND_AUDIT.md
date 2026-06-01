# Rhythm Master Frontend Runtime Error Audit

**Date:** 2026-05-29
**Scope:** All `.vue` and `.js` files under `src/components/atoms/`, `src/components/molecules/`, `src/components/organisms/`, `src/composables/`, `src/stores/`, `src/views/`, plus `src/router/index.js` and `src/App.vue`.
**Reference:** The previously-fixed ClockPanel.vue bug (`const [hours, minutes] = computed(...)` destructuring a ComputedRef) is used as the benchmark for the class of errors this audit targets.

---

## Summary

**Total files audited:** 47
**Bugs found:** 6
**Critical:** 0
**High:** 1
**Medium:** 1
**Low:** 4

No bugs matching the severity of the original ClockPanel.vue crash were found. However, one high-severity latent crash and several medium/low maintenance issues were identified.

---

## BUG-001 [HIGH] -- ChatMessage.vue: Unprotected string method calls on `props.message.content`

**File:** `src/components/molecules/ChatMessage.vue`
**Lines:** 72-78

**Problematic code:**

```js
// Line 72-74
const toolLabel = computed(() => {
  return props.message.toolName || props.message.content.split('\n')[0]?.split(/\s/)[0] || 'Tool'
})

// Line 76
const firstLine = computed(() => props.message.content.split('\n')[0] ?? '')

// Line 77
const rest = computed(() => props.message.content.slice(firstLine.value.length + 1))

// Line 78
const previewText = computed(() => rest.value.slice(0, 80))
```

**Why it will crash:**

These four `computed` properties all call `.split()` or `.slice()` directly on `props.message.content` without first verifying that it is a string. If `message.content` is `null`, `undefined`, a number, or any non-string value, calling `.split()` or `.slice()` on it will throw a `TypeError` at runtime.

The prop definition `message: { type: Object, required: true }` only enforces that `message` is an Object -- it does nothing to guarantee that `message.content` is a string.

These computed properties are used in the tool-message section of the template (the `v-if="message.role === 'tool'"` branch). If a message arrives with `role: 'tool'` but a missing or non-string `content`, the template will attempt to evaluate these computed properties, and the component (possibly the entire app) crashes.

**Fix:**

Add a type guard at the top of each computed, or create a shared safe-content accessor:

```js
const safeContent = computed(() => {
  const c = props.message.content
  return typeof c === 'string' ? c : ''
})

const toolLabel = computed(() => {
  return props.message.toolName || safeContent.value.split('\n')[0]?.split(/\s/)[0] || 'Tool'
})

const firstLine = computed(() => safeContent.value.split('\n')[0] ?? '')

const rest = computed(() => safeContent.value.slice(firstLine.value.length + 1))

const previewText = computed(() => rest.value.slice(0, 80))
```

---

## BUG-002 [MEDIUM] -- useAudioPlayer.js: Entire composable is dead code

**File:** `src/composables/useAudioPlayer.js`
**Lines:** 1-70 (entire file)

**Problematic code:**

The entire `useAudioPlayer.js` composable -- which sets up audio element event listeners and syncs them with the player store -- is never imported or used by any component in the project.

Meanwhile, `src/views/HomeView.vue` (lines 51-92) contains an inline, manually-written duplicate of the exact same logic inside its own `onMounted` hook.

**Why it will crash:**

It will not crash. This is dead code that causes confusion and a maintenance hazard: two copies of the same logic exist, and a developer fixing a bug in one copy may not realize the other copy needs the same fix (or may not realize the composable exists at all).

**Fix:**

Either delete `useAudioPlayer.js` and keep the inline version in `HomeView.vue`, or (preferably) refactor `HomeView.vue` to call `useAudioPlayer()` and remove the duplicate inline code. The composable already returns `{ audioRef }` which is exactly what `HomeView` needs. The HomeView template line 33 `<audio ref="audioEl" ...>` would need to use `ref="audioRef"` or the composable's return would need to be wired up.

---

## BUG-003 [LOW] -- AddedCards.vue: Unused import of `useTemplateRef` (Vue 3.5+ API)

**File:** `src/components/molecules/AddedCards.vue`
**Line:** 26

**Problematic code:**

```js
import { onMounted, useTemplateRef } from 'vue'
```

**Why it may crash:**

`useTemplateRef` was introduced in Vue 3.5. If the project is using Vue 3.4 or earlier, this import will fail at runtime because the named export does not exist in the `vue` package. Even on Vue 3.5+, the import is completely unused in this file (no template refs are accessed via `useTemplateRef`).

**Fix:**

Remove the unused import. The correct import should be:

```js
import { onMounted } from 'vue'
```

---

## BUG-004 [LOW] -- ChatMessage.vue: Three store instances instantiated but never used

**File:** `src/components/molecules/ChatMessage.vue`
**Lines:** 61-63

**Problematic code:**

```js
const playerStore = usePlayerStore()
const chatStore = useChatStore()
const danmakuStore = useDanmakuStore()
```

**Why this is a problem:**

None of these three store instances (`playerStore`, `chatStore`, `danmakuStore`) are ever referenced anywhere in the ChatMessage component's script or template. Each call to `useXxxStore()` creates and returns the store instance. While this does not cause a crash, it wastes resources and is misleading for anyone reading the code -- they would expect these stores to be used somewhere.

**Fix:**

Remove lines 61-63 and the corresponding import statements at lines 49-51:

```js
// Delete these lines
import { usePlayerStore } from '@/stores/player'
import { useChatStore } from '@/stores/chat'
import { useDanmakuStore } from '@/stores/danmaku'
```

---

## BUG-005 [LOW] -- HomeView.vue: Missing `onUnmounted` cleanup for audio event listeners

**File:** `src/views/HomeView.vue`
**Lines:** 51-92

**Problematic code:**

```js
onMounted(() => {
  if (audioEl.value) {
    playerStore.setAudioRef(audioEl.value)
    const el = audioEl.value
    const syncDuration = () => { playerStore.duration = Number.isFinite(el.duration) ? el.duration : 0 }
    const syncProgress = () => { playerStore.progress = Number.isFinite(el.currentTime) ? el.currentTime : 0 }
    const syncPlay = () => { playerStore.playing = true }
    const syncPause = () => { playerStore.playing = false }
    const syncEnded = () => { /* ... */ }
    const syncVol = () => { playerStore.volume = Number.isFinite(el.volume) ? el.volume : 1 }

    el.addEventListener('loadedmetadata', syncDuration)
    el.addEventListener('durationchange', syncDuration)
    el.addEventListener('timeupdate', syncProgress)
    el.addEventListener('play', syncPlay)
    el.addEventListener('playing', syncPlay)
    el.addEventListener('pause', syncPause)
    el.addEventListener('ended', syncEnded)
    el.addEventListener('volumechange', syncVol)

    el.volume = playerStore.volume
  }
})
// Missing: onUnmounted(() => { /* remove listeners */ })
```

**Why this is a problem:**

Nine event listeners are added to the `<audio>` DOM element in `onMounted` but are never removed in `onUnmounted`. While the audio element lives inside the component template and is destroyed along with the component, relying on DOM removal for listener cleanup is fragile:

- During hot-module replacement (HMR) in development, old listener references can linger.
- If the component is ever mounted/unmounted rapidly (route changes, conditional rendering), it is possible for stale listeners to fire on a detached element.
- This is inconsistent with the `useAudioPlayer.js` composable (see BUG-002), which does have proper `onUnmounted` cleanup.

**Fix:**

Add an `onUnmounted` hook that removes all listeners by keeping references to the handler functions, or use the `useAudioPlayer` composable (which already handles cleanup correctly):

```js
onUnmounted(() => {
  if (audioEl.value) {
    const el = audioEl.value
    el.removeEventListener('loadedmetadata', syncDuration)
    el.removeEventListener('durationchange', syncDuration)
    el.removeEventListener('timeupdate', syncProgress)
    el.removeEventListener('play', syncPlay)
    el.removeEventListener('playing', syncPlay)
    el.removeEventListener('pause', syncPause)
    el.removeEventListener('ended', syncEnded)
    el.removeEventListener('volumechange', syncVol)
  }
})
```

This requires moving the handler function declarations outside of the `if` block so they are in scope for both `onMounted` and `onUnmounted`.

---

## BUG-006 [LOW] -- player.js store: Parameter name `ref` shadows Vue import

**File:** `src/stores/player.js`
**Line:** 20

**Problematic code:**

```js
import { ref, computed } from 'vue'
// ...
function setAudioRef(ref) {
  audioRef.value = ref
}
```

**Why this is a problem:**

The parameter name `ref` shadows the `ref` function imported from Vue at line 1. Inside the `setAudioRef` function body, calling `ref(...)` would reference the HTML element parameter instead of Vue's `ref()`. This function currently does not call `ref()`, so no crash occurs -- but any future code added inside this function that tries to use `ref(...)` would silently fail.

**Fix:**

Rename the parameter to avoid shadowing:

```js
function setAudioRef(element) {
  audioRef.value = element
}
```

---

## Items Verified and Confirmed Clean

The following patterns were specifically checked across all 47 files and found to have **zero instances** of bugs:

| Check | Result |
|---|---|
| JS destructuring of non-iterable values (e.g. `const [a, b] = computed(...)`) | No occurrences found |
| Accessing `.value` on non-ref values | No occurrences found |
| Forgetting `.value` on refs inside `<script setup>` | No occurrences found |
| Imported modules/components that don't exist on disk | All imports resolve correctly |
| Template references to variables not defined in `<script>` | All template bindings are valid |
| `props.xxx` used without a matching `defineProps` | All prop accesses match defined props |
| Store properties/methods that don't exist on the actual store | All store accesses match the store definitions |
| Composable return destructuring that doesn't match | `useClock` returns 4 refs; `ClockPanel.vue` destructures 3 (ignores `seconds`) -- valid. `useSSE` destructuring in chat store is correct |

---

## Additional Observations (Non-Bugs)

1. **HomeView.vue** duplicates audio-element wiring that also exists in `useAudioPlayer.js`. The two implementations are nearly identical but kept separate. See BUG-002.

2. **DanmakuOverlay.vue** (line 56): The first `watch` callback execution has `lastProgress.value === 0`. If `playerStore.progress` jumps to a large value on first emit, `delta > 3` triggers an unnecessary "seeked" branch. This is a logic edge case, not a crash -- the seek logic gracefully handles this.

3. **ChatMessage.vue** (lines 88-89): Module-level regex constants `FENCED_RE` and `OBJ_RE` use the `/g` flag. Their `.lastIndex` state is managed correctly with explicit resets, but if shared across multiple component instances, this is an anti-pattern. Consider moving these inside the function that uses them or using `.matchAll()` instead of `.exec()` loops.

4. **auth.js store** (line 56): `getMeApi()` is called, and on success `user.value = data.user || data` is assigned. The response interceptor in `api/index.js` already unwraps the `ApiResponse` envelope, so `data` here is the unwrapped `body.data`. If the backend ever changes its response shape, this fallback chain is fragile.

5. **useSSE.js** (line 33): No defensive check for `options` being `undefined`. All current callers pass a valid object, but a future caller passing nothing would crash on the destructuring.
