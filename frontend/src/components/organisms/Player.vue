<template>
  <div class="player">
    <TrackInfo :track="playerStore.current" :playing="playerStore.playing" />
    <div class="player__controls-row">
      <ControlBar
        :playing="playerStore.playing"
        @prev="playerStore.prev()"
        @toggle="playerStore.togglePlay()"
        @next="playerStore.next()"
        @stop="playerStore.stop()"
      />
      <VolumeControl :volume="playerStore.volume" @change="playerStore.setVolume($event)" />
    </div>
    <SeekBar
      :progress="playerStore.progress"
      :duration="playerStore.duration"
      :playing="playerStore.playing"
      @seek="playerStore.seek($event)"
    />
  </div>
</template>

<script setup>
import { onMounted, onUnmounted } from 'vue'
import { usePlayerStore } from '@/stores/player'
import ControlBar from '@/components/molecules/ControlBar.vue'
import SeekBar from '@/components/molecules/SeekBar.vue'
import TrackInfo from '@/components/molecules/TrackInfo.vue'
import VolumeControl from '@/components/molecules/VolumeControl.vue'

const playerStore = usePlayerStore()

function handleKeydown(e) {
  const tag = e.target?.tagName
  if (tag === 'INPUT' || tag === 'TEXTAREA' || e.target?.isContentEditable) return
  if (e.code === 'Space') {
    e.preventDefault()
    playerStore.togglePlay()
  }
}

onMounted(() => {
  window.addEventListener('keydown', handleKeydown)
})

onUnmounted(() => {
  window.removeEventListener('keydown', handleKeydown)
})
</script>

<style scoped>
.player {
  display: flex;
  flex-direction: column;
  gap: 20px;
  border-radius: 2px;
  border: 1px solid var(--color-surface-container-high);
  padding: 16px;
  background-color: color-mix(in srgb, var(--color-surface-container-low) 88%, transparent);
}

@media (min-width: 768px) {
  .player {
    padding: 20px;
  }
}

.player__controls-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}
</style>
