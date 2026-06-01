import api from './index'

export function getUsersApi(params) {
  return api.get('/users', { params })
}

export function updateUserApi(id, data) {
  return api.put(`/users/${id}`, data)
}

export function deleteUserApi(id) {
  return api.delete(`/users/${id}`)
}

export function updateUserInfoApi(userId, data) {
  return api.put(`/users/${userId}/info`, data)
}

export function resetPasswordApi(id) {
  return api.put(`/users/${id}/reset-password`)
}
