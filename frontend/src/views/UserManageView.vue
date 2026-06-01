<template>
  <div class="user-manage">
    <div class="user-manage__inner">
      <div class="user-manage__header">
        <Label size="md">USER_MANAGEMENT.PANEL</Label>
        <span class="user-manage__count">[{{ total }}]</span>
      </div>

      <div class="user-manage__toolbar">
        <div class="user-manage__search">
          <label class="sr-only" for="user-search">Search users</label>
          <input
            id="user-search"
            v-model="searchQuery"
            type="search"
            placeholder="FILTER_USERS..."
            class="user-manage__search-input"
            autocomplete="off"
            autocorrect="off"
            spellcheck="false"
          />
        </div>
      </div>

      <div class="user-manage__table-wrap">
        <el-table
          :data="filteredUsers"
          style="width: 100%"
          :border="true"
          stripe
          size="default"
          v-loading="loading"
        >
          <el-table-column type="index" label="#" width="50" />
          <el-table-column prop="username" label="USERNAME" min-width="120">
            <template #default="{ row }">
              <span class="user-manage__username">{{ row.username }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="email" label="EMAIL" min-width="180" />
          <el-table-column prop="role" label="ROLE" width="100">
            <template #default="{ row }">
              <span :class="['user-manage__role', `user-manage__role--${row.role}`]">
                {{ row.role?.toUpperCase() || 'USER' }}
              </span>
            </template>
          </el-table-column>
          <el-table-column prop="createdAt" label="CREATED" width="140">
            <template #default="{ row }">
              {{ formatDate(row.createdAt) }}
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div class="user-manage__pagination">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50]"
          :total="total"
          layout="total, sizes, prev, pager, next"
          small
          @size-change="handleSizeChange"
          @current-change="handlePageChange"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { getUsersApi } from '@/api/user'
import Label from '@/components/atoms/Label.vue'
import { ElMessage } from 'element-plus'

const loading = ref(false)
const users = ref([])
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(10)
const searchQuery = ref('')

const filteredUsers = computed(() => {
  const q = searchQuery.value.trim().toLowerCase()
  if (!q) return users.value
  return users.value.filter((u) => {
    const hay = `${u.username} ${u.email}`.toLowerCase()
    return hay.includes(q)
  })
})

function formatDate(dateStr) {
  if (!dateStr) return '--'
  try {
    return new Date(dateStr).toLocaleDateString()
  } catch {
    return dateStr
  }
}

async function fetchUsers() {
  loading.value = true
  try {
    const { data } = await getUsersApi({ page: currentPage.value, pageSize: pageSize.value })
    users.value = data.users || data.data || []
    total.value = data.total || 0
  } catch (error) {
    const msg = error.response?.data?.message || 'Failed to fetch users'
    ElMessage.error(msg)
  } finally {
    loading.value = false
  }
}

function handlePageChange(page) {
  currentPage.value = page
  fetchUsers()
}

function handleSizeChange(size) {
  pageSize.value = size
  currentPage.value = 1
  fetchUsers()
}

onMounted(fetchUsers)
</script>

<style scoped>
.user-manage {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 16px;
  min-height: 100%;
}

@media (min-width: 768px) {
  .user-manage {
    padding: 24px;
  }
}

.user-manage__inner {
  width: 100%;
  max-width: 960px;
  border-radius: 4px;
  border: 1px solid var(--color-outline-variant);
  overflow: hidden;
  background-color: var(--color-surface-container-low);
}

.user-manage__header {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 8px;
  border-bottom: 1px solid var(--color-outline-variant);
  padding: 12px 16px;
}

@media (min-width: 768px) {
  .user-manage__header {
    padding: 12px 24px;
  }
}

.user-manage__count {
  font-family: var(--font-body);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  opacity: 0.72;
}

.user-manage__toolbar {
  border-bottom: 1px solid var(--color-outline-variant);
  padding: 12px 16px;
}

@media (min-width: 768px) {
  .user-manage__toolbar {
    padding: 12px 24px;
  }
}

.user-manage__search-input {
  width: 100%;
  max-width: 320px;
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

.user-manage__search-input::placeholder {
  color: var(--color-outline);
  text-transform: uppercase;
  letter-spacing: 0.12em;
}

.user-manage__search-input:focus {
  border-color: var(--color-outline);
}

.user-manage__table-wrap {
  padding: 0;
}

.user-manage__username {
  font-family: var(--font-headline);
  font-weight: 600;
  letter-spacing: 0.06em;
}

.user-manage__role {
  font-family: var(--font-headline);
  font-size: 10px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.12em;
  border-radius: 2px;
  padding: 2px 8px;
}

.user-manage__role--admin {
  color: var(--color-primary);
  background-color: color-mix(in srgb, var(--color-primary) 12%, transparent);
  border: 1px solid var(--color-primary);
}

.user-manage__role--user {
  color: var(--color-outline);
  background-color: var(--color-surface-container);
  border: 1px solid var(--color-outline-variant);
}

.user-manage__pagination {
  display: flex;
  justify-content: flex-end;
  border-top: 1px solid var(--color-outline-variant);
  padding: 12px 16px;
}

@media (min-width: 768px) {
  .user-manage__pagination {
    padding: 12px 24px;
  }
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border-width: 0;
}
</style>
