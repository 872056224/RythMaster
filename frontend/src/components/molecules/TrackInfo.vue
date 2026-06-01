<template>
  <div class="track-info">
    <div class="track-info__row">
      <div ref="containerRef" class="track-info__title-wrap">
        <div
          class="track-info__title-inner"
          :style="marqueeStyle"
        >
          <span ref="textRef" class="track-info__title">{{ displayTitle }}</span>
          <span v-if="needsMarquee" class="track-info__title track-info__title--clone">
            {{ track?.title }}
          </span>
        </div>
      </div>
      <span v-if="hasTrack" class="track-info__author">{{ track.author }}</span>
    </div>
    <div class="track-info__meta">
      <span class="track-info__playing-badge" :class="{ 'track-info__playing-badge--active': hasTrack }">
        PLAYING
      </span>
      <SpectrumBars :active="playing" :muted="!hasTrack" />
      <DanmakuToggle />
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch, nextTick } from 'vue'
import SpectrumBars from '@/components/atoms/SpectrumBars.vue'
import DanmakuToggle from '@/components/atoms/DanmakuToggle.vue'

const props = defineProps({
  track: { type: Object, default: null },
  playing: { type: Boolean, default: false },
})

const containerRef = ref(null)
const textRef = ref(null)
const textWidth = ref(0)

const hasTrack = computed(() => !!props.track)
const displayTitle = computed(() => (hasTrack.value ? props.track.title : 'NO SIGNAL'))

const MQ_GAP = 64
const MQ_SPEED = 40
const needsMarquee = computed(() => textWidth.value > 0)
const offset = computed(() => textWidth.value + MQ_GAP)

const marqueeStyle = computed(() => {
  if (!needsMarquee.value) return undefined
  return {
    animation: `pcb-mq ${offset.value / MQ_SPEED}s linear infinite`,
    '--mq-offset': `${offset.value}px`,
  }
})

let resizeObserver = null

function checkOverflow() {
  if (!containerRef.value || !textRef.value) {
    textWidth.value = 0
    return
  }
  const containerW = containerRef.value.clientWidth
  const textW = textRef.value.scrollWidth
  textWidth.value = textW > containerW ? textW : 0
}

onMounted(() => {
  checkOverflow()
  if (containerRef.value) {
    resizeObserver = new ResizeObserver(checkOverflow)
    resizeObserver.observe(containerRef.value)
  }
})

onUnmounted(() => {
  if (resizeObserver) resizeObserver.disconnect()
})

watch(() => props.track?.id, () => nextTick(checkOverflow))
</script>

<style scoped>
.track-info {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.track-info__row {
  display: flex;
  align-items: baseline;
  gap: 12px;
}

.track-info__title-wrap {
  min-width: 0;
  flex: 1;
  overflow: hidden;
}

.track-info__title-inner {
  display: inline-flex;
  white-space: nowrap;
}

.track-info__title {
  font-family: var(--font-headline);
  font-size: 18px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: var(--tracking-headline);
  color: var(--color-on-surface);
}

@media (min-width: 768px) {
  .track-info__title {
    font-size: 20px;
  }
}

.track-info__title--clone {
  padding-left: 64px;
}

.track-info__author {
  flex-shrink: 0;
  min-width: 112px;
  font-family: var(--font-body);
  font-size: 14px;
  opacity: 0.78;
  text-align: right;
}

.track-info__meta {
  display: flex;
  align-items: center;
  gap: 8px;
}

.track-info__playing-badge {
  width: fit-content;
  border-radius: 2px;
  border: 1px solid var(--color-outline-variant);
  padding: 2px 8px;
  font-family: var(--font-headline);
  font-size: 10px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.18em;
  color: var(--color-outline);
  opacity: 0.45;
  box-shadow: none;
}

.track-info__playing-badge--active {
  border-color: var(--color-primary);
  color: var(--color-primary);
  box-shadow: 0 0 12px var(--color-crt-glow-soft);
  opacity: 1;
}
</style>
