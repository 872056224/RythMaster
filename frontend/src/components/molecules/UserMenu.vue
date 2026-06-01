<template>
  <el-dropdown trigger="click" class="user-menu" popper-class="user-menu__popper">
    <button class="user-menu__trigger">
      <el-icon class="user-menu__icon"><User /></el-icon>
      <span class="user-menu__username">{{ authStore.user?.username || 'User' }}</span>
    </button>
    <template #dropdown>
      <el-dropdown-menu class="user-menu__dropdown">
        <el-dropdown-item @click="router.push('/settings')">
          <el-icon><Setting /></el-icon>
          <span>Settings</span>
        </el-dropdown-item>
        <el-dropdown-item @click="router.push('/change-password')">
          <el-icon><Key /></el-icon>
          <span>Change Password</span>
        </el-dropdown-item>
        <el-dropdown-item divided @click="handleLogout">
          <el-icon><SwitchButton /></el-icon>
          <span>Logout</span>
        </el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { User, Setting, Key, SwitchButton } from '@element-plus/icons-vue'

const router = useRouter()
const authStore = useAuthStore()

function handleLogout() {
  authStore.logout()
  router.push('/login')
}
</script>

<style scoped>
.user-menu__trigger {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border-radius: 2px;
  border: 1px solid var(--color-outline-variant);
  padding: 4px 12px;
  background: transparent;
  font-family: var(--font-headline);
  font-size: 11px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.12em;
  color: var(--color-outline);
  cursor: pointer;
  transition: border-color 0.15s, color 0.15s;
}

.user-menu__trigger:hover {
  border-color: var(--color-primary);
  color: var(--color-primary);
}

.user-menu__icon {
  font-size: 14px;
}

.user-menu__username {
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>

<style>
.user-menu__popper {
  background-color: var(--color-surface-container-lowest) !important;
  border: 1px solid var(--color-outline-variant) !important;
  border-radius: 2px !important;
}

.user-menu__popper .el-dropdown-menu__item {
  display: flex;
  align-items: center;
  gap: 8px;
  font-family: var(--font-headline);
  font-size: 11px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.08em;
  color: var(--color-outline) !important;
  padding: 8px 16px;
}

.user-menu__popper .el-dropdown-menu__item:hover {
  color: var(--color-primary) !important;
  background-color: color-mix(in srgb, var(--color-primary) 12%, transparent) !important;
}

.user-menu__popper .el-dropdown-menu__item.is-divided {
  border-top: 1px solid var(--color-outline-variant);
}
</style>
