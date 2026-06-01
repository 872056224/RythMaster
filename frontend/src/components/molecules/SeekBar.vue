<template>
  <div class="seekbar">
    <div class="seekbar__labels">
      <span>{{ fmt(progress) }}</span>
      <span>{{ fmt(duration) }}</span>
    </div>
    <div
      ref="barRef"
      class="terminal-progress seekbar__track"
      role="slider"
      tabindex="0"
      :aria-valuemin="0"
      :aria-valuemax="Math.round(duration)"
      :aria-valuenow="Math.round(progress)"
      :style="{ '--progress-pct': `${pct}%` }"
      @mousedown="onMouseDown"
      @keydown="onKeyDown"
    >
      <div class="terminal-progress-fill" />
      <svg
        width="24"
        height="24"
        viewBox="0 0 11 8"
        fill="currentColor"
        aria-hidden="true"
        shape-rendering="crispEdges"
        class="terminal-progress-crab"
        style="color: var(--color-primary)"
      >
        <g :class="{ 'pcb-body': playing, 'pcb-body-static': !playing }">
          <g :class="{ 'pcb-cl': playing }">
            <path d="M1 0h1v1H1zM0 1h2v1H0z" />
          </g>
          <g :class="{ 'pcb-cr': playing }">
            <path d="M9 0h1v1H9zM9 1h2v1H9z" />
          </g>
          <path d="M1 2h9v1H1zM1 3h2v1H1zM4 3h3v1H4zM8 3h2v1H8zM1 4h9v1H1zM2 5h7v1H2z" />
          <g :class="{ 'pcb-lg': playing }">
            <path d="M1 6h1v1H1zM3 6h1v1H3zM5 6h1v1H5zM7 6h1v1H7zM9 6h1v1H9zM0 7h1v1H0zM10 7h1v1H10z" />
          </g>
        </g>
      </svg>
    </div>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'

const props = defineProps({
  progress: { type: Number, default: 0 },
  duration: { type: Number, default: 0 },
  playing: { type: Boolean, default: false },
})

const emit = defineEmits(['seek'])

const barRef = ref(null)

const d = computed(() =>
  Number.isFinite(props.duration) && props.duration > 0 ? props.duration : 0
)

const pct = computed(() =>
  d.value > 0 ? Math.min(100, Math.max(0, (props.progress / d.value) * 100)) : 0
)

function fmt(seconds) {
  if (!Number.isFinite(seconds) || seconds < 0) return '00:00'
  const total = Math.floor(seconds)
  const m = Math.floor(total / 60)
  const s = total % 60
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
}

function scrub(clientX) {
  const el = barRef.value
  if (!el || d.value <= 0) return
  const rect = el.getBoundingClientRect()
  const ratio = rect.width <= 0 ? 0 : (clientX - rect.left) / rect.width
  emit('seek', Math.max(0, Math.min(ratio, 1)) * d.value)
}

function onMouseDown(e) {
  scrub(e.clientX)
  const mm = (ev) => scrub(ev.clientX)
  const up = () => {
    window.removeEventListener('mousemove', mm)
    window.removeEventListener('mouseup', up)
  }
  window.addEventListener('mousemove', mm)
  window.addEventListener('mouseup', up)
}

function onKeyDown(e) {
  if (d.value <= 0) return
  if (e.key === 'ArrowRight') {
    e.preventDefault()
    emit('seek', Math.min(d.value, props.progress + 5))
  } else if (e.key === 'ArrowLeft') {
    e.preventDefault()
    emit('seek', Math.max(0, props.progress - 5))
  }
}
</script>

<style scoped>
.seekbar {
  display: flex;
  width: 100%;
  flex-direction: column;
  gap: 8px;
}

.seekbar__labels {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-family: var(--font-headline);
  font-size: 11px;
  text-transform: uppercase;
  letter-spacing: 0.12em;
  color: var(--color-outline);
}

.seekbar__track {
  cursor: pointer;
}

.pcb-body-static {
  /* No animation for the static crab */
}
</style>
