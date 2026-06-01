<template>
  <!-- Tool message -->
  <article v-if="message.role === 'tool'" class="chat-msg chat-msg--tool">
    <button
      type="button"
      class="chat-msg__tool-btn"
      :style="{ borderLeftColor: 'var(--color-secondary)', opacity: open ? 0.8 : 0.5 }"
      @click="open = !open"
    >
      <span class="chat-msg__toggle-icon">{{ open ? '\u25BE' : '\u25B8' }}</span>
      <div class="chat-msg__tool-body">
        <div class="chat-msg__tool-header">
          <span class="chat-msg__tool-label">[{{ toolLabel }}]</span>
          <span v-if="!open && rest" class="chat-msg__tool-preview">{{ previewText }}</span>
        </div>
        <pre v-if="open && rest" class="chat-msg__tool-detail">{{ rest }}</pre>
      </div>
    </button>
  </article>

  <!-- Non-tool message -->
  <article v-else class="chat-msg" :class="{ 'chat-msg--operator': isOp }">
    <div
      class="chat-msg__body"
      :class="{
        'chat-msg__body--agent': message.role === 'agent',
        'chat-msg__body--operator': isOp,
      }"
      :style="borderStyle"
    >
      <div class="chat-msg__header" :class="{ 'chat-msg__header--right': isOp }">
        <span class="terminal-label chat-msg__role-label">{{ roleLabel }}</span>
        <span class="chat-msg__ts">{{ formatTs(message.timestamp) }}</span>
      </div>
      <div v-if="message.role === 'agent'" :class="isOp ? 'text-right' : 'text-left'">
        <template v-for="(part, i) in parsedParts" :key="i">
          <AddedCards v-if="part.type === 'added'" :tracks="part.tracks" />
          <TrackCards v-else-if="part.type === 'tracks'" :tracks="part.tracks" />
          <pre v-else class="chat-msg__text">{{ part.text }}</pre>
        </template>
      </div>
      <pre v-else class="chat-msg__text" :class="{ 'text-right': isOp }">{{ message.content }}</pre>
    </div>
  </article>
</template>

<script setup>
import { ref, computed } from 'vue'
import TrackCards from './TrackCards.vue'
import AddedCards from './AddedCards.vue'

const props = defineProps({
  message: { type: Object, required: true },
})

const open = ref(false)

const isOp = computed(() => props.message.role === 'operator')

const roleLabel = computed(() => {
  const map = { agent: 'AGENT_01', operator: 'OPERATOR', tool: 'TOOL', system: 'SYS' }
  return map[props.message.role] || 'SYS'
})

const toolLabel = computed(() => {
  const content = typeof props.message.content === 'string' ? props.message.content : ''
  return props.message.toolName || content.split('\n')[0]?.split(/\s/)[0] || 'Tool'
})

const firstLine = computed(() => {
  const content = typeof props.message.content === 'string' ? props.message.content : ''
  return content.split('\n')[0] ?? ''
})
const rest = computed(() => {
  const content = typeof props.message.content === 'string' ? props.message.content : ''
  return content.slice(firstLine.value.length + 1)
})
const previewText = computed(() => rest.value.slice(0, 80))

const borderStyle = computed(() => {
  const edge = props.message.role === 'system' ? 'var(--color-error)' : 'var(--color-outline-variant)'
  return isOp.value
    ? { borderRightColor: edge }
    : { borderLeftColor: edge }
})

// Parse agent content for ```tracks and ```added blocks
const FENCED_RE = /```(?:tracks|json|added)?\s*\n([\s\S]*?)```/g
const OBJ_RE = /\{([^}]*)\}/g

function looksLikeTracks(arr) {
  if (arr.length === 0) return false
  const first = arr[0]
  return typeof first === 'object' && first !== null && 'title' in first
}

function tryParseTrackArray(raw) {
  try {
    const trimmed = raw.trim()
    const parsed = JSON.parse(trimmed)
    if (Array.isArray(parsed) && looksLikeTracks(parsed)) return parsed
    if (parsed?.tracks && Array.isArray(parsed.tracks) && looksLikeTracks(parsed.tracks))
      return parsed.tracks
  } catch { /* not valid JSON */ }
  return tryExtractTracksFromRaw(raw)
}

function tryExtractTracksFromRaw(raw) {
  const tracks = []
  OBJ_RE.lastIndex = 0
  let m
  while ((m = OBJ_RE.exec(raw)) !== null) {
    const obj = m[1]
    const bvid = obj.match(/"bvid"\s*:\s*"([^"]+)"/)?.[1]
    const id = obj.match(/"id"\s*:\s*"([^"]+)"/)?.[1]
    const title = obj.match(/"title"\s*:\s*"([\s\S]+?)"\s*,\s*"(?:author|duration|url|bvid|id)"/)?.[1]
    const author = obj.match(/"author"\s*:\s*"([\s\S]+?)"\s*,\s*"(?:duration|url|bvid)"/)?.[1]
    const duration = obj.match(/"duration"\s*:\s*"([^"]+)"/)?.[1]
    const url = obj.match(/"url"\s*:\s*"([^"]+)"/)?.[1]

    const trackId = bvid || id
    if (trackId && title) {
      tracks.push({
        id: trackId,
        ...(bvid ? { bvid } : {}),
        title,
        author: author ?? '',
        ...(duration ? { duration } : {}),
        url: url ?? '',
        date: '',
        filename: '',
        subDir: '',
        size: 0,
      })
    }
  }
  OBJ_RE.lastIndex = 0
  return tracks.length > 0 ? tracks : null
}

function detectTag(matchStr) {
  if (matchStr.startsWith('```added')) return 'added'
  return 'tracks'
}

const parsedParts = computed(() => {
  const content = props.message.content
  if (!content || props.message.role !== 'agent') return null

  const parts = []
  let last = 0

  FENCED_RE.lastIndex = 0
  let match
  while ((match = FENCED_RE.exec(content)) !== null) {
    const tracks = tryParseTrackArray(match[1])
    if (match.index > last) {
      parts.push({ type: 'text', text: content.slice(last, match.index) })
    }
    if (tracks) {
      const tag = detectTag(match[0])
      parts.push({ type: tag, tracks })
    } else {
      parts.push({ type: 'text', text: match[1] })
    }
    last = match.index + match[0].length
  }

  if (last < content.length) {
    const remainder = content.slice(last)
    const bare = remainder.match(/(\[[\s\n]*\{[\s\S]*?\}[\s\n]*\])/)
    if (bare) {
      const tracks = tryParseTrackArray(bare[1])
      if (tracks) {
        const idx = remainder.indexOf(bare[1])
        if (idx > 0) parts.push({ type: 'text', text: remainder.slice(0, idx) })
        parts.push({ type: 'tracks', tracks })
        const end = idx + bare[1].length
        if (end < remainder.length) parts.push({ type: 'text', text: remainder.slice(end) })
        return parts
      }
    }
    parts.push({ type: 'text', text: remainder })
  }
  return parts
})

function formatTs(ts) {
  try {
    return new Intl.DateTimeFormat(undefined, {
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      hour12: false,
    }).format(ts)
  } catch {
    return String(ts)
  }
}
</script>

<style scoped>
.chat-msg {
  margin-bottom: 24px;
  display: flex;
  width: 100%;
  justify-content: flex-start;
}

.chat-msg--operator {
  justify-content: flex-end;
}

.chat-msg--tool {
  margin-bottom: 4px;
  justify-content: flex-start;
}

.chat-msg__body {
  max-width: min(100%, 38rem);
  padding: 12px 16px;
  border-left: 3px solid transparent;
  border-right: 3px solid transparent;
}

.chat-msg__body--agent {
  background-color: var(--color-surface-container-high);
}

.chat-msg__body--operator {
  border-left-color: transparent !important;
}

.chat-msg__header {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 8px;
  margin-bottom: 12px;
  opacity: 0.92;
}

.chat-msg__header--right {
  justify-content: flex-end;
}

.chat-msg__role-label {
  font-family: var(--font-headline);
  letter-spacing: var(--tracking-label);
}

.chat-msg__ts {
  font-size: 11px;
  color: var(--color-outline);
}

.chat-msg__text {
  margin: 0;
  white-space: pre-wrap;
  word-break: break-word;
  font-family: var(--font-body);
  font-size: 14px;
  line-height: 1.625;
  color: var(--color-on-surface);
}

.text-right {
  text-align: right;
}

.text-left {
  text-align: left;
}

/* Tool message */
.chat-msg__tool-btn {
  display: flex;
  max-width: min(100%, 38rem);
  cursor: pointer;
  align-items: flex-start;
  gap: 6px;
  border: none;
  border-left: 3px solid transparent;
  padding: 4px 16px;
  background: transparent;
  text-align: left;
  transition: opacity 0.15s;
}

.chat-msg__tool-btn:hover {
  opacity: 0.9 !important;
}

.chat-msg__toggle-icon {
  margin-top: 1px;
  flex-shrink: 0;
  font-size: 10px;
  color: var(--color-outline);
}

.chat-msg__tool-body {
  min-width: 0;
  flex: 1;
}

.chat-msg__tool-header {
  display: flex;
  align-items: baseline;
  min-width: 0;
}

.chat-msg__tool-label {
  flex-shrink: 0;
  font-family: var(--font-headline);
  font-size: 10px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.12em;
  color: var(--color-secondary);
}

.chat-msg__tool-preview {
  margin-left: 6px;
  font-family: var(--font-body);
  font-size: 11px;
  color: var(--color-outline);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.chat-msg__tool-detail {
  margin: 4px 0 0;
  white-space: pre-wrap;
  word-break: break-word;
  font-family: var(--font-body);
  font-size: 11px;
  line-height: 1.5;
  color: var(--color-outline);
}

/* Track cards inside chat */
.terminal-label {
  font-family: var(--font-headline);
  letter-spacing: var(--tracking-label);
  font-size: 0.75rem;
  text-transform: uppercase;
}
</style>
