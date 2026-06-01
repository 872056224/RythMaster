<template>
  <span
    role="presentation"
    class="glow-dot"
    :style="dotStyle"
  />
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  color: { type: String, default: 'primary' },
  size: { type: Number, default: 8 },
})

const colorMap = {
  primary: {
    dot: 'var(--color-primary)',
    shadow: '0 0 10px color-mix(in srgb, var(--color-primary) 70%, transparent)',
  },
  error: {
    dot: 'var(--color-error)',
    shadow: '0 0 10px color-mix(in srgb, var(--color-error) 70%, transparent)',
  },
}

const dotStyle = computed(() => {
  const { dot, shadow } = colorMap[props.color] || colorMap.primary
  return {
    width: `${props.size}px`,
    height: `${props.size}px`,
    backgroundColor: dot,
    boxShadow: shadow,
  }
})
</script>

<style scoped>
.glow-dot {
  display: inline-block;
  flex-shrink: 0;
  border-radius: 50%;
  animation: glow-pulse 1.5s ease-in-out infinite;
}
</style>
