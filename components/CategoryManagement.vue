<script setup>
import { ref, onMounted } from 'vue'
import {
  getAdminCategories,
  createCategory,
  updateCategory,
  deleteCategory,
} from '../services/apiService.js'
import FeedbackDialog from './FeedbackDialog.vue'
import { useDialogFeedback } from '../services/useDialogFeedback.js'

const emit = defineEmits(['back'])

const categories = ref([])
const loading = ref(false)
const notice = ref({ type: 'success', message: '' })
const showModal = ref(false)
const editingCategory = ref(null)
const form = ref({
  parentId: 0,
  name: '',
  level: 1,
  sortOrder: 0,
  iconUrl: '',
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

const loadCategories = async () => {
  loading.value = true
  try {
    categories.value = await getAdminCategories()
  } catch (error) {
    showAlert(error.message || '加载分类失败')
  } finally {
    loading.value = false
  }
}

const openModal = (category = null) => {
  if (category) {
    editingCategory.value = category
    form.value = {
      parentId: category.parentId,
      name: category.name,
      level: category.level,
      sortOrder: category.sortOrder,
      iconUrl: category.iconUrl || '',
    }
  } else {
    editingCategory.value = null
    form.value = {
      parentId: 0,
      name: '',
      level: 1,
      sortOrder: 0,
      iconUrl: '',
    }
  }
  showModal.value = true
}

const saveCategory = async () => {
  if (!form.value.name.trim()) {
    showAlert('请输入分类名称')
    return
  }
  try {
    if (editingCategory.value) {
      await updateCategory(editingCategory.value.id, form.value)
      setNotice('分类更新成功')
    } else {
      await createCategory(form.value)
      setNotice('分类创建成功')
    }
    showModal.value = false
    loadCategories()
  } catch (error) {
    showAlert(error.message || '保存失败')
  }
}

const handleDelete = (category) => {
  showConfirm(`确定要删除分类「${category.name}」吗？`, async () => {
    try {
      await deleteCategory(category.id)
      setNotice('分类已删除')
      loadCategories()
    } catch (error) {
      showAlert(error.message || '删除失败')
    }
  }, { title: '删除分类', tone: 'danger' })
}

onMounted(() => {
  loadCategories()
})
</script>

<template>
  <div class="space-y-6">
    <div class="flex items-center justify-between">
      <div>
        <h2 class="text-2xl font-bold text-gray-800">分类管理</h2>
        <p class="mt-1 text-sm text-gray-500">动态管理工艺品的分类体系</p>
      </div>
      <div class="flex items-center gap-3">
        <button @click="emit('back')" class="text-sm text-gray-500 hover:text-gray-700">
          ← 返回后台
        </button>
        <button @click="openModal()" class="rounded-lg bg-artisan-500 px-4 py-2 text-sm font-medium text-white hover:bg-artisan-600">
          + 新增分类
        </button>
      </div>
    </div>

    <div v-if="notice.message" :class="['rounded-xl border px-4 py-3 text-sm', notice.type === 'success' ? 'border-emerald-200 bg-emerald-50 text-emerald-700' : 'border-rose-200 bg-rose-50 text-rose-700']">
      {{ notice.message }}
    </div>

    <div class="rounded-xl border border-gray-100 bg-white shadow-sm overflow-hidden">
      <table class="w-full text-left text-sm">
        <thead class="bg-gray-50 text-gray-500">
          <tr>
            <th class="p-4">ID</th>
            <th class="p-4">分类名称</th>
            <th class="p-4">层级</th>
            <th class="p-4">排序</th>
            <th class="p-4 text-right">操作</th>
          </tr>
        </thead>
        <tbody class="divide-y divide-gray-100">
          <tr v-for="category in categories" :key="category.id">
            <td class="p-4 text-gray-400">{{ category.id }}</td>
            <td class="p-4 font-medium text-gray-800">
              <span :style="{ paddingLeft: (category.level - 1) * 20 + 'px' }">
                {{ category.level > 1 ? '└ ' : '' }}{{ category.name }}
              </span>
            </td>
            <td class="p-4 text-gray-500">第{{ category.level }}级</td>
            <td class="p-4 text-gray-500">{{ category.sortOrder }}</td>
            <td class="p-4 text-right space-x-2">
              <button @click="openModal(category)" class="rounded px-2 py-1 text-xs text-blue-500 hover:bg-blue-50">
                编辑
              </button>
              <button @click="handleDelete(category)" class="rounded px-2 py-1 text-xs text-rose-500 hover:bg-rose-50">
                删除
              </button>
            </td>
          </tr>
        </tbody>
      </table>
      <div v-if="categories.length === 0 && !loading" class="py-16 text-center text-gray-400">
        暂无分类数据
      </div>
    </div>

    <!-- 编辑弹窗 -->
    <div v-if="showModal" class="fixed inset-0 z-50 flex items-center justify-center bg-black/45 p-4">
      <div class="w-full max-w-md rounded-2xl bg-white p-6 shadow-2xl">
        <h3 class="text-xl font-bold text-gray-800">{{ editingCategory ? '编辑分类' : '新增分类' }}</h3>
        <div class="mt-4 space-y-4">
          <div>
            <label class="mb-2 block text-sm font-medium text-gray-700">分类名称 <span class="text-rose-500">*</span></label>
            <input v-model="form.name" type="text" placeholder="请输入分类名称" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
          </div>
          <div class="grid grid-cols-2 gap-4">
            <div>
              <label class="mb-2 block text-sm font-medium text-gray-700">层级</label>
              <select v-model="form.level" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500">
                <option :value="1">一级分类</option>
                <option :value="2">二级分类</option>
              </select>
            </div>
            <div>
              <label class="mb-2 block text-sm font-medium text-gray-700">排序</label>
              <input v-model.number="form.sortOrder" type="number" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
            </div>
          </div>
          <div>
            <label class="mb-2 block text-sm font-medium text-gray-700">图标URL</label>
            <input v-model="form.iconUrl" type="text" placeholder="可选" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
          </div>
        </div>
        <div class="mt-6 flex justify-end gap-3">
          <button @click="showModal = false" class="rounded-lg px-4 py-2 text-sm text-gray-500 hover:bg-gray-100">取消</button>
          <button @click="saveCategory" class="rounded-lg bg-artisan-500 px-4 py-2 text-sm text-white hover:bg-artisan-600">保存</button>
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
