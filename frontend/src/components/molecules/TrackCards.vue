<template>
  <div class="track-cards">
    <div class="track-cards__header">
      <span class="track-cards__title">[{{ tracks.length }} TRACKS]</span>
      <button
        class="track-cards__add-all"
        :disabled="allDone"
        @click="handleAddAll"
      >
        {{ allDone ? 'ALL_ADDED' : 'ADD_ALL' }}
      </button>
    </div>
    <div class="track-cards__list">
      <div
        v-for="t in tracks"
        :key="t.bvid || t.id"
        class="track-cards__item"
      >
        <div class="track-cards__info">
          <p class="track-cards__name">
            <a
              v-if="t.bvid"
              :href="`https://www.bilibili.com/video/${t.bvid}`"
              target="_blank"
              rel="noopener noreferrer"
              class="track-cards__link"
              :title="t.title"
            >
              {{ t.title }}
            </a>
            <span v-else>{{ t.title }}</span>
          </p>
          <p class="track-cards__author">
            {{ t.author }}
            <span v-if="t.duration" class="track-cards__duration">{{ t.duration }}</span>
          </p>
        </div>
        <div class="track-cards__actions">
          <button
            class="track-cards__btn track-cards__btn--play"
            :style="{
              borderColor: 'var(--color-secondary)',
              color: 'var(--color-secondary)',
            }"
            @click="handlePlay(t)"
            title="Play now"
          >
            &#9654;
          </button>
          <button
            class="track-cards__btn"
            :disabled="getBtnState(t).disabled"
            :style="{
              borderColor: getBtnState(t).disabled ? 'var(--color-outline-variant)' : 'var(--color-primary)',
              color: getBtnState(t).disabled ? 'var(--color-outline)' : 'var(--color-primary)',
            }"
            @click="handleAdd(t)"
          >
            {{ getBtnState(t).label }}
          </button>
          <button
            v-if="t.bvid"
            class="track-cards__btn track-cards__btn--save"
            :disabled="savedSet.has(t.bvid)"
            :style="{
              borderColor: savedSet.has(t.bvid) ? 'var(--color-outline-variant)' : 'var(--color-outline)',
              color: savedSet.has(t.bvid) ? 'var(--color-outline)' : 'var(--color-outline)',
            }"
            @click="handleSave(t)"
            title="Save to local"
          >
            {{ savedSet.has(t.bvid) ? 'SAVED' : 'SAVE' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { usePlayerStore } from '@/stores/player'
import { useDanmakuStore } from '@/stores/danmaku'
import { saveBiliTrackApi } from '@/api/track'
import { ElMessage } from 'element-plus'

const props = defineProps({
  tracks: { type: Array, required: true },
})

const playerStore = usePlayerStore()
const danmakuStore = useDanmakuStore()
const savedSet = ref(new Set())

const inPlaylist = computed(() => new Set(playerStore.playlist.map((t) => t.id)))

const allDone = computed(() =>
  props.tracks.every((t) => {
    const s = getBtnState(t)
    return s.label !== '+ ADD'
  })
)

function getBtnState(track) {
  if (inPlaylist.value.has(track.id) || (track.bvid && inPlaylist.value.has(track.bvid)))
    return { label: 'ADDED', disabled: true }
  return { label: '+ ADD', disabled: false }
}

function buildPlayableTrack(track) {
  if (track.bvid) {
    return {
      id: track.bvid,
      bvid: track.bvid,
      title: track.title || 'B站视频',
      author: track.author || '',
      url: `/api/bili/stream/${track.bvid}`,
      filename: '',
      subDir: '',
      size: 0,
      duration: track.duration || 0,
    }
  }
  return track
}

function handlePlay(track) {
  const playable = buildPlayableTrack(track)
  playerStore.playTrack(playable)
  if (track.bvid) {
    danmakuStore.fetchDanmaku(track.bvid)
  }
}

function handleAdd(track) {
  const playable = buildPlayableTrack(track)
  playerStore.addTracks([playable])
  if (track.bvid) {
    danmakuStore.fetchDanmaku(track.bvid)
  }
}

async function handleSave(track) {
  try {
    await saveBiliTrackApi({
      bvid: track.bvid,
      title: track.title,
      author: track.author || '',
      duration: track.duration || 0,
    })
    savedSet.value = new Set([...savedSet.value, track.bvid])

    // Immediately add to playlist so it appears in CLOUD_SAVED tab
    const savedTrack = {
      id: 'bili-' + track.bvid,
      bvid: track.bvid,
      title: track.title || 'B站视频',
      author: track.author || '',
      url: '/api/bili/stream/' + track.bvid,
      filename: '',
      subDir: 'bili-saved',
      size: 0,
      duration: track.duration || 0,
    }
    playerStore.addTracks([savedTrack])

    ElMessage.success('已保存到本地歌单')
  } catch (e) {
    const msg = e.response?.data?.message || '保存失败'
    ElMessage.error(msg)
  }
}

function handleAddAll() {
  const toAdd = props.tracks
    .filter((t) => getBtnState(t).label === '+ ADD')
    .map(buildPlayableTrack)
  if (toAdd.length) {
    playerStore.addTracks(toAdd)
    props.tracks.filter((t) => t.bvid).forEach((t) => danmakuStore.fetchDanmaku(t.bvid))
  }
}
</script>

<style scoped>
.track-cards {
  margin: 8px 0;
  overflow: hidden;
  border-radius: 2px;
  border: 1px solid var(--color-outline-variant);
}

.track-cards__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 8px 12px;
  background-color: var(--color-surface-container);
}

.track-cards__title {
  font-family: var(--font-headline);
  font-size: 11px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.14em;
  color: var(--color-outline);
}

.track-cards__add-all {
  border-radius: 2px;
  border: 1px solid var(--color-primary);
  padding: 2px 8px;
  background: transparent;
  font-family: var(--font-headline);
  font-size: 10px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.14em;
  color: var(--color-primary);
  cursor: pointer;
  transition: opacity 0.15s;
}

.track-cards__add-all:disabled {
  opacity: 0.4;
  cursor: default;
}

.track-cards__list {
  max-height: 16rem;
  overflow-y: auto;
}

.track-cards__item {
  display: flex;
  align-items: center;
  gap: 8px;
  border-top: 1px solid var(--color-outline-variant);
  padding: 8px 12px;
}

.track-cards__info {
  min-width: 0;
  flex: 1;
}

.track-cards__name {
  margin: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-family: var(--font-body);
  font-size: 14px;
}

.track-cards__link {
  color: var(--color-primary);
  text-decoration: none;
  transition: text-decoration 0.15s;
}

.track-cards__link:hover {
  text-decoration: underline;
}

.track-cards__author {
  margin: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-family: var(--font-body);
  font-size: 12px;
  opacity: 0.6;
}

.track-cards__duration {
  margin-left: 8px;
  opacity: 0.7;
}

.track-cards__actions {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  gap: 6px;
}

.track-cards__btn {
  flex-shrink: 0;
  border-radius: 2px;
  border: 1px solid;
  padding: 2px 8px;
  background: transparent;
  font-family: var(--font-headline);
  font-size: 10px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.12em;
  cursor: pointer;
  transition: opacity 0.15s;
}

.track-cards__btn--play {
  padding: 2px 6px;
  font-size: 12px;
}

.track-cards__btn--save {
  font-size: 9px;
}

.track-cards__btn:disabled {
  opacity: 0.4;
  cursor: default;
}
</style>
