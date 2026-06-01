import api from './index'

export function getUsersApi(params) {
  return api.get('/users', { params })
}

export function getUserApi(id) {
  return api.get(`/users/${id}`)
}

export function updateUserApi(id, data) {
  return api.put(`/users/${id}`, data)
}

export function deleteUserApi(id) {
  return api.delete(`/users/${id}`)
}
