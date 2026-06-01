<template>
  <div class="danmaku-toggle">
    <button
      class="danmaku-toggle__btn"
      :class="{ 'danmaku-toggle__btn--active': danmakuStore.enabled }"
      :disabled="!danmakuStore.hasDanmaku"
      :title="danmakuStore.hasDanmaku ? undefined : '当前音频无弹幕'"
      @click="danmakuStore.toggleDanmaku()"
    >
      DANMAKU
    </button>
  </div>
</template>

<script setup>
import { useDanmakuStore } from '@/stores/danmaku'

const danmakuStore = useDanmakuStore()
</script>

<style scoped>
.danmaku-toggle {
  position: relative;
  margin-left: auto;
}

.danmaku-toggle__btn {
  border-radius: 2px;
  border: 1px solid var(--color-outline-variant);
  padding: 2px 8px;
  background: transparent;
  font-family: var(--font-headline), "Space Grotesk", sans-serif;
  font-size: 10px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.15em;
  color: var(--color-outline);
  cursor: pointer;
  transition: border-color 0.15s, color 0.15s, box-shadow 0.15s;
}

.danmaku-toggle__btn--active {
  border-color: var(--color-primary);
  color: var(--color-primary);
  box-shadow: 0 0 8px rgba(111, 238, 225, 0.25);
}

.danmaku-toggle__btn:disabled {
  cursor: not-allowed;
  opacity: 0.3;
}
</style>
