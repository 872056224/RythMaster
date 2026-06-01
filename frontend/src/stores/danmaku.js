import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { usePlayerStore } from './player'

export const useDanmakuStore = defineStore('danmaku', () => {
  const enabled = ref(false)
  const danmakuMap = ref({})

  const playerStore = usePlayerStore()

  const currentBvid = computed(() => playerStore.current?.bvid ?? null)
  const currentDanmaku = computed(() => {
    const bvid = currentBvid.value
    return bvid ? danmakuMap.value[bvid] ?? [] : []
  })
  const hasDanmaku = computed(() => currentDanmaku.value.length > 0)

  function toggleDanmaku() {
    enabled.value = !enabled.value
  }

  async function fetchDanmaku(bvid) {
    if (danmakuMap.value[bvid]) return

    try {
      const res = await fetch(`/api/bili/danmaku?bvid=${encodeURIComponent(bvid)}`)
      const json = await res.json()
      // Backend wraps in ApiResponse: { code, message, data: [...] }
      const danmakuData = json.data || json.danmaku
      if (danmakuData?.length) {
        danmakuMap.value = {
          ...danmakuMap.value,
          [bvid]: danmakuData,
        }
      }
    } catch {
      // ignore fetch errors
    }
  }

  return {
    enabled,
    danmakuMap,
    currentDanmaku,
    hasDanmaku,
    toggleDanmaku,
    fetchDanmaku,
  }
})
