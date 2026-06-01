<template>
  <div
    v-if="danmakuStore.enabled && danmakuStore.currentDanmaku.length"
    class="danmaku-overlay"
    aria-hidden="true"
  >
    <span
      v-for="d in activeList"
      :key="d.spawnId"
      class="danmaku-overlay__item"
      :style="getDanmakuStyle(d)"
    >
      {{ d.content }}
    </span>
  </div>
</template>

<script setup>
import { ref, watch, onUnmounted } from 'vue'
import { useDanmakuStore } from '@/stores/danmaku'
import { usePlayerStore } from '@/stores/player'

const danmakuStore = useDanmakuStore()
const playerStore = usePlayerStore()

const SCROLL_DURATION = 12
const LOOKAHEAD = 0.3
const ROWS = 5

let spawnIdCounter = 0
const activeList = ref([])
const lastProgress = ref(0)
const lastIndex = ref(0)

function spawnDanmaku(item) {
  const spawnId = ++spawnIdCounter
  activeList.value = [...activeList.value, { ...item, spawnId }]
  setTimeout(() => {
    activeList.value = activeList.value.filter((d) => d.spawnId !== spawnId)
  }, SCROLL_DURATION * 1000 + 500)
}

watch(
  () => playerStore.progress,
  (progress) => {
    const enabled = danmakuStore.enabled
    const danmaku = danmakuStore.currentDanmaku

    if (!enabled || !danmaku.length) {
      activeList.value = []
      lastIndex.value = 0
      lastProgress.value = progress
      return
    }

    const delta = progress - lastProgress.value
    const seeked = delta < -1 || delta > 3
    lastProgress.value = progress

    if (seeked) {
      activeList.value = []
      lastIndex.value = 0
      if (progress <= 0) return
      const resumeIdx = danmaku.findIndex((d) => d.time >= progress - LOOKAHEAD)
      lastIndex.value = Math.max(0, resumeIdx)
    }

    const target = progress + LOOKAHEAD
    let idx = lastIndex.value
    while (idx < danmaku.length && danmaku[idx].time <= target) {
      spawnDanmaku(danmaku[idx])
      idx++
    }
    lastIndex.value = idx
  }
)

function getDanmakuStyle(d) {
  const row = d.spawnId % ROWS
  const topPct = (row / ROWS) * 80
  return {
    top: `${topPct + (d.spawnId * 7) % 15}%`,
    animation: `dm-scroll ${SCROLL_DURATION}s linear forwards`,
    color: d.color || '#ffffff',
    fontFamily: "var(--font-headline), 'Space Grotesk', sans-serif",
    textShadow: '0 0 4px rgba(0,0,0,0.8), 0 0 8px rgba(0,0,0,0.5), 0 1px 2px rgba(0,0,0,0.9)',
  }
}

onUnmounted(() => {
  activeList.value = []
})
</script>

<style scoped>
.danmaku-overlay {
  pointer-events: none;
  position: absolute;
  inset: 0;
  z-index: 30;
  overflow: hidden;
}

.danmaku-overlay__item {
  position: absolute;
  left: 0;
  white-space: nowrap;
  font-size: 14px;
  font-weight: 500;
}
</style>
