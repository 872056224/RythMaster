import { defineStore } from 'pinia'
import { ref } from 'vue'

export const useModeStore = defineStore('mode', () => {
  const mode = ref('local')

  function setMode(m) {
    mode.value = m
  }

  return { mode, setMode }
})
