<template>
  <div class="change-password">
    <div class="change-password__card">
      <h2 class="change-password__title">Change Password</h2>
      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
        @submit.prevent="handleSubmit"
      >
        <div class="change-password__form-grid">
          <el-form-item label="Current Password" prop="oldPassword">
            <el-input
              v-model="form.oldPassword"
              type="password"
              show-password
              placeholder="Enter current password"
              autocomplete="current-password"
            />
          </el-form-item>
          <div></div>
          <el-form-item label="New Password" prop="newPassword">
            <el-input
              v-model="form.newPassword"
              type="password"
              show-password
              placeholder="Enter new password"
              autocomplete="new-password"
            />
          </el-form-item>
          <el-form-item label="Confirm New Password" prop="confirmPassword">
            <el-input
              v-model="form.confirmPassword"
              type="password"
              show-password
              placeholder="Confirm new password"
              autocomplete="new-password"
            />
          </el-form-item>
        </div>
        <el-form-item>
          <el-button
            type="primary"
            native-type="submit"
            :loading="loading"
            class="change-password__submit"
            style="width: 100%"
          >
            Update Password
          </el-button>
        </el-form-item>
      </el-form>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { changePasswordApi } from '@/api/auth'
import { ElMessage } from 'element-plus'

const router = useRouter()
const formRef = ref(null)
const loading = ref(false)

const form = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: '',
})

const validateConfirmPassword = (rule, value, callback) => {
  if (value !== form.newPassword) {
    callback(new Error('Passwords do not match'))
  } else {
    callback()
  }
}

const rules = {
  oldPassword: [
    { required: true, message: 'Current password is required', trigger: 'blur' },
  ],
  newPassword: [
    { required: true, message: 'New password is required', trigger: 'blur' },
    { min: 8, message: 'Password must be at least 8 characters', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: 'Please confirm your new password', trigger: 'blur' },
    { validator: validateConfirmPassword, trigger: 'blur' },
  ],
}

async function handleSubmit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    await changePasswordApi({
      oldPassword: form.oldPassword,
      newPassword: form.newPassword,
      confirmPassword: form.confirmPassword,
    })
    ElMessage.success('Password changed successfully')
    router.push('/')
  } catch (error) {
    const msg = error.response?.data?.message || 'Failed to change password'
    ElMessage.error(msg)
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.change-password {
  display: flex;
  justify-content: center;
  align-items: flex-start;
  padding: 48px 16px;
}

.change-password__card {
  width: 100%;
  max-width: 480px;
  padding: 32px;
  background-color: var(--color-surface-container-lowest);
  border: 1px solid var(--color-outline-variant);
  border-radius: 2px;
}

@media (min-width: 800px) {
  .change-password__card {
    max-width: 720px;
  }
}

.change-password__title {
  font-family: var(--font-headline);
  font-size: 18px;
  font-weight: 600;
  letter-spacing: 0.2em;
  text-transform: uppercase;
  text-align: center;
  margin: 0 0 24px;
  color: var(--color-primary);
}

.change-password__form-grid {
  display: grid;
  grid-template-columns: 1fr;
  gap: 0 16px;
}

@media (min-width: 800px) {
  .change-password__form-grid {
    grid-template-columns: 1fr 1fr;
  }
}

.change-password__submit {
  margin-top: 8px;
}
</style>
