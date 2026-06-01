<template>
  <div class="default-layout">
    <header class="default-layout__header">
      <Logo />
      <nav class="default-layout__nav">
        <router-link to="/" class="default-layout__nav-link">Home</router-link>
        <router-link to="/info" class="default-layout__nav-link">Info</router-link>
        <router-link v-if="authStore.isAdmin" to="/user-management" class="default-layout__nav-link">Users</router-link>
      </nav>
      <div class="default-layout__actions">
        <ThemeSwitch />
        <UserMenu />
      </div>
    </header>

    <main class="default-layout__main">
      <router-view />
    </main>

    <StatusBar />
  </div>
</template>

<script setup>
import { useAuthStore } from '@/stores/auth'
import Logo from '@/components/atoms/Logo.vue'
import ThemeSwitch from '@/components/atoms/ThemeSwitch.vue'
import UserMenu from '@/components/molecules/UserMenu.vue'
import StatusBar from '@/components/organisms/StatusBar.vue'

const authStore = useAuthStore()
</script>

<style scoped>
.default-layout {
  display: flex;
  flex-direction: column;
  min-height: 100dvh;
}

.default-layout__header {
  display: flex;
  flex-shrink: 0;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  border-bottom: 1px solid var(--color-outline-variant);
  padding: 12px 16px;
  background-color: color-mix(in srgb, var(--color-surface-container-low) 94%, transparent);
}

@media (min-width: 768px) {
  .default-layout__header {
    padding: 12px 24px;
  }
}

.default-layout__nav {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 16px;
}

.default-layout__nav-link {
  font-family: var(--font-headline);
  font-size: 12px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.12em;
  color: var(--color-outline);
  text-decoration: none;
  transition: color 0.15s;
}

.default-layout__nav-link:hover,
.default-layout__nav-link.router-link-active {
  color: var(--color-primary);
}

.default-layout__actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.default-layout__main {
  flex: 1;
}
</style>
