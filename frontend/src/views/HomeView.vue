<template>
  <div class="home-view dot-matrix-bg">
    <div class="home-view__container">
      <!-- Header -->
      <header class="home-view__header">
        <Logo />
        <div class="home-view__header-right">
          <!-- Collapsible menu button -->
          <button
            class="home-view__menu-toggle"
            @click="menuOpen = !menuOpen"
          >
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <line x1="3" y1="6" x2="21" y2="6"></line>
              <line x1="3" y1="12" x2="21" y2="12"></line>
              <line x1="3" y1="18" x2="21" y2="18"></line>
            </svg>
          </button>
          <!-- Menu content (collapsible) -->
          <div
            class="home-view__actions"
            :class="{ 'home-view__actions--open': menuOpen }"
          >
            <ModeSwitch />
            <ThemeSwitch />
            <router-link v-if="authStore.isAdmin" to="/user-management" class="home-view__users-btn">USERS</router-link>
            <UserMenu />
          </div>
        </div>
      </header>

      <!-- Main content: 2-column grid -->
      <main class="home-view__main">
        <!-- Left column -->
        <div class="home-view__left">
          <DanmakuOverlay />
          <ClockPanel class="home-view__clock-panel" />
          <Player />
          <Playlist class="home-view__playlist" />
        </div>

        <!-- Right column -->
        <div class="home-view__right">
          <AgentChat />
        </div>
      </main>

      <StatusBar />
    </div>

    <!-- Hidden audio element for playback -->
    <audio
      ref="audioEl"
      class="hidden"
      preload="metadata"
      aria-hidden="true"
    />
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { usePlayerStore } from '@/stores/player'
import { useAuthStore } from '@/stores/auth'
import Logo from '@/components/atoms/Logo.vue'
import ModeSwitch from '@/components/atoms/ModeSwitch.vue'
import ThemeSwitch from '@/components/atoms/ThemeSwitch.vue'
import UserMenu from '@/components/molecules/UserMenu.vue'
import { Player, Playlist, ClockPanel, AgentChat, DanmakuOverlay, StatusBar } from '@/components/organisms'

const playerStore = usePlayerStore()
const authStore = useAuthStore()
const audioEl = ref(null)
const menuOpen = ref(false)

onMounted(() => {
  playerStore.loadTracks()
  if (audioEl.value) {
    playerStore.setAudioRef(audioEl.value)

    const el = audioEl.value
    const syncDuration = () => {
      playerStore.duration = Number.isFinite(el.duration) ? el.duration : 0
    }
    const syncProgress = () => {
      playerStore.progress = Number.isFinite(el.currentTime) ? el.currentTime : 0
    }
    const syncPlay = () => { playerStore.playing = true }
    const syncPause = () => { playerStore.playing = false }
    const syncEnded = () => {
      playerStore.playing = false
      const pl = playerStore.playlist
      if (pl.length) {
        const ni = (playerStore.index + 1) % pl.length
        const t = pl[ni]
        if (t) {
          playerStore.index = ni
          el.src = t.url
          el.load()
          el.play().catch(() => {})
        }
      }
    }
    const syncVol = () => {
      playerStore.volume = Number.isFinite(el.volume) ? el.volume : 1
    }

    el.addEventListener('loadedmetadata', syncDuration)
    el.addEventListener('durationchange', syncDuration)
    el.addEventListener('timeupdate', syncProgress)
    el.addEventListener('play', syncPlay)
    el.addEventListener('playing', syncPlay)
    el.addEventListener('pause', syncPause)
    el.addEventListener('ended', syncEnded)
    el.addEventListener('volumechange', syncVol)

    el.volume = playerStore.volume

    // Store cleanup functions for onUnmounted
    el._cleanup = () => {
      el.removeEventListener('loadedmetadata', syncDuration)
      el.removeEventListener('durationchange', syncDuration)
      el.removeEventListener('timeupdate', syncProgress)
      el.removeEventListener('play', syncPlay)
      el.removeEventListener('playing', syncPlay)
      el.removeEventListener('pause', syncPause)
      el.removeEventListener('ended', syncEnded)
      el.removeEventListener('volumechange', syncVol)
    }
  }
})

onUnmounted(() => {
  if (audioEl.value) {
    const el = audioEl.value
    el.pause()
    el.src = ''
    el.load()
    if (el._cleanup) el._cleanup()
  }
})
</script>

<style scoped>
.home-view {
  display: flex;
  min-height: 100dvh;
  align-items: center;
  justify-content: center;
  padding: 12px;
  color: var(--color-on-surface);
}

@media (min-width: 768px) {
  .home-view {
    padding: 24px;
  }
}

@media (min-width: 1024px) {
  .home-view {
    padding: 32px;
  }
}

.home-view__container {
  display: flex;
  height: min(94dvh, 56rem);
  width: 100%;
  max-width: 1280px;
  flex-direction: column;
  overflow: hidden;
  border-radius: 4px;
  border: 1px solid var(--color-outline-variant);
  background-color: color-mix(in srgb, var(--color-surface) 97%, transparent);
  box-shadow: 0 0 48px var(--color-crt-glow-soft);
}

.home-view__header {
  display: flex;
  flex-shrink: 0;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  border-bottom: 1px solid var(--color-outline-variant);
  padding: 12px 16px;
  background-color: color-mix(in srgb, var(--color-surface-container-low) 94%, transparent);
}

@media (min-width: 768px) {
  .home-view__header {
    padding: 12px 24px;
  }
}

.home-view__header-right {
  position: relative;
  display: flex;
  align-items: center;
  gap: 8px;
}

.home-view__menu-toggle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 2px;
  border: 1px solid var(--color-outline-variant);
  background: transparent;
  color: var(--color-outline);
  cursor: pointer;
  transition: border-color 0.15s, color 0.15s;
}

.home-view__menu-toggle:hover {
  border-color: var(--color-primary);
  color: var(--color-primary);
}

@media (min-width: 1024px) {
  .home-view__menu-toggle {
    display: none;
  }
}

.home-view__actions {
  position: absolute;
  top: 100%;
  right: 0;
  margin-top: 4px;
  display: none;
  flex-direction: column;
  gap: 8px;
  padding: 12px;
  background-color: var(--color-surface-container-lowest);
  border: 1px solid var(--color-outline-variant);
  border-radius: 2px;
  z-index: 100;
}

.home-view__actions--open {
  display: flex;
}

@media (min-width: 1024px) {
  .home-view__actions {
    position: static;
    display: flex;
    flex-direction: row;
    gap: 24px;
    padding: 0;
    background-color: transparent;
    border: none;
    margin-top: 0;
  }
}

.home-view__main {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  gap: 16px;
  padding: 16px;
  /* On small screens, allow scrolling the whole page */
  overflow-y: auto;
  overflow-x: hidden;
}

@media (min-width: 768px) {
  .home-view__main {
    display: grid;
    grid-template-columns: 1fr 1fr;
    grid-template-rows: 1fr;
    gap: 24px;
    padding: 24px;
    /* On desktop, hide overflow since children handle their own scrolling */
    overflow: hidden;
  }
}

.home-view__left {
  position: relative;
  display: flex;
  min-height: 0;
  min-width: 0;
  flex: 1;
  flex-direction: column;
  gap: 16px;
}

@media (max-width: 767px) {
  .home-view__left {
    /* On mobile, don't limit height - let content determine it */
    flex: none;
    min-height: auto;
  }
}

/* Hide clock panel on small screens */
.home-view__clock-panel {
  display: none;
}

@media (min-width: 768px) {
  .home-view__clock-panel {
    display: block;
  }
}

/* Playlist: fixed height + scrollable on mobile */
.home-view__playlist {
  flex: none;
  max-height: 280px;
  min-height: 160px;
}

@media (min-width: 768px) {
  .home-view__playlist {
    flex: 1;
    max-height: none;
    min-height: 0;
  }
}

.home-view__right {
  display: flex;
  min-height: 0;
  min-width: 0;
  flex: 1;
}

@media (max-width: 767px) {
  .home-view__right {
    /* On mobile, give agent chat a fixed height */
    flex: none;
    min-height: 320px;
    max-height: 50vh;
  }
}

.home-view__users-btn {
  display: inline-flex;
  align-items: center;
  border-radius: 2px;
  border: 1px solid var(--color-primary);
  padding: 4px 12px;
  background: transparent;
  font-family: var(--font-headline);
  font-size: 11px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.12em;
  color: var(--color-primary);
  cursor: pointer;
  text-decoration: none;
  transition: background-color 0.15s;
}

.home-view__users-btn:hover {
  background-color: color-mix(in srgb, var(--color-primary) 12%, transparent);
}

.hidden {
  display: none;
}
</style>
