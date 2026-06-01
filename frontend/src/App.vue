<template>
  <component :is="layout">
    <router-view />
  </component>
</template>

<script setup>
import { computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { useThemeStore } from '@/stores/theme'
import { useAuthStore } from '@/stores/auth'
import AuthLayout from '@/layouts/AuthLayout.vue'
import DefaultLayout from '@/layouts/DefaultLayout.vue'

const route = useRoute()
const themeStore = useThemeStore()
const authStore = useAuthStore()

const layout = computed(() => {
  const layoutName = route.meta.layout
  if (layoutName === 'auth') return AuthLayout
  if (layoutName === 'default') return DefaultLayout
  // For pages that are self-contained (like HomeView), just render directly
  return 'div'
})

onMounted(async () => {
  themeStore.initTheme()
  if (authStore.token) {
    try {
      await authStore.fetchMe()
    } catch {
      authStore.logout()
    }
  }
})
</script>
