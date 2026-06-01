import { ref, onMounted, onUnmounted, watch } from 'vue'
import { usePlayerStore } from '@/stores/player'

export function useAudioPlayer() {
  const audioRef = ref(null)
  const playerStore = usePlayerStore()

  onMounted(() => {
    if (audioRef.value) {
      playerStore.setAudioRef(audioRef.value)

      const el = audioRef.value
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
        // Auto-play next track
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

      onUnmounted(() => {
        el.removeEventListener('loadedmetadata', syncDuration)
        el.removeEventListener('durationchange', syncDuration)
        el.removeEventListener('timeupdate', syncProgress)
        el.removeEventListener('play', syncPlay)
        el.removeEventListener('playing', syncPlay)
        el.removeEventListener('pause', syncPause)
        el.removeEventListener('ended', syncEnded)
        el.removeEventListener('volumechange', syncVol)
      })
    }
  })

  // Keep audio volume in sync
  watch(() => playerStore.volume, (v) => {
    if (audioRef.value) audioRef.value.volume = v
  })

  return { audioRef }
}
