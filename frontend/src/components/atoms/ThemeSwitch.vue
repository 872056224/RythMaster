<template>
  <div class="theme-switch">
    <!-- Mode toggle -->
    <div class="theme-switch__mode">
      <button
        v-for="m in ['dark', 'light']"
        :key="m"
        class="theme-switch__mode-btn"
        :class="{ 'theme-switch__mode-btn--active': themeStore.mode === m }"
        @click="themeStore.setMode(m)"
      >
        {{ m.toUpperCase() }}
      </button>
    </div>
    <!-- Palette selector -->
    <select
      :value="themeStore.palette"
      class="theme-switch__palette"
      @change="themeStore.setPalette(($event.target).value)"
    >
      <option v-for="p in themeStore.palettes" :key="p" :value="p">
        {{ p.toUpperCase() }}
      </option>
    </select>
  </div>
</template>

<script setup>
import { useThemeStore } from '@/stores/theme'

const themeStore = useThemeStore()
</script>

<style scoped>
.theme-switch {
  display: flex;
  align-items: center;
  gap: 8px;
}

.theme-switch__mode {
  display: flex;
  overflow: hidden;
  border-radius: 4px;
  border: 1px solid var(--color-outline-variant);
}

.theme-switch__mode-btn {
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

.theme-switch__mode-btn--active {
  background-color: color-mix(in srgb, var(--color-primary) 18%, transparent);
  color: var(--color-primary);
}

.theme-switch__mode-btn:hover:not(.theme-switch__mode-btn--active) {
  background-color: color-mix(in srgb, var(--color-surface-container-high) 50%, transparent);
}

.theme-switch__palette {
  border-radius: 2px;
  border: 1px solid var(--color-outline-variant);
  padding: 4px 8px;
  background-color: var(--color-surface-container-lowest);
  font-family: var(--font-headline);
  font-size: 11px;
  text-transform: uppercase;
  letter-spacing: 0.08em;
  color: var(--color-on-surface);
  cursor: pointer;
  outline: none;
}

.theme-switch__palette:focus {
  border-color: var(--color-primary);
}
</style>
