<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ticketApi } from '../api/tickets'
import { userApi } from '../api/users'
import { useUserStore } from '../stores/user'
import { useChatStore } from '../stores/chat'
import ChatPanel from '../components/ChatPanel.vue'

const userStore = useUserStore()
const chatStore = useChatStore()

// ========== 字典映射 ==========
const STATUS_MAP = {
  NEW:       { label: '新建',     type: 'info' },
  PROCESSING:{ label: '处理中',   type: 'warning' },
  CLOSED:    { label: '已关闭',   type: 'success' },
}
const PRIORITY_MAP = {
  LOW:    { label: '低', type: 'info' },
  MEDIUM: { label: '中', type: 'warning' },
  HIGH:   { label: '高', type: 'danger' },
}
const statusLabel   = (s) => STATUS_MAP[s]?.label   || s
const statusType    = (s) => STATUS_MAP[s]?.type     || 'info'
const priorityLabel = (p) => PRIORITY_MAP[p]?.label  || p
const priorityType  = (p) => PRIORITY_MAP[p]?.type    || 'info'

// ========== 列表状态 ==========
const loading = ref(false)
const list = ref([])
const page = reactive({ page: 1, size: 10, total: 0 })
const filter = reactive({ status: '', priority: '', keyword: '', dateRange: [] })

function buildParams() {
  const params = { page: page.page - 1, size: page.size, sort: 'createdAt,desc' }
  if (filter.status)   params.status = filter.status
  if (filter.priority) params.priority = filter.priority
  if (filter.keyword?.trim()) params.keyword = filter.keyword.trim()
  if (filter.dateRange?.length === 2) {
    params.createdAfter  = filter.dateRange[0]
    params.createdBefore = filter.dateRange[1]
  }
  return params
}

async function fetchList() {
  loading.value = true
  try {
    const data = await ticketApi.pageQuery(buildParams())
    list.value = data.content || []
    page.total = data.totalElements || 0
  } catch { list.value = []; page.total = 0 }
  finally { loading.value = false }
}

function resetFilter() {
  Object.assign(filter, { status: '', priority: '', keyword: '', dateRange: [] })
  page.page = 1
  fetchList()
}

const onPageChange = (p) => { page.page = p; fetchList() }
const onSizeChange = (s) => { page.size = s; page.page = 1; fetchList() }

function formatTime(t) {
  if (!t) return '-'
  const d = new Date(t)
  if (isNaN(d.getTime())) return t
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

// ========== 详情抽屉 ==========
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref(null)
const actionLoading = ref(false)

// 评论/标签/附件
const comments = ref([])
const attachments = ref([])
const allTags = ref([])
const currentTagNames = ref([])

// 客服列表(分配用)
const agentList = ref([])

async function openDetail(id) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    const data = await ticketApi.getDetail(id)
    detail.value = data
    // 加载评论/附件/标签
    loadComments(id)
    loadAttachments(id)
    loadTags(id)
    loadAgentList()
  } catch { detailVisible.value = false }
  finally { detailLoading.value = false }
}

async function loadComments(id) {
  try { comments.value = await ticketApi.getComments(id) } catch { comments.value = [] }
}

async function loadAttachments(id) {
  try { attachments.value = await ticketApi.getAttachments(id) } catch { attachments.value = [] }
}

async function loadTags(id) {
  try {
    allTags.value = await ticketApi.listTags()
    const t = detail.value?.ticket
    currentTagNames.value = t?.tags?.map(tag => tag.name) || []
  } catch { allTags.value = []; currentTagNames.value = [] }
}

async function loadAgentList() {
  try {
    const data = await userApi.pageQuery({ page: 0, size: 100, role: 'AGENT' })
    agentList.value = data.content || []
  } catch { agentList.value = [] }
}

// 状态变更
async function changeStatus(newStatus) {
  if (!detail.value?.ticket) return
  const id = detail.value.ticket.id
  try {
    await ElMessageBox.confirm(
      `确定将工单 #${id} 的状态改为"${statusLabel(newStatus)}"吗?`,
      '状态变更确认',
      { type: 'warning', confirmButtonText: '确定', cancelButtonText: '取消' }
    )
  } catch { return }

  actionLoading.value = true
  try {
    const updated = await ticketApi.updateStatus(id, newStatus)
    detail.value = { ...detail.value, ticket: { ...detail.value.ticket, ...updated } }
    ElMessage.success(`已变更为"${statusLabel(newStatus)}"`)
    fetchList()
    if (newStatus === 'CLOSED') setTimeout(() => { detailVisible.value = false }, 800)
  } catch {} finally { actionLoading.value = false }
}

const allowedActions = computed(() => {
  const s = detail.value?.ticket?.status
  if (s === 'NEW') return [
    { key: 'PROCESSING', label: '▶ 开始处理', type: 'primary' },
    { key: 'CLOSED',     label: '关闭工单',   type: 'danger', plain: true },
  ]
  if (s === 'PROCESSING') return [{ key: 'CLOSED', label: '✓ 标记解决', type: 'success' }]
  return []
})

const defaultChatTo = computed(() => {
  const t = detail.value?.ticket
  if (!t) return ''
  if (t.assigneeId && t.assigneeId !== userStore.username) return `user${t.assigneeId}`
  return ''
})

// AI 自动回复
const aiAutoReplyLoading = ref(false)
const aiAutoReplyEnabled = computed({
  get: () => detail.value?.ticket?.aiAutoReply || false,
  set: (val) => { if (detail.value?.ticket) detail.value.ticket.aiAutoReply = val }
})

async function toggleAiAutoReply(enabled) {
  if (!detail.value?.ticket) return
  const id = detail.value.ticket.id
  aiAutoReplyLoading.value = true
  try {
    const updated = await ticketApi.toggleAiAutoReply(id, enabled)
    detail.value = { ...detail.value, ticket: { ...detail.value.ticket, ...updated } }
    ElMessage.success(enabled ? '已开启 AI 自动回复' : '已关闭 AI 自动回复')
  } catch { aiAutoReplyEnabled.value = !enabled }
  finally { aiAutoReplyLoading.value = false }
}

function onHumanTakeover() {
  if (detail.value?.ticket?.aiAutoReply) toggleAiAutoReply(false)
}

// ===== 分配工单 =====
const assignLoading = ref(false)
async function handleAssign(assigneeId) {
  if (!detail.value?.ticket || !assigneeId) return
  assignLoading.value = true
  try {
    const updated = await ticketApi.assign(detail.value.ticket.id, assigneeId)
    detail.value = { ...detail.value, ticket: { ...detail.value.ticket, ...updated } }
    ElMessage.success('已分配')
    fetchList()
  } catch {} finally { assignLoading.value = false }
}

// ===== 评论 =====
const commentContent = ref('')
const commentType = ref('INTERNAL')
const commentLoading = ref(false)

async function submitComment() {
  if (!detail.value?.ticket || !commentContent.value.trim()) return
  commentLoading.value = true
  try {
    const c = await ticketApi.addComment(detail.value.ticket.id, {
      content: commentContent.value.trim(),
      type: commentType.value,
    })
    comments.value.push(c)
    commentContent.value = ''
    ElMessage.success('评论已添加')
  } catch {} finally { commentLoading.value = false }
}

// ===== 标签 =====
const tagLoading = ref(false)
const tagInputVisible = ref(false)
const tagInputValue = ref('')

async function handleTagChange() {
  if (!detail.value?.ticket) return
  tagLoading.value = true
  try {
    const tags = await ticketApi.updateTags(detail.value.ticket.id, currentTagNames.value)
    detail.value = { ...detail.value, ticket: { ...detail.value.ticket, tags } }
    ElMessage.success('标签已更新')
  } catch {} finally { tagLoading.value = false }
}

function addTag() {
  if (tagInputValue.value.trim() && !currentTagNames.value.includes(tagInputValue.value.trim())) {
    currentTagNames.value.push(tagInputValue.value.trim())
    handleTagChange()
  }
  tagInputVisible.value = false
  tagInputValue.value = ''
}

function removeTag(name) {
  currentTagNames.value = currentTagNames.value.filter(t => t !== name)
  handleTagChange()
}

// ===== 附件 =====
const uploadLoading = ref(false)

async function handleUpload(e) {
  const file = e.target.files?.[0] || e.raw
  if (!file || !detail.value?.ticket) return
  uploadLoading.value = true
  try {
    const att = await ticketApi.uploadAttachment(detail.value.ticket.id, file)
    attachments.value.unshift(att)
    ElMessage.success('上传成功')
  } catch {} finally { uploadLoading.value = false }
}

async function handleDeleteAttachment(att) {
  try {
    await ElMessageBox.confirm(`确定删除附件 "${att.fileName}" 吗?`, '确认', { type: 'warning' })
  } catch { return }
  try {
    await ticketApi.deleteAttachment(att.id)
    attachments.value = attachments.value.filter(a => a.id !== att.id)
    ElMessage.success('已删除')
  } catch {}
}

function formatFileSize(bytes) {
  if (!bytes) return '-'
  if (bytes < 1024) return bytes + ' B'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB'
  return (bytes / 1024 / 1024).toFixed(1) + ' MB'
}

function openUrl(url) { window.open(url) }

onMounted(() => {
  fetchList()
  chatStore.fetchUnreadCounts()
})
</script>

<template>
  <div class="page-wrapper">
  <div class="page-card">
    <div class="page-header">
      <h2 class="page-title">工单管理</h2>
      <el-button type="primary" plain>+ 新建工单</el-button>
    </div>

    <!-- 筛选栏 -->
    <el-form :inline="true" class="filter-form" @submit.prevent="fetchList">
      <el-form-item label="状态">
        <el-select v-model="filter.status" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="(v, k) in STATUS_MAP" :key="k" :label="v.label" :value="k" />
        </el-select>
      </el-form-item>
      <el-form-item label="优先级">
        <el-select v-model="filter.priority" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="(v, k) in PRIORITY_MAP" :key="k" :label="v.label" :value="k" />
        </el-select>
      </el-form-item>
      <el-form-item label="创建时间">
        <el-date-picker v-model="filter.dateRange" type="datetimerange" range-separator="至"
          start-placeholder="开始" end-placeholder="结束" format="YYYY-MM-DD HH:mm"
          value-format="YYYY-MM-DDTHH:mm:ss" style="width: 360px" />
      </el-form-item>
      <el-form-item label="搜索">
        <el-input v-model="filter.keyword" placeholder="按标题模糊搜索" clearable style="width: 200px" @keyup.enter="fetchList" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="fetchList">查询</el-button>
        <el-button @click="resetFilter">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- 表格 -->
    <el-table :data="list" v-loading="loading" stripe border highlight-current-row style="width: 100%"
      :empty-text="page.total === 0 && !loading ? '暂无工单' : '加载中...'"
      @row-click="(row) => openDetail(row.id)">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip>
        <template #default="{ row }">
          <span>{{ row.title }}</span>
          <el-badge v-if="chatStore.unreadCounts[row.id]" :value="chatStore.unreadCounts[row.id]" :max="99" style="margin-left: 6px" />
        </template>
      </el-table-column>
      <el-table-column label="标签" width="160">
        <template #default="{ row }">
          <el-tag v-for="tag in (row.tags || []).slice(0, 2)" :key="tag.id" size="small" style="margin-right:4px">{{ tag.name }}</el-tag>
          <span v-if="(row.tags || []).length > 2" class="text-muted">+{{ row.tags.length - 2 }}</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" effect="dark">{{ statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="优先级" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="priorityType(row.priority)" effect="plain">{{ priorityLabel(row.priority) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="处理人" width="100" align="center">
        <template #default="{ row }">
          <span v-if="row.assigneeId">#{{ row.assigneeId }}</span>
          <span v-else class="text-muted">未指派</span>
        </template>
      </el-table-column>
      <el-table-column label="创建时间" width="170" align="center">
        <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="80" align="center" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click.stop="openDetail(row.id)">查看</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination-bar">
      <el-pagination v-model:current-page="page.page" :page-size="page.size" :total="page.total"
        :page-sizes="[10, 20, 50, 100]" layout="total, sizes, prev, pager, next, jumper"
        background @current-change="onPageChange" @size-change="onSizeChange" />
    </div>
  </div>

  <!-- 详情抽屉 -->
  <el-drawer v-model="detailVisible" title="工单详情" direction="rtl" size="60%" :destroy-on-close="false">
    <div v-loading="detailLoading" class="detail-body">
      <template v-if="detail?.ticket">
        <el-descriptions title="基础信息" :column="2" border>
          <el-descriptions-item label="工单 ID">#{{ detail.ticket.id }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="statusType(detail.ticket.status)" effect="dark">{{ statusLabel(detail.ticket.status) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="优先级">
            <el-tag :type="priorityType(detail.ticket.priority)" effect="plain">{{ priorityLabel(detail.ticket.priority) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="处理人">
            <span v-if="detail.ticket.assigneeId">#{{ detail.ticket.assigneeId }}</span>
            <span v-else class="text-muted">未指派</span>
          </el-descriptions-item>
          <el-descriptions-item label="创建人">#{{ detail.ticket.creatorId || '-' }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ formatTime(detail.ticket.createdAt) }}</el-descriptions-item>
          <el-descriptions-item label="标题" :span="2">{{ detail.ticket.title }}</el-descriptions-item>
          <el-descriptions-item label="描述" :span="2">
            <div class="desc-content">{{ detail.ticket.description || '(无)' }}</div>
          </el-descriptions-item>
        </el-descriptions>

        <!-- 标签 -->
        <div class="section-title">标签</div>
        <div class="tag-bar">
          <el-tag v-for="name in currentTagNames" :key="name" closable size="large"
            style="margin-right: 6px" @close="removeTag(name)">{{ name }}</el-tag>
          <el-input v-if="tagInputVisible" v-model="tagInputValue" size="small" style="width: 120px"
            @keyup.enter="addTag" @blur="addTag" />
          <el-button v-else size="small" @click="tagInputVisible = true">+ 添加</el-button>
        </div>

        <!-- 分配 -->
        <div class="section-title">分配工单</div>
        <div class="assign-bar">
          <el-select :model-value="detail.ticket.assigneeId" placeholder="选择客服" clearable
            style="width: 200px" @change="handleAssign">
            <el-option v-for="a in agentList" :key="a.id" :label="a.username" :value="a.id" />
          </el-select>
          <span class="text-muted" style="margin-left: 8px">选择客服后自动分配</span>
        </div>

        <!-- AI 自动回复 -->
        <div class="section-title">AI 自动回复</div>
        <div class="ai-auto-reply-bar">
          <el-switch v-model="aiAutoReplyEnabled" :loading="aiAutoReplyLoading"
            active-text="开启" inactive-text="关闭" @change="toggleAiAutoReply" />
          <span class="ai-hint">开启后 AI 自动回复客户消息；人工发消息后自动关闭</span>
        </div>

        <!-- 操作 -->
        <div class="section-title">操作</div>
        <div class="action-bar">
          <template v-if="allowedActions.length">
            <el-button v-for="a in allowedActions" :key="a.key" :type="a.type" :plain="a.plain"
              :loading="actionLoading" @click="changeStatus(a.key)">{{ a.label }}</el-button>
          </template>
          <el-tag v-else type="success" effect="plain">工单已关闭</el-tag>
        </div>

        <!-- 附件 -->
        <div class="section-title">附件</div>
        <div class="attachment-bar">
          <el-upload :show-file-list="false" :before-upload="() => false" @change="handleUpload" accept="*/*">
            <el-button size="small" type="primary" :loading="uploadLoading">上传文件</el-button>
          </el-upload>
        </div>
        <el-table v-if="attachments.length" :data="attachments" size="small" style="margin-top: 8px">
          <el-table-column prop="fileName" label="文件名" min-width="200" show-overflow-tooltip />
          <el-table-column label="大小" width="100" align="center">
            <template #default="{ row }">{{ formatFileSize(row.fileSize) }}</template>
          </el-table-column>
          <el-table-column label="上传时间" width="160" align="center">
            <template #default="{ row }">{{ formatTime(row.uploadedAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="130" align="center">
            <template #default="{ row }">
              <el-button link type="primary" @click="openUrl('/api' + row.url)">下载</el-button>
              <el-button link type="danger" @click="handleDeleteAttachment(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-else description="暂无附件" :image-size="40" />

        <!-- 内部评论 -->
        <div class="section-title">内部备注</div>
        <div class="comment-input">
          <el-input v-model="commentContent" type="textarea" :rows="2" placeholder="添加内部备注(客户不可见)..." />
          <div class="comment-input-footer">
            <el-select v-model="commentType" size="small" style="width: 120px">
              <el-option label="内部备注" value="INTERNAL" />
              <el-option label="公开评论" value="PUBLIC" />
            </el-select>
            <el-button type="primary" size="small" :loading="commentLoading" :disabled="!commentContent.trim()" @click="submitComment">发送</el-button>
          </div>
        </div>
        <div v-if="comments.length" class="comment-list">
          <div v-for="c in comments" :key="c.id" class="comment-item">
            <div class="comment-header">
              <span class="comment-author">{{ c.authorName }}</span>
              <el-tag v-if="c.type === 'INTERNAL'" size="small" type="warning">内部</el-tag>
              <el-tag v-else size="small" type="success">公开</el-tag>
              <span class="comment-time">{{ formatTime(c.createdAt) }}</span>
            </div>
            <div class="comment-content">{{ c.content }}</div>
          </div>
        </div>
        <el-empty v-else description="暂无评论" :image-size="40" />

        <!-- 实时对话 -->
        <div class="section-title">实时对话</div>
        <ChatPanel :ticket-id="detail.ticket.id" :default-to="defaultChatTo"
          :ai-auto-reply="detail.ticket.aiAutoReply || false" @human-takeover="onHumanTakeover" />
      </template>
    </div>
  </el-drawer>
  </div>
</template>

<style scoped>
.page-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 8px; }
.page-header .page-title { margin: 0; }
.filter-form { padding: 16px; margin-bottom: 16px; background: #fafbfc; border: 1px solid #ebeef5; border-radius: 6px; }
.pagination-bar { display: flex; justify-content: flex-end; margin-top: 16px; }
.text-muted { color: #a3acbd; font-size: 12px; }
.detail-body { padding: 0 8px; }
.section-title { margin: 24px 0 12px; font-size: 14px; font-weight: 600; color: #1f2937; }
.desc-content { white-space: pre-wrap; word-break: break-word; color: #4b5563; line-height: 1.6; }
.action-bar { display: flex; gap: 12px; align-items: center; }
.ai-auto-reply-bar { display: flex; align-items: center; gap: 12px; }
.ai-hint { font-size: 12px; color: #909399; }
.tag-bar { display: flex; flex-wrap: wrap; align-items: center; gap: 4px; }
.assign-bar { display: flex; align-items: center; }
.attachment-bar { margin-bottom: 8px; }
.comment-input { margin-bottom: 12px; }
.comment-input-footer { display: flex; justify-content: space-between; align-items: center; margin-top: 8px; }
.comment-list { max-height: 300px; overflow-y: auto; }
.comment-item { padding: 10px 0; border-bottom: 1px solid #f0f0f0; }
.comment-item:last-child { border-bottom: none; }
.comment-header { display: flex; align-items: center; gap: 8px; margin-bottom: 4px; }
.comment-author { font-weight: 600; font-size: 13px; color: #303133; }
.comment-time { font-size: 12px; color: #909399; }
.comment-content { font-size: 13px; color: #4b5563; line-height: 1.5; white-space: pre-wrap; }
</style>
