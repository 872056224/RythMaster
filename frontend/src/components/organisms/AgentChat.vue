<template>
  <section class="agent-chat">
    <header class="agent-chat__header">
      <GlowDot color="primary" />
      <Label size="md" class="agent-chat__title">NEURAL_AGENT</Label>
      <div class="agent-chat__badges">
        <Badge v-if="chatStore.loading" label="PROCESSING" variant="primary" />
      </div>
    </header>

    <div ref="listRef" class="agent-chat__messages">
      <p v-if="messages.length === 0 && !chatStore.loading" class="agent-chat__empty">
        Awaiting operator input...
      </p>
      <template v-else>
        <template v-for="(item, idx) in renderedMessages" :key="idx">
          <template v-if="item.type === 'thinking'">
            <article class="chat-msg chat-msg--agent" style="justify-content: flex-start">
              <div class="chat-msg__body chat-msg__body--agent" style="border-left-color: var(--color-outline-variant)">
                <div class="chat-msg__header">
                  <span class="terminal-label">AGENT_01</span>
                  <span class="chat-msg__thinking-label">thinking</span>
                </div>
                <div class="agent-chat__thinking-dots">
                  <span v-for="i in 3" :key="i" class="agent-chat__dot" :style="{ animationDelay: `${(i - 1) * 0.2}s` }" />
                </div>
              </div>
            </article>
          </template>
          <template v-else>
            <ChatMessage :message="item" />
          </template>
        </template>
      </template>
      <div ref="bottomRef" aria-hidden="true" />
    </div>

    <div class="agent-chat__input">
      <div class="agent-chat__input-row">
        <div class="agent-chat__cmd-wrap">
          <CommandInput :disabled="chatStore.loading" @submit="chatStore.sendMessage($event)" />
        </div>
        <button
          v-if="chatStore.loading"
          type="button"
          aria-label="中断"
          class="agent-chat__stop-btn"
          @click="chatStore.cancel()"
        >
          <svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor">
            <rect x="6" y="6" width="12" height="12" rx="1" stroke="none" />
          </svg>
          <span class="agent-chat__stop-tooltip">STOP</span>
        </button>
      </div>
    </div>
  </section>
</template>

<script setup>
import { ref, computed, watch, nextTick } from 'vue'
import { useChatStore } from '@/stores/chat'
import GlowDot from '@/components/atoms/GlowDot.vue'
import Label from '@/components/atoms/Label.vue'
import Badge from '@/components/atoms/Badge.vue'
import CommandInput from '@/components/molecules/CommandInput.vue'
import ChatMessage from '@/components/molecules/ChatMessage.vue'

const chatStore = useChatStore()
const listRef = ref(null)
const bottomRef = ref(null)

const messages = computed(() => chatStore.messages)

const showThinking = computed(() => {
  if (!chatStore.loading) return false
  const msgs = messages.value
  if (msgs.length === 0) return true
  return msgs[msgs.length - 1].role !== 'agent'
})

const renderedMessages = computed(() => {
  const msgs = messages.value
  const result = []
  if (!showThinking.value || msgs.length === 0) {
    if (showThinking.value) {
      result.push({ type: 'thinking' })
    }
    msgs.forEach((m) => result.push(m))
    return result
  }

  // Insert thinking card before tool messages after the last agent message
  let insertIdx = msgs.length
  for (let i = msgs.length - 1; i >= 0; i--) {
    if (msgs[i].role !== 'tool') {
      insertIdx = i + 1
      break
    }
  }

  for (let i = 0; i < insertIdx; i++) result.push(msgs[i])
  result.push({ type: 'thinking' })
  for (let i = insertIdx; i < msgs.length; i++) result.push(msgs[i])

  return result
})

// Auto-scroll to bottom
watch(
  () => [chatStore.messages.length, chatStore.loading],
  () => {
    nextTick(() => {
      if (listRef.value) {
        listRef.value.scrollTop = listRef.value.scrollHeight
      }
    })
  },
  { deep: true }
)
</script>

<style scoped>
.agent-chat {
  display: flex;
  height: 100%;
  min-height: 280px;
  width: 100%;
  flex: 1;
  flex-direction: column;
  overflow: hidden;
  border-radius: 2px;
  border: 1px solid var(--color-surface-container-high);
  background-color: var(--color-surface-container-low);
}

@media (min-width: 768px) {
  .agent-chat {
    min-height: 0;
  }
}

.agent-chat__header {
  display: flex;
  flex-shrink: 0;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 12px;
  border-bottom: 1px solid var(--color-outline-variant);
  padding: 10px 12px;
}

@media (min-width: 768px) {
  .agent-chat__header {
    padding: 10px 16px;
  }
}

.agent-chat__title {
  color: var(--color-on-surface) !important;
}

.agent-chat__badges {
  margin-left: auto;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.agent-chat__messages {
  min-height: 0;
  flex: 1;
  overflow-y: auto;
  padding: 12px 8px;
}

@media (min-width: 768px) {
  .agent-chat__messages {
    padding: 16px 12px;
  }
}

.agent-chat__empty {
  padding: 0 8px;
  text-align: center;
  font-family: var(--font-body);
  font-size: 14px;
  opacity: 0.55;
}

.agent-chat__thinking-dots {
  display: flex;
  align-items: center;
  gap: 6px;
}

.agent-chat__dot {
  display: inline-block;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background-color: var(--color-primary);
  animation: thinking-dot 1.4s ease-in-out infinite;
}

.agent-chat__input {
  flex-shrink: 0;
  border-top: 1px solid var(--color-outline-variant);
  padding: 12px 12px;
}

@media (min-width: 768px) {
  .agent-chat__input {
    padding: 12px 16px;
  }
}

.agent-chat__input-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.agent-chat__cmd-wrap {
  min-width: 0;
  flex: 1;
}

.agent-chat__stop-btn {
  position: relative;
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: 2px;
  border: 1px solid var(--color-outline-variant);
  background: transparent;
  color: var(--color-outline);
  cursor: pointer;
  transition: border-color 0.15s, color 0.15s;
  outline: none;
}

.agent-chat__stop-btn:hover {
  border-color: var(--color-error);
  color: var(--color-error);
}

.agent-chat__stop-btn:focus-visible {
  outline: 1px solid var(--color-primary);
}

.agent-chat__stop-tooltip {
  pointer-events: none;
  position: absolute;
  bottom: -32px;
  left: 50%;
  transform: translateX(-50%);
  white-space: nowrap;
  border-radius: 2px;
  padding: 4px 8px;
  font-family: var(--font-headline);
  font-size: 10px;
  text-transform: uppercase;
  letter-spacing: 0.12em;
  background-color: var(--color-surface-container-high);
  color: var(--color-error);
  border: 1px solid var(--color-outline-variant);
  opacity: 0;
  transition: opacity 0.15s;
}

.agent-chat__stop-btn:hover .agent-chat__stop-tooltip {
  opacity: 1;
}

/* Chat message re-used styles for thinking card */
.chat-msg {
  margin-bottom: 24px;
  display: flex;
  width: 100%;
}

.chat-msg__body {
  max-width: min(100%, 38rem);
  padding: 12px 16px;
  border-left: 3px solid transparent;
}

.chat-msg__body--agent {
  background-color: var(--color-surface-container-high);
}

.chat-msg__header {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 8px;
  margin-bottom: 8px;
  opacity: 0.92;
}

.chat-msg__thinking-label {
  font-family: var(--font-headline);
  font-size: 10px;
  text-transform: uppercase;
  letter-spacing: 0.12em;
  color: var(--color-outline);
}

.terminal-label {
  font-family: var(--font-headline);
  letter-spacing: var(--tracking-label);
  font-size: 0.75rem;
  text-transform: uppercase;
}
</style>
