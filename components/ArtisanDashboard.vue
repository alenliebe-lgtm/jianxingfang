<script setup>
import { computed, reactive, ref, watch } from 'vue'
import {
  createProduct,
  deleteCommunityPost,
  getCategories,
  getCommunityPosts,
  getCustomRequests,
  getMyProducts,
  getOrders,
  publishCommunityPost,
  uploadCommunityImages,
  uploadProductImages,
  updateCommunityPost,
} from '../services/apiService.js'
import { onImageError } from '../services/imageFallback.js'
import FeedbackDialog from './FeedbackDialog.vue'
import { useDialogFeedback } from '../services/useDialogFeedback.js'

const props = defineProps({
  user: { type: Object, default: null },
})

const activeTab = ref('worktable')
const stats = ref({ pendingOrders: 0, activeRequests: 0, totalProducts: 0 })
const pendingShipOrders = ref([])
const myProducts = ref([])
const productsLoading = ref(false)
const showCreateForm = ref(false)
const categoryList = ref([])
const creating = ref(false)
const communityPosts = ref([])
const communityLoading = ref(false)
const publishingPost = ref(false)
const showPublishForm = ref(false)
const editingPostId = ref(null)
const productImageUploading = ref(false)
const uploadedProductImages = ref([])
const productFileInputRef = ref(null)
const productDropActive = ref(false)
const draggedProductImageIndex = ref(null)
const communityImageUploading = ref(false)
const uploadedPostImages = ref([])
const communityFileInputRef = ref(null)
const communityDropActive = ref(false)
const draggedPostImageIndex = ref(null)

const { dialog, showAlert, showConfirm, closeDialog, handleDialogConfirm } = useDialogFeedback()

const newProduct = reactive({
  name: '',
  subTitle: '',
  categoryId: '',
  priceMin: '',
  style: '',
  material: '',
  tags: '',
  mainImages: '',
  detailHtml: '',
  type: 1,
})

const newPost = reactive({
  type: 'dynamic',
  title: '',
  content: '',
  images: '',
  tags: '',
  price: '',
})

const userName = computed(() => props.user?.name || '匠人')

const communityStats = computed(() => ({
  total: communityPosts.value.length,
  article: communityPosts.value.filter((post) => post.type === 'article').length,
  course: communityPosts.value.filter((post) => post.type === 'course').length,
}))

const postTypeLabelMap = {
  dynamic: '动态',
  article: '文章',
  course: '教程',
}

const postAuditLabelMap = {
  PENDING: '待审核',
  APPROVED: '已通过',
  REJECTED: '已驳回',
}

const postAuditClassMap = {
  PENDING: 'bg-amber-100 text-amber-700',
  APPROVED: 'bg-emerald-100 text-emerald-700',
  REJECTED: 'bg-rose-100 text-rose-700',
}

const loadStats = async () => {
  try {
    const [ordersPage, products, customRequests] = await Promise.all([
      getOrders({ page: 0, size: 100, status: 'paid' }),
      getMyProducts(),
      getCustomRequests(),
    ])

    const safeOrders = ordersPage?.content || []
    const safeProducts = products || []
    const safeRequests = customRequests || []
    const paidOrders = [...safeOrders].sort((a, b) => (b.createdAt || 0) - (a.createdAt || 0))

    pendingShipOrders.value = paidOrders.slice(0, 5)
    stats.value = {
      pendingOrders: ordersPage?.totalElements ?? paidOrders.length,
      activeRequests: safeRequests.filter((request) => request.status !== 'completed').length,
      totalProducts: safeProducts.length,
    }
  } catch (error) {
    console.error('加载匠人工作台数据失败', error)
    pendingShipOrders.value = []
    stats.value = { pendingOrders: 0, activeRequests: 0, totalProducts: 0 }
    showAlert(error.message || '加载匠人工作台失败')
  }
}

const loadMyProducts = async () => {
  productsLoading.value = true
  try {
    myProducts.value = await getMyProducts() || []
  } catch (error) {
    console.error('获取商品列表失败', error)
    myProducts.value = []
    showAlert(error.message || '获取商品列表失败')
  } finally {
    productsLoading.value = false
  }
}

const loadCategories = async () => {
  try {
    categoryList.value = await getCategories() || []
  } catch (error) {
    console.error('获取分类失败', error)
    categoryList.value = []
    showAlert(error.message || '获取分类失败')
  }
}

const resetProductForm = () => {
  Object.assign(newProduct, {
    name: '',
    subTitle: '',
    categoryId: '',
    priceMin: '',
    style: '',
    material: '',
    tags: '',
    mainImages: '',
    detailHtml: '',
    type: 1,
  })
  uploadedProductImages.value = []
  productDropActive.value = false
  draggedProductImageIndex.value = null
}

const triggerProductFilePicker = () => {
  productFileInputRef.value?.click()
}

const uploadProductFiles = async (files) => {
  if (files.length === 0) return

  productImageUploading.value = true
  try {
    const urls = await uploadProductImages(files)
    uploadedProductImages.value = [...uploadedProductImages.value, ...urls]
    showAlert('商品图片上传成功', { title: '上传完成' })
  } catch (error) {
    console.error('上传商品图片失败', error)
    showAlert(error.message || '上传商品图片失败', { title: '上传失败', tone: 'danger' })
  } finally {
    productImageUploading.value = false
  }
}

const handleProductImageUpload = async (event) => {
  const files = Array.from(event.target?.files || [])
  await uploadProductFiles(files)
  if (event.target) {
    event.target.value = ''
  }
}

const handleProductDragEnter = () => {
  if (!productImageUploading.value) {
    productDropActive.value = true
  }
}

const handleProductDragLeave = (event) => {
  if (event.currentTarget === event.target) {
    productDropActive.value = false
  }
}

const handleProductDrop = async (event) => {
  productDropActive.value = false
  const files = Array.from(event.dataTransfer?.files || [])
    .filter((file) => file.type?.startsWith('image/'))
  await uploadProductFiles(files)
}

const moveProductImage = (fromIndex, toIndex) => {
  if (
    fromIndex === toIndex
    || fromIndex == null
    || toIndex == null
    || fromIndex < 0
    || toIndex < 0
    || fromIndex >= uploadedProductImages.value.length
    || toIndex >= uploadedProductImages.value.length
  ) {
    return
  }

  const nextImages = [...uploadedProductImages.value]
  const [movedImage] = nextImages.splice(fromIndex, 1)
  nextImages.splice(toIndex, 0, movedImage)
  uploadedProductImages.value = nextImages
}

const handleProductImageDragStart = (index) => {
  draggedProductImageIndex.value = index
}

const handleProductImageDrop = (index) => {
  moveProductImage(draggedProductImageIndex.value, index)
  draggedProductImageIndex.value = null
}

const handleProductImageDragEnd = () => {
  draggedProductImageIndex.value = null
}

const setProductImageAsCover = (index) => {
  moveProductImage(index, 0)
}

const removeUploadedProductImage = (index) => {
  uploadedProductImages.value = uploadedProductImages.value.filter((_, currentIndex) => currentIndex !== index)
  if (draggedProductImageIndex.value === index) {
    draggedProductImageIndex.value = null
  }
}

const handleCreateProduct = async () => {
  if (!newProduct.name.trim()) {
    showAlert('商品名称不能为空')
    return
  }
  if (!newProduct.categoryId) {
    showAlert('请选择分类')
    return
  }
  if (!newProduct.priceMin || Number(newProduct.priceMin) <= 0) {
    showAlert('请输入有效价格')
    return
  }

  creating.value = true
  try {
    const manualImages = newProduct.mainImages
      ? newProduct.mainImages.split(',').map((item) => item.trim()).filter(Boolean)
      : []
    const images = [...uploadedProductImages.value, ...manualImages]

    await createProduct({
      name: newProduct.name.trim(),
      subTitle: newProduct.subTitle.trim() || undefined,
      categoryId: Number(newProduct.categoryId),
      priceMin: Number(newProduct.priceMin),
      style: newProduct.style.trim() || undefined,
      material: newProduct.material
        ? newProduct.material.split(/[,，]/).map((item) => item.trim()).filter(Boolean)
        : undefined,
      tags: newProduct.tags
        ? newProduct.tags.split(/[,，]/).map((item) => item.trim()).filter(Boolean)
        : undefined,
      mainImages: images.length > 0 ? images : undefined,
      detailHtml: newProduct.detailHtml.trim() || undefined,
      type: newProduct.type,
    })

    resetProductForm()
    showCreateForm.value = false
    await Promise.all([loadMyProducts(), loadStats()])
    showAlert('商品上架成功', { title: '操作成功' })
  } catch (error) {
    console.error('上架商品失败', error)
    showAlert(error.message || '上架失败，请重试', { title: '上架失败', tone: 'danger' })
  } finally {
    creating.value = false
  }
}

const loadCommunityPosts = async () => {
  communityLoading.value = true
  try {
    communityPosts.value = await getCommunityPosts({ artisanId: props.user?.id }) || []
  } catch (error) {
    console.error('获取社区帖子失败', error)
    communityPosts.value = []
    showAlert(error.message || '获取社区内容失败')
  } finally {
    communityLoading.value = false
  }
}

const resetPostForm = () => {
  Object.assign(newPost, {
    type: 'dynamic',
    title: '',
    content: '',
    images: '',
    tags: '',
    price: '',
  })
  editingPostId.value = null
  uploadedPostImages.value = []
  communityDropActive.value = false
  draggedPostImageIndex.value = null
}

const formatPostTime = (timestamp) => {
  if (!timestamp) return '-'
  return new Date(timestamp).toLocaleString()
}

const triggerCommunityFilePicker = () => {
  communityFileInputRef.value?.click()
}

const uploadCommunityFiles = async (files) => {
  if (files.length === 0) return

  communityImageUploading.value = true
  try {
    const urls = await uploadCommunityImages(files)
    uploadedPostImages.value = [...uploadedPostImages.value, ...urls]
    showAlert('社区图片上传成功', { title: '上传完成' })
  } catch (error) {
    console.error('上传社区图片失败', error)
    showAlert(error.message || '上传社区图片失败', { title: '上传失败', tone: 'danger' })
  } finally {
    communityImageUploading.value = false
  }
}

const handleCommunityImageUpload = async (event) => {
  const files = Array.from(event.target?.files || [])
  await uploadCommunityFiles(files)
  if (event.target) {
    event.target.value = ''
  }
}

const handleCommunityDragEnter = () => {
  if (!communityImageUploading.value) {
    communityDropActive.value = true
  }
}

const handleCommunityDragLeave = (event) => {
  if (event.currentTarget === event.target) {
    communityDropActive.value = false
  }
}

const handleCommunityDrop = async (event) => {
  communityDropActive.value = false
  const files = Array.from(event.dataTransfer?.files || [])
    .filter((file) => file.type?.startsWith('image/'))
  await uploadCommunityFiles(files)
}

const movePostImage = (fromIndex, toIndex) => {
  if (
    fromIndex === toIndex
    || fromIndex == null
    || toIndex == null
    || fromIndex < 0
    || toIndex < 0
    || fromIndex >= uploadedPostImages.value.length
    || toIndex >= uploadedPostImages.value.length
  ) {
    return
  }

  const nextImages = [...uploadedPostImages.value]
  const [movedImage] = nextImages.splice(fromIndex, 1)
  nextImages.splice(toIndex, 0, movedImage)
  uploadedPostImages.value = nextImages
}

const handlePostImageDragStart = (index) => {
  draggedPostImageIndex.value = index
}

const handlePostImageDrop = (index) => {
  movePostImage(draggedPostImageIndex.value, index)
  draggedPostImageIndex.value = null
}

const handlePostImageDragEnd = () => {
  draggedPostImageIndex.value = null
}

const setPostImageAsCover = (index) => {
  movePostImage(index, 0)
}

const removeUploadedPostImage = (index) => {
  uploadedPostImages.value = uploadedPostImages.value.filter((_, currentIndex) => currentIndex !== index)
  if (draggedPostImageIndex.value === index) {
    draggedPostImageIndex.value = null
  }
}

const submitPostForm = async () => {
  if (!newPost.title.trim() && !newPost.content.trim()) {
    showAlert('请填写标题或内容')
    return
  }

  publishingPost.value = true
  try {
    const manualImages = newPost.images
      ? newPost.images.split(',').map((item) => item.trim()).filter(Boolean)
      : []
    const images = [...uploadedPostImages.value, ...manualImages]
    const tags = newPost.tags
      ? newPost.tags.split(/[,，]/).map((item) => item.trim()).filter(Boolean)
      : []

    const payload = {
      type: newPost.type,
      title: newPost.title.trim() || undefined,
      content: newPost.content.trim() || undefined,
      images,
      tags,
      price: newPost.price ? Number(newPost.price) : undefined,
    }

    const isEditing = Boolean(editingPostId.value)
    if (isEditing) {
      await updateCommunityPost(editingPostId.value, payload)
    } else {
      await publishCommunityPost(payload)
    }

    resetPostForm()
    showPublishForm.value = false
    await loadCommunityPosts()
    showAlert(isEditing ? '内容已更新，等待重新审核' : '内容已发布，等待审核', { title: '提交成功' })
  } catch (error) {
    console.error('提交内容失败', error)
    showAlert(error.message || '提交内容失败', { title: '提交失败', tone: 'danger' })
  } finally {
    publishingPost.value = false
  }
}

const handleEditPost = (post) => {
  editingPostId.value = post.id
  Object.assign(newPost, {
    type: post.type || 'dynamic',
    title: post.title || '',
    content: post.content || '',
    images: '',
    tags: Array.isArray(post.tags) ? post.tags.join(', ') : '',
    price: post.price ?? '',
  })
  uploadedPostImages.value = Array.isArray(post.images) ? [...post.images] : []
  showPublishForm.value = true
}

const cancelPostForm = () => {
  resetPostForm()
  showPublishForm.value = false
}

const togglePostForm = () => {
  if (showPublishForm.value) {
    cancelPostForm()
    return
  }
  resetPostForm()
  showPublishForm.value = true
}

const handleDeletePost = async (post) => {
  showConfirm('确认删除这条内容吗？', async () => {
    try {
      await deleteCommunityPost(post.id)
      if (editingPostId.value === post.id) {
        cancelPostForm()
      }
      await loadCommunityPosts()
      showAlert('内容已删除', { title: '操作成功' })
    } catch (error) {
      console.error('删除内容失败', error)
      showAlert(error.message || '删除内容失败', { title: '删除失败', tone: 'danger' })
    }
  }, { title: '删除社区内容', tone: 'danger' })
}

watch(activeTab, async (tab) => {
  if (tab === 'worktable') {
    await loadStats()
    return
  }
  if (tab === 'products') {
    await Promise.all([loadMyProducts(), loadCategories()])
    return
  }
  if (tab === 'community') {
    await loadCommunityPosts()
  }
}, { immediate: true })
</script>

<template>
  <div class="space-y-6 animate-fade-in">
    <div>
      <div class="mb-6 flex items-end justify-between">
        <div>
          <h1 class="text-3xl font-serif font-bold text-gray-800">匠人中心</h1>
          <p class="mt-1 text-gray-500">欢迎回来，{{ userName }}。这里已经接入真实订单、商品和社区内容数据。</p>
        </div>
      </div>
      <div class="flex border-b border-gray-200">
        <button @click="activeTab = 'worktable'" :class="['relative px-6 py-3 text-sm font-medium transition-colors', activeTab === 'worktable' ? 'text-artisan-600' : 'text-gray-500 hover:text-gray-700']">
          工作台
          <span v-if="activeTab === 'worktable'" class="absolute bottom-0 left-0 h-0.5 w-full bg-artisan-500"></span>
        </button>
        <button @click="activeTab = 'products'" :class="['relative px-6 py-3 text-sm font-medium transition-colors', activeTab === 'products' ? 'text-artisan-600' : 'text-gray-500 hover:text-gray-700']">
          商品管理
          <span v-if="activeTab === 'products'" class="absolute bottom-0 left-0 h-0.5 w-full bg-artisan-500"></span>
        </button>
        <button @click="activeTab = 'community'" :class="['relative px-6 py-3 text-sm font-medium transition-colors', activeTab === 'community' ? 'text-artisan-600' : 'text-gray-500 hover:text-gray-700']">
          社区内容
          <span v-if="activeTab === 'community'" class="absolute bottom-0 left-0 h-0.5 w-full bg-artisan-500"></span>
        </button>
      </div>
    </div>

    <div v-if="activeTab === 'worktable'" class="space-y-8">
      <div class="grid grid-cols-1 gap-6 md:grid-cols-3">
        <div class="flex items-center space-x-4 rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
          <div class="flex h-12 w-12 items-center justify-center rounded-full bg-orange-500 text-white">
            <svg class="h-6 w-6" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M20 7l-8-4-8 4m16 0l-8 4m8-4v10l-8 4m0-10L4 7m8 4v10M4 7v10l8 4"></path></svg>
          </div>
          <div><p class="text-sm text-gray-500">待发货订单</p><h3 class="text-2xl font-bold text-gray-800">{{ stats.pendingOrders }}</h3></div>
        </div>
        <div class="flex items-center space-x-4 rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
          <div class="flex h-12 w-12 items-center justify-center rounded-full bg-blue-500 text-white">
            <svg class="h-6 w-6" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 11H5m14 0a2 2 0 012 2v6a2 2 0 01-2 2H5a2 2 0 01-2-2v-6a2 2 0 012-2m14 0V9a2 2 0 00-2-2M5 11V9a2 2 0 012-2m0 0V5a2 2 0 012-2h6a2 2 0 012 2v2M7 7h10"></path></svg>
          </div>
          <div><p class="text-sm text-gray-500">在售商品</p><h3 class="text-2xl font-bold text-gray-800">{{ stats.totalProducts }}</h3></div>
        </div>
        <div class="flex items-center space-x-4 rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
          <div class="flex h-12 w-12 items-center justify-center rounded-full bg-purple-500 text-white">
            <svg class="h-6 w-6" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15.232 5.232l3.536 3.536m-2.036-5.036a2.5 2.5 0 113.536 3.536L6.5 21.036H3v-3.572L16.732 3.732z"></path></svg>
          </div>
          <div><p class="text-sm text-gray-500">进行中定制</p><h3 class="text-2xl font-bold text-gray-800">{{ stats.activeRequests }}</h3></div>
        </div>
      </div>

      <div class="grid grid-cols-1 gap-8 lg:grid-cols-2">
        <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
          <h2 class="mb-4 font-bold text-gray-800">待办事项</h2>
          <ul v-if="pendingShipOrders.length > 0" class="space-y-3">
            <li v-for="order in pendingShipOrders" :key="order.id" class="flex items-center justify-between rounded-lg border border-red-100 bg-red-50 p-3">
              <div class="text-sm text-red-700">
                <div class="font-semibold">订单 {{ order.orderNo || `#${order.id}` }}</div>
                <div class="mt-0.5 text-xs text-red-600">金额：¥{{ order.totalAmount }} | 商品数：{{ order.items?.length || 0 }}</div>
              </div>
              <span class="text-xs text-red-500">{{ new Date(order.createdAt).toLocaleDateString() }}</span>
            </li>
          </ul>
          <p v-else class="py-4 text-center text-sm text-gray-400">暂无待发货订单</p>
        </div>

        <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
          <h2 class="mb-4 font-bold text-gray-800">工作提醒</h2>
          <div class="space-y-4 text-sm text-gray-600">
            <div>
              <span class="mb-1 block font-bold text-gray-800">当前已接入完整商品信息</span>
              你可以在“商品管理”里补充材质、风格、标签，让前台筛选和搜索更准确。
            </div>
            <div>
              <span class="mb-1 block font-bold text-gray-800">社区内容需要审核</span>
              新发动态、文章、教程会进入审核流程；你能在“社区内容”里看到审核状态和备注。
            </div>
          </div>
        </div>
      </div>
    </div>

    <div v-if="activeTab === 'products'" class="space-y-6">
      <div class="flex items-center justify-between">
        <h2 class="text-xl font-bold text-gray-800">我的商品</h2>
        <button @click="showCreateForm = !showCreateForm" class="flex items-center rounded-lg bg-artisan-500 px-5 py-2.5 text-sm font-medium text-white transition-colors hover:bg-artisan-600">
          <svg class="mr-2 h-4 w-4" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 4v16m8-8H4"></path></svg>
          {{ showCreateForm ? '收起表单' : '新建商品' }}
        </button>
      </div>

      <div v-if="showCreateForm" class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
        <h3 class="mb-4 flex items-center font-bold text-gray-800">
          <svg class="mr-2 h-5 w-5 text-artisan-500" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 4v16m8-8H4"></path></svg>
          上架新商品
        </h3>
        <div class="grid grid-cols-1 gap-4 md:grid-cols-2">
          <div><label class="mb-1 block text-sm font-medium text-gray-700">商品名称 *</label><input v-model="newProduct.name" type="text" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" /></div>
          <div><label class="mb-1 block text-sm font-medium text-gray-700">副标题</label><input v-model="newProduct.subTitle" type="text" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" /></div>
          <div>
            <label class="mb-1 block text-sm font-medium text-gray-700">分类 *</label>
            <select v-model="newProduct.categoryId" class="w-full rounded-lg border border-gray-200 bg-white px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500">
              <option value="">请选择分类</option>
              <option v-for="cat in categoryList" :key="cat.id" :value="cat.id">{{ cat.name }}</option>
            </select>
          </div>
          <div><label class="mb-1 block text-sm font-medium text-gray-700">价格 *</label><input v-model="newProduct.priceMin" type="number" min="0" step="0.01" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" /></div>
          <div><label class="mb-1 block text-sm font-medium text-gray-700">风格</label><input v-model="newProduct.style" type="text" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" /></div>
          <div><label class="mb-1 block text-sm font-medium text-gray-700">材质</label><input v-model="newProduct.material" type="text" placeholder="多个用逗号分隔" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" /></div>
          <div class="md:col-span-2"><label class="mb-1 block text-sm font-medium text-gray-700">标签</label><input v-model="newProduct.tags" type="text" placeholder="多个用逗号分隔" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" /></div>
          <div class="md:col-span-2 space-y-3">
            <div class="flex items-center justify-between gap-3">
              <label class="mb-1 block text-sm font-medium text-gray-700">????</label>
              <button
                type="button"
                @click="triggerProductFilePicker"
                :disabled="productImageUploading"
                class="rounded-lg border border-artisan-200 bg-artisan-50 px-4 py-2 text-sm font-medium text-artisan-700 transition-colors hover:bg-artisan-100 disabled:cursor-wait disabled:opacity-60"
              >
                {{ productImageUploading ? '???...' : '??????' }}
              </button>
            </div>
            <div
              :class="[
                'rounded-2xl border border-dashed px-4 py-6 text-center transition-colors',
                productDropActive ? 'border-artisan-400 bg-artisan-50 text-artisan-700' : 'border-gray-300 bg-gray-50 text-gray-500',
              ]"
              @click="triggerProductFilePicker"
              @dragenter.prevent="handleProductDragEnter"
              @dragover.prevent="handleProductDragEnter"
              @dragleave.prevent="handleProductDragLeave"
              @drop.prevent="handleProductDrop"
            >
              <div class="space-y-2">
                <p class="text-sm font-medium">{{ productDropActive ? '??????' : '????????????' }}</p>
                <p class="text-xs text-gray-400">?????????????????????????????</p>
              </div>
            </div>
            <input
              ref="productFileInputRef"
              type="file"
              accept="image/*"
              multiple
              class="hidden"
              @change="handleProductImageUpload"
            />
            <div v-if="uploadedProductImages.length > 0" class="grid grid-cols-2 gap-3 md:grid-cols-4">
              <div
                v-for="(image, index) in uploadedProductImages"
                :key="`${image}-${index}`"
                draggable="true"
                class="group relative overflow-hidden rounded-xl border border-gray-200 bg-gray-50"
                @dragstart="handleProductImageDragStart(index)"
                @dragover.prevent
                @drop.prevent="handleProductImageDrop(index)"
                @dragend="handleProductImageDragEnd"
              >
                <img :src="image" @error="onImageError" alt="????" class="h-28 w-full object-cover" />
                <div v-if="index === 0" class="absolute left-2 top-2 rounded-full bg-artisan-500 px-2 py-1 text-[11px] font-medium text-white">
                  ??
                </div>
                <div class="absolute inset-x-0 bottom-0 flex items-center justify-between bg-black/55 px-2 py-2 text-white opacity-0 transition-opacity group-hover:opacity-100">
                  <span class="text-[11px]">????</span>
                  <button
                    type="button"
                    @click.stop="setProductImageAsCover(index)"
                    class="rounded-full border border-white/30 px-2 py-1 text-[11px]"
                  >
                    ????
                  </button>
                </div>
                <button
                  type="button"
                  @click.stop="removeUploadedProductImage(index)"
                  class="absolute right-2 top-2 rounded-full bg-black/65 p-1 text-white opacity-0 transition-opacity group-hover:opacity-100"
                >
                  <svg class="h-3.5 w-3.5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path></svg>
                </button>
              </div>
            </div>
            <div>
              <label class="mb-1 block text-sm font-medium text-gray-700">???? URL</label>
              <input v-model="newProduct.mainImages" type="text" placeholder="??????????" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
            </div>
          </div>
          <div class="md:col-span-2"><label class="mb-1 block text-sm font-medium text-gray-700">商品详情</label><textarea v-model="newProduct.detailHtml" rows="3" class="w-full resize-none rounded-lg border border-gray-200 px-4 py-3 text-sm outline-none focus:ring-2 focus:ring-artisan-500"></textarea></div>
          <div>
            <label class="mb-1 block text-sm font-medium text-gray-700">商品类型</label>
            <div class="mt-2 flex space-x-4">
              <label class="flex cursor-pointer items-center"><input :checked="newProduct.type === 1" @change="newProduct.type = 1" type="radio" class="mr-2 text-artisan-600" /><span class="text-sm text-gray-700">成品</span></label>
              <label class="flex cursor-pointer items-center"><input :checked="newProduct.type === 2" @change="newProduct.type = 2" type="radio" class="mr-2 text-artisan-600" /><span class="text-sm text-gray-700">支持定制</span></label>
            </div>
          </div>
        </div>
        <div class="mt-4 flex justify-end border-t border-gray-100 pt-4">
          <button @click="showCreateForm = false" class="mr-3 px-4 py-2 text-sm text-gray-500 hover:text-gray-700">取消</button>
          <button @click="handleCreateProduct" :disabled="creating" class="rounded-lg bg-artisan-500 px-6 py-2 text-sm font-medium text-white transition-colors hover:bg-artisan-600 disabled:opacity-50">{{ creating ? '提交中...' : '确认上架' }}</button>
        </div>
      </div>

      <div v-if="productsLoading" class="py-12 text-center text-gray-400">加载中...</div>
      <div v-else-if="myProducts.length === 0" class="rounded-xl border border-gray-100 bg-white p-12 text-center shadow-sm">
        <p class="mb-2 text-gray-500">你还没有上架任何商品</p>
        <p class="text-sm text-gray-400">点击上方“新建商品”开始发布</p>
      </div>
      <div v-else class="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-3">
        <div v-for="product in myProducts" :key="product.id" class="overflow-hidden rounded-xl border border-gray-100 bg-white shadow-sm transition-shadow hover:shadow-md">
          <img v-if="product.images && product.images.length > 0" :src="product.images[0]" @error="onImageError" :alt="product.name" class="h-40 w-full object-cover" />
          <div v-else class="flex h-40 w-full items-center justify-center bg-gray-100 text-gray-400">
            <svg class="h-12 w-12" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="1" d="M4 16l4.586-4.586a2 2 0 012.828 0L16 16m-2-2l1.586-1.586a2 2 0 012.828 0L20 14m-6-6h.01M6 20h12a2 2 0 002-2V6a2 2 0 00-2-2H6a2 2 0 00-2 2v12a2 2 0 002 2z"></path></svg>
          </div>
          <div class="p-4">
            <div class="mb-2 flex items-start justify-between gap-3">
              <div>
                <h3 class="text-sm font-bold text-gray-800">{{ product.name }}</h3>
                <p v-if="product.style" class="mt-1 text-xs text-gray-400">{{ product.style }}</p>
              </div>
              <span :class="['rounded px-2 py-0.5 text-xs font-medium', product.status === 'active' ? 'bg-green-100 text-green-700' : 'bg-red-100 text-red-700']">{{ product.status === 'active' ? '在售' : '已下架' }}</span>
            </div>
            <p v-if="product.description" class="mb-2 text-xs text-gray-500">{{ product.description }}</p>
            <div class="mb-3 flex flex-wrap gap-2" v-if="product.tags?.length">
              <span v-for="tag in product.tags.slice(0, 3)" :key="`${product.id}-${tag}`" class="rounded-full bg-gray-100 px-2 py-1 text-[11px] text-gray-600">{{ tag }}</span>
            </div>
            <div class="flex items-center justify-between">
              <span class="font-bold text-artisan-600">¥{{ product.price }}</span>
              <span class="text-xs text-gray-400">评分 {{ (product.rating || 0).toFixed(1) }} / {{ product.reviewCount || 0 }} 条</span>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div v-if="activeTab === 'community'" class="space-y-6">
      <div class="grid grid-cols-1 gap-4 md:grid-cols-3">
        <div class="rounded-xl border border-gray-100 bg-white p-5 shadow-sm">
          <div class="text-sm text-gray-500">帖子总数</div>
          <div class="mt-2 text-2xl font-bold text-gray-800">{{ communityStats.total }}</div>
        </div>
        <div class="rounded-xl border border-gray-100 bg-white p-5 shadow-sm">
          <div class="text-sm text-gray-500">文章</div>
          <div class="mt-2 text-2xl font-bold text-gray-800">{{ communityStats.article }}</div>
        </div>
        <div class="rounded-xl border border-gray-100 bg-white p-5 shadow-sm">
          <div class="text-sm text-gray-500">教程</div>
          <div class="mt-2 text-2xl font-bold text-gray-800">{{ communityStats.course }}</div>
        </div>
      </div>

      <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
        <div class="flex items-center justify-between">
          <div>
            <h3 class="font-bold text-gray-800">发布社区内容</h3>
            <p class="mt-1 text-sm text-gray-500">支持动态、文章和教程，发布后会进入审核流程。</p>
          </div>
          <button @click="togglePostForm" class="rounded-lg bg-artisan-500 px-5 py-2.5 text-sm font-medium text-white transition-colors hover:bg-artisan-600">
            {{ showPublishForm ? '收起表单' : '新建帖子' }}
          </button>
        </div>

        <div v-if="showPublishForm" class="mt-6 grid grid-cols-1 gap-4 md:grid-cols-2">
          <div>
            <label class="mb-1 block text-sm font-medium text-gray-700">内容类型</label>
            <select v-model="newPost.type" class="w-full rounded-lg border border-gray-200 bg-white px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500">
              <option value="dynamic">动态</option>
              <option value="article">文章</option>
              <option value="course">教程</option>
            </select>
          </div>
          <div>
            <label class="mb-1 block text-sm font-medium text-gray-700">标题</label>
            <input v-model="newPost.title" type="text" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
          </div>
          <div class="md:col-span-2">
            <label class="mb-1 block text-sm font-medium text-gray-700">内容</label>
            <textarea v-model="newPost.content" rows="4" class="w-full resize-none rounded-lg border border-gray-200 px-4 py-3 text-sm outline-none focus:ring-2 focus:ring-artisan-500"></textarea>
          </div>
          <div class="md:col-span-2 space-y-3">
            <div class="flex items-center justify-between gap-3">
              <label class="mb-1 block text-sm font-medium text-gray-700">????</label>
              <button
                type="button"
                @click="triggerCommunityFilePicker"
                :disabled="communityImageUploading"
                class="rounded-lg border border-artisan-200 bg-artisan-50 px-4 py-2 text-sm font-medium text-artisan-700 transition-colors hover:bg-artisan-100 disabled:cursor-wait disabled:opacity-60"
              >
                {{ communityImageUploading ? '???...' : '??????' }}
              </button>
            </div>
            <div
              :class="[
                'rounded-2xl border border-dashed px-4 py-6 text-center transition-colors',
                communityDropActive ? 'border-artisan-400 bg-artisan-50 text-artisan-700' : 'border-gray-300 bg-gray-50 text-gray-500',
              ]"
              @click="triggerCommunityFilePicker"
              @dragenter.prevent="handleCommunityDragEnter"
              @dragover.prevent="handleCommunityDragEnter"
              @dragleave.prevent="handleCommunityDragLeave"
              @drop.prevent="handleCommunityDrop"
            >
              <div class="space-y-2">
                <p class="text-sm font-medium">{{ communityDropActive ? '??????' : '????????????' }}</p>
                <p class="text-xs text-gray-400">?????????????????????????????</p>
              </div>
            </div>
            <input
              ref="communityFileInputRef"
              type="file"
              accept="image/*"
              multiple
              class="hidden"
              @change="handleCommunityImageUpload"
            />
            <div v-if="uploadedPostImages.length > 0" class="grid grid-cols-2 gap-3 md:grid-cols-4">
              <div
                v-for="(image, index) in uploadedPostImages"
                :key="`${image}-${index}`"
                draggable="true"
                class="group relative overflow-hidden rounded-xl border border-gray-200 bg-gray-50"
                @dragstart="handlePostImageDragStart(index)"
                @dragover.prevent
                @drop.prevent="handlePostImageDrop(index)"
                @dragend="handlePostImageDragEnd"
              >
                <img :src="image" @error="onImageError" alt="????" class="h-28 w-full object-cover" />
                <div v-if="index === 0" class="absolute left-2 top-2 rounded-full bg-artisan-500 px-2 py-1 text-[11px] font-medium text-white">
                  ??
                </div>
                <div class="absolute inset-x-0 bottom-0 flex items-center justify-between bg-black/55 px-2 py-2 text-white opacity-0 transition-opacity group-hover:opacity-100">
                  <span class="text-[11px]">????</span>
                  <button
                    type="button"
                    @click.stop="setPostImageAsCover(index)"
                    class="rounded-full border border-white/30 px-2 py-1 text-[11px]"
                  >
                    ????
                  </button>
                </div>
                <button
                  type="button"
                  @click.stop="removeUploadedPostImage(index)"
                  class="absolute right-2 top-2 rounded-full bg-black/65 p-1 text-white opacity-0 transition-opacity group-hover:opacity-100"
                >
                  <svg class="h-3.5 w-3.5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path></svg>
                </button>
              </div>
            </div>
            <div>
              <label class="mb-1 block text-sm font-medium text-gray-700">???? URL</label>
              <input v-model="newPost.images" type="text" placeholder="??????????" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
            </div>
          </div>
          <div>
            <label class="mb-1 block text-sm font-medium text-gray-700">标签</label>
            <input v-model="newPost.tags" type="text" placeholder="多个用逗号分隔" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
          </div>
          <div class="md:col-span-2 flex justify-end">
            <div class="w-full md:w-56">
              <label class="mb-1 block text-sm font-medium text-gray-700">价格</label>
              <input v-model="newPost.price" type="number" min="0" step="0.01" placeholder="动态可不填" class="w-full rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
            </div>
          </div>
          <div class="md:col-span-2 flex justify-end gap-3 pt-2">
            <button @click="cancelPostForm" class="px-4 py-2 text-sm text-gray-500 hover:text-gray-700">取消</button>
            <button @click="submitPostForm" :disabled="publishingPost" class="rounded-lg bg-artisan-500 px-6 py-2 text-sm font-medium text-white transition-colors hover:bg-artisan-600 disabled:opacity-50">
              {{ publishingPost ? '保存中...' : (editingPostId ? '保存修改' : '发布内容') }}
            </button>
          </div>
        </div>
      </div>

      <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
        <div class="mb-4 flex items-center justify-between">
          <h3 class="font-bold text-gray-800">我的社区内容</h3>
          <span class="text-sm text-gray-400">{{ communityPosts.length }} 条</span>
        </div>

        <div v-if="communityLoading" class="py-12 text-center text-gray-400">加载中...</div>
        <div v-else-if="communityPosts.length === 0" class="py-12 text-center text-gray-400">暂无社区内容，先发布第一条吧。</div>
        <div v-else class="space-y-4">
          <article v-for="post in communityPosts" :key="post.id" class="overflow-hidden rounded-xl border border-gray-100 bg-gray-50/70">
            <div class="p-5">
              <div class="flex items-start justify-between gap-4">
                <div>
                  <div class="mb-2 flex items-center gap-2">
                    <span class="rounded-full bg-artisan-100 px-2.5 py-1 text-xs font-medium text-artisan-700">{{ postTypeLabelMap[post.type] || post.type }}</span>
                    <span :class="['rounded-full px-2.5 py-1 text-xs font-medium', postAuditClassMap[post.auditStatus] || 'bg-gray-100 text-gray-600']">{{ postAuditLabelMap[post.auditStatus] || post.auditStatus || '待审核' }}</span>
                    <span class="text-xs text-gray-400">{{ formatPostTime(post.createdAt) }}</span>
                  </div>
                  <h4 v-if="post.title" class="text-lg font-bold text-gray-800">{{ post.title }}</h4>
                </div>
                <div class="flex items-start gap-3">
                  <button @click="handleEditPost(post)" class="text-sm text-artisan-600 hover:text-artisan-700">编辑</button>
                  <button @click="handleDeletePost(post)" class="text-sm text-red-500 hover:text-red-600">删除</button>
                  <div v-if="post.price" class="font-bold text-artisan-600">¥{{ Number(post.price).toFixed(2) }}</div>
                </div>
              </div>

              <p class="mt-3 whitespace-pre-line text-sm leading-6 text-gray-600">{{ post.content }}</p>

              <div v-if="post.images && post.images.length > 0" class="mt-4 grid grid-cols-1 gap-3 md:grid-cols-2">
                <img v-for="(image, index) in post.images" :key="`${post.id}-${index}`" :src="image" @error="onImageError" :alt="post.title || post.id" class="h-48 w-full rounded-lg border border-gray-100 object-cover" />
              </div>

              <div v-if="post.tags && post.tags.length > 0" class="mt-4 flex flex-wrap gap-2">
                <span v-for="tag in post.tags" :key="`${post.id}-${tag}`" class="rounded-full border border-gray-200 bg-white px-2.5 py-1 text-xs text-gray-600">#{{ tag }}</span>
              </div>

              <div v-if="post.auditComment" class="mt-4 rounded-lg border border-amber-100 bg-amber-50 px-4 py-3 text-sm text-amber-700">
                审核备注：{{ post.auditComment }}
              </div>
            </div>

            <div class="flex justify-between border-t border-gray-100 bg-white/70 px-5 py-3 text-xs text-gray-500">
              <span>作者：{{ post.artisanName }}</span>
              <span>点赞 {{ post.likes || 0 }} · 评论 {{ post.comments || 0 }}</span>
            </div>
          </article>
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

