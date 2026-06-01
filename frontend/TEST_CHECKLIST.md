# Rhythm Master - Frontend Manual Test Checklist

> **Testing Date:** ___________ | **Tester:** ___________ | **Environment:** ___________ | **Browser:** ___________ | **Screen Size:** ___________

---

## 1. Course Requirements Checklist

### 1.1 Login Page (LoginView.vue)

- [ ] Login page renders correctly on desktop (viewport >= 1024px)
  - Verify the "LOGIN" title is visible
  - Username input field with label is displayed
  - Password input field with label and show-password toggle is displayed
  - "SIGN IN" button takes full width
  - "Create Account" link and "Forgot Password?" link are visible and functional
  - The page is centered vertically and horizontally
- [ ] Login page renders correctly on tablet (viewport 768px - 1023px)
  - All elements remain visible and properly spaced
  - No horizontal scrollbar appears
- [ ] Login page renders correctly on mobile (viewport < 768px, breakpoint at 800px)
  - Form inputs are easy to tap
  - Links stack or remain accessible
- [ ] Empty form submission shows validation errors
  - "Username is required" appears when username is empty
  - "Password is required" appears when password is empty
- [ ] Login with valid credentials succeeds
  - Loading state shown on button during request
  - Success message displayed
  - Redirect to home or specified redirect URL
- [ ] Login with invalid credentials shows error
  - Error message from API displayed
  - Button re-enabled after error
- [ ] Enter key submits the login form
- [ ] "Create Account" link navigates to `/register`
- [ ] "Forgot Password?" link navigates to `/forgot-password`

### 1.2 Register Page (RegisterView.vue)

- [ ] Register page validates email format
  - Enter "notanemail" and blur - "Invalid email format" error should appear
  - Enter "user@example.com" - no email format error
- [ ] Register page validates birthday field
  - Leaving birthday empty shows "Birthday is required"
  - Selecting a date from the date picker satisfies the requirement
- [ ] Register page rejects empty username
  - Submit without username - "Username is required" error
- [ ] Register page rejects empty password
  - Submit without password - "Password is required" error
- [ ] Register page rejects short passwords (< 6 characters)
  - Enter "abc" and blur - "Password must be at least 6 characters" error
- [ ] Register page rejects short usernames (< 3 characters)
  - Enter "ab" and blur - "Username must be at least 3 characters" error
- [ ] Register with all valid fields succeeds
  - Success toast message shown
  - Redirected to `/login`
- [ ] Register with duplicate username shows error from server
- [ ] Register with duplicate email shows error from server
- [ ] "Already have an account? Sign in" link navigates to `/login`

### 1.3 Forgot Password Page (ForgotPasswordView.vue)

- [ ] Forgot password page validates new password = confirm password
  - Enter different values in "New Password" and "Confirm Password"
  - Blur confirm password - "Passwords do not match" error should appear
- [ ] Forgot password page validates email format
  - Invalid email format shows error
- [ ] Empty email shows "Email is required"
- [ ] Empty new password shows "New password is required"
- [ ] Successful password reset shows success message and redirects to login
- [ ] Password reset for unregistered email shows error
- [ ] "Back to login" link navigates to `/login`

### 1.4 Home Page (HomeView.vue)

- [ ] Home page renders with all core components
  - [x] Logo component visible in header
  - [x] ModeSwitch component visible in header
  - [x] ClockPanel visible in left column
  - [x] Player visible in left column
  - [x] Playlist visible in left column
  - [x] AgentChat visible in right column
  - [x] DanmakuOverlay visible (if enabled)
  - [x] StatusBar visible at bottom
- [ ] Hidden audio element exists in DOM
- [ ] Two-column grid layout applies at >= 768px viewport
- [ ] Single-column layout applies at < 768px viewport
- [ ] Container has border-radius, border, and CRT glow box-shadow
- [ ] Dot-matrix background is visible on `.home-view`
- [ ] Audio event listeners properly sync with Pinia player store

### 1.5 Theme Switching

- [ ] Blue style: theme switch changes interface to blue
  - [x] Set theme to "blue" - clock time color changes to #409EFF
  - [x] Primary buttons change to blue (#409EFF)
  - [x] CRT glow color shifts to blue tones
  - [x] Active playlist row border becomes blue
  - [x] Element Plus component primary color changes to blue
  - [x] Blinking cursor in chat input becomes blue
  - [x] Glow dots and spectrum bars adopt blue tint
- [ ] Yellow style: theme switch changes interface to yellow
  - [x] Set theme to "yellow" - clock time color changes to yellow (see theme-yellow.css)
  - [x] Primary buttons change to yellow
  - [x] CRT glow shifts to yellow tones
  - [x] All accent coloring reflects yellow theme
- [ ] Theme persists across page reload
  - Set theme to "blue", reload page, theme should still be "blue"
  - Set theme to "default", reload page, theme should still be "default"
- [ ] Theme switcher UI (ModeSwitch component) toggles correctly
  - Clicking cycles through available themes
  - Current theme is visually indicated

### 1.6 User Management Page (UserManageView.vue)

- [ ] User management page shows el-table with pagination
  - [x] Table columns: #, USERNAME, EMAIL, ROLE, CREATED
  - [x] Table data loads from API on mount
  - [x] Pagination component at bottom with total, sizes, prev, pager, next
  - [x] Page size options: 10, 20, 50
  - [x] Changing page triggers data reload
  - [x] Changing page size resets to page 1
- [ ] User management search/filter works
  - [x] Typing in search input filters the displayed rows client-side
  - [x] Filtering checks username and email fields
  - [x] Empty search shows all users
- [ ] Admin role is styled differently (#user-manage__role--admin)
  - Teal/primary color background and border
- [ ] User role uses outline/muted color scheme
- [ ] Table supports responsive layout
  - Columns remain readable on smaller screens

### 1.7 Responsive Layout (All Pages)

- [ ] All pages use responsive layout
  - Login/Register/ForgotPassword: centered form with max-width
  - Home: two-column grid on desktop, single column on mobile
  - UserManage: max-width container, scrollable table
- [ ] No horizontal overflow at viewport widths: 375px, 768px, 1024px, 1440px
- [ ] Text remains readable at all breakpoints
- [ ] Buttons and interactive elements have adequate touch targets (>= 44px)

---

## 2. Player Checklist

### 2.1 Audio Playback

- [ ] Audio plays when a track is selected from the playlist
  - Click a track row in the playlist
  - Audio should begin playing
  - The clicked track becomes visually active (left border highlight)
- [ ] Audio plays when a track is selected via AgentChat or other source
  - Track is added to playlist and playback starts
- [ ] Audio element is cleaned up properly on component unmount

### 2.2 Playback Controls

- [ ] Play/Pause button toggles correctly
  - Click play: audio starts, button shows pause icon
  - Click pause: audio pauses, button shows play icon
  - Audio `play` event updates `playerStore.playing = true`
  - Audio `pause` event updates `playerStore.playing = false`
- [ ] Previous track button works
  - When not on first track: goes to previous track in playlist
  - When on first track (index 0): does nothing (prev() guards with `index.value <= 0`)
- [ ] Next track button works
  - Goes to next track in playlist if available
  - When on last track: does nothing (next() guards with `Math.min`)
- [ ] Stop button works
  - Audio pauses
  - Current time resets to 0
  - Progress resets to 0
  - `playing` state becomes false
- [ ] Keyboard shortcuts
  - Space bar toggles play/pause (only when not in input/textarea/contentEditable)
  - Works on home page when Player component is mounted

### 2.3 Seek Bar

- [ ] Seek bar updates with audio progress
  - `timeupdate` event updates `playerStore.progress`
  - Progress bar width reflects currentTime / duration ratio
  - Progress fill (--progress-pct) updates in real-time
- [ ] Clicking/dragging on seek bar changes playback position
  - `seek()` adjusts `audioRef.currentTime`
  - Progress updates to match new position
- [ ] Duration is displayed correctly
  - `loadedmetadata` and `durationchange` events set `playerStore.duration`
  - Duration shows as mm:ss format
- [ ] Glowing playhead indicator moves with progress
  - Playhead position matches progress percentage

### 2.4 Volume Control

- [ ] Volume control changes audio volume
  - Default volume is 0.8 (80%)
  - Drag/slide volume control changes audio volume
  - Volume between 0 (mute) and 1 (max)
- [ ] Volume change event syncs to store
  - `volumechange` event updates `playerStore.volume`
  - Store volume is applied to audio element on mount
- [ ] Volume icon reflects current level
  - Mute icon at 0
  - Low/high icons at appropriate levels

### 2.5 Playlist

- [ ] Playlist shows track list
  - Table with #, TITLE, DUR columns
  - Active track highlighted with left border accent
  - Track count displayed in header `[X/Y]`
- [ ] Playlist filter works
  - Type in "FILTER..." input
  - Table filters tracks matching title, author, or filename
  - Empty filter shows all tracks
  - No matches shows "NO_MATCHES" message
- [ ] Playlist empty state
  - When no tracks are loaded, show "QUEUE_EMPTY" message
- [ ] Remove track button
  - Hover over track row to reveal remove (X) button
  - Click remove: track is removed from playlist
  - If active track is removed, playback moves to next track (or stops if none left)
- [ ] Clicking track row starts playback of that track
- [ ] Enter/Space on focused track row starts playback

### 2.6 Clock Display

- [ ] Clock displays current time
  - Shows hours and minutes in HH:MM format
  - Clock updates in real-time (using `useClock` composable)
- [ ] Clock uses Press Start 2P font
  - Font family is `var(--font-press-start)` (Press Start 2P)
  - Font size is 48px
  - Text color is primary color (`var(--color-primary)`)
- [ ] Colon between hours and minutes blinks
  - `.colon-blink` animation class applied
  - Blinks on 1.05s interval
- [ ] Date row shows day name and date
  - Day in uppercase with letter-spacing
  - Date in body font
- [ ] GlowDot with "error" color in header
- [ ] Live feed label and SYNC indicator visible

---

## 3. Style Checklist

### 3.1 Background Effects

- [ ] Dot-matrix background visible
  - `.dot-matrix-bg` class applied on home page container
  - Radial gradient dots visible with `var(--dot-matrix-gap)` spacing
  - Dots use outline-variant color
- [ ] Dot-matrix background visible on dark surface
  - Background color is `var(--color-surface)` (#131314)

### 3.2 CRT Effects

- [ ] CRT glow effect on containers
  - `.crt-glow` class applied to relevant containers
  - Inner box-shadow with `--color-crt-glow-soft` visible
  - Outline with `--color-outline-variant` visible
- [ ] Scanline animation running
  - `.scanline-overlay::after` animation active
  - Repeating horizontal lines moving from top to bottom
  - Animation duration: var(--dur-scanline) = 8s
  - Mix-blend-mode: soft-light
- [ ] Terminal pulse animation on `.terminal-on-air` elements
  - Pulsing brightness effect over 2.4s

### 3.3 Cursor & Interactive Elements

- [ ] Block cursor blinking in chat input
  - `.terminal-cursor-block` visible in AgentChat input area
  - Width: 0.55em, background: primary color
  - Blinks on 1.05s interval (steps animation)
- [ ] Glow dots animating
  - `.glow-pulse` keyframes applied to GlowDot components
  - Opacity and scale oscillate
  - Brightness filter shifts during animation

### 3.4 Spectrum & Music Visualization

- [ ] Spectrum bars animating when playing
  - `sp-bounce` keyframes applied to spectrum visualization bars
  - Bars scale vertically between 0.35 and 1.0
  - Each bar has staggered animation timing for wave effect
- [ ] No spectrum animation when paused/stopped

### 3.5 Typography

- [ ] "Space Grotesk" font used for labels and headers
  - CSS variable: `--font-headline` = "Space Grotesk", sans-serif
  - Used on h1-h6 tags
  - Used on `.terminal-label` class
  - Used on login/register/forgot-password page titles
  - Letter-spacing: var(--tracking-headline) = 0.08em
- [ ] "Press Start 2P" font used for clock
  - CSS variable: `--font-press-start` = "Press Start 2P", monospace
  - Applied on `.clock-panel__time`
  - Font size: 48px
- [ ] All labels are uppercase with letter-spacing
  - `.terminal-label`, `label` elements: `text-transform: uppercase`
  - Letter-spacing: var(--tracking-label) = 0.12em
  - Font size: 0.75rem (12px)
- [ ] "Inter" font used for body text
  - CSS variable: `--font-body` = "Inter", sans-serif
  - Applied to body element

### 3.6 Terminal Color Scheme (AuraPlayer)

- [ ] Background color matches #131314
  - CSS variable: `--color-surface: #131314`
  - HTML element background-color is #131314
  - Body background-color uses `--color-surface`
- [ ] Primary color is #6feee1 (teal/cyan)
  - CSS variable: `--color-primary: #6feee1`
  - Used for clock time color
  - Used for active playlist row border
  - Used for primary buttons
  - Used for cursor block
  - Used for progress bar fill
- [ ] Dark surface layers follow tonal hierarchy
  - `--color-surface-container-lowest: #0e0e0f` (darkest)
  - `--color-surface-container-low: #161617`
  - `--color-surface-container: #1e1f20`
  - `--color-surface-container-high: #29282a`
  - `--color-surface-container-highest: #353436` (lightest)
- [ ] On-surface text color is #e5e2e3 (light gray)
  - CSS variable: `--color-on-surface: #e5e2e3`
- [ ] Outline color is #869491
  - CSS variable: `--color-outline: #869491`
- [ ] Outline variant is #3c4947
  - CSS variable: `--color-outline-variant: #3c4947`

### 3.7 Progress Bar Styling

- [ ] Progress bar is 2px tall
  - `--progress-height: 2px`
  - Class: `.terminal-progress`
- [ ] Progress fill has gradient effect
  - Linear gradient from dim to primary color
  - Glowing box-shadow with primary color at 70% and 35% opacity
- [ ] Playhead is 10px size with glow
  - `--playhead-size: 10px`
  - Border and box-shadow glow effects

### 3.8 Scrollbar Styling

- [ ] Custom thin dark scrollbars visible
  - Webkit scrollbar: 8px width
  - Track: `--color-surface-container-lowest`
  - Thumb: `--color-outline-variant` with 4px border-radius
  - Thumb hover: `--color-outline`
  - Firefox: `scrollbar-width: thin`, matching colors

### 3.9 Animations

- [ ] Scanline animation: 8s linear infinite (from top to bottom)
- [ ] Blink animation: 1.05s steps(1, end) infinite (cursor, colon)
- [ ] Glow pulse: 2.4s ease infinite (optic dots, terminal-on-air)
- [ ] Spectrum bounce: scaleY oscillation for spectrum bars
- [ ] Danmaku scroll: horizontal marquee effect
- [ ] PCB idle animations: subtle transform for decorative elements
- [ ] Spin: 360deg rotation for loading indicators

### 3.10 Glassmorphism

- [ ] `.glass-panel` class on applicable containers
  - backdrop-filter: blur(30px)
  - Background: 97% surface color mixed with transparent

---

## 4. Test Execution Summary

| Category | Pass | Fail | N/A | Notes |
|----------|------|------|-----|-------|
| Course Requirements | | | | |
| Player Functions | | | | |
| Style/Visual | | | | |
| **TOTAL** | | | | |

### Bug Reports

| ID | Severity | Component | Description | Steps to Reproduce |
|----|----------|-----------|-------------|-------------------|
| BUG-001 | | | | |
| BUG-002 | | | | |
| BUG-003 | | | | |

---

## 5. Test Data

### Valid Test User
- Username: `testuser`
- Password: `TestPass123`
- Email: `testuser@example.com`
- Birthday: `2000-01-01`

### Valid Track (example)
- Title: `Test Song`
- Filename: `test_song.mp3`
- SubDir: `album1`
- URL: `/api/tracks/stream/album1/test_song.mp3`

### Test Environment Matrix

| Browser | Version | OS | Screen Size | Status |
|---------|---------|----|-------------|--------|
| Chrome | Latest | Windows | 1920x1080 | |
| Firefox | Latest | Windows | 1920x1080 | |
| Edge | Latest | Windows | 1920x1080 | |
| Chrome | Latest | Windows | 375x812 (mobile) | |
| Safari | Latest | macOS | 1440x900 | |
