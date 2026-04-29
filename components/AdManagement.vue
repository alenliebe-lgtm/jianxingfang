<script setup>
import { computed, onMounted, ref } from 'vue'
import {
  createAdContent,
  createAdPosition,
  deleteAdContent,
  getAdContents,
  getAdPositions,
  updateAdContent,
  updateAdContentStatus,
  uploadAdImage,
} from '../services/apiService.js'
import { onImageError } from '../services/imageFallback.js'
import FeedbackDialog from './FeedbackDialog.vue'
import { useDialogFeedback } from '../services/useDialogFeedback.js'

const emit = defineEmits(['back'])

const DEMO_POSITION_CODE = 'HOME_BANNER'
const DEMO_POSITION_NAME = '首页轮播图'

const loading = ref(false)
const ads = ref([])
const demoPosition = ref(null)
const notice = ref({ type: 'success', message: '' })
const showModal = ref(false)
const editingAd = ref(null)
const form = ref({
  title: '',
  imageUrl: '',
  linkUrl: '',
  status: 1,
})

const { dialog, showAlert, showConfirm, closeDialog, handleDialogConfirm } = useDialogFeedback()

const enabledCount = computed(() => ads.value.filter((item) => item.status === 1).length)

const setNotice = (message, type = 'success') => {
  notice.value = { message, type }
  window.clearTimeout(setNotice.timer)
  setNotice.timer = window.setTimeout(() => {
    notice.value = { type: 'success', message: '' }
  }, 2500)
}
setNotice.timer = null

const ensureDemoPosition = async () => {
  const page = await getAdPositions({ page: 0, size: 50 })
  const existing = (page.content || []).find((item) => item.positionCode === DEMO_POSITION_CODE)
  if (existing) {
    demoPosition.value = existing
    return existing
  }

  const created = await createAdPosition({
    positionCode: DEMO_POSITION_CODE,
    positionName: DEMO_POSITION_NAME,
    description: '毕设演示：首页顶部轮播广告',
    status: 1,
    sortOrder: 0,
  })
  demoPosition.value = created
  return created
}

const loadAds = async () => {
  loading.value = true
  try {
    const position = await ensureDemoPosition()
    const page = await getAdContents({
      positionId: position.id,
      page: 0,
      size: 20,
    })
    ads.value = page.content || []
  } catch (error) {
    showAlert(error.message || '加载广告失败')
  } finally {
    loading.value = false
  }
}

const resetForm = () => {
  form.value = {
    title: '',
    imageUrl: '',
    linkUrl: '',
    status: 1,
  }
}

const openModal = (ad = null) => {
  editingAd.value = ad
  form.value = ad
    ? {
        title: ad.title || '',
        imageUrl: ad.imageUrl || '',
        linkUrl: ad.linkUrl || '',
        status: ad.status ?? 1,
      }
    : {
        title: '',
        imageUrl: '',
        linkUrl: '',
        status: 1,
      }
  showModal.value = true
}

const handleImageUpload = async (event) => {
  const file = event.target.files?.[0]
  if (!file) return

  try {
    form.value.imageUrl = await uploadAdImage(file)
    setNotice('图片上传成功')
  } catch (error) {
    showAlert(error.message || '图片上传失败')
  } finally {
    event.target.value = ''
  }
}

const saveAd = async () => {
  if (!form.value.title.trim()) {
    showAlert('请填写广告标题')
    return
  }
  if (!form.value.imageUrl.trim()) {
    showAlert('请上传或填写广告图片')
    return
  }

  try {
    const position = demoPosition.value || await ensureDemoPosition()
    const payload = {
      positionId: position.id,
      title: form.value.title.trim(),
      imageUrl: form.value.imageUrl.trim(),
      linkUrl: form.value.linkUrl.trim(),
      linkType: form.value.linkUrl.trim() ? 'url' : 'url',
      linkTarget: null,
      startTime: null,
      endTime: null,
      status: form.value.status,
      sortOrder: 0,
    }

    if (editingAd.value) {
      await updateAdContent(editingAd.value.id, payload)
      setNotice('广告已更新')
    } else {
      await createAdContent(payload)
      setNotice('广告已新增')
    }

    showModal.value = false
    resetForm()
    await loadAds()
  } catch (error) {
    showAlert(error.message || '保存广告失败')
  }
}

const toggleStatus = (ad) => {
  const nextStatus = ad.status === 1 ? 0 : 1
  const action = nextStatus === 1 ? '启用' : '停用'
  showConfirm(`确认${action}“${ad.title}”吗？`, async () => {
    try {
      await updateAdContentStatus(ad.id, nextStatus)
      setNotice(`广告已${action}`)
      await loadAds()
    } catch (error) {
      showAlert(error.message || `${action}失败`)
    }
  }, { title: `${action}广告` })
}

const removeAd = (ad) => {
  showConfirm(`确认删除“${ad.title}”吗？`, async () => {
    try {
      await deleteAdContent(ad.id)
      setNotice('广告已删除')
      await loadAds()
    } catch (error) {
      showAlert(error.message || '删除失败')
    }
  }, { title: '删除广告', tone: 'danger' })
}

onMounted(loadAds)
</script>

<template>
  <div class="space-y-4">
    <div class="flex flex-col gap-3 rounded-2xl bg-white p-4 shadow-sm ring-1 ring-gray-100 lg:flex-row lg:items-center lg:justify-between">
      <div>
        <div class="text-xs uppercase tracking-[0.2em] text-artisan-500">Demo Ads</div>
        <h2 class="mt-1 text-2xl font-bold text-gray-900">广告位管理</h2>
        <p class="mt-1 text-sm text-gray-500">毕设演示简化版：只维护首页轮播图，展示广告新增、图片上传、启停和删除。</p>
      </div>
      <div class="flex flex-wrap items-center gap-3">
        <button @click="emit('back')" class="rounded-full border border-gray-200 px-4 py-2 text-sm text-gray-500 hover:border-gray-300 hover:text-gray-700">
          返回后台
        </button>
        <button @click="openModal()" class="rounded-full bg-gray-900 px-5 py-2 text-sm font-medium text-white hover:bg-artisan-600">
          新增轮播广告
        </button>
      </div>
    </div>

    <div class="grid gap-3 md:grid-cols-3">
      <div class="rounded-2xl bg-gray-900 p-4 text-white shadow-sm">
        <div class="text-sm text-white/60">演示广告位</div>
        <div class="mt-1 text-2xl font-bold">{{ DEMO_POSITION_NAME }}</div>
        <div class="mt-1 text-xs text-white/50">{{ DEMO_POSITION_CODE }}</div>
      </div>
      <div class="rounded-2xl border border-gray-100 bg-white p-4 shadow-sm">
        <div class="text-sm text-gray-500">广告总数</div>
        <div class="mt-1 text-3xl font-bold text-gray-900">{{ ads.length }}</div>
      </div>
      <div class="rounded-2xl border border-gray-100 bg-white p-4 shadow-sm">
        <div class="text-sm text-gray-500">正在展示</div>
        <div class="mt-1 text-3xl font-bold text-emerald-600">{{ enabledCount }}</div>
      </div>
    </div>

    <div v-if="notice.message" :class="['rounded-xl border px-4 py-3 text-sm', notice.type === 'success' ? 'border-emerald-200 bg-emerald-50 text-emerald-700' : 'border-rose-200 bg-rose-50 text-rose-700']">
      {{ notice.message }}
    </div>

    <div v-if="loading" class="grid gap-3 md:grid-cols-2 xl:grid-cols-3">
      <div v-for="item in 3" :key="item" class="h-56 animate-pulse rounded-2xl bg-gray-100"></div>
    </div>

    <div v-else-if="ads.length === 0" class="rounded-2xl border border-dashed border-gray-200 bg-white py-10 text-center shadow-sm">
      <div class="mx-auto mb-3 flex h-12 w-12 items-center justify-center rounded-full bg-orange-50 text-lg text-artisan-500">AD</div>
      <p class="font-medium text-gray-700">暂无轮播广告</p>
      <p class="mt-1 text-sm text-gray-400">添加一条广告即可在首页轮播图展示。</p>
      <button @click="openModal()" class="mt-4 rounded-full bg-artisan-500 px-5 py-2 text-sm font-medium text-white hover:bg-artisan-600">
        新增广告
      </button>
    </div>

    <div v-else class="grid gap-3 md:grid-cols-2 xl:grid-cols-3">
      <article v-for="ad in ads" :key="ad.id" class="overflow-hidden rounded-2xl border border-gray-100 bg-white shadow-sm">
        <img :src="ad.imageUrl" :alt="ad.title" class="h-36 w-full object-cover" @error="onImageError" />
        <div class="p-4">
          <div class="flex items-start justify-between gap-3">
            <div class="min-w-0">
              <h3 class="truncate text-lg font-bold text-gray-900">{{ ad.title }}</h3>
              <p class="mt-1 truncate text-xs text-gray-400">{{ ad.linkUrl || '未设置跳转链接' }}</p>
            </div>
            <span :class="['rounded-full px-2.5 py-1 text-xs font-medium', ad.status === 1 ? 'bg-emerald-100 text-emerald-700' : 'bg-gray-100 text-gray-500']">
              {{ ad.status === 1 ? '展示中' : '已停用' }}
            </span>
          </div>

          <div class="mt-4 flex gap-2">
            <button @click="toggleStatus(ad)" class="flex-1 rounded-lg border px-3 py-2 text-sm transition-colors" :class="ad.status === 1 ? 'border-rose-200 text-rose-600 hover:bg-rose-50' : 'border-emerald-200 text-emerald-600 hover:bg-emerald-50'">
              {{ ad.status === 1 ? '停用' : '启用' }}
            </button>
            <button @click="openModal(ad)" class="flex-1 rounded-lg border border-blue-200 px-3 py-2 text-sm text-blue-600 hover:bg-blue-50">
              编辑
            </button>
            <button @click="removeAd(ad)" class="rounded-lg border border-rose-200 px-3 py-2 text-sm text-rose-600 hover:bg-rose-50">
              删除
            </button>
          </div>
        </div>
      </article>
    </div>

    <div v-if="showModal" class="fixed inset-0 z-50 flex items-center justify-center bg-black/45 p-4">
      <div class="w-full max-w-xl rounded-2xl bg-white p-5 shadow-2xl">
        <div class="flex items-start justify-between gap-4">
          <div>
            <h3 class="text-xl font-bold text-gray-900">{{ editingAd ? '编辑轮播广告' : '新增轮播广告' }}</h3>
            <p class="mt-1 text-sm text-gray-500">用于首页顶部轮播展示，演示时只需维护标题、图片和跳转链接。</p>
          </div>
          <button @click="showModal = false" class="rounded-full p-2 text-gray-400 hover:bg-gray-100 hover:text-gray-600">
            <svg class="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12" /></svg>
          </button>
        </div>

        <div class="mt-4 space-y-3">
          <label class="block">
            <span class="mb-1 block text-sm font-medium text-gray-700">广告标题</span>
            <input v-model="form.title" type="text" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" placeholder="例如：春季手作新品展" />
          </label>

          <label class="block">
            <span class="mb-1 block text-sm font-medium text-gray-700">广告图片</span>
            <input type="file" accept="image/*" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm" @change="handleImageUpload" />
          </label>

          <div v-if="form.imageUrl" class="overflow-hidden rounded-xl border border-gray-100">
            <img :src="form.imageUrl" alt="广告预览" class="h-36 w-full object-cover" @error="onImageError" />
          </div>

          <label class="block">
            <span class="mb-1 block text-sm font-medium text-gray-700">图片地址</span>
            <input v-model="form.imageUrl" type="text" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" placeholder="可上传图片自动生成，也可粘贴图片 URL" />
          </label>

          <label class="block">
            <span class="mb-1 block text-sm font-medium text-gray-700">跳转链接</span>
            <input v-model="form.linkUrl" type="text" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" placeholder="选填，例如 https://example.com" />
          </label>

          <label class="flex items-center justify-between rounded-xl bg-gray-50 px-4 py-3">
            <span class="text-sm font-medium text-gray-700">立即展示</span>
            <input v-model="form.status" :true-value="1" :false-value="0" type="checkbox" class="h-4 w-4 rounded border-gray-300 text-artisan-500 focus:ring-artisan-500" />
          </label>
        </div>

        <div class="mt-5 flex justify-end gap-3">
          <button @click="showModal = false" class="rounded-lg px-4 py-2 text-sm text-gray-500 hover:bg-gray-100">取消</button>
          <button @click="saveAd" class="rounded-lg bg-gray-900 px-5 py-2 text-sm font-medium text-white hover:bg-artisan-600">保存广告</button>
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
      :showCancel="dialog.showCancel"
      @close="closeDialog"
      @confirm="handleDialogConfirm"
    />
  </div>
</template>
