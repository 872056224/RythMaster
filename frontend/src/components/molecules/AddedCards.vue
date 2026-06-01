<template>
  <div class="added-cards">
    <div class="added-cards__header">
      <span class="added-cards__title">[{{ tracks.length }} TRACKS ADDED]</span>
    </div>
    <div class="added-cards__list">
      <div
        v-for="(t, i) in tracks"
        :key="t.id || i"
        class="added-cards__item"
      >
        <div class="added-cards__info">
          <p class="added-cards__name">{{ t.title }}</p>
          <p class="added-cards__author">
            {{ t.author }}
            <span v-if="t.duration" class="added-cards__duration">{{ t.duration }}</span>
          </p>
        </div>
        <span class="added-cards__badge">ADDED</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted } from 'vue'
import { usePlayerStore } from '@/stores/player'

const props = defineProps({
  tracks: { type: Array, required: true },
})

const playerStore = usePlayerStore()
const didAutoAdd = { current: false }

onMounted(() => {
  if (!didAutoAdd.current && props.tracks.length > 0) {
    didAutoAdd.current = true
    playerStore.addTracks(props.tracks)
  }
})
</script>

<style scoped>
.added-cards {
  margin: 8px 0;
  overflow: hidden;
  border-radius: 2px;
  border: 1px solid var(--color-outline-variant);
}

.added-cards__header {
  padding: 8px 12px;
  background-color: var(--color-surface-container);
}

.added-cards__title {
  font-family: var(--font-headline);
  font-size: 11px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.14em;
  color: var(--color-primary);
}

.added-cards__list {
  max-height: 16rem;
  overflow-y: auto;
}

.added-cards__item {
  display: flex;
  align-items: center;
  gap: 8px;
  border-top: 1px solid var(--color-outline-variant);
  padding: 8px 12px;
}

.added-cards__info {
  min-width: 0;
  flex: 1;
}

.added-cards__name {
  margin: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-family: var(--font-body);
  font-size: 14px;
  color: var(--color-on-surface);
}

.added-cards__author {
  margin: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-family: var(--font-body);
  font-size: 12px;
  opacity: 0.6;
}

.added-cards__duration {
  margin-left: 8px;
  opacity: 0.7;
}

.added-cards__badge {
  flex-shrink: 0;
  border-radius: 2px;
  border: 1px solid var(--color-outline-variant);
  padding: 2px 8px;
  font-family: var(--font-headline);
  font-size: 10px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.12em;
  color: var(--color-outline);
  opacity: 0.5;
}
</style>
