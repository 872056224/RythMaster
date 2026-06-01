<template>
  <div class="playlist">
    <div class="playlist__header">
      <div class="playlist__header-left">
        <Label size="md">MUSIC_POOL</Label>
        <span class="playlist__count">[{{ rows.length }}/{{ allTracks.length }}]</span>
      </div>
    </div>

    <!-- Category tabs -->
    <div class="playlist__tabs">
      <button
        class="playlist__tab"
        :class="{ 'playlist__tab--active': activeTab === 'all' }"
        @click="activeTab = 'all'"
      >ALL</button>
      <button
        class="playlist__tab"
        :class="{ 'playlist__tab--active': activeTab === 'local' }"
        @click="activeTab = 'local'"
      >LOCAL</button>
      <button
        class="playlist__tab"
        :class="{ 'playlist__tab--active': activeTab === 'cloud' }"
        @click="activeTab = 'cloud'"
      >CLOUD_SAVED</button>
      <button
        v-for="pl in customPlaylists"
        :key="pl.id"
        class="playlist__tab"
        :class="{ 'playlist__tab--active': activeTab === pl.id }"
        @click="activeTab = pl.id"
      >{{ pl.name.toUpperCase() }}</button>
      <button
        class="playlist__tab playlist__tab--new"
        @click="showNewDialog = true"
        title="New playlist"
      >+</button>
    </div>

    <!-- New playlist dialog -->
    <div v-if="showNewDialog" class="playlist__dialog-overlay" @click.self="showNewDialog = false">
      <div class="playlist__dialog">
        <span class="playlist__dialog-title">NEW_PLAYLIST</span>
        <input
          v-model="newPlaylistName"
          class="playlist__dialog-input"
          placeholder="Enter playlist name..."
          autocomplete="off"
          @keydown.enter="createPlaylist"
        />
        <div class="playlist__dialog-actions">
          <button class="playlist__dialog-btn" @click="showNewDialog = false">CANCEL</button>
          <button
            class="playlist__dialog-btn playlist__dialog-btn--ok"
            :disabled="!newPlaylistName.trim()"
            @click="createPlaylist"
          >CREATE</button>
        </div>
      </div>
    </div>

    <!-- Filter input -->
    <div class="playlist__filter">
      <label class="sr-only" for="playlist-search">Filter queue</label>
      <input
        id="playlist-search"
        type="search"
        placeholder="FILTER..."
        v-model="filter"
        class="playlist__filter-input"
        autocomplete="off"
        autocorrect="off"
        spellcheck="false"
      />
    </div>

    <!-- Empty state: LOCAL with no tracks → show scan -->
    <div v-if="filteredTracks.length === 0" class="playlist__empty">
      <template v-if="activeTab === 'local' && localTracks.length === 0">
        <p class="playlist__empty-text">NO_LOCAL_TRACKS -- 需要扫描 music 文件夹</p>
        <button
          class="playlist__scan-btn"
          :disabled="scanning"
          @click="handleScan"
        >
          {{ scanning ? 'SCANNING...' : 'SCAN_MUSIC_DIR' }}
        </button>
        <p v-if="scanError" class="playlist__scan-error">{{ scanError }}</p>
      </template>
      <p v-else-if="allTracks.length === 0" class="playlist__empty-text">
        QUEUE_EMPTY -- 通过 Agent 对话添加歌曲
      </p>
      <p v-else-if="activeTab === 'cloud' && cloudSavedCount === 0" class="playlist__empty-text">
        NO_CLOUD_SAVED -- 在B站搜索结果中点击 SAVE 保存歌曲
      </p>
      <p v-else class="playlist__empty-text">NO_MATCHES</p>
    </div>

    <!-- No matches from filter -->
    <p v-else-if="rows.length === 0" class="playlist__no-match">NO_MATCHES</p>

    <!-- Track table -->
    <div v-else class="playlist__table-wrap">
      <table class="playlist__table">
        <thead>
          <tr>
            <th class="playlist__th playlist__th--num">#</th>
            <th class="playlist__th">TITLE</th>
            <th class="playlist__th playlist__th--dur">DUR</th>
            <th class="playlist__th playlist__th--act"></th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="(t, idx) in rows"
            :key="t.id"
            class="playlist__row"
            :class="{ 'playlist__row--active': playerStore.current?.id === t.id }"
            tabindex="0"
            @click="playerStore.playTrack(t)"
            @keydown.enter.prevent="playerStore.playTrack(t)"
            @keydown.space.prevent="playerStore.playTrack(t)"
          >
            <td class="playlist__td playlist__td--num">{{ idx + 1 }}</td>
            <td class="playlist__td playlist__td--title">{{ t.title }}</td>
            <td class="playlist__td playlist__td--dur">
              {{ active && stateDuration > 0 ? fmtSec(stateDuration) : fmtSec(durMap[t.id]) }}
            </td>
            <td class="playlist__actions">
              <button
                type="button"
                aria-label="移除"
                class="playlist__remove"
                @click.stop="playerStore.removeTrack(t.id)"
              >
                <svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round">
                  <line x1="18" y1="6" x2="6" y2="18" />
                  <line x1="6" y1="6" x2="18" y2="18" />
                </svg>
                <span class="playlist__remove-tooltip">REMOVE</span>
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { usePlayerStore } from '@/stores/player'
import { scanTracksApi } from '@/api/track'
import { ElMessage } from 'element-plus'
import Label from '@/components/atoms/Label.vue'

const playerStore = usePlayerStore()
const filter = ref('')
const activeTab = ref('all')
const showNewDialog = ref(false)
const newPlaylistName = ref('')
const scanning = ref(false)
const scanError = ref('')

async function handleScan() {
  scanning.value = true
  scanError.value = ''
  try {
    const { data } = await scanTracksApi()
    const count = data.scanned || data.tracks?.length || 0
    ElMessage.success(`扫描完成，找到 ${count} 首歌曲`)
    await playerStore.reloadTracks()
  } catch (e) {
    const msg = e.response?.data?.message || '扫描失败'
    scanError.value = msg
    ElMessage.error(msg)
  } finally {
    scanning.value = false
  }
}

// Custom playlists stored in localStorage
const STORAGE_KEY = 'rm_custom_playlists'

function loadPlaylists() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    return raw ? JSON.parse(raw) : []
  } catch { return [] }
}

function savePlaylists(pls) {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(pls))
}

const customPlaylists = ref(loadPlaylists())

function createPlaylist() {
  const name = newPlaylistName.value.trim()
  if (!name) return
  const id = 'pl-' + Date.now()
  customPlaylists.value = [...customPlaylists.value, { id, name, trackIds: [] }]
  savePlaylists(customPlaylists.value)
  newPlaylistName.value = ''
  showNewDialog.value = false
  activeTab.value = id
}

const allTracks = computed(() => playerStore.playlist)
const active = computed(() => playerStore.current)
const stateDuration = computed(() => playerStore.duration)

const q = computed(() => filter.value.trim().toLowerCase())

// Categorize tracks
const localTracks = computed(() =>
  allTracks.value.filter((t) => !t.bvid && t.subDir !== 'bili-saved')
)
const cloudSavedTracks = computed(() =>
  allTracks.value.filter((t) => t.bvid || t.subDir === 'bili-saved')
)
const cloudSavedCount = computed(() => cloudSavedTracks.value.length)

// Get tracks for custom playlist
const customTracks = computed(() => {
  const pl = customPlaylists.value.find((p) => p.id === activeTab.value)
  if (!pl) return []
  const idSet = new Set(pl.trackIds)
  return allTracks.value.filter((t) => idSet.has(t.id))
})

// Which source list to use based on active tab
const filteredTracks = computed(() => {
  if (activeTab.value === 'local') return localTracks.value
  if (activeTab.value === 'cloud') return cloudSavedTracks.value
  if (activeTab.value !== 'all') return customTracks.value
  return allTracks.value
})

const rows = computed(() => {
  const source = filteredTracks.value
  if (!q.value.length) return source
  return source.filter((t) => {
    const hay = `${t.title} ${t.author} ${t.filename}`.toLowerCase()
    return hay.includes(q.value)
  })
})

// Duration map
const durMap = ref({})

function fmtSec(s) {
  if (!Number.isFinite(s) || s <= 0) return '--'
  const m = Math.floor(s / 60)
  const sec = Math.floor(s % 60)
  return `${m}:${sec.toString().padStart(2, '0')}`
}

// Reset tab if playlist data changes and current tab has no content
watch(activeTab, (tab) => {
  if (tab !== 'all' && tab !== 'local' && tab !== 'cloud') {
    const pl = customPlaylists.value.find((p) => p.id === tab)
    if (!pl) activeTab.value = 'all'
  }
})
</script>

<style scoped>
.playlist {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  overflow: hidden;
  border-radius: 2px;
  border: 1px solid var(--color-surface-container-high);
  background-color: var(--color-surface-container-low);
}

.playlist__header {
  display: flex;
  flex-shrink: 0;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  border-bottom: 1px solid var(--color-outline-variant);
  padding: 8px 12px;
}

@media (min-width: 768px) {
  .playlist__header {
    padding: 8px 16px;
  }
}

.playlist__header-left {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 8px;
}

.playlist__count {
  font-family: var(--font-body);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  opacity: 0.72;
}

/* Tabs */
.playlist__tabs {
  display: flex;
  flex-shrink: 0;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px;
  border-bottom: 1px solid var(--color-outline-variant);
  padding: 6px 12px;
  overflow-x: auto;
}

@media (min-width: 768px) {
  .playlist__tabs {
    padding: 6px 16px;
  }
}

.playlist__tab {
  flex-shrink: 0;
  border-radius: 2px;
  border: 1px solid var(--color-outline-variant);
  padding: 3px 10px;
  background: transparent;
  font-family: var(--font-headline);
  font-size: 10px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.1em;
  color: var(--color-outline);
  cursor: pointer;
  transition: border-color 0.15s, color 0.15s, background-color 0.15s;
}

.playlist__tab:hover {
  border-color: var(--color-primary);
  color: var(--color-primary);
}

.playlist__tab--active {
  border-color: var(--color-primary);
  color: var(--color-primary);
  background-color: color-mix(in srgb, var(--color-primary) 10%, transparent);
}

.playlist__tab--new {
  border-style: dashed;
  padding: 3px 8px;
  font-size: 12px;
}

/* New playlist dialog */
.playlist__dialog-overlay {
  position: fixed;
  inset: 0;
  z-index: 200;
  display: flex;
  align-items: center;
  justify-content: center;
  background-color: rgba(0, 0, 0, 0.5);
}

.playlist__dialog {
  width: 280px;
  border-radius: 4px;
  border: 1px solid var(--color-outline-variant);
  padding: 16px;
  background-color: var(--color-surface-container-lowest);
  box-shadow: 0 0 32px var(--color-crt-glow-soft);
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.playlist__dialog-title {
  font-family: var(--font-headline);
  font-size: 11px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.14em;
  color: var(--color-primary);
}

.playlist__dialog-input {
  border-radius: 2px;
  border: 1px solid var(--color-outline-variant);
  padding: 8px 12px;
  background-color: var(--color-surface-container);
  font-family: var(--font-body);
  font-size: 14px;
  color: var(--color-on-surface);
  outline: none;
}

.playlist__dialog-input:focus {
  border-color: var(--color-outline);
}

.playlist__dialog-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.playlist__dialog-btn {
  border-radius: 2px;
  border: 1px solid var(--color-outline-variant);
  padding: 4px 12px;
  background: transparent;
  font-family: var(--font-headline);
  font-size: 10px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.1em;
  color: var(--color-outline);
  cursor: pointer;
}

.playlist__dialog-btn--ok {
  border-color: var(--color-primary);
  color: var(--color-primary);
}

.playlist__dialog-btn--ok:disabled {
  opacity: 0.4;
  cursor: default;
}

.playlist__filter {
  flex-shrink: 0;
  padding: 8px 12px;
}

@media (min-width: 768px) {
  .playlist__filter {
    padding: 8px 16px;
  }
}

.playlist__filter-input {
  width: 100%;
  border-radius: 2px;
  border: 1px solid var(--color-outline-variant);
  padding: 8px 12px;
  background-color: var(--color-surface-container-lowest);
  font-family: var(--font-body);
  font-size: 14px;
  color: var(--color-on-surface);
  outline: none;
  transition: border-color 0.15s;
}

.playlist__filter-input::placeholder {
  color: var(--color-outline);
  text-transform: uppercase;
  letter-spacing: 0.14em;
}

.playlist__filter-input:focus {
  border-color: var(--color-outline);
}

.playlist__empty {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 16px 16px 24px;
}

.playlist__empty-text {
  text-align: center;
  font-family: var(--font-headline);
  font-size: 12px;
  text-transform: uppercase;
  letter-spacing: 0.14em;
  opacity: 0.5;
}

.playlist__scan-btn {
  border-radius: 2px;
  border: 1px solid var(--color-primary);
  padding: 6px 16px;
  background: transparent;
  font-family: var(--font-headline);
  font-size: 11px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.14em;
  color: var(--color-primary);
  cursor: pointer;
  transition: opacity 0.15s;
}

.playlist__scan-btn:disabled {
  opacity: 0.4;
  cursor: default;
}

.playlist__scan-btn:hover:not(:disabled) {
  background-color: color-mix(in srgb, var(--color-primary) 10%, transparent);
}

.playlist__scan-error {
  font-family: var(--font-body);
  font-size: 12px;
  color: var(--color-error);
  opacity: 0.8;
}

.playlist__no-match {
  padding: 12px 16px;
  font-family: var(--font-body);
  font-size: 14px;
  opacity: 0.6;
}

.playlist__table-wrap {
  min-height: 0;
  flex: 1;
  overflow: auto;
}

.playlist__table {
  width: 100%;
  border-collapse: collapse;
  text-align: left;
  font-size: 14px;
}

.playlist__table thead {
  position: sticky;
  top: 0;
  z-index: 1;
}

.playlist__th {
  padding: 8px;
  font-family: var(--font-headline);
  font-size: 11px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.14em;
  color: var(--color-outline);
  border-bottom: 1px solid var(--color-outline-variant);
  background-color: var(--color-surface-container);
}

.playlist__th--num { width: 40px; }
.playlist__th--dur { width: 80px; }
.playlist__th--act { width: 36px; }

.playlist__row {
  position: relative;
  cursor: pointer;
  transition: background-color 0.15s;
  border-left: 3px solid transparent;
}

.playlist__row:hover {
  background-color: color-mix(in srgb, var(--color-surface-container-high) 55%, transparent);
}

.playlist__row:focus-visible {
  outline: none;
  box-shadow: inset 0 0 0 1px var(--color-primary);
  background-color: color-mix(in srgb, var(--color-surface-container-high) 55%, transparent);
}

.playlist__row--active {
  border-left-color: var(--color-primary);
}

.playlist__td {
  padding: 10px 8px;
  border-bottom: 1px solid var(--color-outline-variant);
  font-family: var(--font-body);
  color: var(--color-on-surface);
}

.playlist__td--num {
  font-variant-numeric: tabular-nums;
  color: var(--color-outline);
}

.playlist__td--title {
  max-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.playlist__td--dur {
  text-align: right;
  font-variant-numeric: tabular-nums;
  opacity: 0.82;
}

.playlist__actions {
  position: absolute;
  right: 0;
  top: 0;
  bottom: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0 4px;
  background-color: color-mix(in srgb, var(--color-surface-container) 92%, transparent);
  opacity: 0;
  transition: opacity 0.15s;
}

.playlist__row:hover .playlist__actions {
  opacity: 1;
}

.playlist__remove {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  border-radius: 2px;
  border: 1px solid var(--color-outline-variant);
  background: transparent;
  color: var(--color-outline);
  cursor: pointer;
  transition: border-color 0.15s, color 0.15s;
}

.playlist__remove:hover {
  border-color: var(--color-error);
  color: var(--color-error);
}

.playlist__remove-tooltip {
  pointer-events: none;
  position: absolute;
  top: -32px;
  right: 0;
  z-index: 10;
  white-space: nowrap;
  border-radius: 2px;
  padding: 4px 8px;
  font-family: var(--font-headline);
  font-size: 10px;
  text-transform: uppercase;
  letter-spacing: 0.12em;
  background-color: var(--color-surface-container-high);
  color: var(--color-error);
  border: 1px solid var(--color-outline-variant);
  opacity: 0;
  transition: opacity 0.15s;
}

.playlist__remove:hover .playlist__remove-tooltip {
  opacity: 1;
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border-width: 0;
}
</style>
