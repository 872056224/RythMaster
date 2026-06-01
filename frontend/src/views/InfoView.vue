<template>
  <div class="info-view">
    <div class="info-view__card crt-glow">
      <div class="info-view__section">
        <Label size="md">SYSTEM_INFO.VERSION</Label>
        <p class="info-view__value">Rhythm Master v1.0.4-BETA</p>
      </div>

      <div class="info-view__divider" />

      <div class="info-view__section">
        <Label size="md">DESCRIPTION</Label>
        <p class="info-view__description">
          Rhythm Master is a retro-futuristic terminal music player built with Vue 3 and Element Plus.
          It features a distinctive CRT-style interface with dot-matrix backgrounds, scanline effects,
          and a glowing mint-green aesthetic. The player supports local music playback, Bilibili video
          integration, real-time danmaku overlay, and an AI-powered chat agent for music discovery.
        </p>
      </div>

      <div class="info-view__divider" />

      <div class="info-view__section">
        <Label size="md">TECHNICAL_STACK</Label>
        <div class="info-view__tech-list">
          <span class="info-view__tech-item">
            <span class="info-view__tech-dot" />
            Vue 3 (Composition API)
          </span>
          <span class="info-view__tech-item">
            <span class="info-view__tech-dot" />
            Vite 5
          </span>
          <span class="info-view__tech-item">
            <span class="info-view__tech-dot" />
            Pinia State Management
          </span>
          <span class="info-view__tech-item">
            <span class="info-view__tech-dot" />
            Vue Router 4
          </span>
          <span class="info-view__tech-item">
            <span class="info-view__tech-dot" />
            Element Plus
          </span>
          <span class="info-view__tech-item">
            <span class="info-view__tech-dot" />
            Axios
          </span>
          <span class="info-view__tech-item">
            <span class="info-view__tech-dot" />
            SSE Streaming
          </span>
        </div>
      </div>

      <div class="info-view__divider" />

      <div class="info-view__section">
        <Label size="md">CONTACT_INFO</Label>
        <p class="info-view__value info-view__value--mono">system@rhythm-master.local</p>
        <p class="info-view__value info-view__value--mono">github.com/rhythm-master</p>
      </div>

      <div class="info-view__footer">
        <GlowDot color="primary" :size="6" />
        <span class="info-view__footer-text">SYSTEM_OPERATIONAL</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import Label from '@/components/atoms/Label.vue'
import GlowDot from '@/components/atoms/GlowDot.vue'
</script>

<style scoped>
.info-view {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px 16px;
  min-height: 100%;
}

.info-view__card {
  width: 100%;
  max-width: 640px;
  border-radius: 4px;
  border: 1px solid var(--color-outline-variant);
  padding: 32px 24px;
  background-color: color-mix(in srgb, var(--color-surface) 97%, transparent);
}

@media (min-width: 768px) {
  .info-view__card {
    padding: 40px 32px;
  }
}

.info-view__section {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.info-view__value {
  margin: 0;
  font-family: var(--font-body);
  font-size: 16px;
  color: var(--color-on-surface);
}

.info-view__value--mono {
  font-family: ui-monospace, monospace;
  font-size: 14px;
  color: var(--color-primary);
  opacity: 0.85;
}

.info-view__description {
  margin: 0;
  font-family: var(--font-body);
  font-size: 14px;
  line-height: 1.7;
  color: var(--color-on-surface);
  opacity: 0.82;
}

.info-view__divider {
  height: 1px;
  background-color: var(--color-outline-variant);
  margin: 24px 0;
}

.info-view__tech-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 20px;
}

.info-view__tech-item {
  display: flex;
  align-items: center;
  gap: 8px;
  font-family: var(--font-body);
  font-size: 14px;
  color: var(--color-on-surface);
  opacity: 0.82;
}

.info-view__tech-dot {
  display: inline-block;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background-color: var(--color-primary);
}

.info-view__footer {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  margin-top: 24px;
  padding-top: 24px;
  border-top: 1px solid var(--color-outline-variant);
}

.info-view__footer-text {
  font-family: var(--font-headline);
  font-size: 11px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.15em;
  color: var(--color-primary);
}
</style>
