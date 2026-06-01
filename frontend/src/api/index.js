import axios from 'axios'
import { useAuthStore } from '@/stores/auth'

const api = axios.create({
  baseURL: '/api',
  timeout: 30000,
  headers: {
    'Content-Type': 'application/json',
  },
})

// Request interceptor — attach JWT
api.interceptors.request.use(
  (config) => {
    const authStore = useAuthStore()
    if (authStore.token) {
      config.headers.Authorization = `Bearer ${authStore.token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

// Response interceptor — unwrap ApiResponse envelope on success + handle 401
api.interceptors.response.use(
  (response) => {
    // Backend wraps responses as { code, message, data }
    // Only unwrap on success (code === 200), reject otherwise
    const body = response.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 200) {
        return { ...response, data: body.data }
      }
      // Non-200 code: treat as error
      const error = new Error(body.message || 'Request failed')
      error.response = response
      return Promise.reject(error)
    }
    return response
  },
  (error) => {
    if (error.response?.status === 401) {
      const authStore = useAuthStore()
      const isAuthEndpoint = error.config?.url?.startsWith('/auth/')
      // Only redirect if already logged in (not during login/register attempts)
      if (!isAuthEndpoint && authStore.token) {
        authStore.logout()
        // Use a microtask to avoid circular dependency with router import;
        // the router instance is guaranteed to be initialized by call time.
        import('@/router').then(({ default: router }) => {
          router.push('/login').catch(() => {})
        })
      }
    }
    return Promise.reject(error)
  }
)

export default api
