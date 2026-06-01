import { defineStore } from 'pinia'
import { ref, watch } from 'vue'
import { useSSE } from '@/composables/useSSE'
import { useModeStore } from './mode'

function newId() {
  if (typeof crypto !== 'undefined' && crypto.randomUUID) return crypto.randomUUID()
  return `m-${Date.now()}-${Math.random().toString(36).slice(2)}`
}

export const useChatStore = defineStore('chat', () => {
  const messages = ref([])
  const loading = ref(false)
  const sessionId = ref(null)
  const streamingMsgId = ref(null)

  const convertQueue = ref([])
  const convertingSet = ref([]) // stored as array for reactivity
  const convertedSet = ref([])  // stored as array for reactivity

  function appendFromSdkPayload(data) {
    if (!data || typeof data !== 'object') return
    const d = data

    const sid = d.session_id
    if (typeof sid === 'string' && sid) {
      if (!sessionId.value) sessionId.value = sid
    }

    const t = d.type
    const ts = Date.now()

    if (t === 'assistant') {
      // Simple format from backend: { type: "assistant", text: "..." }
      if (typeof d.text === 'string' && d.text.trim()) {
        if (streamingMsgId.value) {
          // Append to existing streaming message (replace object to trigger reactivity)
          const idx = messages.value.findIndex((m) => m.id === streamingMsgId.value)
          if (idx >= 0) {
            messages.value[idx] = { ...messages.value[idx], content: messages.value[idx].content + d.text }
            return
          }
        }
        // First chunk: create new message and track it
        const id = newId()
        streamingMsgId.value = id
        messages.value.push({ id, role: 'agent', content: d.text, timestamp: ts })
        return
      }
      // Complex format (Claude SDK style): { type: "assistant", message: { content: [...] } }
      const content = d.message?.content
      if (!Array.isArray(content)) return
      for (const block of content) {
        if (block.type === 'text') {
          const text = block.text
          if (typeof text === 'string' && text.trim()) {
            messages.value.push({ id: newId(), role: 'agent', content: text, timestamp: ts })
          }
        } else if (block.type === 'tool_use') {
          const tool = block.name
          if (typeof tool === 'string') {
            let summary = `Tool: ${tool}`
            if (block.input !== undefined) {
              try {
                summary += `\n${JSON.stringify(block.input).slice(0, 480)}`
              } catch { summary += `\n[input]` }
            }
            messages.value.push({ id: newId(), role: 'tool', content: summary, timestamp: ts, toolName: tool })
          }
        }
      }
      return
    }

    if (t === 'tool_call') {
      const name = (typeof d.name === 'string' && d.name) || (typeof d.tool === 'string' && d.tool) || 'tool'
      let body = typeof d.arguments === 'string' ? d.arguments : d.input !== undefined ? JSON.stringify(d.input) : ''
      if (!body.trim()) body = '{}'
      messages.value.push({ id: newId(), role: 'tool', content: `${name}\n${body.slice(0, 512)}`, timestamp: ts, toolName: name })
      return
    }

    if (t === 'result' && d.subtype === 'success' && typeof d.result === 'string') {
      const text = d.result.trim()
      if (text.length) {
        const lastAgent = [...messages.value].reverse().find((m) => m.role === 'agent')
        if (lastAgent && lastAgent.content === text) return
        messages.value.push({ id: newId(), role: 'agent', content: text, timestamp: ts })
      }
    }
  }

  const { send: sseSend, cancel: sseCancel, loading: sseLoading } = useSSE({
    url: '/api/chat',
    body: {},
    onMessage: (msg) => {
      if (msg.event === 'output') {
        appendFromSdkPayload(msg.data)
        return
      }
      if (msg.event === 'status') {
        const status = typeof msg.data === 'object' ? msg.data : {}
        if (status.status === 'thinking' || status.status === 'streaming' || status.status === 'processing') {
          loading.value = true
        } else if (status.status === 'done') {
          loading.value = false
        }
        return
      }
      if (msg.event === 'done') {
        loading.value = false
        streamingMsgId.value = null
        return
      }
      if (msg.event === 'error') {
        loading.value = false
        const err = typeof msg.data === 'string' ? msg.data : JSON.stringify(msg.data ?? 'error')
        messages.value.push({
          id: newId(),
          role: 'system',
          content: err,
          timestamp: Date.now(),
        })
      }
    },
  })

  // Sync SSE loading with store loading
  watch(sseLoading, (val, prev) => {
    loading.value = val
    // When loading finishes (true -> false), flush remaining conversions
    if (prev && !val) {
      // Move converting -> converted
      if (convertingSet.value.length > 0) {
        convertedSet.value = [...new Set([...convertedSet.value, ...convertingSet.value])]
        convertingSet.value = []
      }
      // Flush pending queue
      if (convertQueue.value.length > 0) {
        setTimeout(() => flush(), 50)
      }
    }
  })

  async function sendMessage(text) {
    const trimmed = text.trim()
    if (!trimmed) return
    const ts = Date.now()
    streamingMsgId.value = null
    messages.value.push({ id: newId(), role: 'operator', content: trimmed, timestamp: ts })

    const history = messages.value
      .filter((m) => m.role === 'agent' || m.role === 'operator')
      .slice(-30)
      .map((m) => ({ role: m.role === 'operator' ? 'user' : 'assistant', content: m.content }))

    const modeStore = useModeStore()
    await sseSend(trimmed, { mode: modeStore.mode, history })
  }

  function queueConvert(bvids) {
    const existing = new Set([...convertQueue.value, ...convertingSet.value, ...convertedSet.value])
    const fresh = bvids.filter((bv) => !existing.has(bv))
    if (!fresh.length) return
    convertQueue.value = [...convertQueue.value, ...fresh]

    if (!loading.value) {
      setTimeout(() => flush(), 0)
    }
  }

  async function flush() {
    const queue = [...convertQueue.value]
    if (!queue.length) return

    convertQueue.value = []
    convertingSet.value = [...new Set([...convertingSet.value, ...queue])]

    const urls = queue.map((bv) => `https://www.bilibili.com/video/${bv}`).join('\n')
    const msg = `请将以下B站视频转为音频并加入播放列表:\n${urls}`
    await sendMessage(msg)
  }

  function cancel() {
    sseCancel()
    streamingMsgId.value = null
    convertQueue.value = []
    convertingSet.value = []
  }

  // Auto-flush queue when loading is done
  // Using a watcher-like approach via the composable

  return {
    messages,
    loading,
    sessionId,
    sendMessage,
    queueConvert,
    cancel,
    convertQueue,
    convertingSet,
    convertedSet,
    appendFromSdkPayload,
  }
})
