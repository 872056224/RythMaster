<template>
  <span class="badge" :class="variantClass">
    {{ label }}
  </span>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  label: { type: String, required: true },
  variant: { type: String, default: 'default' },
})

const variantClass = computed(() => `badge--${props.variant}`)
</script>

<style scoped>
.badge {
  display: inline-flex;
  align-items: center;
  border-radius: 2px;
  padding: 2px 8px;
  font-family: var(--font-headline), "Space Grotesk", sans-serif;
  font-size: 12px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.15em;
}

.badge--primary {
  background-color: color-mix(in srgb, var(--color-primary) 12%, transparent);
  color: var(--color-primary);
}

.badge--error {
  background-color: color-mix(in srgb, var(--color-error) 12%, transparent);
  color: var(--color-error);
}

.badge--default {
  color: var(--color-outline);
  background-color: var(--color-surface-container);
}
</style>
