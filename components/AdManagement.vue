<script setup>
import { computed, ref, watch } from 'vue'
import {
  getAdPositions,
  createAdPosition,
  updateAdPosition,
  deleteAdPosition,
  updateAdPositionStatus,
  getAdContents,
  getAdContentsByPositionId,
  createAdContent,
  updateAdContent,
  deleteAdContent,
  updateAdContentStatus,
  uploadAdImage,
} from '../services/apiService.js'
import { onImageError } from '../services/imageFallback.js'
import FeedbackDialog from './FeedbackDialog.vue'
import { useDialogFeedback } from '../services/useDialogFeedback.js'

const emit = defineEmits(['back'])

const activeTab = ref('positions')
const positions = ref([])
const contents = ref([])
const loading = ref(false)
const notice = ref({ type: 'success', message: '' })

// 分页参数
const positionPage = ref({ page: 0, size: 10, totalElements: 0 })
const contentPage = ref({ page: 0, size: 10, totalElements: 0 })

// 弹窗状态
const showPositionModal = ref(false)
const showContentModal = ref(false)
const editingPosition = ref(null)
const editingContent = ref(null)

// 表单数据
const positionForm = ref({
  positionCode: '',
  positionName: '',
  description: '',
  status: 1,
  sortOrder: 0,
})

const contentForm = ref({
  positionId: null,
  title: '',
  imageUrl: '',
  linkUrl: '',
  linkType: 'url',
  linkTarget: null,
  startTime: '',
  endTime: '',
  status: 1,
  sortOrder: 0,
})

// 筛选条件
const contentFilterPositionId = ref(null)
const contentFilterStatus = ref(null)

const { dialog, showAlert, showConfirm, closeDialog, handleDialogConfirm } = useDialogFeedback()

// 常用广告位编码
const positionCodeOptions = [
  { value: 'HOME_BANNER', label: '首页轮播图' },
  { value: 'HOME_RECOMMEND', label: '首页推荐位' },
  { value: 'CATEGORY_TOP', label: '分类页顶部广告' },
  { value: 'PRODUCT_DETAIL', label: '商品详情页广告' },
]

// 链接类型选项
const linkTypeOptions = [
  { value: 'url', label: '外部链接' },
  { value: 'product', label: '商品详情' },
  { value: 'category', label: '分类页面' },
]

const setNotice = (message, type = 'success') => {
  notice.value = { message, type }
  window.clearTimeout(setNotice.timer)
  setNotice.timer = window.setTimeout(() => {
    notice.value = { type: 'success', message: '' }
  }, 2800)
}
setNotice.timer = null

const loadPositions = async () => {
  loading.value = true
  try {
    const data = await getAdPositions({
      page: positionPage.value.page,
      size: positionPage.value.size,
    })
    positions.value = data.content || []
    positionPage.value.totalElements = data.totalElements || 0
  } catch (error) {
    showAlert(error.message || '加载广告位失败')
  } finally {
    loading.value = false
  }
}

const loadContents = async () => {
  loading.value = true
  try {
    const data = await getAdContents({
      positionId: contentFilterPositionId.value,
      status: contentFilterStatus.value,
      page: contentPage.value.page,
      size: contentPage.value.size,
    })
    contents.value = data.content || []
    contentPage.value.totalElements = data.totalElements || 0
  } catch (error) {
    showAlert(error.message || '加载广告内容失败')
  } finally {
    loading.value = false
  }
}

watch(activeTab, () => {
  if (activeTab.value === 'positions') {
    loadPositions()
  } else {
    // 切换到广告内容时，先确保广告位数据已加载(用于下拉选择)
    if (positions.value.length === 0) {
      loadPositions().then(() => loadContents())
    } else {
      loadContents()
    }
  }
}, { immediate: true })

// 广告位操作
const openPositionModal = (position = null) => {
  if (position) {
    editingPosition.value = position
    positionForm.value = {
      positionCode: position.positionCode,
      positionName: position.positionName,
      description: position.description || '',
      status: position.status,
      sortOrder: position.sortOrder || 0,
    }
  } else {
    editingPosition.value = null
    positionForm.value = {
      positionCode: '',
      positionName: '',
      description: '',
      status: 1,
      sortOrder: 0,
    }
  }
  showPositionModal.value = true
}

const savePosition = async () => {
  try {
    if (editingPosition.value) {
      await updateAdPosition(editingPosition.value.id, positionForm.value)
      setNotice('广告位更新成功')
    } else {
      await createAdPosition(positionForm.value)
      setNotice('广告位创建成功')
    }
    showPositionModal.value = false
    loadPositions()
  } catch (error) {
    showAlert(error.message || '保存失败')
  }
}

const handleDeletePosition = (position) => {
  showConfirm(`确定要删除广告位「${position.positionName}」吗？删除后该广告位下的所有广告内容也将被删除。`, async () => {
    try {
      await deleteAdPosition(position.id)
      setNotice('广告位已删除')
      loadPositions()
    } catch (error) {
      showAlert(error.message || '删除失败')
    }
  }, { title: '删除广告位', tone: 'danger' })
}

const handleTogglePositionStatus = async (position) => {
  const newStatus = position.status === 1 ? 0 : 1
  const action = newStatus === 1 ? '启用' : '禁用'
  showConfirm(`确定要${action}广告位「${position.positionName}」吗？`, async () => {
    try {
      await updateAdPositionStatus(position.id, newStatus)
      setNotice(`广告位已${action}`)
      loadPositions()
    } catch (error) {
      showAlert(error.message || '操作失败')
    }
  }, { title: `${action}广告位` })
}

// 广告内容操作
const openContentModal = async (content = null) => {
  if (content) {
    editingContent.value = content
    contentForm.value = {
      positionId: content.positionId,
      title: content.title,
      imageUrl: content.imageUrl,
      linkUrl: content.linkUrl || '',
      linkType: content.linkType || 'url',
      linkTarget: content.linkTarget,
      startTime: content.startTime ? content.startTime.slice(0, 16) : '',
      endTime: content.endTime ? content.endTime.slice(0, 16) : '',
      status: content.status,
      sortOrder: content.sortOrder || 0,
    }
  } else {
    editingContent.value = null
    contentForm.value = {
      positionId: contentFilterPositionId.value || null,
      title: '',
      imageUrl: '',
      linkUrl: '',
      linkType: 'url',
      linkTarget: null,
      startTime: '',
      endTime: '',
      status: 1,
      sortOrder: 0,
    }
  }
  showContentModal.value = true
}

const handleImageUpload = async (event) => {
  const file = event.target.files?.[0]
  if (!file) return
  try {
    const url = await uploadAdImage(file)
    contentForm.value.imageUrl = url
    setNotice('图片上传成功')
  } catch (error) {
    showAlert(error.message || '图片上传失败')
  }
}

const saveContent = async () => {
  if (!contentForm.value.positionId) {
    showAlert('请选择广告位')
    return
  }
  if (!contentForm.value.title) {
    showAlert('请输入广告标题')
    return
  }
  if (!contentForm.value.imageUrl) {
    showAlert('请上传广告图片')
    return
  }

  try {
    const payload = {
      ...contentForm.value,
      startTime: contentForm.value.startTime ? new Date(contentForm.value.startTime).toISOString() : null,
      endTime: contentForm.value.endTime ? new Date(contentForm.value.endTime).toISOString() : null,
      linkTarget: contentForm.value.linkTarget ? Number(contentForm.value.linkTarget) : null,
    }

    if (editingContent.value) {
      await updateAdContent(editingContent.value.id, payload)
      setNotice('广告内容更新成功')
    } else {
      await createAdContent(payload)
      setNotice('广告内容创建成功')
    }
    showContentModal.value = false
    loadContents()
  } catch (error) {
    showAlert(error.message || '保存失败')
  }
}

const handleDeleteContent = (content) => {
  showConfirm(`确定要删除广告「${content.title}」吗？`, async () => {
    try {
      await deleteAdContent(content.id)
      setNotice('广告内容已删除')
      loadContents()
    } catch (error) {
      showAlert(error.message || '删除失败')
    }
  }, { title: '删除广告内容', tone: 'danger' })
}

const handleToggleContentStatus = async (content) => {
  const newStatus = content.status === 1 ? 0 : 1
  const action = newStatus === 1 ? '启用' : '禁用'
  showConfirm(`确定要${action}广告「${content.title}」吗？`, async () => {
    try {
      await updateAdContentStatus(content.id, newStatus)
      setNotice(`广告内容已${action}`)
      loadContents()
    } catch (error) {
      showAlert(error.message || '操作失败')
    }
  }, { title: `${action}广告内容` })
}

const statusLabel = (status) => (status === 1 ? '启用' : '禁用')
const statusClass = (status) =>
  status === 1 ? 'bg-emerald-100 text-emerald-700' : 'bg-rose-100 text-rose-700'

const getPositionName = (positionId) => {
  const position = positions.value.find((p) => p.id === positionId)
  return position?.positionName || `广告位ID: ${positionId}`
}

const formatDateTime = (dateStr) => {
  if (!dateStr) return '-'
  return new Date(dateStr).toLocaleString()
}
</script>

<template>
  <div class="space-y-6">
    <div class="flex items-center justify-between">
      <div>
        <h2 class="text-2xl font-bold text-gray-800">广告位管理</h2>
        <p class="mt-1 text-sm text-gray-500">管理首页轮播图、推荐位等广告内容</p>
      </div>
      <button @click="emit('back')" class="text-sm text-gray-500 hover:text-gray-700">
        ← 返回后台
      </button>
    </div>

    <div v-if="notice.message" :class="['rounded-xl border px-4 py-3 text-sm', notice.type === 'success' ? 'border-emerald-200 bg-emerald-50 text-emerald-700' : 'border-rose-200 bg-rose-50 text-rose-700']">
      {{ notice.message }}
    </div>

    <!-- Tab切换 -->
    <div class="flex gap-2 rounded-full bg-white p-1 shadow-sm ring-1 ring-gray-200 w-fit">
      <button @click="activeTab = 'positions'" :class="['rounded-full px-4 py-2 text-sm transition-colors', activeTab === 'positions' ? 'bg-gray-900 text-white' : 'text-gray-500 hover:text-gray-700']">
        广告位管理
      </button>
      <button @click="activeTab = 'contents'" :class="['rounded-full px-4 py-2 text-sm transition-colors', activeTab === 'contents' ? 'bg-gray-900 text-white' : 'text-gray-500 hover:text-gray-700']">
        广告内容管理
      </button>
    </div>

    <!-- 广告位管理 -->
    <section v-if="activeTab === 'positions'" class="space-y-6">
      <div class="flex justify-end">
        <button @click="openPositionModal()" class="rounded-lg bg-artisan-500 px-4 py-2 text-sm font-medium text-white hover:bg-artisan-600">
          + 新增广告位
        </button>
      </div>

      <div class="rounded-xl border border-gray-100 bg-white shadow-sm overflow-hidden">
        <table class="w-full text-left text-sm">
          <thead class="bg-gray-50 text-gray-500">
            <tr>
              <th class="p-4">位置编码</th>
              <th class="p-4">位置名称</th>
              <th class="p-4">描述</th>
              <th class="p-4">广告数量</th>
              <th class="p-4">状态</th>
              <th class="p-4 text-right">操作</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-gray-100">
            <tr v-for="position in positions" :key="position.id">
              <td class="p-4 font-mono text-xs text-gray-500">{{ position.positionCode }}</td>
              <td class="p-4 font-medium text-gray-800">{{ position.positionName }}</td>
              <td class="p-4 text-gray-500">{{ position.description || '-' }}</td>
              <td class="p-4 text-gray-600">{{ position.adCount || 0 }}</td>
              <td class="p-4">
                <span :class="['rounded-full px-2.5 py-1 text-xs font-medium', statusClass(position.status)]">
                  {{ statusLabel(position.status) }}
                </span>
              </td>
              <td class="p-4 text-right space-x-2">
                <button @click="handleTogglePositionStatus(position)" class="rounded px-2 py-1 text-xs hover:bg-gray-100" :class="position.status === 1 ? 'text-rose-500' : 'text-emerald-500'">
                  {{ position.status === 1 ? '禁用' : '启用' }}
                </button>
                <button @click="openPositionModal(position)" class="rounded px-2 py-1 text-xs text-blue-500 hover:bg-blue-50">
                  编辑
                </button>
                <button @click="handleDeletePosition(position)" class="rounded px-2 py-1 text-xs text-rose-500 hover:bg-rose-50">
                  删除
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      <div v-if="positions.length === 0 && !loading" class="py-16 text-center">
        <div class="mx-auto mb-4 h-16 w-16 rounded-full bg-artisan-50 flex items-center justify-center">
          <svg class="h-8 w-8 text-artisan-400" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" stroke-width="1.5" d="M19 11H5m14 0a2 2 0 012 2v6a2 2 0 01-2 2H5a2 2 0 01-2-2v-6a2 2 0 012-2m14 0V9a2 2 0 00-2-2M5 11V9a2 2 0 012-2m0 0V5a2 2 0 012-2h6a2 2 0 012 2v2M7 7h10" />
          </svg>
        </div>
        <p class="text-gray-500 mb-4">暂无广告位</p>
        <button @click="openPositionModal()" class="inline-flex items-center gap-2 rounded-lg bg-artisan-500 px-4 py-2 text-sm font-medium text-white hover:bg-artisan-600">
          <svg class="h-4 w-4" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 4v16m8-8H4" /></svg>
          创建第一个广告位
        </button>
      </div>
      </div>
    </section>

    <!-- 广告内容管理 -->
    <section v-if="activeTab === 'contents'" class="space-y-6">
      <div class="flex flex-wrap items-center justify-between gap-4">
        <div class="flex items-center gap-3">
          <select v-model="contentFilterPositionId" @change="loadContents" class="rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:ring-2 focus:ring-artisan-500">
            <option :value="null">全部广告位</option>
            <option v-for="position in positions" :key="position.id" :value="position.id">
              {{ position.positionName }}
            </option>
          </select>
          <select v-model="contentFilterStatus" @change="loadContents" class="rounded-lg border border-gray-200 px-3 py-2 text-sm outline-none focus:ring-2 focus:ring-artisan-500">
            <option :value="null">全部状态</option>
            <option :value="1">启用</option>
            <option :value="0">禁用</option>
          </select>
        </div>
        <button @click="openContentModal()" class="rounded-lg bg-artisan-500 px-4 py-2 text-sm font-medium text-white hover:bg-artisan-600">
          + 新增广告
        </button>
      </div>

      <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
        <div v-for="content in contents" :key="content.id" class="rounded-xl border border-gray-100 bg-white shadow-sm overflow-hidden">
          <img :src="content.imageUrl" @error="onImageError" :alt="content.title" class="h-40 w-full object-cover" />
          <div class="p-4">
            <div class="flex items-start justify-between">
              <div>
                <h4 class="font-medium text-gray-800">{{ content.title }}</h4>
                <p class="text-xs text-gray-400 mt-1">{{ getPositionName(content.positionId) }}</p>
              </div>
              <span :class="['rounded-full px-2 py-0.5 text-xs font-medium', statusClass(content.status)]">
                {{ statusLabel(content.status) }}
              </span>
            </div>
            <div class="mt-3 text-xs text-gray-500 space-y-1">
              <p v-if="content.linkUrl">链接: {{ content.linkUrl }}</p>
              <p v-if="content.startTime || content.endTime">
                有效期: {{ formatDateTime(content.startTime) }} ~ {{ formatDateTime(content.endTime) }}
              </p>
            </div>
            <div class="mt-4 flex gap-2">
              <button @click="handleToggleContentStatus(content)" class="flex-1 rounded border px-2 py-1.5 text-xs transition-colors" :class="content.status === 1 ? 'border-rose-200 text-rose-500 hover:bg-rose-50' : 'border-emerald-200 text-emerald-500 hover:bg-emerald-50'">
                {{ content.status === 1 ? '禁用' : '启用' }}
              </button>
              <button @click="openContentModal(content)" class="flex-1 rounded border border-blue-200 px-2 py-1.5 text-xs text-blue-500 hover:bg-blue-50">
                编辑
              </button>
              <button @click="handleDeleteContent(content)" class="rounded border border-rose-200 px-2 py-1.5 text-xs text-rose-500 hover:bg-rose-50">
                删除
              </button>
            </div>
          </div>
        </div>
      </div>
      <div v-if="contents.length === 0 && !loading" class="rounded-xl border border-dashed border-gray-200 bg-white py-16 text-center">
        <div class="mx-auto mb-4 h-16 w-16 rounded-full bg-amber-50 flex items-center justify-center">
          <svg class="h-8 w-8 text-amber-400" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" stroke-width="1.5" d="M4 16l4.586-4.586a2 2 0 012.828 0L16 16m-2-2l1.586-1.586a2 2 0 012.828 0L20 14m-6-6h.01M6 20h12a2 2 0 002-2V6a2 2 0 00-2-2H6a2 2 0 00-2 2v12a2 2 0 002 2z" />
          </svg>
        </div>
        <p class="text-gray-500 mb-2">暂无广告内容</p>
        <p class="text-sm text-gray-400 mb-4">请先确保已创建广告位，然后添加广告内容</p>
        <button @click="openContentModal()" class="inline-flex items-center gap-2 rounded-lg bg-artisan-500 px-4 py-2 text-sm font-medium text-white hover:bg-artisan-600">
          <svg class="h-4 w-4" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 4v16m8-8H4" /></svg>
          添加广告
        </button>
      </div>
    </section>

    <!-- 广告位弹窗 -->
    <div v-if="showPositionModal" class="fixed inset-0 z-50 flex items-center justify-center bg-black/45 p-4">
      <div class="w-full max-w-lg rounded-2xl bg-white p-6 shadow-2xl">
        <h3 class="text-xl font-bold text-gray-800">{{ editingPosition ? '编辑广告位' : '新增广告位' }}</h3>
        <div class="mt-4 space-y-4">
          <div>
            <label class="mb-2 block text-sm font-medium text-gray-700">位置编码 <span class="text-rose-500">*</span></label>
            <select v-model="positionForm.positionCode" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500">
              <option value="">请选择或手动输入</option>
              <option v-for="opt in positionCodeOptions" :key="opt.value" :value="opt.value">{{ opt.label }} ({{ opt.value }})</option>
            </select>
            <input v-model="positionForm.positionCode" type="text" placeholder="或自定义编码(如 HOME_BANNER)" class="mt-2 w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
          </div>
          <div>
            <label class="mb-2 block text-sm font-medium text-gray-700">位置名称 <span class="text-rose-500">*</span></label>
            <input v-model="positionForm.positionName" type="text" placeholder="如: 首页轮播图" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
          </div>
          <div>
            <label class="mb-2 block text-sm font-medium text-gray-700">描述</label>
            <textarea v-model="positionForm.description" rows="2" placeholder="广告位描述说明" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500"></textarea>
          </div>
          <div class="grid grid-cols-2 gap-4">
            <div>
              <label class="mb-2 block text-sm font-medium text-gray-700">排序值</label>
              <input v-model.number="positionForm.sortOrder" type="number" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
            </div>
            <div>
              <label class="mb-2 block text-sm font-medium text-gray-700">状态</label>
              <select v-model="positionForm.status" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500">
                <option :value="1">启用</option>
                <option :value="0">禁用</option>
              </select>
            </div>
          </div>
        </div>
        <div class="mt-6 flex justify-end gap-3">
          <button @click="showPositionModal = false" class="rounded-lg px-4 py-2 text-sm text-gray-500 hover:bg-gray-100">取消</button>
          <button @click="savePosition" class="rounded-lg bg-artisan-500 px-4 py-2 text-sm text-white hover:bg-artisan-600">保存</button>
        </div>
      </div>
    </div>

    <!-- 广告内容弹窗 -->
    <div v-if="showContentModal" class="fixed inset-0 z-50 flex items-center justify-center bg-black/45 p-4">
      <div class="w-full max-w-lg rounded-2xl bg-white p-6 shadow-2xl max-h-[90vh] overflow-y-auto">
        <h3 class="text-xl font-bold text-gray-800">{{ editingContent ? '编辑广告内容' : '新增广告内容' }}</h3>
        <div class="mt-4 space-y-4">
          <div>
            <label class="mb-2 block text-sm font-medium text-gray-700">所属广告位 <span class="text-rose-500">*</span></label>
            <select v-model="contentForm.positionId" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500">
              <option :value="null">请选择广告位</option>
              <option v-for="position in positions" :key="position.id" :value="position.id">
                {{ position.positionName }} ({{ position.positionCode }})
              </option>
            </select>
          </div>
          <div>
            <label class="mb-2 block text-sm font-medium text-gray-700">广告标题 <span class="text-rose-500">*</span></label>
            <input v-model="contentForm.title" type="text" placeholder="如: 春节促销活动" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
          </div>
          <div>
            <label class="mb-2 block text-sm font-medium text-gray-700">广告图片 <span class="text-rose-500">*</span></label>
            <div class="flex items-center gap-3">
              <label class="flex-1 cursor-pointer rounded-lg border-2 border-dashed border-gray-200 px-4 py-6 text-center hover:border-artisan-400 transition-colors">
                <input type="file" accept="image/*" @change="handleImageUpload" class="hidden" />
                <span class="text-sm text-gray-500">点击上传图片</span>
              </label>
            </div>
            <div v-if="contentForm.imageUrl" class="mt-3">
              <img :src="contentForm.imageUrl" @error="onImageError" class="h-32 rounded-lg object-cover" alt="预览" />
            </div>
          </div>
          <div>
            <label class="mb-2 block text-sm font-medium text-gray-700">链接类型</label>
            <select v-model="contentForm.linkType" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500">
              <option v-for="opt in linkTypeOptions" :key="opt.value" :value="opt.value">{{ opt.label }}</option>
            </select>
          </div>
          <div v-if="contentForm.linkType === 'url'">
            <label class="mb-2 block text-sm font-medium text-gray-700">跳转链接</label>
            <input v-model="contentForm.linkUrl" type="text" placeholder="https://example.com" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
          </div>
          <div v-else>
            <label class="mb-2 block text-sm font-medium text-gray-700">目标ID</label>
            <input v-model.number="contentForm.linkTarget" type="number" placeholder="商品ID或分类ID" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
          </div>
          <div class="grid grid-cols-2 gap-4">
            <div>
              <label class="mb-2 block text-sm font-medium text-gray-700">生效开始时间</label>
              <input v-model="contentForm.startTime" type="datetime-local" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
            </div>
            <div>
              <label class="mb-2 block text-sm font-medium text-gray-700">生效结束时间</label>
              <input v-model="contentForm.endTime" type="datetime-local" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
            </div>
          </div>
          <div class="grid grid-cols-2 gap-4">
            <div>
              <label class="mb-2 block text-sm font-medium text-gray-700">排序值</label>
              <input v-model.number="contentForm.sortOrder" type="number" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
            </div>
            <div>
              <label class="mb-2 block text-sm font-medium text-gray-700">状态</label>
              <select v-model="contentForm.status" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500">
                <option :value="1">启用</option>
                <option :value="0">禁用</option>
              </select>
            </div>
          </div>
        </div>
        <div class="mt-6 flex justify-end gap-3">
          <button @click="showContentModal = false" class="rounded-lg px-4 py-2 text-sm text-gray-500 hover:bg-gray-100">取消</button>
          <button @click="saveContent" class="rounded-lg bg-artisan-500 px-4 py-2 text-sm text-white hover:bg-artisan-600">保存</button>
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
