<template>
  <div class="volume-control">
    <span class="volume-control__icon" aria-hidden="true">
      <!-- Muted icon -->
      <svg v-if="volume <= 0.001" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1">
        <path d="M11 5L6 9H4a1 1 0 00-1 1v4a1 1 0 001 1h2l5 4V5z" stroke-linejoin="miter" />
        <path d="M16 16l9-9M16 7l9 9" stroke-linecap="square" />
      </svg>
      <!-- Volume icon -->
      <svg v-else width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1">
        <path d="M11 5L6 9H4a1 1 0 00-1 1v4a1 1 0 001 1h2l5 4V5z" stroke-linecap="square" />
        <path
          d="M16 11a5 5 0 014 5m-4 1a9 9 0 019 9"
          stroke-linecap="round"
          :style="{ opacity: volume < 0.35 ? 0.35 : 1 }"
        />
      </svg>
    </span>
    <label class="sr-only" for="volume-slider">Volume</label>
    <div class="volume-control__slider-wrap">
      <div class="volume-control__track">
        <div class="volume-control__fill" :style="{ width: `${pct}%` }" />
      </div>
      <input
        id="volume-slider"
        type="range"
        min="0"
        max="1"
        step="0.01"
        :value="volume"
        class="volume-control__input"
        @input="onInput"
      />
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  volume: { type: Number, default: 0.8 },
})

const emit = defineEmits(['change'])

const pct = computed(() => {
  const v = Number.isFinite(props.volume) ? props.volume : 0
  return Math.round(v * 100)
})

function onInput(e) {
  emit('change', Number(e.target.value))
}
</script>

<style scoped>
.volume-control {
  display: flex;
  min-width: 140px;
  max-width: 220px;
  align-items: center;
  gap: 12px;
}

.volume-control__icon {
  flex-shrink: 0;
  color: var(--color-outline);
}

.volume-control__slider-wrap {
  position: relative;
  display: flex;
  flex: 1;
  align-items: center;
  height: 20px;
}

.volume-control__track {
  pointer-events: none;
  position: absolute;
  left: 0;
  right: 0;
  overflow: hidden;
  border-radius: 2px;
  height: 6px;
  background-color: var(--color-surface-container-high);
  border: 1px solid var(--color-outline-variant);
}

.volume-control__fill {
  height: 100%;
  border-radius: 2px;
  background: linear-gradient(to right, var(--color-primary-dim), var(--color-primary));
  box-shadow: 0 0 8px var(--color-crt-glow-soft);
  transition: width 0.1s;
}

.volume-control__input {
  position: relative;
  z-index: 1;
  width: 100%;
  height: 20px;
  cursor: pointer;
  appearance: none;
  background: transparent;
  outline: none;
}

.volume-control__input::-webkit-slider-thumb {
  height: 12px;
  width: 12px;
  appearance: none;
  border-radius: 50%;
  border: 0;
  background-color: var(--color-primary);
  box-shadow: 0 0 10px color-mix(in srgb, var(--color-primary) 70%, transparent);
}

.volume-control__input::-webkit-slider-runnable-track {
  background: transparent;
  height: 12px;
}

.volume-control__input::-moz-range-thumb {
  height: 12px;
  width: 12px;
  border-radius: 50%;
  border: 0;
  background-color: var(--color-primary);
  box-shadow: 0 0 10px color-mix(in srgb, var(--color-primary) 70%, transparent);
}

.volume-control__input::-moz-range-track {
  background: transparent;
  height: 12px;
  border: 0;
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
