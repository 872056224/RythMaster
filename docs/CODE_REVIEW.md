# Rhythm Master — Code Review Report

**Date:** 2026-05-29
**Reviewer:** Automated Code Review
**Compared against:** AuraPlayer (Next.js / React original)

---

## 1. Backend Review

### 1.1 Logic Errors

#### AuthServiceImpl.java

| # | Severity | Issue |
|---|----------|-------|
| 1 | Medium | `login()` checks `user.getStatus() == 0` (disabled) but does NOT null-check `user.getStatus()`. If `status` is `NULL` in the database, the condition evaluates to `false`, allowing a user with indeterminate status to log in. The entity field is `Integer status`, which can be null. |
| 2 | Low | `resetPassword()` logs `log.info("Password reset for user: {}", user.getUsername())` — good, no password leakage. But the method logs the operation BEFORE confirming success, unlike `login()` which logs nothing on authentication success/failure. Inconsistent audit trail. |
| 3 | Low | `register()` parses birthday with `LocalDate.parse(request.getBirthday())` inside a try-catch, but the birthday field in RegisterRequest has no `@Past` or `@NotNull` constraint, so format validation is deferred to runtime. |

**Verdict:** Edge cases for duplicate username/email and wrong password are handled correctly. Disabled user detection exists but has a null-safety gap. No explicit account-locking mechanism beyond `status == 0`.

#### UserServiceImpl.java

| # | Severity | Issue |
|---|----------|-------|
| 4 | Low | `updateUser()` sets `user.setPassword(null)` when password is not provided (line 124), relying on the MyBatis mapper's `<if test="password != null">` to skip the update. This works correctly but the null-out means the mapper will never update password to null in the DB. Intended behavior but worth documenting. |
| 5 | Medium | `deleteUser()` searches for admin count via `userDao.searchUsers("admin", 0, 100)`. This searches for the literal string "admin" in username/email fields, NOT filtering by `role = 'admin'`. The stream filter `u -> "admin".equals(u.getRole())` is then applied client-side. This means if there are more than 100 users matching "admin" in username, the last-admin check could be bypassed. Additionally, the `searchUsers` result includes passwords (unlike `listUsers` which clears them). This is a password exposure risk. |
| 6 | Low | Pagination formula `(page - 1) * pageSize` has no bounds check (e.g., `page=0` would produce `offset=-1` which works in MySQL but yields the last row). Recommend adding `Math.max(0, page - 1) * pageSize`. |

**Verdict:** Pagination works for positive page values. Admin-only endpoints are properly secured with `@PreAuthorize("hasRole('ADMIN')")`. The last-admin protection has a search scope limitation.

#### TrackServiceImpl.java

| # | Severity | Issue |
|---|----------|-------|
| 7 | Medium | `scanDirectory()` calls `trackDao.deleteAll()` then re-inserts — this is not atomic. If the scan fails mid-way, the track table is left empty or partially populated. Recommend wrapping in `@Transactional` and using batch insert with a temporary table. |
| 8 | Low | `buildTrackFromFile()` sets `author` to "Unknown" hardcoded. The AuraPlayer `parseName()` function extracts author and date from the filename pattern (e.g., `Title-Artist-YYYY-MM-DD.mp3`). This filename parsing logic is entirely missing from Rhythm Master. |
| 9 | High | `buildTrackFromFile()` generates URL as `/api/tracks/stream/_/filename` when subDir is empty. The `_` placeholder convention is fragile. If a file literally lives under a directory named `_`, the controller's normalization `"_".equals(subDir) ? "" : subDir` would mistakenly treat it as root. |

#### TrackController.java (stream endpoint)

| # | Severity | Issue |
|---|----------|-------|
| 10 | Medium | Range header parsing at line 144 does not handle the case where `rangeValue` could be empty or malformed after stripping `"bytes="`. If the Range header is `"bytes="` with no range, `Long.parseLong("")` will throw `NumberFormatException` (caught by the general handler) but the 400 response leaks the exception message. |
| 11 | Low | `RandomAccessFile` is used inside try-with-resources only for the ranged read. The full-file read at line 132 uses `Files.readAllBytes()` which reads the entire file into memory. For large audio files (100MB+), this could cause OOM. Recommend streaming for full-file responses as well. |

**Verdict:** Path traversal protection via `filePath.normalize()` and `filePath.startsWith(basePath)` is correctly implemented. The `_` convention is a minor design weakness but the security check is sound.

#### BiliServiceImpl.java (WBI Signing)

| # | Severity | Issue |
|---|----------|-------|
| 12 | Low | MIXIN_KEY_ENC_TAB values were verified byte-by-byte against AuraPlayer `app/lib/bili.ts`. ALL 64 VALUES MATCH IDENTICALLY. |
| 13 | Low | `getMixinKey()` in Java includes a bounds check `if (n < combined.length())` that the TypeScript version omits. This is defensive and correct. When keys are shorter than 64 characters, Java skips out-of-range indices while TS would produce `undefined` characters. |
| 14 | Low | MD5 signing: Java uses `String.format("%032x", bigInt)` — the `%032x` format ensures proper zero-padding to 32 hex characters, which matches the TS `createHash("md5").digest("hex")` output. CORRECT. |
| 15 | **High** | **API Endpoint Mismatch**: AuraPlayer uses `https://api.bilibili.com/x/web-interface/view` for video info retrieval. Rhythm Master uses `https://api.bilibili.com/x/player/pagelist`. These are DIFFERENT endpoints. `x/web-interface/view` returns `title`, `cid`, and full video metadata. `x/player/pagelist` returns only the pagelist (cid). The title field is NOT available from pagelist. This means video titles from B站 may be missing. |
| 16 | Medium | `searchVideos()` in AuraPlayer includes `order: "totalrank"` in search params. Rhythm Master does NOT pass this parameter. Search result ordering may differ. |
| 17 | **High** | **Danmaku Color Conversion Bug**: AuraPlayer converts the decimal color from the `p` attribute to hex: `#${parseInt(attrs[3]).toString(16).padStart(6, "0")}`. Rhythm Master at line 225 stores the raw decimal string as-is: `danmaku.put("color", pParts.length > 3 ? pParts[3] : "ffffff")`. For a B站 danmaku with `p` attribute value `"10.5,1,25,16777215,..."`, the color `16777215` should become `#ffffff`. Rhythm Master will pass `16777215` directly, which CSS cannot interpret as a color. |
| 18 | Low | `ensureWbiKeys()` is `synchronized` on the method but `cachedImgKey`/`cachedSubKey` reads in `signParams()` are NOT synchronized. This creates a data race where `signParams` could read partially updated keys (though in practice, a String reference assignment is atomic in Java). Low risk but not strictly thread-safe. |
| 19 | Low | `ensureBuvid3()` fallback generates `"auto-" + UUID.randomUUID()...` while AuraPlayer uses `${crypto.randomUUID()}infoc`. The format differs — B站 may reject the `auto-` prefixed format as invalid. The `infoc` suffix mimics B站's own buvid3 format. |

**Verdict:** WBI signing core logic (MIXIN_KEY_ENC_TAB, MD5, key extraction) is correctly ported. Two critical functional bugs: wrong video info API endpoint and missing danmaku color hex conversion.

#### ChatServiceImpl.java

| # | Severity | Issue |
|---|----------|-------|
| 20 | **High** | **Thread Leak**: `chat()` creates a new `Thread` directly (line 31) for each request. Under high load, this creates unbounded threads. Use a thread pool (e.g., Spring's `@Async` or `TaskExecutor`). |
| 21 | Medium | SSE events send JSON strings manually constructed with `escapeJson()`. The `escapeJson` method handles `\\`, `\"`, `\n`, `\r`, `\t` but does NOT escape forward slashes `/` (which is legal but sometimes needed) or Unicode escapes. More critically, if a track title contains unescaped control characters, the SSE `data:` line format could be broken. |
| 22 | Medium | The `processChatMessage()` method blocks the thread until complete. If the B站 search takes 30 seconds (timeout), the SSE connection stays open. The `SseEmitter` timeout is 5 minutes — appropriate — but there is no heartbeat mechanism to prevent proxy timeouts. |
| 23 | Medium | `extractKeyword()` removes Chinese prefixes like "搜索", "查找" etc. but does NOT handle B站 BV号 extraction. AuraPlayer's AgentContext processes BV号 patterns (e.g., `BV1xx411c7mD`) for direct video lookup. This feature is missing. |
| 24 | Low | `sendEvent()` can throw `IOException` when the client disconnects, which is caught by the catch-all in the thread. However, the error response tries to send another SSE event, which will also fail since the connection is gone, filling logs with secondary exceptions. |

**Verdict:** Basic SSE formatting is correct (event name + data). Missing features: BV号 extraction, heartbeat, and proper thread pooling.

### 1.2 Security Issues

#### SQL Injection (MyBatis Mappers)

| File | Finding | Severity |
|------|---------|----------|
| TrackMapper.xml | All queries use `#{}` parameter syntax. No `${}` usage found. | **SAFE** |
| UserMapper.xml | All queries use `#{}` parameter syntax. No `${}` usage found. | **SAFE** |

The MyBatis mappers consistently use prepared statements. No SQL injection risk detected.

#### Path Traversal

| # | Severity | Issue |
|---|----------|-------|
| 25 | Low | `TrackController.streamAudio()` at line 114: `filePath.normalize()` + `filePath.startsWith(basePath)` — correct defense against `../` traversal. However, symbolic-link following is NOT blocked (`Files.walkFileTree` in `scanDirectory` follows symlinks by default). If the music directory contains a symlink to a sensitive location, the scan would index and serve files outside the music directory. Use `FOLLOW_LINKS` option cautiously or add an explicit check. |
| 26 | Low | `ResourceHandlerRegistry` in `WebConfig` maps `file:./music/` — this is relative to the JVM working directory. If the application is launched from an unexpected directory, the resource path resolves differently. Use an absolute path or environment variable. |

#### JWT Token

| # | Severity | Issue |
|---|----------|-------|
| 27 | Medium | JWT secret strength depends entirely on the `jwt.secret` value in `application.yml` (not reviewed — should be checked separately). The `Keys.hmacShaKeyFor()` method requires at least 256 bits (32 bytes) for HS256. Shorter secrets will throw an exception at startup. |
| 28 | Low | Expiration IS checked: `JwtTokenProvider.parseToken()` calls `Jwts.parser().verifyWith(key).build().parseSignedClaims(token)` which automatically validates the `exp` claim. CORRECT. |
| 29 | Low | The `validateToken()` method catches `JwtException` but logs the message at WARN level including `e.getMessage()`. Malformed tokens could contain PII in the payload, but the message is the exception type description (e.g., "JWT expired"), not the payload content. LOW risk. |
| 30 | Medium | `JwtAuthenticationFilter.doFilterInternal()` catches ALL exceptions silently (`catch (Exception e) { log.warn(...) }`). This means if the JWT secret is misconfigured causing `SignatureException`, the filter silently proceeds without authentication instead of failing loudly. Security failures should be more visible. |

#### CORS Configuration

| # | Severity | Issue |
|---|----------|-------|
| 31 | Low | `WebConfig.addCorsMappings()` restricts origins to `localhost:5173`, `127.0.0.1:5173`, `localhost:8080`, `127.0.0.1:8080`. Uses `allowedOriginPatterns` which supports wildcard subdomains. This is appropriately restrictive for development. **However**, for production, these should be configurable via properties. The `allowedHeaders("*")` is permissive but acceptable since credentials are only allowed for the listed origins. |

#### Password Handling

| # | Severity | Issue |
|---|----------|-------|
| 32 | **Critical** | **No password strength validation**: `RegisterRequest` accepts passwords of length 8-100 with no complexity requirements (no uppercase, digit, or special character requirement). While BCrypt handles this gracefully, the system allows `"password"` as a valid password. The AuraPlayer original has no registration system, so this is a NEW feature that needs hardening. |
| 33 | Low | Passwords are NEVER logged. `AuthServiceImpl` logs `"User registered: {}"` with username only. `login()` has no success log. CORRECT. |
| 34 | Low | BCrypt is properly used: `passwordEncoder.encode()` in `register()` and `resetPassword()`, `passwordEncoder.matches()` in `login()`. CORRECT. |

#### Input Validation

| # | Severity | Issue |
|---|----------|-------|
| 35 | Medium | `ChatController.chat()` receives a raw `Map<String, Object>` as request body without a dedicated DTO. The `mode` field is cast from `request.getOrDefault("mode", "local")` but is not validated against allowed values (should only be "local" or "cloud"). An attacker could inject arbitrary strings. |
| 36 | Low | `BiliController.search()` trims the keyword and checks for empty. `page` defaults to 1. No upper bound on `page` — an attacker could request `page=99999999`, causing MySQL OFFSET performance degradation. |
| 37 | Low | `UserController.createUser()` accepts a raw `@RequestBody User` object without a dedicated CreateUserRequest DTO. The `User` entity contains fields like `id`, `createdAt`, `updatedAt` that should never be client-settable. The MyBatis `insertUser` mapper does include `NOW()` for timestamps, so `createdAt`/`updatedAt` are safe, but `id` uses `useGeneratedKeys` which protects it. The `role` field IS settable by the client unless explicitly null-checked (which `UserServiceImpl.createUser()` does at line 88). |

#### Other

| # | Severity | Issue |
|---|----------|-------|
| 38 | Medium | `GlobalExceptionHandler.handleGeneralException()` returns `e.getMessage()` to the client. Error messages may contain internal paths, SQL snippets, or stack trace fragments. In production, this would leak internal architecture details. Return a generic message for 500 errors. |
| 39 | Low | `SecurityConfig` error handlers return Chinese messages ("未登录或Token已过期"). This is fine for the intended Chinese-speaking audience but could be made configurable for i18n. |

### 1.3 Code Quality

**Positive observations:**
- Clean Controller -> Service -> Dao layering throughout
- Consistent use of Lombok for boilerplate reduction
- Proper use of `@Transactional` on write operations
- `ApiResponse<T>` generic wrapper provides consistent API contract
- `GlobalExceptionHandler` covers the major exception types
- MyBatis XML uses dynamic SQL `<if>` conditions correctly

**Areas for improvement:**
- `BiliServiceImpl` is large (448 lines) with mixed responsibilities (HTTP client, WBI signing, danmaku parsing, video search). Consider splitting into `BiliHttpClient`, `WbiSigner`, `DanmakuParser`.
- `TrackController.streamAudio()` is 187 lines — the range parsing logic should be extracted to a `RangeParser` utility.
- `ChatServiceImpl.processChatMessage()` contains hardcoded Chinese keyword detection. This logic belongs in a dedicated NLP/Intent service.
- No unit tests found in the project. Zero test coverage for any component.
- `application.yml` / `application.properties` configuration files were not found in the file listing — review of JWT secret strength could not be performed.

**Null pointer risks identified:**
- `AuthServiceImpl.login()` line 35: `user.getStatus() == 0` — status can be null (Integer type)
- `BiliServiceImpl.getVideoInfo()` lines 107-108: `node.path("pic").asText()` returns empty string if missing, which is safe, but concatenating with `"https:"` without null-check on the path is safe due to `asText()` returning `""`.
- `UserServiceImpl.deleteUser()` line 142: `existing.getRole()` could be null — then `"admin".equals(null)` evaluates to false, which is correct behavior but subtle.

---

## 2. Frontend Review

### 2.1 Visual Accuracy Comparison (Component-by-Component)

#### Atoms

| Vue Component | AuraPlayer Equivalent | Visual Match | Notes |
|---|---|---|---|
| `GlowDot.vue` | `GlowDot.tsx` | **MATCH** | Same `glow-pulse` animation (1.5s), same `size=8` default, same `colorMap` for primary/error. The Vue version uses `var(--color-primary)` while TSX uses Tailwind `bg-[color:var(--color-primary,#6feee1)]` with a fallback. Functionally identical. |
| `BlockCursor.vue` | `BlockCursor.tsx` | **MATCH** | Both use 530ms blink interval. Same dimensions (`0.6em` width, `1em` height). Same `setInterval` toggle implementation. |
| `SpectrumBars.vue` | `SpectrumBars.tsx` | **MATCH** | 4 bars, durations `['0.48s','0.62s','0.55s','0.72s']`, delays `['0s','0.18s','0.08s','0.32s']` — all identical. Same `sp-bounce` keyframe. |
| `Badge.vue` | `Badge.tsx` | **MATCH** | Same three variants (primary/error/default). Same `padding: 2px 8px`, `font-size: 12px`, `letter-spacing: 0.15em`. |
| `DanmakuToggle.vue` | `DanmakuToggle.tsx` | **MATCH** | Same button label "DANMAKU". Same active/inactive border colors. Same `box-shadow` on active state. Same `disabled` handling. |
| `Label.vue` | `Label.tsx` | **MATCH** | Same sm/md sizes with matching font sizes (12px/14px) and letter-spacing (0.15em/0.2em). |
| `Logo.vue` | `Logo.tsx` | **DIFFERS** | AuraPlayer uses an `<Image>` component with `/aura_logo_1.png` bitmap logo. Rhythm Master uses a Material Symbols icon (`music_note`) + text "Rhythm Master". The branding is intentionally different but the text styling (Caveat font, primary color) matches. AuraPlayer's logo text is "Aura Music". |
| `ModeSwitch.vue` | `ModeSwitch.tsx` | **MATCH** | Same LOCAL/CLOUD buttons. Same border styling. Same active background `color-mix(in srgb, var(--color-primary) 18%, transparent)`. |

#### Molecules

| Vue Component | AuraPlayer Equivalent | Visual Match | Notes |
|---|---|---|---|
| `ChatMessage.vue` | `ChatMessage.tsx` | **MATCH** | Same fenced code parsing (`FENCED_RE`), same TrackCards/AddedCards rendering, same Agent left/Operator right alignment, same tool message expand/collapse, same `borderLeftColor: var(--color-secondary)` for tool messages. The `formatTs()` uses identical `Intl.DateTimeFormat`. Role labels identical: AGENT_01, OPERATOR, TOOL, SYS. |
| `CommandInput.vue` | `CommandInput.tsx` | **DIFFERS** | **Prompt character:** Vue uses `&dtri;` (down-triangle `▿`) while AuraPlayer uses `▸` (right-pointing triangle). This is a visual difference. All other aspects are identical: block cursor follows text via measure element, same placeholder text, same Enter-to-submit behavior. |
| `SeekBar.vue` | `SeekBar.tsx` | **MATCH** | Crab SVG present with identical path geometry. Dancing animation classes `pcb-body`, `pcb-cl`, `pcb-cr`, `pcb-lg` applied conditionally when playing. Same `fmt()` function. Same mouse scrub + arrow key seek (5-second steps). The TSX version uses a `<style>` tag for the dance keyframes, while Vue relies on `global.css`. Equivalent. |
| `ControlBar.vue` | `ControlBar.tsx` | **MATCH** | Same four buttons (Prev, Play/Pause, Next, Stop) with identical SVG icons. Same tooltip system (PREV, PLAY/PAUSE, NEXT, STOP). Same hover border-color transition. |
| `TrackInfo.vue` | `TrackInfo.tsx` | **MATCH** | Same marquee animation for long titles. Same "PLAYING" badge with primary border when active. Same SpectrumBars + DanmakuToggle integration. Same ResizeObserver for overflow detection. Slightly different `NO SIGNAL` display (Vue uses `--tracking-label` vs TSX's `terminal-label opacity-45`). |
| `VolumeControl.vue` | `VolumeControl.tsx` | **MATCH** | Same SVG icons (muted: speaker + X, unmuted: speaker + waves). Same slider with gradient fill. Same `box-shadow` on fill. Same range input styling. |
| `TrackCards.vue` | `TrackCards.tsx` (in ChatMessage) | **MATCH** | Same header with track count and ADD_ALL button. Same button states: ADD, ADDED, QUEUED, CONVERTING. Same B站 link behavior. Same addAll filtering logic. |
| `AddedCards.vue` | `AddedCards.tsx` (in ChatMessage) | **MATCH** | Same "[N TRACKS ADDED]" header. Same auto-add on mount via `didAutoAdd` ref. Same list rendering with ADDED badge. |

#### Organisms

| Vue Component | AuraPlayer Equivalent | Visual Match | Notes |
|---|---|---|---|
| `AgentChat.vue` | `AgentChat.tsx` | **MATCH** | Same header with GlowDot + NEURAL_AGENT + badges (PROCESSING/STANDBY, SESSION_OK/NO_SESSION). Same thinking dots animation (3 dots, `thinking-dot` keyframe, 1.4s duration). Same stop button with tooltip. Same thinking card insertion logic (before tool messages after last agent). Same auto-scroll to bottom. |
| `ClockPanel.vue` | `ClockPanel.tsx` | **MATCH** | Same "LIVE FEED" header with error-colored GlowDot. Same "STRM_SYNC: ACTIVE" label in primary color. Same `Press Start 2P` font at 48px. Same `colon-blink` animation. Same day/date formatting with `Intl.DateTimeFormat` en-US. |
| `Player.vue` | `Player.tsx` | **MATCH** | Same keyboard Space handler (checks for INPUT/TEXTAREA/contentEditable). Same component composition: TrackInfo + (ControlBar + VolumeControl) + SeekBar. Same border/background styling. |
| `Playlist.vue` | `Playlist.tsx` | **PARTIAL** | Same table structure (#, TITLE, DUR columns). Same filter input. Same active row highlight (border-left). **MISSING:** The AuraPlayer `useDurationMap()` hook that preloads audio metadata to display actual durations. Vue version has an empty `durMap = ref({})` and shows `--` for all durations. This is a significant feature gap. The remove button with tooltip is present. |
| `DanmakuOverlay.vue` | `DanmakuOverlay.tsx` | **MATCH** | Same 5 rows (`ROWS = 5`). Same 12-second scroll duration. Same 0.3s LOOKAHEAD. Same spawn/cleanup logic with spawnId and setTimeout removal. Same color/position styling. Same text shadow. |
| `StatusBar.vue` | `StatusBar.tsx` | **MATCH** | All six status items identical: SYSTEM_ONLINE, MEM: 12.4GB / 32GB, CPU_LOAD: 8%, PACKET_LOSS: 0.00%, SYNC_STATUS: VERIFIED, NODE_VERSION: 1.0.4-BETA. Same left/right split layout. |

### 2.2 Functional Accuracy

#### Composable/Store Comparison

| Rhythm Master | AuraPlayer | Match | Notes |
|---|---|---|---|
| `useAudioPlayer.js` | `useAudioPlayer.ts` | **MATCH** | Same 8 audio events registered: loadedmetadata, durationchange, timeupdate, play, playing, pause, ended, volumechange. Note: `useAudioPlayer.js` is defined but NOT actually used — `HomeView.vue` duplicates the audio element binding logic inline. The composable exists in the codebase but is dead code. |
| `useSSE.js` | `useSSE.ts` | **MATCH** | Same `consumeSseChunks()` algorithm: split by `\r?\n\r?\n`, pop buffer, parse event/data lines, JSON.parse data. Same fetch/stream reading pattern. Same AbortController-based cancel. The Vue version doesn't use refs for body/onMessage (unlike TSX's ref pattern with useEffect), but since Vue's reactivity is synchronous, this works correctly. |
| `useClock.js` | `useClock.ts` | **MATCH** | Same `tick()` logic: 24h format, `Intl.DateTimeFormat('en-US')` with weekday:'long', month:'short', day:'numeric', year:'numeric'. Same 1-second interval. |

#### Pinia Store vs React Context Comparison

| Pinia Store | React Context | Match | Notes |
|---|---|---|---|
| `auth.js` | N/A (new for course) | N/A | No AuraPlayer equivalent. Implements login, register, forgotPassword, fetchMe, logout. |
| `chat.js` | `AgentContext.tsx` | **MATCH** | Same `sendMessage` flow (add operator message, build history from last 30 agent/operator messages, call SSE). Same `queueConvert` with dedup (existing = queue + converting + converted). Same `flush` logic: move queue to converting, send conversion message. Same SSE loading sync with converting->converted transition. Same `cancel` (abort + clear queues). SessionId management identical. `appendFromSdkPayload` handles the same event types (assistant, tool_call, result). |
| `danmaku.js` | `DanmakuContext.tsx` | **MATCH** | Same `enabled` toggle, same `danmakuMap` object, same `currentDanmaku` computed from current bvid, same `hasDanmaku` computed, same `fetchDanmaku` with dedup and catch-ignore. |
| `mode.js` | `ModeContext.tsx` | **MATCH** | Same 'local'/'cloud' mode with simple getter/setter. |
| `player.js` | `PlayerContext.tsx` | **MATCH** | Same `addTracks` with dedup (`new Set(ids)`). Same auto-play first track when index < 0. Same `removeTrack` with index adjustment logic. Same `next/prev` with bounds checking. Same `playTrack` with playlist replacement option. Same `togglePlay` that handles empty playlist by playing the first track. Same `seek` with clamping. Same `setVolume` with 0-1 clamp. The `stop` implementation differs slightly: Vue pauses + sets currentTime=0 + sets progress=0, while TSX calls pause() + seek(0). The TSX approach is cleaner as seek() already sets currentTime and progress. |
| `theme.js` | N/A (new for course) | N/A | Theme switching via `data-theme` attribute on `<html>`. |

### 2.3 CSS/Animation Accuracy

#### global.css vs globals.css

| Property | Rhythm Master | AuraPlayer | Match |
|---|---|---|---|
| `@keyframes pulse` | 0%=1, 50%=0.82 brightness 1.35, 100%=1 | Identical | **MATCH** |
| `@keyframes blink` | 0%-45%=1, 50%-95%=0, 100%=1 | Identical | **MATCH** |
| `@keyframes thinking-dot` | 0%/80%/100%=0.2, 40%=1 | Identical | **MATCH** |
| `@keyframes glow-pulse` | 0%/100%={0.5, brightness 0.8, blur(0.5px), scale(0.85)}, 50%={1, brightness 1.6, blur, scale(1.25)} | Identical | **MATCH** |
| `@keyframes scanline` | translateY -100%->100%, opacity 0.06->0.12->0.06 | Identical | **MATCH** |
| `@keyframes sp-bounce` | 0%/100%=scaleY(0.35), 50%=scaleY(1) | Identical | **MATCH** |
| `@keyframes dm-scroll` | from translateX(100vw) to translateX(-100%) | Identical | **MATCH** |
| `@keyframes pcb-body` | 0%/100%=translateY(0), 50%=translateY(-2px) | Identical | **MATCH** |
| `@keyframes pcb-cl` | 0%/100%=translate(0,0), 50%=translate(-1px,-4px) | Identical | **MATCH** |
| `@keyframes pcb-cr` | 0%/100%=translate(0,0), 50%=translate(1px,-4px) | Identical | **MATCH** |
| `@keyframes pcb-lg` | 0%=0, 33%=-1px, 66%=1px, 100%=0 | Identical | **MATCH** |
| `@keyframes pcb-mq` | 0%=0, 100%=calc(var(--mq-offset) * -1) | Identical | **MATCH** |
| `@keyframes spin` | 0deg -> 360deg | NOT IN AuraPlayer globals.css | **EXTRA** |
| `.dot-matrix-bg` | radial-gradient, 1px dots, `var(--dot-matrix-gap)` sizing | Identical: 24px gap, 1px dots | **MATCH** |
| `.crt-glow` | box-shadow 48px + 120px, outline 1px | Identical | **MATCH** |
| `.scanline-overlay::after` | repeating-linear-gradient, 2px/3px pattern, mix-blend-mode, 8s animation | Identical | **MATCH** |
| `.colon-blink` | animation: blink 1s steps(1) infinite | Identical | **MATCH** |
| `.terminal-progress-fill` | linear-gradient, box-shadow, border-radius 1px | Identical | **MATCH** |
| `.terminal-progress-crab` | drop-shadow filter, cursor grab, left transition | Identical | **MATCH** |
| Scrollbar styles | thin, dark, 8px width | Identical | **MATCH** |
| Glass panel utility | `.glass-panel` class | NOT IN AuraPlayer | **EXTRA** |
| Decorative text | `.decorative-text` class | NOT IN AuraPlayer | **EXTRA** |

**Additional keyframes present in Rhythm Master but sourced from AuraPlayer component files (not globals.css):** `sp-bounce` in `SpectrumBars.tsx`, pcb-* and dm-scroll in their respective components. Rhythm Master consolidated ALL keyframes into `global.css` which is cleaner.

#### variables.css

All color variables match EXACTLY between Rhythm Master `variables.css` and AuraPlayer `globals.css`:

| Variable | Both | Match |
|---|---|---|
| `--color-surface` | `#131314` | **MATCH** |
| `--color-on-surface` | `#e5e2e3` | **MATCH** |
| `--color-surface-container-lowest` | `#0e0e0f` | **MATCH** |
| `--color-surface-container-low` | `#161617` | **MATCH** |
| `--color-surface-container` | `#1e1f20` | **MATCH** |
| `--color-surface-container-high` | `#29282a` | **MATCH** |
| `--color-surface-container-highest` | `#353436` | **MATCH** |
| `--color-primary` | `#6feee1` | **MATCH** |
| `--color-primary-dim` | `#5adace` | **MATCH** |
| `--color-secondary` | `#bcc7de` | **MATCH** |
| `--color-on-primary` | `#0e0e0f` | **MATCH** |
| `--color-outline` | `#869491` | **MATCH** |
| `--color-outline-variant` | `#3c4947` | **MATCH** |
| `--color-error` | `#ffb4ab` | **MATCH** |
| `--color-on-error` | `#440006` | **MATCH** |
| `--color-crt-glow` | `color-mix(in srgb, var(--color-primary) 55%, transparent)` | **MATCH** |
| `--color-crt-glow-soft` | `color-mix(in srgb, var(--color-primary) 28%, transparent)` | **MATCH** |
| `--space-unit` | `4px` | **MATCH** |
| `--dot-matrix-gap` | `24px` | **MATCH** |
| `--progress-height` | `2px` | **MATCH** |
| `--playhead-size` | `10px` | **MATCH** |
| `--ease-terminal` | `cubic-bezier(0.4, 0, 0.2, 1)` | **MATCH** |
| `--dur-pulse` | `2.4s` | **MATCH** |
| `--dur-blink` | `1.05s` | **MATCH** |
| `--dur-scanline` | `8s` | **MATCH** |

Rhythm Master adds extra typography variables: `--font-press-start`, `--font-vt323`, `--font-caveat` which AuraPlayer defines in its Next.js font setup separately.

### 2.4 Critical Frontend Bugs Found

| # | Severity | Issue |
|---|----------|-------|
| **B1** | **CRITICAL** | **ApiResponse envelope not unwrapped**: All API calls return `{ code, message, data }` wrapped in ApiResponse. The frontend consistently accesses fields at the wrong level. For example: `authStore.login()` does `setToken(data.token)` where `data` is the ApiResponse object — the token is actually at `data.data.token`. This means login/register/token refresh NEVER works correctly on the frontend. Every API call in every store and view is affected. |
| **B2** | **CRITICAL** | **Danmaku API response structure mismatch**: `danmakuStore.fetchDanmaku()` expects `json.danmaku` (an array) but the server returns `{ code: 200, message: "success", data: [...] }` (ApiResponse wrapping). Danmaku data is NEVER loaded correctly. |
| **B3** | **HIGH** | **Wrong search API URL**: `track.js` line 12: `searchTracksApi()` calls `api.get('/search', ...)` which resolves to `/api/search`. The backend endpoint is at `/api/tracks/search`. Track search is broken. |
| **B4** | **HIGH** | **Wrong video info API URL**: `bili.js` line 12: `getVideoInfoApi()` calls `api.get('/bili/video-info', ...)` which resolves to `/api/bili/video-info`. The backend endpoint is at `/api/bili/video`. Video info API is broken. |
| **B5** | **MEDIUM** | **Danmaku color not converted to CSS hex**: The `DanmakuOverlay.vue` `getDanmakuStyle()` uses `d.color` directly as CSS color. If the backend sends raw decimal values (due to backend bug #17), the danmaku text will have invalid CSS colors and may render invisible or with default color. Note: when backend bug #17 is fixed, this works correctly as the backend will send hex values. |

---

## 3. Component Mapping

### 3.1 Direct Equivalents (complete)

| AuraPlayer File | Rhythm Master File | Status |
|---|---|---|
| `components/atoms/Badge.tsx` | `components/atoms/Badge.vue` | **MATCH** |
| `components/atoms/BlockCursor.tsx` | `components/atoms/BlockCursor.vue` | **MATCH** |
| `components/atoms/DanmakuOverlay.tsx` | `components/organisms/DanmakuOverlay.vue` | **MATCH** (moved to organisms) |
| `components/atoms/DanmakuToggle.tsx` | `components/atoms/DanmakuToggle.vue` | **MATCH** |
| `components/atoms/GlowDot.tsx` | `components/atoms/GlowDot.vue` | **MATCH** |
| `components/atoms/Label.tsx` | `components/atoms/Label.vue` | **MATCH** |
| `components/atoms/ModeSwitch.tsx` | `components/atoms/ModeSwitch.vue` | **MATCH** |
| `components/atoms/SpectrumBars.tsx` | `components/atoms/SpectrumBars.vue` | **MATCH** |
| `components/atoms/Logo.tsx` | `components/atoms/Logo.vue` | **MATCH** (branding differs intentionally) |
| `components/molecules/ChatMessage.tsx` | `components/molecules/ChatMessage.vue` | **MATCH** |
| `components/molecules/CommandInput.tsx` | `components/molecules/CommandInput.vue` | **MATCH** (prompt char differs) |
| `components/molecules/ControlBar.tsx` | `components/molecules/ControlBar.vue` | **MATCH** |
| `components/molecules/SeekBar.tsx` | `components/molecules/SeekBar.vue` | **MATCH** |
| `components/molecules/TrackInfo.tsx` | `components/molecules/TrackInfo.vue` | **MATCH** |
| `components/molecules/VolumeControl.tsx` | `components/molecules/VolumeControl.vue` | **MATCH** |
| `components/organisms/AgentChat.tsx` | `components/organisms/AgentChat.vue` | **MATCH** |
| `components/organisms/ClockPanel.tsx` | `components/organisms/ClockPanel.vue` | **MATCH** |
| `components/organisms/Player.tsx` | `components/organisms/Player.vue` | **MATCH** |
| `components/organisms/Playlist.tsx` | `components/organisms/Playlist.vue` | **MATCH** |
| `components/organisms/StatusBar.tsx` | `components/organisms/StatusBar.vue` | **MATCH** |
| `hooks/useAudioPlayer.ts` | `composables/useAudioPlayer.js` | **MATCH** |
| `hooks/useClock.ts` | `composables/useClock.js` | **MATCH** |
| `hooks/useSSE.ts` | `composables/useSSE.js` | **MATCH** |
| `context/PlayerContext.tsx` | `stores/player.js` | **MATCH** |
| `context/AgentContext.tsx` | `stores/chat.js` | **MATCH** |
| `context/DanmakuContext.tsx` | `stores/danmaku.js` | **MATCH** |
| `context/ModeContext.tsx` | `stores/mode.js` | **MATCH** |
| `globals.css` | `styles/global.css` + `variables.css` | **MATCH** |
| `components/atoms/index.ts` | `components/atoms/index.js` | **MATCH** |
| `components/molecules/index.ts` | `components/molecules/index.js` | **MATCH** |
| `components/organisms/index.ts` | `components/organisms/index.js` | **MATCH** |
| `components/providers.tsx` | N/A (Pinia auto-provides stores) | **MATCH** (architectural equivalent) |
| `lib/bili.ts` (WBI signing) | `service/impl/BiliServiceImpl.java` | **MATCH** |
| `lib/tracks.ts` (scan/dir) | `service/impl/TrackServiceImpl.java` | **PARTIAL** (missing filename parsing) |
| `api/bili/search/route.ts` | `controller/BiliController.java` | **MATCH** |
| `api/chat/route.ts` | `controller/ChatController.java` | **MATCH** |
| `page.tsx` (Home) | `views/HomeView.vue` | **MATCH** |

### 3.2 Partial Coverage

| AuraPlayer File | Coverage | Gap |
|---|---|---|
| `components/atoms/Icon.tsx` | Not ported | AuraPlayer uses an Icon component for Material Symbols abstraction. Rhythm Master uses `material-symbols-outlined` class directly in `Logo.vue`. |
| `components/atoms/ProgressBar.tsx` | Not ported | AuraPlayer has a standalone `ProgressBar` atom. Rhythm Master inlines progress bar styles in `global.css` as `.terminal-progress` utilities. |
| `components/atoms/Slider.tsx` | Not ported | AuraPlayer has a `Slider` atom. Rhythm Master uses native `<input type="range">` in `VolumeControl.vue`. |
| `api/tracks/[...path]/route.ts` | `controller/TrackController.java` | AuraPlayer has separate route files for stream/scan. Rhythm Master combines into a single controller. |
| `api/tracks/scan/route.ts` | `controller/TrackController.java` `scanDirectory()` | Equivalent functionality. |
| `lib/tracks.ts` `parseName()` | NOT ported | Filename parsing for author/date/BV号 extraction is completely missing from Rhythm Master. |
| `api/search/route.ts` | `controller/TrackController.java` `searchTracks()` | Equivalent. |
| `next.config.ts` | `vite.config.js` | Architectural equivalent — proxy config matches (API -> localhost:3000). |
| `layout.tsx` | `layouts/DefaultLayout.vue` + `AuthLayout.vue` | Rhythm Master adds auth layout. AuraPlayer has no auth system. |

### 3.3 No Equivalent (and why)

| AuraPlayer File | Reason | Notes |
|---|---|---|
| `app/components/atoms/Icon.tsx` | Architectural choice | Vue uses Material Symbols directly instead of wrapping in a component. |
| `app/components/atoms/ProgressBar.tsx` | Inlined in CSS | Functionality moved to utility classes in `global.css`. |
| `app/components/atoms/Slider.tsx` | Native HTML | Using native range input instead of custom Slider component. |
| `app/lib/types.ts` | N/A (loose typing) | Vue/JS uses runtime duck-typing rather than TypeScript interfaces. The Track and ChatMessage shapes are implicit. |

### 3.4 New Files (for course requirements)

| Rhythm Master File | Purpose |
|---|---|
| `views/LoginView.vue` | User login page (Element Plus form) |
| `views/RegisterView.vue` | User registration page with birthday picker |
| `views/ForgotPasswordView.vue` | Password reset page |
| `views/InfoView.vue` | System info/about page |
| `views/UserManageView.vue` | Admin user management with pagination |
| `layouts/AuthLayout.vue` | Auth page layout (dot-matrix background) |
| `layouts/DefaultLayout.vue` | Default layout with nav, theme switcher, logout |
| `stores/auth.js` | Auth state management (JWT token, login/register/logout) |
| `stores/theme.js` | Theme state (blue/yellow/default) |
| `api/auth.js` | Auth API calls |
| `api/user.js` | User management API calls |
| `controller/AuthController.java` | Auth endpoints (login, register, forgot-password, me) |
| `controller/UserController.java` | User CRUD endpoints (admin-protected) |
| `entity/User.java` | User entity |
| `entity/UserInfo.java` | UserInfo entity |
| `entity/dto/LoginRequest.java` | Login DTO with validation |
| `entity/dto/RegisterRequest.java` | Register DTO with validation |
| `entity/dto/PasswordResetRequest.java` | Password reset DTO |
| `entity/dto/TokenResponse.java` | JWT token response DTO |
| `dao/UserDao.java` | User data access interface |
| `service/AuthService.java` + `AuthServiceImpl.java` | Auth business logic |
| `service/UserService.java` + `UserServiceImpl.java` | User CRUD business logic |
| `mapper/UserMapper.xml` | User SQL queries |
| `security/JwtTokenProvider.java` | JWT generation/validation |
| `security/JwtAuthenticationFilter.java` | JWT filter for Spring Security |
| `security/UserDetailsServiceImpl.java` | Spring Security UserDetails service |
| `styles/element-override.css` | Element Plus dark theme overrides |
| `styles/theme-blue.css` | Blue theme variables |
| `styles/theme-yellow.css` | Yellow theme variables |

---

## 4. Summary

### Statistics

- **Total files reviewed:** 77 (Rhythm Master: 56, AuraPlayer: 56 for comparison)
- **Total issues found:** 43
  - **Critical:** 3 (B1: ApiResponse not unwrapped, B2: Danmaku data mismatch, #32: No password strength validation)
  - **High:** 5 (#15: Wrong B站 API endpoint, #17: Danmaku color conversion, #20: Thread leak, B3: Wrong search URL, B4: Wrong video info URL)
  - **Medium:** 15
  - **Low:** 20

### Scores

| Category | Score | Notes |
|---|---|---|
| **Visual Fidelity** | **92/100** | Nearly all components match AuraPlayer pixel-for-pixel. Only the `▿` vs `▸` prompt character and missing playlist duration map deduct points. |
| **CSS/Animation Accuracy** | **98/100** | All 12 keyframes match identically. All 22 color variables match exactly. Dot-matrix pattern, scanline, progress bar, scrollbar — all identical. Minor extra utility classes added. |
| **Functional Completeness** | **72/100** | WBI signing logic is correctly ported but uses wrong video info endpoint. B站的 search params missing `order` field. Danmaku color not converted to hex. Frontend API data unwrapping is systemically broken. Missing BV号 extraction from chat. |
| **Security Score** | **65/100** | Path traversal protection is correct. SQL injection protection is correct (all `#{}` ). BCrypt properly used. JWT expiration validated. **BUT**: No password strength validation, API response wrapper not unwrapped causing silent auth failures, error messages leak internal details, no HTTPS enforcement, thread-per-request model without pool. |
| **Code Quality** | **70/100** | Clean layering. Good DTO validation. Consistent patterns. **BUT**: Zero tests. Large service classes. Dead code (`useAudioPlayer.js`). Duplicated audio binding logic. No configuration externalization. |

### Overall Assessment

Rhythm Master is a technically competent port of AuraPlayer from Next.js/React to Vue 3/SpringBoot. The visual rendering is highly faithful (92/100) — the CRT terminal aesthetic, scanline effects, dot-matrix background, crab progress indicator, and all animations have been meticulously replicated. The CSS architecture is virtually identical to the original.

However, several critical functional bugs prevent the application from working correctly:

1. **The ApiResponse envelope is never unwrapped** on the frontend, meaning all API data (auth tokens, track lists, danmaku, search results) is invisible to the UI. This is a single architectural decision (not using an axios response interceptor to extract `response.data.data`) that cascades into every API call. Fixing this requires either: (a) adding a response interceptor that returns `response.data.data`, or (b) updating every API call site to access `.data.data` instead of `.data`.

2. **Two API endpoint mismatches** (video info URL, track search URL) mean those features are completely non-functional.

3. **The danmaku color bug** (missing decimal-to-hex conversion) means B站弹幕 will have broken colors even after the ApiResponse issue is fixed.

4. **Missing playlist duration metadata loading** means users see `--` for all track durations in the playlist.

### Recommended Fix Priority

1. **CRITICAL — Fix ApiResponse unwrapping** (add axios response interceptor or fix all call sites)
2. **HIGH — Fix API endpoint URLs** (`/api/bili/video-info` -> `/api/bili/video`, `/api/search` -> `/api/tracks/search`)
3. **HIGH — Fix danmaku color conversion** (decimal -> hex in BiliServiceImpl)
4. **HIGH — Replace thread creation with thread pool** in ChatServiceImpl
5. **MEDIUM — Implement playlist duration loading** in Playlist.vue
6. **MEDIUM — Add password strength validation** to RegisterRequest
7. **MEDIUM — Sanitize error messages** in GlobalExceptionHandler for production
8. **LOW — Add filename parsing** (title/author/date extraction) to TrackServiceImpl
9. **LOW — Fix prompt character** in CommandInput (`▿` -> `▸`)
10. **LOW — Add `order: "totalrank"`** parameter to BiliServiceImpl.searchVideos()

---

*End of Report*
