<script setup>
import { ref, onMounted } from 'vue'
import {
  getAdminTags,
  createTag,
  updateTag,
  deleteTag,
  updateTagStatus,
} from '../services/apiService.js'
import FeedbackDialog from './FeedbackDialog.vue'
import { useDialogFeedback } from '../services/useDialogFeedback.js'

const emit = defineEmits(['back'])

const tags = ref([])
const loading = ref(false)
const notice = ref({ type: 'success', message: '' })
const showModal = ref(false)
const editingTag = ref(null)
const form = ref({
  name: '',
  sortOrder: 0,
  status: 1,
})

const { dialog, showAlert, showConfirm, closeDialog, handleDialogConfirm } = useDialogFeedback()

const setNotice = (message, type = 'success') => {
  notice.value = { message, type }
  window.clearTimeout(setNotice.timer)
  setNotice.timer = window.setTimeout(() => {
    notice.value = { type: 'success', message: '' }
  }, 2800)
}
setNotice.timer = null

const loadTags = async () => {
  loading.value = true
  try {
    tags.value = await getAdminTags()
  } catch (error) {
    showAlert(error.message || '加载标签失败')
  } finally {
    loading.value = false
  }
}

const openModal = (tag = null) => {
  if (tag) {
    editingTag.value = tag
    form.value = {
      name: tag.name,
      sortOrder: tag.sortOrder,
      status: tag.status,
    }
  } else {
    editingTag.value = null
    form.value = {
      name: '',
      sortOrder: 0,
      status: 1,
    }
  }
  showModal.value = true
}

const saveTag = async () => {
  if (!form.value.name.trim()) {
    showAlert('请输入标签名称')
    return
  }
  try {
    if (editingTag.value) {
      await updateTag(editingTag.value.id, form.value)
      setNotice('标签更新成功')
    } else {
      await createTag(form.value)
      setNotice('标签创建成功')
    }
    showModal.value = false
    loadTags()
  } catch (error) {
    showAlert(error.message || '保存失败')
  }
}

const handleDelete = (tag) => {
  showConfirm(`确定要删除标签「${tag.name}」吗？`, async () => {
    try {
      await deleteTag(tag.id)
      setNotice('标签已删除')
      loadTags()
    } catch (error) {
      showAlert(error.message || '删除失败')
    }
  }, { title: '删除标签', tone: 'danger' })
}

const handleToggleStatus = async (tag) => {
  const newStatus = tag.status === 1 ? 0 : 1
  const action = newStatus === 1 ? '启用' : '禁用'
  showConfirm(`确定要${action}标签「${tag.name}」吗？`, async () => {
    try {
      await updateTagStatus(tag.id, newStatus)
      setNotice(`标签已${action}`)
      loadTags()
    } catch (error) {
      showAlert(error.message || '操作失败')
    }
  }, { title: `${action}标签` })
}

const statusLabel = (status) => (status === 1 ? '启用' : '禁用')
const statusClass = (status) =>
  status === 1 ? 'bg-emerald-100 text-emerald-700' : 'bg-rose-100 text-rose-700'

onMounted(() => {
  loadTags()
})
</script>

<template>
  <div class="space-y-6">
    <div class="flex items-center justify-between">
      <div>
        <h2 class="text-2xl font-bold text-gray-800">标签管理</h2>
        <p class="mt-1 text-sm text-gray-500">统一管理商品标签，支持启用/禁用</p>
      </div>
      <div class="flex items-center gap-3">
        <button @click="emit('back')" class="text-sm text-gray-500 hover:text-gray-700">
          ← 返回后台
        </button>
        <button @click="openModal()" class="rounded-lg bg-artisan-500 px-4 py-2 text-sm font-medium text-white hover:bg-artisan-600">
          + 新增标签
        </button>
      </div>
    </div>

    <div v-if="notice.message" :class="['rounded-xl border px-4 py-3 text-sm', notice.type === 'success' ? 'border-emerald-200 bg-emerald-50 text-emerald-700' : 'border-rose-200 bg-rose-50 text-rose-700']">
      {{ notice.message }}
    </div>

    <div class="grid grid-cols-2 md:grid-cols-4 lg:grid-cols-6 gap-4">
      <div v-for="tag in tags" :key="tag.id" 
           class="rounded-xl border border-gray-100 bg-white p-4 shadow-sm hover:shadow-md transition-shadow">
        <div class="flex items-center justify-between mb-2">
          <span class="font-medium text-gray-800">#{{ tag.name }}</span>
          <span :class="['rounded-full px-2 py-0.5 text-xs font-medium', statusClass(tag.status)]">
            {{ statusLabel(tag.status) }}
          </span>
        </div>
        <div class="text-xs text-gray-400 mb-3">
          使用次数: {{ tag.useCount || 0 }}
        </div>
        <div class="flex gap-2">
          <button @click="handleToggleStatus(tag)" class="flex-1 rounded border px-2 py-1.5 text-xs transition-colors"
                  :class="tag.status === 1 ? 'border-rose-200 text-rose-500 hover:bg-rose-50' : 'border-emerald-200 text-emerald-500 hover:bg-emerald-50'">
            {{ tag.status === 1 ? '禁用' : '启用' }}
          </button>
          <button @click="openModal(tag)" class="flex-1 rounded border border-blue-200 px-2 py-1.5 text-xs text-blue-500 hover:bg-blue-50">
            编辑
          </button>
          <button @click="handleDelete(tag)" class="rounded border border-rose-200 px-2 py-1.5 text-xs text-rose-500 hover:bg-rose-50">
            删除
          </button>
        </div>
      </div>
    </div>

    <div v-if="tags.length === 0 && !loading" class="rounded-xl border border-dashed border-gray-200 bg-white py-16 text-center">
      <div class="mx-auto mb-4 h-16 w-16 rounded-full bg-artisan-50 flex items-center justify-center">
        <svg class="h-8 w-8 text-artisan-400" fill="none" stroke="currentColor" viewBox="0 0 24 24">
          <path stroke-linecap="round" stroke-linejoin="round" stroke-width="1.5" d="M7 7h.01M7 3h5c.512 0 1.024.195 1.414.586l7 7a2 2 0 010 2.828l-7 7a2 2 0 01-2.828 0l-7-7A1.994 1.994 0 013 12V7a4 4 0 014-4z" />
        </svg>
      </div>
      <p class="text-gray-500 mb-4">暂无标签数据</p>
      <button @click="openModal()" class="inline-flex items-center gap-2 rounded-lg bg-artisan-500 px-4 py-2 text-sm font-medium text-white hover:bg-artisan-600">
        <svg class="h-4 w-4" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 4v16m8-8H4" /></svg>
        创建第一个标签
      </button>
    </div>

    <!-- 编辑弹窗 -->
    <div v-if="showModal" class="fixed inset-0 z-50 flex items-center justify-center bg-black/45 p-4">
      <div class="w-full max-w-md rounded-2xl bg-white p-6 shadow-2xl">
        <h3 class="text-xl font-bold text-gray-800">{{ editingTag ? '编辑标签' : '新增标签' }}</h3>
        <div class="mt-4 space-y-4">
          <div>
            <label class="mb-2 block text-sm font-medium text-gray-700">标签名称 <span class="text-rose-500">*</span></label>
            <input v-model="form.name" type="text" placeholder="请输入标签名称" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
          </div>
          <div class="grid grid-cols-2 gap-4">
            <div>
              <label class="mb-2 block text-sm font-medium text-gray-700">排序</label>
              <input v-model.number="form.sortOrder" type="number" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
            </div>
            <div>
              <label class="mb-2 block text-sm font-medium text-gray-700">状态</label>
              <select v-model="form.status" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500">
                <option :value="1">启用</option>
                <option :value="0">禁用</option>
              </select>
            </div>
          </div>
        </div>
        <div class="mt-6 flex justify-end gap-3">
          <button @click="showModal = false" class="rounded-lg px-4 py-2 text-sm text-gray-500 hover:bg-gray-100">取消</button>
          <button @click="saveTag" class="rounded-lg bg-artisan-500 px-4 py-2 text-sm text-white hover:bg-artisan-600">保存</button>
        </div>
      </div>
    </div>

    <FeedbackDialog
      :open="dialog.open"
      :mode="dialog.mode"
      :title="dialog.title"
      :message="dialog.message"
      :confirmText="dialog.confirmText"
      :cancelText="dialog.cancelText"
      :tone="dialog.tone"
      @confirm="handleDialogConfirm"
      @close="closeDialog"
    />
  </div>
</template>
