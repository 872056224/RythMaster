<template>
  <div class="mode-switch">
    <button
      v-for="{ key, label } in modes"
      :key="key"
      class="mode-switch__btn"
      :class="{ 'mode-switch__btn--active': modeStore.mode === key }"
      @click="modeStore.setMode(key)"
    >
      {{ label }}
    </button>
  </div>
</template>

<script setup>
import { useModeStore } from '@/stores/mode'

const modeStore = useModeStore()

const modes = [
  { key: 'local', label: 'LOCAL' },
  { key: 'cloud', label: 'CLOUD' },
]
</script>

<style scoped>
.mode-switch {
  display: flex;
  overflow: hidden;
  border-radius: 4px;
  border: 1px solid var(--color-outline-variant);
}

.mode-switch__btn {
  padding: 4px 12px;
  border: none;
  background: transparent;
  font-family: var(--font-headline);
  font-size: 11px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.16em;
  color: var(--color-outline);
  cursor: pointer;
  transition: background-color 0.15s, color 0.15s;
}

.mode-switch__btn--active {
  background-color: color-mix(in srgb, var(--color-primary) 18%, transparent);
  color: var(--color-primary);
}

.mode-switch__btn:hover:not(.mode-switch__btn--active) {
  background-color: color-mix(in srgb, var(--color-surface-container-high) 50%, transparent);
}
</style>
