<template>
  <div class="command-input">
    <div class="command-input__row">
      <span class="command-input__prompt" aria-hidden="true">&#x25B8;</span>
      <div class="command-input__input-wrap">
        <input
          ref="inputRef"
          type="text"
          :disabled="disabled"
          v-model="value"
          :placeholder="placeholder"
          class="command-input__input"
          autocomplete="off"
          autocorrect="off"
          spellcheck="false"
          @input="onInput"
          @keydown="onKeyDown"
          @keyup="syncCursor"
          @select="syncCursor"
          @click="syncCursor"
        />
        <span
          ref="measureRef"
          class="command-input__measure"
          aria-hidden="true"
        />
        <span
          class="terminal-cursor-block command-input__cursor"
          :style="{ left: `${cursorLeft}px`, display: disabled ? 'none' : 'inline-block' }"
          aria-hidden="true"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, nextTick } from 'vue'

const props = defineProps({
  disabled: { type: Boolean, default: false },
  placeholder: { type: String, default: 'Hi, 告诉我你想听什么...' },
})

const emit = defineEmits(['submit'])

const value = ref('')
const cursorLeft = ref(0)
const inputRef = ref(null)
const measureRef = ref(null)

function syncCursor() {
  const input = inputRef.value
  const measure = measureRef.value
  if (!input || !measure) return
  const pos = input.selectionStart ?? value.value.length
  measure.textContent = value.value.slice(0, pos)
  cursorLeft.value = measure.offsetWidth
}

function onInput() {
  requestAnimationFrame(syncCursor)
}

function submit() {
  const t = value.value.trim()
  if (!t || props.disabled) return
  emit('submit', t)
  value.value = ''
  nextTick(syncCursor)
}

function onKeyDown(e) {
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault()
    submit()
    return
  }
  requestAnimationFrame(syncCursor)
}
</script>

<style scoped>
.command-input {
  width: 100%;
  padding-bottom: 4px;
  border-bottom: 1px solid var(--color-outline-variant);
}

.command-input__row {
  display: flex;
  align-items: flex-start;
  gap: 8px;
}

.command-input__prompt {
  flex-shrink: 0;
  user-select: none;
  padding-top: 8px;
  padding-bottom: 8px;
  color: var(--color-primary);
}

.command-input__input-wrap {
  position: relative;
  min-width: 0;
  flex: 1;
  padding-top: 8px;
  padding-bottom: 8px;
  font-family: ui-monospace, monospace;
}

.command-input__input {
  width: 100%;
  border: 0;
  background: transparent;
  padding: 0;
  font-size: 14px;
  line-height: 1.5;
  color: var(--color-on-surface);
  outline: none;
  caret-color: transparent;
  letter-spacing: 0.045em;
  font-family: ui-monospace, monospace;
}

.command-input__input::placeholder {
  color: var(--color-outline);
}

.command-input__input:disabled {
  opacity: 0.5;
}

.command-input__measure {
  pointer-events: none;
  visibility: hidden;
  position: absolute;
  top: 8px;
  left: 0;
  white-space: pre;
  font-size: 14px;
  letter-spacing: 0.045em;
}

.command-input__cursor {
  pointer-events: none;
  position: absolute;
  top: 8px;
  transform: translateY(0.125em);
}
</style>
