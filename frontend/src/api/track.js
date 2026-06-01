import api from './index'

export function getTracksApi(params) {
  return api.get('/tracks', { params })
}

export function scanTracksApi() {
  return api.post('/tracks/scan')
}

export function searchTracksApi(query) {
  return api.get('/tracks/search', { params: { q: query } })
}

export function getBiliSavedApi(params) {
  return api.get('/bili-saved', { params })
}

export function saveBiliTrackApi(data) {
  return api.post('/bili-saved', data)
}
