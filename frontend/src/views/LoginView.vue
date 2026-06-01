<template>
  <div class="login-view">
    <h2 class="login-view__title">LOGIN</h2>
    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-position="top"
      @submit.prevent="handleLogin"
    >
      <el-form-item label="Username" prop="username">
        <el-input
          v-model="form.username"
          placeholder="Enter your username"
          autocomplete="off"
          name="login-username"
        />
      </el-form-item>
      <el-form-item label="Password" prop="password">
        <el-input
          v-model="form.password"
          type="password"
          placeholder="Enter your password"
          show-password
          autocomplete="off"
          name="login-password"
        />
      </el-form-item>
      <el-form-item>
        <el-button
          type="primary"
          native-type="submit"
          :loading="authStore.loading"
          class="login-view__submit"
          style="width: 100%"
        >
          SIGN IN
        </el-button>
      </el-form-item>
    </el-form>

    <div class="login-view__links">
      <router-link to="/register" class="login-view__link">Create Account</router-link>
      <router-link to="/forgot-password" class="login-view__link">Forgot Password?</router-link>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { ElMessage } from 'element-plus'

const router = useRouter()
const route = useRoute()
const authStore = useAuthStore()
const formRef = ref(null)

const form = reactive({
  username: '',
  password: '',
})

const rules = {
  username: [{ required: true, message: 'Username is required', trigger: 'blur' }],
  password: [{ required: true, message: 'Password is required', trigger: 'blur' }],
}

function clearForm() {
  form.username = ''
  form.password = ''
  if (formRef.value) {
    formRef.value.clearValidate()
  }
}

async function handleLogin() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  try {
    await authStore.login({
      username: form.username,
      password: form.password,
    })
    ElMessage.success('Login successful')
    const redirect = route.query.redirect || '/'
    router.push(redirect)
  } catch (error) {
    const msg = error.response?.data?.message || 'Login failed'
    ElMessage.error(msg)
  }
}

onMounted(clearForm)
watch(() => route.fullPath, () => {
  if (route.name === 'Login') {
    clearForm()
  }
})
</script>

<style scoped>
.login-view__title {
  font-family: var(--font-headline);
  font-size: 18px;
  font-weight: 600;
  letter-spacing: 0.2em;
  text-transform: uppercase;
  text-align: center;
  margin: 0 0 24px;
  color: var(--color-primary);
}

.login-view__submit {
  margin-top: 8px;
}

.login-view__links {
  display: flex;
  justify-content: space-between;
  margin-top: 20px;
}

.login-view__link {
  font-family: var(--font-body);
  font-size: 13px;
  color: var(--color-outline);
  text-decoration: none;
  transition: color 0.15s;
}

.login-view__link:hover {
  color: var(--color-primary);
}
</style>
