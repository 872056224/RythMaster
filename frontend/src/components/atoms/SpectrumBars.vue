<template>
  <span
    class="spectrum-bars"
    :style="{ opacity: muted ? 0.45 : 1 }"
    aria-hidden="true"
  >
    <span
      v-for="(item, i) in bars"
      :key="i"
      class="spectrum-bar"
      :class="{ paused: !shouldAnimate }"
      :style="item.style"
    />
  </span>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  active: { type: Boolean, default: false },
  muted: { type: Boolean, default: false },
})

const durations = ['0.48s', '0.62s', '0.55s', '0.72s']
const delays = ['0s', '0.18s', '0.08s', '0.32s']

const shouldAnimate = computed(() => props.active && !props.muted)

const bars = computed(() =>
  Array.from({ length: 4 }, (_, i) => ({
    style: {
      animationDuration: durations[i],
      animationDelay: delays[i],
      backgroundColor: props.muted ? 'var(--color-outline)' : 'var(--color-primary)',
      boxShadow: props.muted ? 'none' : '0 0 6px var(--color-crt-glow-soft)',
    },
  }))
)
</script>

<style scoped>
.spectrum-bars {
  display: inline-flex;
  align-items: flex-end;
  gap: 3px;
  height: 20px;
}

.spectrum-bar {
  display: inline-block;
  width: 4px;
  border-radius: 9999px;
  height: 100%;
  animation-name: sp-bounce;
  animation-iteration-count: infinite;
  animation-timing-function: ease-in-out;
  transform-origin: bottom;
}

.spectrum-bar.paused {
  animation-play-state: paused;
}
</style>
