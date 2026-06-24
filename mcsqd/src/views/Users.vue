<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { userApi } from '../api/users'
import { useUserStore } from '../stores/user'

const userStore = useUserStore()

// ========== 字典映射 ==========
const ROLE_MAP = {
  ADMIN:  { label: '管理员', type: 'danger' },
  AGENT:  { label: '客服',   type: 'warning' },
  VIEWER: { label: '观察员', type: 'info' },
}
const roleLabel = (r) => ROLE_MAP[r]?.label || r
const roleType  = (r) => ROLE_MAP[r]?.type  || 'info'

// ========== 列表 ==========
const loading = ref(false)
const list = ref([])
const page = reactive({ page: 1, size: 10, total: 0 })
const filter = reactive({ role: '', keyword: '', enabled: '' })

function buildParams() {
  const params = {
    page: page.page - 1,
    size: page.size,
  }
  if (filter.role) params.role = filter.role
  if (filter.keyword?.trim()) params.keyword = filter.keyword.trim()
  if (filter.enabled !== '') params.enabled = filter.enabled
  return params
}

async function fetchList() {
  loading.value = true
  try {
    const data = await userApi.pageQuery(buildParams())
    list.value = data.content || []
    page.total = data.totalElements || 0
  } catch {
    list.value = []
    page.total = 0
  } finally {
    loading.value = false
  }
}

function resetFilter() {
  filter.role = ''
  filter.keyword = ''
  filter.enabled = ''
  page.page = 1
  fetchList()
}

const onPageChange = (p) => { page.page = p; fetchList() }
const onSizeChange = (s) => { page.size = s; page.page = 1; fetchList() }

// ========== 创建/编辑弹窗 ==========
const dialogVisible = ref(false)
const dialogTitle = ref('新建用户')
const formRef = ref()
const formLoading = ref(false)
const form = reactive({
  id: null,
  username: '',
  password: '',
  role: 'AGENT',
})
const isEdit = ref(false)

const formRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
  role: [{ required: true, message: '请选择角色', trigger: 'change' }],
}

function openCreate() {
  isEdit.value = false
  dialogTitle.value = '新建用户'
  form.id = null
  form.username = ''
  form.password = ''
  form.role = 'AGENT'
  dialogVisible.value = true
}

function openEdit(row) {
  isEdit.value = true
  dialogTitle.value = '编辑用户'
  form.id = row.id
  form.username = row.username
  form.password = ''
  form.role = row.role
  dialogVisible.value = true
}

async function submitForm() {
  if (!formRef.value) return
  try { await formRef.value.validate() } catch { return }

  formLoading.value = true
  try {
    if (isEdit.value) {
      await userApi.update(form.id, { role: form.role })
      ElMessage.success('更新成功')
    } else {
      await userApi.create({ username: form.username, password: form.password, role: form.role })
      ElMessage.success('创建成功')
    }
    dialogVisible.value = false
    fetchList()
  } catch {
    // 拦截器已弹错
  } finally {
    formLoading.value = false
  }
}

// ========== 操作 ==========
async function handleToggleStatus(row) {
  const newStatus = !row.enabled
  const action = newStatus ? '启用' : '禁用'
  try {
    await ElMessageBox.confirm(`确定${action}用户 "${row.username}" 吗?`, '确认', { type: 'warning' })
  } catch { return }

  try {
    await userApi.toggleStatus(row.id, newStatus)
    ElMessage.success(`已${action}`)
    fetchList()
  } catch {}
}

async function handleResetPassword(row) {
  try {
    const { value } = await ElMessageBox.prompt('请输入新密码', '重置密码', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      inputPattern: /.{6,}/,
      inputErrorMessage: '密码至少6位',
    })
    await userApi.resetPassword(row.id, value)
    ElMessage.success('密码已重置')
  } catch {}
}

async function handleDelete(row) {
  if (row.username === userStore.username) {
    ElMessage.warning('不能删除自己')
    return
  }
  try {
    await ElMessageBox.confirm(`确定删除用户 "${row.username}" 吗?`, '确认', { type: 'danger' })
  } catch { return }

  try {
    await userApi.delete(row.id)
    ElMessage.success('已删除')
    fetchList()
  } catch {}
}

onMounted(fetchList)
</script>

<template>
  <div class="page-wrapper">
    <div class="page-card">
      <div class="page-header">
        <h2 class="page-title">用户管理</h2>
        <el-button type="primary" plain @click="openCreate">+ 新建用户</el-button>
      </div>

      <!-- 筛选栏 -->
      <el-form :inline="true" class="filter-form" @submit.prevent="fetchList">
        <el-form-item label="角色">
          <el-select v-model="filter.role" placeholder="全部" clearable style="width: 130px">
            <el-option v-for="(v, k) in ROLE_MAP" :key="k" :label="v.label" :value="k" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filter.enabled" placeholder="全部" clearable style="width: 100px">
            <el-option label="启用" :value="true" />
            <el-option label="禁用" :value="false" />
          </el-select>
        </el-form-item>
        <el-form-item label="搜索">
          <el-input v-model="filter.keyword" placeholder="按用户名搜索" clearable style="width: 180px" @keyup.enter="fetchList" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="fetchList">查询</el-button>
          <el-button @click="resetFilter">重置</el-button>
        </el-form-item>
      </el-form>

      <!-- 表格 -->
      <el-table :data="list" v-loading="loading" stripe border style="width: 100%">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="username" label="用户名" min-width="120" />
        <el-table-column label="角色" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="roleType(row.role)" effect="dark">{{ roleLabel(row.role) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="row.enabled ? 'success' : 'danger'" effect="plain">
              {{ row.enabled ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="280" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link :type="row.enabled ? 'warning' : 'success'" @click="handleToggleStatus(row)">
              {{ row.enabled ? '禁用' : '启用' }}
            </el-button>
            <el-button link type="primary" @click="handleResetPassword(row)">重置密码</el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
      <div class="pagination-bar">
        <el-pagination
          v-model:current-page="page.page"
          :page-size="page.size"
          :total="page.total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          background
          @current-change="onPageChange"
          @size-change="onSizeChange"
        />
      </div>
    </div>

    <!-- 新建/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="460px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="80px">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" :disabled="isEdit" placeholder="请输入用户名" />
        </el-form-item>
        <el-form-item v-if="!isEdit" label="密码" prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="至少6位" />
        </el-form-item>
        <el-form-item label="角色" prop="role">
          <el-select v-model="form.role" style="width: 100%">
            <el-option v-for="(v, k) in ROLE_MAP" :key="k" :label="v.label" :value="k" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="formLoading" @click="submitForm">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}
.page-header .page-title { margin: 0; }
.filter-form {
  padding: 16px;
  margin-bottom: 16px;
  background: #fafbfc;
  border: 1px solid #ebeef5;
  border-radius: 6px;
}
.pagination-bar {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
