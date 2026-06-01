import { ref } from 'vue'
import { useAuthStore } from '@/stores/auth'

function consumeSseChunks(raw) {
  const events = []
  const parts = raw.split(/\r?\n\r?\n/)
  const buffer = parts.pop() ?? ''

  for (const part of parts) {
    let eventType = 'message'
    const dataLines = []
    for (const line of part.split(/\r?\n/)) {
      if (line.startsWith('event:')) {
        eventType = line.slice(6).trim() || 'message'
      } else if (line.startsWith('data:')) {
        dataLines.push(line.slice(5).startsWith(' ') ? line.slice(6) : line.slice(5))
      }
    }
    if (!dataLines.length) continue
    const dataStr = dataLines.join('\n')
    let parsed = dataStr
    try {
      parsed = JSON.parse(dataStr)
    } catch {
      /* plain text payload */
    }
    events.push({ event: eventType, data: parsed })
  }

  return { events, buffer }
}

export function useSSE(options) {
  const { url, body = {}, onMessage } = options

  const loading = ref(false)
  let abortController = null

  function cancel() {
    if (abortController) {
      abortController.abort()
      abortController = null
    }
  }

  async function send(message, extra = {}) {
    cancel()
    const ac = new AbortController()
    abortController = ac
    loading.value = true

    try {
      const authStore = useAuthStore()
      const headers = {
        'Content-Type': 'application/json',
        Accept: 'text/event-stream',
      }
      if (authStore.token) {
        headers['Authorization'] = `Bearer ${authStore.token}`
      }
      const res = await fetch(url, {
        method: 'POST',
        headers,
        body: JSON.stringify({ ...body, ...extra, message }),
        signal: ac.signal,
      })

      if (!res.ok) {
        onMessage({
          event: 'error',
          data: { status: res.status, text: await res.text() },
        })
        return
      }

      const stream = res.body
      if (!stream) return

      const reader = stream.getReader()
      const decoder = new TextDecoder()
      let buf = ''

      while (true) {
        const { done, value } = await reader.read()
        if (done) break
        buf += decoder.decode(value, { stream: true })
        const { events, buffer } = consumeSseChunks(buf)
        buf = buffer
        for (const evt of events) {
          onMessage(evt)
        }
      }

      buf += decoder.decode()
      if (buf.trim()) {
        const { events } = consumeSseChunks(buf + '\n\n')
        for (const evt of events) onMessage(evt)
      }
    } catch (err) {
      if (err.name === 'AbortError') return
      onMessage({ event: 'error', data: String(err) })
    } finally {
      loading.value = false
      if (abortController === ac) abortController = null
    }
  }

  return { send, loading, cancel }
}
