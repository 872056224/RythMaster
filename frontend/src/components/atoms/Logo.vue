<template>
  <div class="logo">
    <span class="logo__icon material-symbols-outlined">
      music_note
    </span>
    <span class="logo__text">Rhythm Master</span>
  </div>
</template>

<style scoped>
.logo {
  display: flex;
  align-items: center;
  gap: 12px;
}

.logo__icon {
  font-size: 28px;
  color: var(--color-primary);
}

.logo__text {
  font-family: var(--font-caveat), "Caveat", cursive;
  font-size: 22px;
  font-weight: 600;
  letter-spacing: 0.02em;
  color: var(--color-primary);
}

@media (min-width: 768px) {
  .logo__text {
    font-size: 24px;
  }
  .logo__icon {
    font-size: 30px;
  }
}
</style>
