import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { loginApi, registerApi, forgotPasswordApi, getMeApi } from '@/api/auth'

export const useAuthStore = defineStore('auth', () => {
  const token = ref(sessionStorage.getItem('token') || '')
  const user = ref(null)
  const loading = ref(false)

  const isLoggedIn = computed(() => !!token.value)
  const isAdmin = computed(() => user.value?.role === 'admin')

  function setToken(newToken) {
    token.value = newToken
    if (newToken) {
      sessionStorage.setItem('token', newToken)
    } else {
      sessionStorage.removeItem('token')
    }
  }

  async function login(credentials) {
    loading.value = true
    try {
      const { data } = await loginApi(credentials)
      setToken(data.token)
      // Fetch full user info after setting token
      await fetchMe()
    } finally {
      loading.value = false
    }
  }

  async function register(formData) {
    loading.value = true
    try {
      const { data } = await registerApi(formData)
      return data
    } finally {
      loading.value = false
    }
  }

  async function forgotPassword(formData) {
    loading.value = true
    try {
      const { data } = await forgotPasswordApi(formData)
      return data
    } finally {
      loading.value = false
    }
  }

  async function fetchMe() {
    try {
      const { data } = await getMeApi()
      user.value = data.user || data
    } catch (error) {
      logout()
      throw error
    }
  }

  function logout() {
    setToken('')
    user.value = null
  }

  return {
    token,
    user,
    loading,
    isLoggedIn,
    isAdmin,
    login,
    register,
    forgotPassword,
    fetchMe,
    logout,
  }
})
