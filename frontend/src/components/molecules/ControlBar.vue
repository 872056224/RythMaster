<template>
  <div class="control-bar">
    <!-- Prev -->
    <button type="button" aria-label="上一首" class="control-btn" @click="$emit('prev')">
      <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1">
        <path d="M20 18L9 12l11-6v12zM5 17V7" stroke-linecap="square" stroke-linejoin="miter" />
      </svg>
      <span class="tooltip">PREV</span>
    </button>

    <!-- Play/Pause -->
    <button type="button" :aria-label="playing ? '暂停' : '播放'" class="control-btn" @click="$emit('toggle')">
      <svg v-if="playing" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1">
        <path d="M9 7v10M15 7v10" stroke-linecap="square" />
      </svg>
      <svg v-else width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1">
        <path d="M10 9l9 6-9 6V9z" stroke-linecap="square" stroke-linejoin="miter" />
      </svg>
      <span class="tooltip">{{ playing ? 'PAUSE' : 'PLAY' }}</span>
    </button>

    <!-- Next -->
    <button type="button" aria-label="下一首" class="control-btn" @click="$emit('next')">
      <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1">
        <path d="M4 18l11-6L4 6v12zm15-11v11" stroke-linecap="square" stroke-linejoin="miter" />
      </svg>
      <span class="tooltip">NEXT</span>
    </button>

    <!-- Stop -->
    <button type="button" aria-label="停止" class="control-btn" @click="$emit('stop')">
      <svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor">
        <rect x="6" y="6" width="12" height="12" rx="1" stroke="none" />
      </svg>
      <span class="tooltip">STOP</span>
    </button>
  </div>
</template>

<script setup>
defineProps({
  playing: { type: Boolean, default: false },
})

defineEmits(['prev', 'toggle', 'next', 'stop'])
</script>

<style scoped>
.control-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--color-outline);
}

.control-btn {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: 2px;
  border: 1px solid transparent;
  background: transparent;
  color: inherit;
  cursor: pointer;
  transition: border-color 0.15s, color 0.15s;
  outline: none;
}

.control-btn:hover {
  border-color: var(--color-primary);
  color: var(--color-primary);
}

.control-btn:focus-visible {
  outline: 1px solid var(--color-primary);
}

.tooltip {
  pointer-events: none;
  position: absolute;
  bottom: -32px;
  left: 50%;
  transform: translateX(-50%);
  white-space: nowrap;
  border-radius: 2px;
  padding: 2px 8px;
  font-family: var(--font-headline);
  font-size: 10px;
  text-transform: uppercase;
  letter-spacing: 0.12em;
  background-color: var(--color-surface-container-high);
  color: var(--color-on-surface);
  border: 1px solid var(--color-outline-variant);
  opacity: 0;
  transition: opacity 0.15s;
}

.control-btn:hover .tooltip {
  opacity: 1;
}
</style>
