<template>
  <footer class="status-bar">
    <div class="status-bar__left">
      <span class="status-bar__item">
        <GlowDot color="primary" :size="7" />
        <Label size="sm" class="status-bar__online">SYSTEM_ONLINE</Label>
      </span>
      <Label size="sm" class="status-bar__metric">MEM: 12.4GB / 32GB</Label>
      <Label size="sm" class="status-bar__metric">CPU_LOAD: 8%</Label>
    </div>
    <div class="status-bar__right">
      <Label size="sm" class="status-bar__metric">PACKET_LOSS: 0.00%</Label>
      <Label size="sm" class="status-bar__metric">SYNC_STATUS: VERIFIED</Label>
      <Label size="sm" class="status-bar__version">NODE_VERSION: 1.0.4-BETA</Label>
    </div>
  </footer>
</template>

<script setup>
import GlowDot from '@/components/atoms/GlowDot.vue'
import Label from '@/components/atoms/Label.vue'
</script>

<style scoped>
.status-bar {
  display: flex;
  flex-shrink: 0;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px 24px;
  border-top: 1px solid var(--color-outline-variant);
  padding: 8px 16px;
  background-color: var(--color-surface-container-low);
}

@media (min-width: 768px) {
  .status-bar {
    padding: 8px 24px;
  }
}

.status-bar__left,
.status-bar__right {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 16px;
}

.status-bar__right {
  justify-content: flex-end;
}

.status-bar__item {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.status-bar__online {
  color: var(--color-primary) !important;
}

.status-bar__metric {
  color: var(--color-outline) !important;
}

.status-bar__version {
  color: var(--color-on-surface) !important;
}
</style>
