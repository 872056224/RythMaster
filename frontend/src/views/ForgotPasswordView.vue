<template>
  <div class="forgot-view">
    <h2 class="forgot-view__title">RESET PASSWORD</h2>
    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      label-position="top"
      @submit.prevent="handleSubmit"
    >
      <div class="forgot-view__form-grid">
        <el-form-item label="Email" prop="email">
          <el-input
            v-model="form.email"
            placeholder="Enter your email"
            autocomplete="email"
          />
        </el-form-item>
        <div></div>
        <el-form-item label="New Password" prop="newPassword">
          <el-input
            v-model="form.newPassword"
            type="password"
            placeholder="Enter new password"
            show-password
            autocomplete="new-password"
          />
        </el-form-item>
        <el-form-item label="Confirm Password" prop="confirmPassword">
          <el-input
            v-model="form.confirmPassword"
            type="password"
            placeholder="Confirm new password"
            show-password
            autocomplete="new-password"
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
          RESET PASSWORD
        </el-button>
      </el-form-item>
    </el-form>

    <div class="forgot-view__links">
      <router-link to="/login" class="forgot-view__link">Back to login</router-link>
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
  email: '',
  newPassword: '',
  confirmPassword: '',
})

const validatePasswordsMatch = (rule, value, callback) => {
  if (value !== form.newPassword) {
    callback(new Error('Passwords do not match'))
  } else {
    callback()
  }
}

const rules = {
  email: [
    { required: true, message: 'Email is required', trigger: 'blur' },
    { type: 'email', message: 'Invalid email format', trigger: 'blur' },
  ],
  newPassword: [
    { required: true, message: 'New password is required', trigger: 'blur' },
    { min: 8, message: 'Password must be at least 8 characters', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: 'Please confirm your password', trigger: 'blur' },
    { validator: validatePasswordsMatch, trigger: 'blur' },
  ],
}

async function handleSubmit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  try {
    await authStore.forgotPassword({
      email: form.email,
      newPassword: form.newPassword,
      confirmPassword: form.confirmPassword,
    })
    ElMessage.success('Password reset successful! Please login.')
    router.push('/login')
  } catch (error) {
    const msg = error.response?.data?.message || 'Password reset failed'
    ElMessage.error(msg)
  }
}
</script>

<style scoped>
.forgot-view__title {
  font-family: var(--font-headline);
  font-size: 18px;
  font-weight: 600;
  letter-spacing: 0.2em;
  text-transform: uppercase;
  text-align: center;
  margin: 0 0 24px;
  color: var(--color-primary);
}

.forgot-view__form-grid {
  display: grid;
  grid-template-columns: 1fr;
  gap: 0 16px;
}

@media (min-width: 800px) {
  .forgot-view__form-grid {
    grid-template-columns: 1fr 1fr;
  }
}

.forgot-view__links {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}

.forgot-view__link {
  font-family: var(--font-body);
  font-size: 13px;
  color: var(--color-outline);
  text-decoration: none;
  transition: color 0.15s;
}

.forgot-view__link:hover {
  color: var(--color-primary);
}
</style>
