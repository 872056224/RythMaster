<template>
  <div class="clock-panel scanline-overlay">
    <div class="clock-panel__inner">
      <div class="clock-panel__header">
        <GlowDot color="error" />
        <Label size="sm">LIVE FEED</Label>
        <Label size="sm" class="clock-panel__sync">STRM_SYNC: ACTIVE</Label>
      </div>

      <div class="clock-panel__time-wrap">
        <div class="clock-panel__time" aria-live="polite">
          {{ hours }}
          <span class="colon-blink">:</span>
          {{ minutes }}
        </div>
        <div class="clock-panel__date-row">
          <span class="clock-panel__day">{{ day }}</span>
          <span class="clock-panel__date">{{ date }}</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useClock } from '@/composables/useClock'
import GlowDot from '@/components/atoms/GlowDot.vue'
import Label from '@/components/atoms/Label.vue'

const { time, day, date } = useClock()

const hours = computed(() => {
  const parts = time.value.split(':')
  return parts[0] || '00'
})
const minutes = computed(() => {
  const parts = time.value.split(':')
  return parts[1] || '00'
})
</script>

<style scoped>
.clock-panel {
  border-radius: 2px;
  border: 1px solid var(--color-surface-container-high);
  padding: 20px;
}

.clock-panel__inner {
  position: relative;
  z-index: 10;
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.clock-panel__header {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px 12px;
}

.clock-panel__sync {
  color: var(--color-primary) !important;
}

.clock-panel__time-wrap {
  text-align: center;
}

.clock-panel__time {
  font-family: var(--font-press-start), "Press Start 2P", monospace;
  font-size: 48px;
  line-height: 1.05;
  letter-spacing: -0.02em;
  color: var(--color-primary);
}

.clock-panel__date-row {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: center;
  gap: 8px 16px;
  margin-top: 16px;
  font-family: var(--font-headline);
  color: var(--color-on-surface);
}

@media (min-width: 768px) {
  .clock-panel__date-row {
    justify-content: flex-start;
  }
}

.clock-panel__day {
  font-size: 14px;
  text-transform: uppercase;
  letter-spacing: 0.2em;
  opacity: 0.92;
}

.clock-panel__date {
  font-family: var(--font-body);
  font-size: 14px;
  opacity: 0.78;
}
</style>
