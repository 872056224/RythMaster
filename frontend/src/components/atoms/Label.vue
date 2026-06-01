<template>
  <span class="label" :class="sizeClass">
    <slot />
  </span>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  size: { type: String, default: 'sm' },
})

const sizeClass = computed(() => `label--${props.size}`)
</script>

<style scoped>
.label {
  display: inline;
  font-family: var(--font-headline), "Space Grotesk", sans-serif;
  text-transform: uppercase;
  color: var(--color-on-surface);
}

.label--sm {
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.15em;
}

.label--md {
  font-size: 14px;
  font-weight: 500;
  letter-spacing: 0.2em;
}
</style>
