import api from './index'

export function searchBiliApi(keyword, page = 1) {
  return api.get('/bili/search', { params: { keyword, page } })
}

export function getDanmakuApi(bvid) {
  return api.get('/bili/danmaku', { params: { bvid } })
}

export function getVideoInfoApi(bvid) {
  return api.get('/bili/video', { params: { bvid } })
}
