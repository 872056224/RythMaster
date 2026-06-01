<template>
  <div class="settings-view">
    <div class="settings-view__card crt-glow">
      <!-- Account Section -->
      <div class="settings-view__section">
        <Label size="md">ACCOUNT</Label>
        <form class="settings-view__form" @submit.prevent="handleSave">
          <div class="settings-view__field">
            <span class="settings-view__field-label">USERNAME</span>
            <input v-model="form.username" type="text" class="settings-view__input" autocomplete="off" spellcheck="false" required minlength="3" placeholder="Enter username" />
          </div>
          <div class="settings-view__field">
            <span class="settings-view__field-label">EMAIL</span>
            <input v-model="form.email" type="email" class="settings-view__input" autocomplete="email" spellcheck="false" required placeholder="Enter email" />
          </div>
          <div class="settings-view__field">
            <span class="settings-view__field-label">BIRTHDAY</span>
            <input v-model="form.birthday" type="date" class="settings-view__input settings-view__input--date" />
          </div>
          <div class="settings-view__field">
            <span class="settings-view__field-label">ROLE</span>
            <span :class="['settings-view__role', `settings-view__role--${authStore.user?.role}`]">{{ (authStore.user?.role || 'user').toUpperCase() }}</span>
          </div>
          <div class="settings-view__actions">
            <button type="submit" class="settings-view__btn settings-view__btn--primary" :disabled="saving">
              {{ saving ? 'SAVING...' : 'SAVE_CHANGES' }}
            </button>
          </div>
        </form>
      </div>

      <div class="settings-view__divider" />

      <!-- Personal Info Section -->
      <div class="settings-view__section">
        <Label size="md">PERSONAL_INFO</Label>
        <form class="settings-view__form" @submit.prevent="handleSaveInfo">
          <div class="settings-view__field">
            <span class="settings-view__field-label">PHONE</span>
            <input v-model="form.phone" type="text" class="settings-view__input" placeholder="Enter phone number" />
          </div>
          <div class="settings-view__field">
            <span class="settings-view__field-label">GENDER</span>
            <select v-model="form.gender" class="settings-view__select">
              <option value="">--</option>
              <option value="male">Male</option>
              <option value="female">Female</option>
              <option value="other">Other</option>
            </select>
          </div>
          <div class="settings-view__field">
            <span class="settings-view__field-label">AGE</span>
            <input v-model.number="form.age" type="number" class="settings-view__input" placeholder="Enter age" />
          </div>
          <div class="settings-view__field">
            <span class="settings-view__field-label">ADDRESS</span>
            <input v-model="form.address" type="text" class="settings-view__input" placeholder="Enter address" />
          </div>
          <div class="settings-view__actions">
            <button type="submit" class="settings-view__btn settings-view__btn--primary" :disabled="savingInfo">
              {{ savingInfo ? 'SAVING...' : 'SAVE_CHANGES' }}
            </button>
          </div>
        </form>
      </div>

      <div class="settings-view__divider" />

      <!-- Security Section -->
      <div class="settings-view__section">
        <Label size="md">SECURITY</Label>
        <p class="settings-view__hint">Change your account password. You will need to provide your current password.</p>
        <button class="settings-view__btn settings-view__btn--secondary" @click="router.push('/change-password')">CHANGE_PASSWORD</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref, watch, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { updateProfileApi, updateProfileInfoApi } from '@/api/auth'
import { ElMessage } from 'element-plus'
import api from '@/api/index'
import Label from '@/components/atoms/Label.vue'

const router = useRouter()
const authStore = useAuthStore()

const saving = ref(false)
const savingInfo = ref(false)

const form = reactive({
  username: '',
  email: '',
  birthday: '',
  phone: '',
  gender: '',
  age: null,
  address: '',
})

function normalizeBirthday(val) {
  if (!val) return ''
  if (Array.isArray(val)) {
    const [y, m, d] = val
    return `${y}-${String(m).padStart(2, '0')}-${String(d).padStart(2, '0')}`
  }
  if (typeof val === 'string') return val
  return ''
}

watch(
  () => authStore.user,
  (user) => {
    if (user) {
      form.username = user.username || ''
      form.email = user.email || ''
      form.birthday = normalizeBirthday(user.birthday)
    }
  },
  { immediate: true },
)

async function fetchUserInfo() {
  if (!authStore.user?.id) return
  try {
    const { data } = await api.get(`/users/${authStore.user.id}/info`)
    if (data) {
      form.phone = data.phone || ''
      form.gender = data.gender || ''
      form.age = data.age || null
      form.address = data.address || ''
    }
  } catch { /* info might not exist yet */ }
}

onMounted(fetchUserInfo)

function validateForm() {
  if (!form.username || form.username.trim().length < 3) {
    ElMessage.error('Username must be at least 3 characters')
    return false
  }
  if (!form.email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email)) {
    ElMessage.error('Please enter a valid email address')
    return false
  }
  return true
}

async function handleSave() {
  if (!authStore.user?.id) return
  if (!validateForm()) return
  saving.value = true
  try {
    await updateProfileApi({
      username: form.username,
      email: form.email,
      birthday: form.birthday || null,
    })
    authStore.user.username = form.username
    authStore.user.email = form.email
    authStore.user.birthday = form.birthday
    ElMessage.success('Profile updated')
  } catch (error) {
    const msg = error.response?.data?.message || 'Failed to update profile'
    ElMessage.error(msg)
  } finally {
    saving.value = false
  }
}

async function handleSaveInfo() {
  if (!authStore.user?.id) return
  savingInfo.value = true
  try {
    await updateProfileInfoApi({
      phone: form.phone || null,
      gender: form.gender || null,
      age: form.age || null,
      address: form.address || null,
    })
    ElMessage.success('Personal info updated')
  } catch (error) {
    const msg = error.response?.data?.message || 'Failed to update'
    ElMessage.error(msg)
  } finally {
    savingInfo.value = false
  }
}
</script>

<style scoped>
.settings-view {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px 16px;
  min-height: 100%;
}

.settings-view__card {
  width: 100%;
  max-width: 560px;
  border-radius: 4px;
  border: 1px solid var(--color-outline-variant);
  padding: 32px 24px;
  background-color: color-mix(in srgb, var(--color-surface) 97%, transparent);
}

@media (min-width: 768px) {
  .settings-view__card {
    padding: 40px 32px;
  }
}

.settings-view__section {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.settings-view__form {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.settings-view__field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.settings-view__field-label {
  font-family: var(--font-headline);
  font-size: 11px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.12em;
  color: var(--color-outline);
}

.settings-view__input {
  border-radius: 2px;
  border: 1px solid var(--color-outline-variant);
  padding: 8px 12px;
  background-color: var(--color-surface-container-lowest);
  font-family: var(--font-body);
  font-size: 14px;
  color: var(--color-on-surface);
  outline: none;
  transition: border-color 0.15s;
}

.settings-view__input:focus {
  border-color: var(--color-outline);
}

.settings-view__select {
  border-radius: 2px;
  border: 1px solid var(--color-outline-variant);
  padding: 8px 12px;
  background-color: var(--color-surface-container-lowest);
  font-family: var(--font-body);
  font-size: 14px;
  color: var(--color-on-surface);
  outline: none;
  transition: border-color 0.15s;
  cursor: pointer;
}

.settings-view__select:focus {
  border-color: var(--color-outline);
}

/* Fix native date picker icon visibility based on theme */
[data-theme-mode="dark"] .settings-view__input--date {
  color-scheme: dark;
}

[data-theme-mode="dark"] .settings-view__input--date::-webkit-calendar-picker-indicator {
  filter: invert(1);
  cursor: pointer;
}

[data-theme-mode="light"] .settings-view__input--date {
  color-scheme: light;
}

[data-theme-mode="light"] .settings-view__input--date::-webkit-calendar-picker-indicator {
  filter: none;
  cursor: pointer;
}

.settings-view__input::placeholder {
  color: var(--color-outline);
  text-transform: uppercase;
  letter-spacing: 0.12em;
}

/* Prevent browser autofill from breaking dark theme */
.settings-view__input:-webkit-autofill,
.settings-view__input:-webkit-autofill:hover,
.settings-view__input:-webkit-autofill:focus {
  -webkit-box-shadow: 0 0 0 1000px var(--color-surface-container-lowest) inset !important;
  -webkit-text-fill-color: var(--color-on-surface) !important;
  transition: background-color 5000s ease-in-out 0s;
}

.settings-view__role {
  display: inline-block;
  align-self: flex-start;
  font-family: var(--font-headline);
  font-size: 10px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.12em;
  border-radius: 2px;
  padding: 4px 12px;
  color: var(--color-outline);
  background-color: var(--color-surface-container);
  border: 1px solid var(--color-outline-variant);
}

.settings-view__role--admin {
  color: var(--color-primary);
  background-color: color-mix(in srgb, var(--color-primary) 12%, transparent);
  border: 1px solid var(--color-primary);
}

.settings-view__actions {
  margin-top: 4px;
}

.settings-view__btn {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  border-radius: 2px;
  border: 1px solid var(--color-outline-variant);
  padding: 8px 20px;
  background: transparent;
  font-family: var(--font-headline);
  font-size: 11px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.12em;
  cursor: pointer;
  transition: border-color 0.15s, color 0.15s, background-color 0.15s;
}

.settings-view__btn--primary {
  color: var(--color-primary);
  border-color: var(--color-primary);
}

.settings-view__btn--primary:hover {
  background-color: color-mix(in srgb, var(--color-primary) 12%, transparent);
}

.settings-view__btn--primary:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.settings-view__btn--secondary {
  color: var(--color-outline);
}

.settings-view__btn--secondary:hover {
  border-color: var(--color-primary);
  color: var(--color-primary);
}

.settings-view__hint {
  margin: 0;
  font-family: var(--font-body);
  font-size: 13px;
  line-height: 1.6;
  color: var(--color-on-surface);
  opacity: 0.65;
}

.settings-view__divider {
  height: 1px;
  background-color: var(--color-outline-variant);
  margin: 28px 0;
}
</style>
