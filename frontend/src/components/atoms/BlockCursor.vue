<template>
  <span
    class="block-cursor"
    :style="{ opacity: visible ? 1 : 0 }"
    aria-hidden="true"
  />
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'

const visible = ref(true)
let intervalId = null

onMounted(() => {
  intervalId = setInterval(() => {
    visible.value = !visible.value
  }, 530)
})

onUnmounted(() => {
  if (intervalId) clearInterval(intervalId)
})
</script>

<style scoped>
.block-cursor {
  display: inline-block;
  height: 1em;
  min-height: 14px;
  width: 0.6em;
  vertical-align: middle;
  border-radius: 1px;
  background-color: var(--color-primary);
}
</style>
