<template>
  <div class="register-view">
    <h2 class="register-view__title">REGISTER</h2>
    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-position="top"
      @submit.prevent="handleRegister"
    >
      <div class="register-view__form-grid">
        <el-form-item label="Username" prop="username">
          <el-input
            v-model="form.username"
            placeholder="Choose a username"
            autocomplete="username"
          />
        </el-form-item>
        <el-form-item label="Email" prop="email">
          <el-input
            v-model="form.email"
            placeholder="Enter your email"
            autocomplete="email"
          />
        </el-form-item>
        <el-form-item label="Password" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="Create a password"
            show-password
            autocomplete="new-password"
          />
        </el-form-item>
        <el-form-item label="Birthday" prop="birthday">
          <el-date-picker
            v-model="form.birthday"
            type="date"
            placeholder="Select your birthday"
            value-format="YYYY-MM-DD"
            :default-value="new Date(2000, 0, 1)"
            style="width: 100%"
          />
        </el-form-item>
      </div>
      <el-form-item>
        <el-button
          type="primary"
          native-type="submit"
          :loading="authStore.loading"
          style="width: 100%"
        >
          CREATE ACCOUNT
        </el-button>
      </el-form-item>
    </el-form>

    <div class="register-view__links">
      <router-link to="/login" class="register-view__link">Already have an account? Sign in</router-link>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { ElMessage } from 'element-plus'

const router = useRouter()
const authStore = useAuthStore()
const formRef = ref(null)

const form = reactive({
  username: '',
  email: '',
  password: '',
  birthday: '',
})

const rules = {
  username: [
    { required: true, message: 'Username is required', trigger: 'blur' },
    { min: 3, message: 'Username must be at least 3 characters', trigger: 'blur' },
  ],
  email: [
    { required: true, message: 'Email is required', trigger: 'blur' },
    { type: 'email', message: 'Invalid email format', trigger: 'blur' },
  ],
  password: [
    { required: true, message: 'Password is required', trigger: 'blur' },
    { min: 8, message: 'Password must be at least 8 characters', trigger: 'blur' },
  ],
  birthday: [{ required: true, message: 'Birthday is required', trigger: 'change' }],
}

async function handleRegister() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  try {
    await authStore.register({
      username: form.username,
      email: form.email,
      password: form.password,
      birthday: form.birthday instanceof Date ? form.birthday.toISOString().split('T')[0] : form.birthday,
    })
    ElMessage.success('Registration successful! Please login.')
    router.push('/login')
  } catch (error) {
    const msg = error.response?.data?.message || 'Registration failed'
    ElMessage.error(msg)
  }
}
</script>

<style scoped>
.register-view__title {
  font-family: var(--font-headline);
  font-size: 18px;
  font-weight: 600;
  letter-spacing: 0.2em;
  text-transform: uppercase;
  text-align: center;
  margin: 0 0 24px;
  color: var(--color-primary);
}

.register-view__form-grid {
  display: grid;
  grid-template-columns: 1fr;
  gap: 0 16px;
}

@media (min-width: 800px) {
  .register-view__form-grid {
    grid-template-columns: 1fr 1fr;
  }
}

.register-view__links {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}

.register-view__link {
  font-family: var(--font-body);
  font-size: 13px;
  color: var(--color-outline);
  text-decoration: none;
  transition: color 0.15s;
}

.register-view__link:hover {
  color: var(--color-primary);
}
</style>
