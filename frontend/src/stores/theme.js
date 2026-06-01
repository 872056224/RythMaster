import { defineStore } from 'pinia'
import { ref, computed } from 'vue'

const DARK_PALETTES = ['default', 'blue', 'yellow']
const LIGHT_PALETTES = ['latte', 'sakura', 'mint']

export const useThemeStore = defineStore('theme', () => {
  const mode = ref(localStorage.getItem('theme-mode') || 'dark')
  const palette = ref(localStorage.getItem('theme-palette') || 'default')

  const palettes = computed(() => mode.value === 'dark' ? DARK_PALETTES : LIGHT_PALETTES)

  function setMode(m) {
    mode.value = m
    localStorage.setItem('theme-mode', m)
    // Reset palette when switching mode
    palette.value = m === 'dark' ? 'default' : 'latte'
    localStorage.setItem('theme-palette', palette.value)
    applyTheme()
  }

  function setPalette(p) {
    palette.value = p
    localStorage.setItem('theme-palette', p)
    applyTheme()
  }

  function applyTheme() {
    const el = document.documentElement
    // Remove all theme attributes
    el.removeAttribute('data-theme')
    el.setAttribute('data-theme-mode', mode.value)
    // Set palette attribute
    el.setAttribute('data-theme', palette.value)
  }

  function initTheme() {
    applyTheme()
  }

  return { mode, palette, palettes, setMode, setPalette, initTheme }
})
