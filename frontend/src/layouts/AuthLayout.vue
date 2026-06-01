<template>
  <div class="auth-layout dot-matrix-bg">
    <div class="auth-layout__card">
      <div class="auth-layout__logo">
        <Logo />
      </div>
      <router-view />
    </div>
  </div>
</template>

<script setup>
import Logo from '@/components/atoms/Logo.vue'
</script>

<style scoped>
.auth-layout {
  display: flex;
  min-height: 100dvh;
  align-items: center;
  justify-content: center;
  padding: 16px;
}

.auth-layout__card {
  width: 100%;
  max-width: 440px;
  border-radius: 4px;
  border: 1px solid var(--color-outline-variant);
  padding: 32px 24px;
  background-color: color-mix(in srgb, var(--color-surface) 97%, transparent);
  box-shadow: 0 0 48px var(--color-crt-glow-soft);
}

@media (min-width: 800px) {
  .auth-layout__card {
    max-width: 720px;
    padding: 40px 32px;
  }
}

.auth-layout__logo {
  display: flex;
  justify-content: center;
  margin-bottom: 32px;
}
</style>
