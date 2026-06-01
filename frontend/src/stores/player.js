import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { getTracksApi, getBiliSavedApi } from '@/api/track'

export const usePlayerStore = defineStore('player', () => {
  const playlist = ref([])
  const index = ref(-1)
  const playing = ref(false)
  const progress = ref(0)
  const duration = ref(0)
  const volume = ref(0.8)
  const audioRef = ref(null)
  const tracksLoaded = ref(false)

  const current = computed(() => {
    if (index.value >= 0 && index.value < playlist.value.length) {
      return playlist.value[index.value] ?? null
    }
    return null
  })

  function setAudioRef(audioEl) {
    audioRef.value = audioEl
  }

  function playTrack(track, pl) {
    if (pl?.length) {
      playlist.value = [...pl]
      const i = Math.max(pl.findIndex((t) => t.id === track.id), 0)
      index.value = i
    } else {
      const cur = playlist.value
      const i = cur.findIndex((t) => t.id === track.id)
      if (i >= 0) {
        index.value = i
      } else {
        playlist.value = [track]
        index.value = 0
      }
    }
    if (audioRef.value) {
      const el = audioRef.value
      el.src = track.url
      el.load()
      progress.value = 0
      duration.value = 0
      el.play().catch(() => {})
    }
  }

  function addTracks(tracks) {
    const ids = new Set(playlist.value.map((t) => t.id))
    const fresh = tracks.filter((t) => !ids.has(t.id))
    if (!fresh.length) return
    playlist.value = [...playlist.value, ...fresh]

    if (index.value < 0 && playlist.value[0]) {
      index.value = 0
      if (audioRef.value) {
        const el = audioRef.value
        el.src = playlist.value[0].url
        el.load()
        el.play().catch(() => {})
      }
    }
  }

  function removeTrack(trackId) {
    const rmIdx = playlist.value.findIndex((t) => t.id === trackId)
    if (rmIdx < 0) return

    playlist.value.splice(rmIdx, 1)
    playlist.value = [...playlist.value] // trigger reactivity

    if (rmIdx === index.value) {
      if (playlist.value.length === 0) {
        index.value = -1
        if (audioRef.value) audioRef.value.pause()
      } else {
        const newIdx = Math.min(rmIdx, playlist.value.length - 1)
        index.value = newIdx
        const t = playlist.value[newIdx]
        if (t && audioRef.value) {
          audioRef.value.src = t.url
          audioRef.value.load()
          audioRef.value.play().catch(() => {})
        }
      }
    } else if (rmIdx < index.value) {
      index.value = index.value - 1
    }
  }

  function next() {
    if (!playlist.value.length) return
    const ni = Math.min(playlist.value.length - 1, Math.max(index.value + 1, 0))
    if (ni === index.value) return
    index.value = ni
    const t = playlist.value[ni]
    if (t && audioRef.value) {
      audioRef.value.src = t.url
      audioRef.value.load()
      audioRef.value.play().catch(() => {})
    }
  }

  function prev() {
    if (!playlist.value.length || index.value <= 0) return
    const ni = Math.max(0, index.value - 1)
    index.value = ni
    const t = playlist.value[ni]
    if (t && audioRef.value) {
      audioRef.value.src = t.url
      audioRef.value.load()
      audioRef.value.play().catch(() => {})
    }
  }

  async function togglePlay() {
    if (index.value < 0 || !playlist.value[index.value]) {
      const first = playlist.value[0]
      if (first) {
        index.value = 0
        if (audioRef.value) {
          audioRef.value.src = first.url
          audioRef.value.load()
          await audioRef.value.play().catch(() => {})
        }
        return
      }
    }
    if (audioRef.value) {
      if (audioRef.value.paused) {
        await audioRef.value.play().catch(() => {})
      } else {
        audioRef.value.pause()
      }
    }
  }

  function seek(seconds) {
    if (audioRef.value) {
      audioRef.value.currentTime = Math.max(0, Math.min(seconds, duration.value || seconds))
      progress.value = audioRef.value.currentTime
    }
  }

  function setVolume(v) {
    const val = Math.max(0, Math.min(1, v))
    volume.value = val
    if (audioRef.value) audioRef.value.volume = val
  }

  function stop() {
    if (audioRef.value) {
      audioRef.value.pause()
      audioRef.value.currentTime = 0
      progress.value = 0
    }
    playing.value = false
  }

  async function loadTracks() {
    if (tracksLoaded.value) return
    return reloadTracks()
  }

  async function reloadTracks() {
    try {
      // Load local tracks
      const { data: localData } = await getTracksApi({ page: 1, pageSize: 500 })
      const localTracks = (localData.records || localData.tracks || localData.data || [])
        .filter((t) => !t.bvid || t.subDir !== 'bili-saved')

      // Load B站 saved tracks and merge into playlist format
      let biliTracks = []
      try {
        const { data: biliData } = await getBiliSavedApi({ page: 1, pageSize: 500 })
        const saved = biliData.records || biliData.data || []
        biliTracks = saved.map((t) => ({
          id: 'bili-' + t.bvid,
          bvid: t.bvid,
          title: t.title,
          author: t.author || '',
          url: '/api/bili/stream/' + t.bvid,
          filename: '',
          subDir: 'bili-saved',
          size: 0,
          duration: t.duration || 0,
        }))
      } catch {
        // Silently fail - no B站 saved yet
      }

      const all = [...localTracks, ...biliTracks]
      if (all.length > 0) {
        playlist.value = all
        tracksLoaded.value = true
      }
    } catch {
      // Silently fail
    }
  }

  return {
    current,
    playlist,
    index,
    playing,
    progress,
    duration,
    volume,
    audioRef,
    setAudioRef,
    playTrack,
    addTracks,
    removeTrack,
    next,
    prev,
    togglePlay,
    seek,
    setVolume,
    stop,
    loadTracks,
    reloadTracks,
    tracksLoaded,
  }
})
