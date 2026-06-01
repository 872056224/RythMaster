import api from './index'

export function loginApi(data) {
  return api.post('/auth/login', data)
}

export function registerApi(data) {
  return api.post('/auth/register', data)
}

export function forgotPasswordApi(data) {
  return api.post('/auth/forgot-password', data)
}

export function getMeApi() {
  return api.get('/auth/me')
}

export function changePasswordApi(data) {
  return api.post('/auth/change-password', data)
}

export function updateProfileApi(data) {
  return api.put('/auth/profile', data)
}

export function updateProfileInfoApi(data) {
  return api.put('/auth/profile-info', data)
}
