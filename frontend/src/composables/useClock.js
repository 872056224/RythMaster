import { ref, onMounted, onUnmounted } from 'vue'

function pad(n) {
  return n.toString().padStart(2, '0')
}

export function useClock() {
  const time = ref('00:00')
  const seconds = ref('00')
  const day = ref('')
  const date = ref('')

  let intervalId = null

  function tick() {
    const d = new Date()
    time.value = `${pad(d.getHours())}:${pad(d.getMinutes())}`
    seconds.value = pad(d.getSeconds())

    day.value = new Intl.DateTimeFormat('en-US', { weekday: 'long' }).format(d)
    date.value = new Intl.DateTimeFormat('en-US', {
      month: 'short', day: 'numeric', year: 'numeric',
    }).format(d)
  }

  // Set initial values immediately
  tick()

  onMounted(() => {
    intervalId = setInterval(tick, 1000)
  })

  onUnmounted(() => {
    if (intervalId) clearInterval(intervalId)
  })

  return { time, seconds, day, date }
}
