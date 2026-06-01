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

      <!-- Horizontally scrollable table area -->
      <div class="user-manage__table-wrap">
        <div class="user-manage__table-scroll" v-loading="loading">
          <table class="user-manage__table">
            <thead>
              <tr>
                <th class="user-manage__th user-manage__th--num">#</th>
                <th class="user-manage__th">USERNAME</th>
                <th class="user-manage__th">NAME</th>
                <th class="user-manage__th">EMAIL</th>
                <th class="user-manage__th">PHONE</th>
                <th class="user-manage__th">GENDER</th>
                <th class="user-manage__th">AGE</th>
                <th class="user-manage__th">ADDRESS</th>
                <th class="user-manage__th">ROLE</th>
                <th class="user-manage__th">STATUS</th>
                <th class="user-manage__th user-manage__th--act">ACTIONS</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(row, idx) in filteredUsers" :key="row.id" class="user-manage__row">
                <td class="user-manage__td user-manage__td--num">{{ (currentPage - 1) * pageSize + idx + 1 }}</td>
                <td class="user-manage__td">
                  <span v-if="editingId !== row.id" class="user-manage__username">{{ row.username }}</span>
                  <input v-else v-model="editForm.username" class="user-manage__edit-input" />
                </td>
                <td class="user-manage__td">
                  <span v-if="editingId !== row.id">{{ row.name || '--' }}</span>
                  <input v-else v-model="editForm.name" class="user-manage__edit-input" />
                </td>
                <td class="user-manage__td">
                  <span v-if="editingId !== row.id" class="user-manage__email">{{ row.email }}</span>
                  <input v-else v-model="editForm.email" class="user-manage__edit-input" />
                </td>
                <td class="user-manage__td">
                  <span v-if="editingId !== row.id">{{ row.phone || '--' }}</span>
                  <input v-else v-model="editForm.phone" class="user-manage__edit-input" />
                </td>
                <td class="user-manage__td">
                  <span v-if="editingId !== row.id">{{ row.gender || '--' }}</span>
                  <select v-else v-model="editForm.gender" class="user-manage__edit-select">
                    <option value="">--</option>
                    <option value="male">male</option>
                    <option value="female">female</option>
                    <option value="other">other</option>
                  </select>
                </td>
                <td class="user-manage__td">
                  <span v-if="editingId !== row.id">{{ row.age || '--' }}</span>
                  <input v-else v-model.number="editForm.age" type="number" class="user-manage__edit-input user-manage__edit-input--sm" />
                </td>
                <td class="user-manage__td">
                  <span v-if="editingId !== row.id">{{ row.address || '--' }}</span>
                  <input v-else v-model="editForm.address" class="user-manage__edit-input" />
                </td>
                <td class="user-manage__td">
                  <span v-if="editingId !== row.id" :class="['user-manage__role', `user-manage__role--${row.role}`]">
                    {{ row.role?.toUpperCase() || 'USER' }}
                  </span>
                  <select v-else v-model="editForm.role" class="user-manage__edit-select">
                    <option value="user">USER</option>
                    <option value="admin">ADMIN</option>
                  </select>
                </td>
                <td class="user-manage__td">
                  <span v-if="editingId !== row.id" :class="['user-manage__status', `user-manage__status--${row.status}`]">
                    {{ row.status === 1 ? 'ACTIVE' : 'BANNED' }}
                  </span>
                  <select v-else v-model="editForm.status" class="user-manage__edit-select">
                    <option :value="1">ACTIVE</option>
                    <option :value="0">BANNED</option>
                  </select>
                </td>
                <td class="user-manage__td user-manage__td--act">
                  <template v-if="editingId === row.id">
                    <button class="user-manage__action-btn user-manage__action-btn--save" @click="handleSave(row)">SAVE</button>
                    <button class="user-manage__action-btn user-manage__action-btn--cancel" @click="cancelEdit">CANCEL</button>
                  </template>
                  <template v-else>
                    <button class="user-manage__action-btn" @click="startEdit(row)">EDIT</button>
                    <button class="user-manage__action-btn user-manage__action-btn--reset" @click="handleReset(row)">RESET</button>
                  </template>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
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
import { ref, computed, onMounted, reactive } from 'vue'
import { getUsersApi, updateUserApi, updateUserInfoApi, resetPasswordApi } from '@/api/user'
import Label from '@/components/atoms/Label.vue'
import { ElMessage } from 'element-plus'

const loading = ref(false)
const users = ref([])
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(10)
const searchQuery = ref('')
const editingId = ref(null)
const editForm = reactive({
  username: '', email: '', name: '', phone: '',
  gender: '', age: null, address: '', role: '', status: 1,
})

const filteredUsers = computed(() => {
  const q = searchQuery.value.trim().toLowerCase()
  if (!q) return users.value
  return users.value.filter((u) => {
    const hay = `${u.username} ${u.email} ${u.name || ''} ${u.phone || ''} ${u.address || ''}`.toLowerCase()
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
    users.value = data.records || data.users || data.data || []
    total.value = data.total || 0
  } catch (error) {
    const msg = error.response?.data?.message || 'Failed to fetch users'
    ElMessage.error(msg)
  } finally {
    loading.value = false
  }
}

function startEdit(row) {
  editingId.value = row.id
  editForm.username = row.username
  editForm.email = row.email
  editForm.name = row.name || ''
  editForm.phone = row.phone || ''
  editForm.gender = row.gender || ''
  editForm.age = row.age || null
  editForm.address = row.address || ''
  editForm.role = row.role || 'user'
  editForm.status = row.status ?? 1
}

function cancelEdit() {
  editingId.value = null
}

async function handleSave(row) {
  try {
    // Update tb_user fields
    await updateUserApi(row.id, {
      username: editForm.username,
      email: editForm.email,
      role: editForm.role,
      status: editForm.status,
    })
    // Update tb_user_info fields
    await updateUserInfoApi(row.id, {
      name: editForm.name,
      phone: editForm.phone,
      gender: editForm.gender,
      age: editForm.age,
      address: editForm.address,
    })
    ElMessage.success('更新成功')
    editingId.value = null
    await fetchUsers()
  } catch (e) {
    const msg = e.response?.data?.message || '更新失败'
    ElMessage.error(msg)
  }
}

async function handleReset(row) {
  try {
    await resetPasswordApi(row.id)
    ElMessage.success(`密码已重置为12345678 (${row.username})`)
  } catch (e) {
    ElMessage.error('重置失败')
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
  align-items: flex-start;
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
  max-width: 1200px;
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

/* Horizontally scrollable table */
.user-manage__table-wrap {
  padding: 0;
}

.user-manage__table-scroll {
  overflow-x: auto;
  min-height: 200px;
}

.user-manage__table {
  width: 100%;
  min-width: 1100px; /* forces horizontal scroll on small screens */
  border-collapse: collapse;
  text-align: left;
  font-size: 13px;
}

.user-manage__table thead {
  position: sticky;
  top: 0;
  z-index: 1;
}

.user-manage__th {
  padding: 10px 8px;
  font-family: var(--font-headline);
  font-size: 11px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.12em;
  color: var(--color-outline);
  border-bottom: 1px solid var(--color-outline-variant);
  background-color: var(--color-surface-container);
  white-space: nowrap;
}

.user-manage__th--num { width: 40px; text-align: center; }
.user-manage__th--act { width: 140px; }

.user-manage__row {
  transition: background-color 0.15s;
}

.user-manage__row:hover {
  background-color: color-mix(in srgb, var(--color-surface-container-high) 55%, transparent);
}

.user-manage__td {
  padding: 8px;
  border-bottom: 1px solid var(--color-outline-variant);
  font-family: var(--font-body);
  color: var(--color-on-surface);
  white-space: nowrap;
}

.user-manage__td--num {
  text-align: center;
  font-variant-numeric: tabular-nums;
  color: var(--color-outline);
}

.user-manage__td--act {
  white-space: nowrap;
}

.user-manage__username {
  font-family: var(--font-headline);
  font-weight: 600;
  letter-spacing: 0.06em;
}

.user-manage__email {
  opacity: 0.85;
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

.user-manage__status {
  font-family: var(--font-headline);
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0.1em;
  border-radius: 2px;
  padding: 2px 8px;
}

.user-manage__status--1 {
  color: #4caf50;
  background-color: color-mix(in srgb, #4caf50 10%, transparent);
  border: 1px solid #4caf50;
}

.user-manage__status--0 {
  color: var(--color-error);
  background-color: color-mix(in srgb, var(--color-error) 10%, transparent);
  border: 1px solid var(--color-error);
}

/* Inline edit inputs */
.user-manage__edit-input {
  width: 100%;
  min-width: 80px;
  border-radius: 2px;
  border: 1px solid var(--color-primary);
  padding: 4px 8px;
  background-color: var(--color-surface-container-lowest);
  font-family: var(--font-body);
  font-size: 13px;
  color: var(--color-on-surface);
  outline: none;
}

.user-manage__edit-input--sm {
  min-width: 50px;
  width: 60px;
}

.user-manage__edit-select {
  width: 100%;
  min-width: 80px;
  border-radius: 2px;
  border: 1px solid var(--color-primary);
  padding: 4px 8px;
  background-color: var(--color-surface-container-lowest);
  font-family: var(--font-body);
  font-size: 13px;
  color: var(--color-on-surface);
  outline: none;
}

/* Action buttons */
.user-manage__action-btn {
  border-radius: 2px;
  border: 1px solid var(--color-outline-variant);
  padding: 3px 10px;
  background: transparent;
  font-family: var(--font-headline);
  font-size: 10px;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.1em;
  color: var(--color-outline);
  cursor: pointer;
  transition: border-color 0.15s, color 0.15s;
  margin-right: 4px;
}

.user-manage__action-btn:hover {
  border-color: var(--color-primary);
  color: var(--color-primary);
}

.user-manage__action-btn--save {
  border-color: #4caf50;
  color: #4caf50;
}

.user-manage__action-btn--save:hover {
  background-color: color-mix(in srgb, #4caf50 10%, transparent);
}

.user-manage__action-btn--cancel {
  border-color: var(--color-error);
  color: var(--color-error);
}

.user-manage__action-btn--cancel:hover {
  background-color: color-mix(in srgb, var(--color-error) 10%, transparent);
}

.user-manage__action-btn--reset {
  border-color: #ff9800;
  color: #ff9800;
}

.user-manage__action-btn--reset:hover {
  background-color: color-mix(in srgb, #ff9800 10%, transparent);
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
