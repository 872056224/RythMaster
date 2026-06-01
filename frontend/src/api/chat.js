import api from './index'

export function sendChatApi(data) {
  return api.post('/chat', data, {
    headers: { Accept: 'text/event-stream' },
    responseType: 'stream',
  })
}
