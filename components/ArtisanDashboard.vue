<script setup>
import { ref, reactive, watch, computed } from 'vue'
import {
  getMyProducts,
  createProduct,
  getCategories,
  getOrders,
  getCustomRequests,
  getCommunityPosts,
  publishCommunityPost,
  updateCommunityPost,
  deleteCommunityPost,
  likePost,
  blockUser,
  unblockUser,
  getBlockedUsers,
} from '../services/apiService.js'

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
// 社区视图：'mine' 我的帖子 / 'all' 全部帖子
const communityView = ref('mine')
// 当前用户拉黑的用户 ID 集合（用于 UI 状态与二次确认）
const blockedSet = ref(new Set())

const newProduct = reactive({
  name: '',
  subTitle: '',
  categoryId: '',
  priceMin: '',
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
  }
}

const loadMyProducts = async () => {
  productsLoading.value = true
  try {
    myProducts.value = await getMyProducts() || []
  } catch (error) {
    console.error('获取商品列表失败', error)
    myProducts.value = []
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
  }
}

const handleCreateProduct = async () => {
  if (!newProduct.name) return alert('商品名称不能为空')
  if (!newProduct.categoryId) return alert('请选择分类')
  if (!newProduct.priceMin || Number(newProduct.priceMin) <= 0) return alert('请输入有效价格')

  creating.value = true
  try {
    const images = newProduct.mainImages
      ? newProduct.mainImages.split(',').map((item) => item.trim()).filter(Boolean)
      : []

    await createProduct({
      name: newProduct.name,
      subTitle: newProduct.subTitle || undefined,
      categoryId: Number(newProduct.categoryId),
      priceMin: Number(newProduct.priceMin),
      mainImages: images.length > 0 ? images : undefined,
      detailHtml: newProduct.detailHtml || undefined,
      type: newProduct.type,
    })

    Object.assign(newProduct, {
      name: '',
      subTitle: '',
      categoryId: '',
      priceMin: '',
      mainImages: '',
      detailHtml: '',
      type: 1,
    })
    showCreateForm.value = false
    await loadMyProducts()
    await loadStats()
    alert('商品上架成功')
  } catch (error) {
    console.error('上架商品失败', error)
    alert(error.message || '上架失败，请重试')
  } finally {
    creating.value = false
  }
}

const loadCommunityPosts = async () => {
  communityLoading.value = true
  try {
    // 先加载拉黑列表，后端会据此过滤；前端再同步 UI 状态
    try {
      const blocked = await getBlockedUsers()
      blockedSet.value = new Set((blocked || []).map(String))
    } catch (e) {
      blockedSet.value = new Set()
    }
    const artisanId = communityView.value === 'mine' ? props.user?.id : null
    communityPosts.value = await getCommunityPosts({ artisanId }) || []
  } catch (error) {
    console.error('获取社区帖子失败', error)
    communityPosts.value = []
  } finally {
    communityLoading.value = false
  }
}

const switchCommunityView = (view) => {
  if (communityView.value === view) return
  communityView.value = view
  loadCommunityPosts()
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
}

const formatPostTime = (timestamp) => {
  if (!timestamp) return '-'
  return new Date(timestamp).toLocaleString()
}

const handlePublishPost = async () => {
  await submitPostForm()
}

const submitPostForm = async () => {
  if (!newPost.title.trim() && !newPost.content.trim()) {
    alert('请填写标题或内容')
    return
  }
  publishingPost.value = true
  try {
    const images = newPost.images
      ? newPost.images.split(',').map((item) => item.trim()).filter(Boolean)
      : []
    const tags = newPost.tags
      ? newPost.tags.split(/[,\uFF0C]/).map((item) => item.trim()).filter(Boolean)
      : []
    const payload = {
      type: newPost.type,
      title: newPost.title.trim() || undefined,
      content: newPost.content.trim() || undefined,
      images,
      tags,
      price: newPost.price ? Number(newPost.price) : undefined,
    }
    const isEditing = !!editingPostId.value
    if (isEditing) {
      await updateCommunityPost(editingPostId.value, payload)
    } else {
      await publishCommunityPost(payload)
    }
    resetPostForm()
    showPublishForm.value = false
    await loadCommunityPosts()
    alert(isEditing ? '内容已更新' : '内容已发布')
  } catch (error) {
    console.error('提交内容失败', error)
    alert(error.message || '提交内容失败')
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
    images: Array.isArray(post.images) ? post.images.join(', ') : '',
    tags: Array.isArray(post.tags) ? post.tags.join(', ') : '',
    price: post.price ?? '',
  })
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
  if (!window.confirm('确认删除这条内容吗？')) {
    return
  }
  try {
    await deleteCommunityPost(post.id)
    if (editingPostId.value === post.id) {
      cancelPostForm()
    }
    await loadCommunityPosts()
    alert('内容已删除')
  } catch (error) {
    console.error('删除内容失败', error)
    alert(error.message || '删除内容失败')
  }
}

const handleLikePost = async (post) => {
  try {
    const liked = await likePost(post.id)
    // 乐观更新：本地计数先变化，避免等待刷新
    post.likes = Math.max(0, (post.likes || 0) + (liked ? 1 : -1))
    post.liked = liked
  } catch (error) {
    console.error('点赞操作失败', error)
    alert(error.message || '点赞操作失败')
  }
}

const handleBlockPost = async (post) => {
  const artisanId = post.artisanId
  if (!artisanId) return
  const isBlocked = blockedSet.value.has(String(artisanId))
  const action = isBlocked ? '取消拉黑' : '拉黑'
  if (!window.confirm(`确认${action}该作者（${post.artisanName || '未知'}）？`)) {
    return
  }
  try {
    if (isBlocked) {
      await unblockUser(artisanId)
      blockedSet.value.delete(String(artisanId))
      alert('已取消拉黑')
    } else {
      await blockUser(artisanId)
      blockedSet.value.add(String(artisanId))
      alert('已拉黑，该作者的帖子将不再显示')
    }
    await loadCommunityPosts()
  } catch (error) {
    console.error('拉黑操作失败', error)
    alert(error.message || '拉黑操作失败')
  }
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
      <div class="flex justify-between items-end mb-6">
        <div>
          <h1 class="text-3xl font-serif font-bold text-gray-800">匠人中心</h1>
          <p class="text-gray-500 mt-1">欢迎回来，{{ userName }}。当前工作台已接入真实订单、商品和定制需求数据。</p>
        </div>
      </div>
      <div class="flex border-b border-gray-200">
        <button @click="activeTab = 'worktable'" :class="['px-6 py-3 font-medium text-sm transition-colors relative', activeTab === 'worktable' ? 'text-artisan-600' : 'text-gray-500 hover:text-gray-700']">
          工作台
          <span v-if="activeTab === 'worktable'" class="absolute bottom-0 left-0 w-full h-0.5 bg-artisan-500"></span>
        </button>
        <button @click="activeTab = 'products'" :class="['px-6 py-3 font-medium text-sm transition-colors relative', activeTab === 'products' ? 'text-artisan-600' : 'text-gray-500 hover:text-gray-700']">
          商品管理
          <span v-if="activeTab === 'products'" class="absolute bottom-0 left-0 w-full h-0.5 bg-artisan-500"></span>
        </button>
        <button @click="activeTab = 'community'" :class="['px-6 py-3 font-medium text-sm transition-colors relative', activeTab === 'community' ? 'text-artisan-600' : 'text-gray-500 hover:text-gray-700']">
          社区
          <span v-if="activeTab === 'community'" class="absolute bottom-0 left-0 w-full h-0.5 bg-artisan-500"></span>
        </button>
      </div>
    </div>

    <div v-if="activeTab === 'worktable'" class="space-y-8 animate-fade-in">
      <div class="grid grid-cols-1 md:grid-cols-3 gap-6">
        <div class="bg-white rounded-xl shadow-sm border border-gray-100 p-6 flex items-center space-x-4">
          <div class="w-12 h-12 rounded-full flex items-center justify-center bg-orange-500 text-white">
            <svg class="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M20 7l-8-4-8 4m16 0l-8 4m8-4v10l-8 4m0-10L4 7m8 4v10M4 7v10l8 4"></path></svg>
          </div>
          <div><p class="text-sm text-gray-500">待发货订单</p><h3 class="text-2xl font-bold text-gray-800">{{ stats.pendingOrders }}</h3></div>
        </div>
        <div class="bg-white rounded-xl shadow-sm border border-gray-100 p-6 flex items-center space-x-4">
          <div class="w-12 h-12 rounded-full flex items-center justify-center bg-blue-500 text-white">
            <svg class="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 11H5m14 0a2 2 0 012 2v6a2 2 0 01-2 2H5a2 2 0 01-2-2v-6a2 2 0 012-2m14 0V9a2 2 0 00-2-2M5 11V9a2 2 0 012-2m0 0V5a2 2 0 012-2h6a2 2 0 012 2v2M7 7h10"></path></svg>
          </div>
          <div><p class="text-sm text-gray-500">在售商品</p><h3 class="text-2xl font-bold text-gray-800">{{ stats.totalProducts }}</h3></div>
        </div>
        <div class="bg-white rounded-xl shadow-sm border border-gray-100 p-6 flex items-center space-x-4">
          <div class="w-12 h-12 rounded-full flex items-center justify-center bg-purple-500 text-white">
            <svg class="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15.232 5.232l3.536 3.536m-2.036-5.036a2.5 2.5 0 113.536 3.536L6.5 21.036H3v-3.572L16.732 3.732z"></path></svg>
          </div>
          <div><p class="text-sm text-gray-500">进行中定制</p><h3 class="text-2xl font-bold text-gray-800">{{ stats.activeRequests }}</h3></div>
        </div>
      </div>

      <div class="grid grid-cols-1 lg:grid-cols-2 gap-8">
        <div class="bg-white rounded-xl shadow-sm border border-gray-100 p-6">
          <h2 class="font-bold text-gray-800 mb-4">待办事项</h2>
          <ul v-if="pendingShipOrders.length > 0" class="space-y-3">
            <li v-for="order in pendingShipOrders" :key="order.id" class="flex items-center justify-between p-3 bg-red-50 rounded-lg border border-red-100">
              <div class="text-red-700 text-sm">
                <div class="font-semibold">订单 #{{ order.id }}</div>
                <div class="text-xs text-red-600 mt-0.5">金额: ¥{{ order.totalAmount }} | 商品数: {{ order.items?.length || 0 }}</div>
              </div>
              <span class="text-xs text-red-500">{{ new Date(order.createdAt).toLocaleDateString() }}</span>
            </li>
          </ul>
          <p v-else class="text-gray-400 text-sm py-4 text-center">暂无待发货订单</p>
        </div>
        <div class="bg-white rounded-xl shadow-sm border border-gray-100 p-6">
          <h2 class="font-bold text-gray-800 mb-4">系统公告</h2>
          <div class="space-y-4">
            <div class="text-sm text-gray-600">
              <span class="font-bold block text-gray-800 mb-1">欢迎使用匠心坊</span>
              你可以在“商品管理”中上架新商品，在订单页面处理发货，在定制管理中跟进客户需求。
            </div>
          </div>
        </div>
      </div>
    </div>

    <div v-if="activeTab === 'products'" class="space-y-6 animate-fade-in">
      <div class="flex justify-between items-center">
        <h2 class="text-xl font-bold text-gray-800">我的商品</h2>
        <button @click="showCreateForm = !showCreateForm" class="bg-artisan-500 hover:bg-artisan-600 text-white px-5 py-2.5 rounded-lg text-sm font-medium transition-colors flex items-center">
          <svg class="w-4 h-4 mr-2" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 4v16m8-8H4"></path></svg>
          {{ showCreateForm ? '收起表单' : '新建商品' }}
        </button>
      </div>

      <div v-if="showCreateForm" class="bg-white rounded-xl shadow-sm border border-gray-100 p-6">
        <h3 class="font-bold text-gray-800 mb-4 flex items-center">
          <svg class="w-5 h-5 mr-2 text-artisan-500" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 4v16m8-8H4"></path></svg>
          上架新商品
        </h3>
        <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div><label class="block text-sm font-medium text-gray-700 mb-1">商品名称 *</label><input type="text" v-model="newProduct.name" class="w-full border border-gray-200 rounded-lg px-4 py-2.5 text-sm focus:ring-2 focus:ring-artisan-500 outline-none" /></div>
          <div><label class="block text-sm font-medium text-gray-700 mb-1">副标题</label><input type="text" v-model="newProduct.subTitle" class="w-full border border-gray-200 rounded-lg px-4 py-2.5 text-sm focus:ring-2 focus:ring-artisan-500 outline-none" /></div>
          <div>
            <label class="block text-sm font-medium text-gray-700 mb-1">分类 *</label>
            <select v-model="newProduct.categoryId" class="w-full border border-gray-200 rounded-lg px-4 py-2.5 text-sm focus:ring-2 focus:ring-artisan-500 outline-none bg-white">
              <option value="">请选择分类</option>
              <option v-for="cat in categoryList" :key="cat.id" :value="cat.id">{{ cat.name }}</option>
            </select>
          </div>
          <div><label class="block text-sm font-medium text-gray-700 mb-1">价格 *</label><input type="number" min="0" step="0.01" v-model="newProduct.priceMin" class="w-full border border-gray-200 rounded-lg px-4 py-2.5 text-sm focus:ring-2 focus:ring-artisan-500 outline-none" /></div>
          <div class="md:col-span-2"><label class="block text-sm font-medium text-gray-700 mb-1">图片 URL</label><input type="text" v-model="newProduct.mainImages" class="w-full border border-gray-200 rounded-lg px-4 py-2.5 text-sm focus:ring-2 focus:ring-artisan-500 outline-none" /></div>
          <div class="md:col-span-2"><label class="block text-sm font-medium text-gray-700 mb-1">商品详情</label><textarea :rows="3" v-model="newProduct.detailHtml" class="w-full border border-gray-200 rounded-lg px-4 py-3 text-sm focus:ring-2 focus:ring-artisan-500 outline-none resize-none"></textarea></div>
          <div>
            <label class="block text-sm font-medium text-gray-700 mb-1">商品类型</label>
            <div class="flex space-x-4 mt-2">
              <label class="flex items-center cursor-pointer"><input type="radio" :checked="newProduct.type === 1" @change="newProduct.type = 1" class="mr-2 text-artisan-600" /><span class="text-sm text-gray-700">成品</span></label>
              <label class="flex items-center cursor-pointer"><input type="radio" :checked="newProduct.type === 2" @change="newProduct.type = 2" class="mr-2 text-artisan-600" /><span class="text-sm text-gray-700">支持定制</span></label>
            </div>
          </div>
        </div>
        <div class="flex justify-end pt-4 mt-4 border-t border-gray-100">
          <button @click="showCreateForm = false" class="px-4 py-2 text-sm text-gray-500 hover:text-gray-700 mr-3">取消</button>
          <button @click="handleCreateProduct" :disabled="creating" class="bg-artisan-500 hover:bg-artisan-600 text-white px-6 py-2 rounded-lg text-sm font-medium transition-colors disabled:opacity-50">{{ creating ? '提交中...' : '确认上架' }}</button>
        </div>
      </div>

      <div v-if="productsLoading" class="text-center py-12 text-gray-400">加载中...</div>
      <div v-else-if="myProducts.length === 0" class="bg-white rounded-xl shadow-sm border border-gray-100 p-12 text-center">
        <p class="text-gray-500 mb-2">你还没有上架任何商品</p>
        <p class="text-gray-400 text-sm">点击上方“上架新商品”开始发布</p>
      </div>
      <div v-else class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
        <div v-for="product in myProducts" :key="product.id" class="bg-white rounded-xl shadow-sm border border-gray-100 overflow-hidden hover:shadow-md transition-shadow">
          <img v-if="product.images && product.images.length > 0" :src="product.images[0]" :alt="product.name" class="w-full h-40 object-cover" />
          <div v-else class="w-full h-40 bg-gray-100 flex items-center justify-center text-gray-400">
            <svg class="w-12 h-12" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="1" d="M4 16l4.586-4.586a2 2 0 012.828 0L16 16m-2-2l1.586-1.586a2 2 0 012.828 0L20 14m-6-6h.01M6 20h12a2 2 0 002-2V6a2 2 0 00-2-2H6a2 2 0 00-2 2v12a2 2 0 002 2z"></path></svg>
          </div>
          <div class="p-4">
            <div class="flex justify-between items-start mb-2">
              <h3 class="font-bold text-gray-800 text-sm truncate flex-1">{{ product.name }}</h3>
              <span :class="['ml-2 px-2 py-0.5 rounded text-xs font-medium', product.status === 'active' ? 'bg-green-100 text-green-700' : 'bg-red-100 text-red-700']">{{ product.status === 'active' ? '在售' : '已下架' }}</span>
            </div>
            <p v-if="product.description" class="text-gray-500 text-xs mb-2 truncate">{{ product.description }}</p>
            <div class="flex justify-between items-center">
              <span class="text-artisan-600 font-bold">¥{{ product.price }}</span>
              <span class="text-xs text-gray-400">{{ product.category }}</span>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div v-if="false && activeTab === 'community'" class="space-y-6 animate-fade-in">
      <div class="bg-white rounded-xl shadow-sm border border-gray-100 p-8">
        <h3 class="font-bold text-gray-800 mb-3">社区功能暂未接入后端</h3>
        <p class="text-sm text-gray-500 leading-6">
          当前版本优先打通交易主链路。匠人工作台中的“工作台”和“商品管理”已接入真实数据。
          社区内容发布与互动将在后续单独接入。
        </p>
      </div>
      <div class="bg-white rounded-xl shadow-sm border border-gray-100 p-6">
        <h3 class="font-bold text-gray-800 mb-4">当前可用能力</h3>
        <ul class="space-y-3 text-sm text-gray-600">
          <li>查看待发货订单、在售商品数量和进行中的定制需求</li>
          <li>创建商品并查看自己的商品列表</li>
          <li>通过订单页面处理已支付订单的发货流程</li>
        </ul>
      </div>
    </div>

    <div v-if="activeTab === 'community'" class="space-y-6 animate-fade-in">
      <div class="grid grid-cols-1 md:grid-cols-3 gap-4">
        <div class="bg-white rounded-xl shadow-sm border border-gray-100 p-5">
          <div class="text-sm text-gray-500">帖子总数</div>
          <div class="text-2xl font-bold text-gray-800 mt-2">{{ communityStats.total }}</div>
        </div>
        <div class="bg-white rounded-xl shadow-sm border border-gray-100 p-5">
          <div class="text-sm text-gray-500">文章</div>
          <div class="text-2xl font-bold text-gray-800 mt-2">{{ communityStats.article }}</div>
        </div>
        <div class="bg-white rounded-xl shadow-sm border border-gray-100 p-5">
          <div class="text-sm text-gray-500">课程</div>
          <div class="text-2xl font-bold text-gray-800 mt-2">{{ communityStats.course }}</div>
        </div>
      </div>

      <div class="bg-white rounded-xl shadow-sm border border-gray-100 p-6">
        <div class="flex justify-between items-center">
          <div>
            <h3 class="font-bold text-gray-800">发布社区内容</h3>
            <p class="text-sm text-gray-500 mt-1">支持动态、文章和课程帖，发布后会进入你的社区中心</p>
          </div>
          <button @click="togglePostForm" class="bg-artisan-500 hover:bg-artisan-600 text-white px-5 py-2.5 rounded-lg text-sm font-medium transition-colors">
            {{ showPublishForm ? '收起表单' : '新建帖子' }}
          </button>
        </div>

        <div v-if="showPublishForm" class="mt-6 grid grid-cols-1 md:grid-cols-2 gap-4">
          <div>
            <label class="block text-sm font-medium text-gray-700 mb-1">内容类型</label>
            <select v-model="newPost.type" class="w-full border border-gray-200 rounded-lg px-4 py-2.5 text-sm focus:ring-2 focus:ring-artisan-500 outline-none bg-white">
              <option value="dynamic">动态</option>
              <option value="article">文章</option>
              <option value="course">课程</option>
            </select>
          </div>
          <div>
            <label class="block text-sm font-medium text-gray-700 mb-1">标题</label>
            <input v-model="newPost.title" type="text" class="w-full border border-gray-200 rounded-lg px-4 py-2.5 text-sm focus:ring-2 focus:ring-artisan-500 outline-none" />
          </div>
          <div class="md:col-span-2">
            <label class="block text-sm font-medium text-gray-700 mb-1">内容</label>
            <textarea v-model="newPost.content" :rows="4" class="w-full border border-gray-200 rounded-lg px-4 py-3 text-sm focus:ring-2 focus:ring-artisan-500 outline-none resize-none"></textarea>
          </div>
          <div>
            <label class="block text-sm font-medium text-gray-700 mb-1">图片 URL</label>
            <input v-model="newPost.images" type="text" placeholder="多个用英文逗号分隔" class="w-full border border-gray-200 rounded-lg px-4 py-2.5 text-sm focus:ring-2 focus:ring-artisan-500 outline-none" />
          </div>
          <div>
            <label class="block text-sm font-medium text-gray-700 mb-1">标签</label>
            <input v-model="newPost.tags" type="text" placeholder="多个用逗号分隔" class="w-full border border-gray-200 rounded-lg px-4 py-2.5 text-sm focus:ring-2 focus:ring-artisan-500 outline-none" />
          </div>
          <div class="md:col-span-2 flex justify-end">
            <div class="w-full md:w-56">
              <label class="block text-sm font-medium text-gray-700 mb-1">价格</label>
              <input v-model="newPost.price" type="number" min="0" step="0.01" placeholder="动态可不填" class="w-full border border-gray-200 rounded-lg px-4 py-2.5 text-sm focus:ring-2 focus:ring-artisan-500 outline-none" />
            </div>
          </div>
          <div class="md:col-span-2 flex justify-end gap-3 pt-2">
            <button @click="cancelPostForm" class="px-4 py-2 text-sm text-gray-500 hover:text-gray-700">取消</button>
            <button @click="submitPostForm" :disabled="publishingPost" class="bg-artisan-500 hover:bg-artisan-600 text-white px-6 py-2 rounded-lg text-sm font-medium transition-colors disabled:opacity-50">
              {{ publishingPost ? '保存中...' : (editingPostId ? '保存修改' : '发布内容') }}
            </button>
          </div>
        </div>
      </div>

      <div class="bg-white rounded-xl shadow-sm border border-gray-100 p-6">
        <div class="flex flex-wrap items-center justify-between gap-3 mb-4">
          <div>
            <h3 class="font-bold text-gray-800">社区内容</h3>
            <div class="flex items-center mt-1 rounded-lg bg-gray-100 p-0.5 text-sm">
              <button @click="switchCommunityView('mine')"
                :class="['px-3 py-1 rounded-md font-medium transition-colors', communityView === 'mine' ? 'bg-white text-artisan-600 shadow-sm' : 'text-gray-500 hover:text-gray-700']">
                我的
              </button>
              <button @click="switchCommunityView('all')"
                :class="['px-3 py-1 rounded-md font-medium transition-colors', communityView === 'all' ? 'bg-white text-artisan-600 shadow-sm' : 'text-gray-500 hover:text-gray-700']">
                全部
              </button>
            </div>
          </div>
          <span class="text-sm text-gray-400">{{ communityPosts.length }} 条</span>
        </div>

        <div v-if="communityLoading" class="text-center py-12 text-gray-400">加载中...</div>
        <div v-else-if="communityPosts.length === 0" class="text-center py-12 text-gray-400">
          暂无社区内容，先发布第一条帖子吧
        </div>
        <div v-else class="space-y-4">
          <article v-for="post in communityPosts" :key="post.id" class="rounded-xl border border-gray-100 bg-gray-50/70 overflow-hidden">
            <div class="p-5">
              <div class="flex justify-between items-start gap-4">
                <div>
                  <div class="flex items-center gap-2 mb-2">
                    <span class="px-2.5 py-1 rounded-full text-xs font-medium bg-artisan-100 text-artisan-700">{{ post.type }}</span>
                    <span class="text-xs text-gray-400">{{ formatPostTime(post.createdAt) }}</span>
                  </div>
                  <h4 v-if="post.title" class="text-lg font-bold text-gray-800">{{ post.title }}</h4>
                </div>
                <div class="flex items-start gap-3">
                  <button @click="handleEditPost(post)" class="text-sm text-artisan-600 hover:text-artisan-700">编辑</button>
                  <button @click="handleDeletePost(post)" class="text-sm text-red-500 hover:text-red-600">删除</button>
                  <div v-if="post.price" class="text-artisan-600 font-bold">¥{{ Number(post.price).toFixed(2) }}</div>
                </div>
              </div>

              <p class="text-sm text-gray-600 leading-6 mt-3 whitespace-pre-line">{{ post.content }}</p>

              <div v-if="post.images && post.images.length > 0" class="grid grid-cols-1 md:grid-cols-2 gap-3 mt-4">
                <img v-for="(image, index) in post.images" :key="`${post.id}-${index}`" :src="image" :alt="post.title || post.id" class="w-full h-48 object-cover rounded-lg border border-gray-100" />
              </div>

              <div class="flex flex-wrap gap-2 mt-4" v-if="post.tags && post.tags.length > 0">
                <span v-for="tag in post.tags" :key="`${post.id}-${tag}`" class="px-2.5 py-1 rounded-full text-xs bg-white border border-gray-200 text-gray-600">
                  #{{ tag }}
                </span>
              </div>
            </div>

            <div class="px-5 py-3 border-t border-gray-100 bg-white/70 flex items-center justify-between gap-3">
              <span class="text-xs text-gray-500">作者：{{ post.artisanName }}</span>
              <div class="flex items-center gap-3">
                <button @click="handleLikePost(post)"
                  :class="['flex items-center gap-1 text-xs px-2.5 py-1 rounded-full border transition-colors', post.liked ? 'bg-rose-50 border-rose-200 text-rose-600' : 'border-gray-200 text-gray-500 hover:text-rose-600 hover:border-rose-200']">
                  <svg class="w-3.5 h-3.5" :class="post.liked ? 'fill-current' : 'fill-none'" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2">
                    <path stroke-linecap="round" stroke-linejoin="round" d="M4.318 6.318a4.5 4.5 0 000 6.364L12 20.364l7.682-7.682a4.5 4.5 0 00-6.364-6.364L12 7.636l-1.318-1.318a4.5 4.5 0 00-6.364 0z"></path>
                  </svg>
                  <span>{{ post.likes || 0 }}</span>
                </button>
                <button v-if="post.artisanId !== props.user?.id" @click="handleBlockPost(post)"
                  :class="['flex items-center gap-1 text-xs px-2.5 py-1 rounded-full border transition-colors', post.artisanBlocked ? 'bg-gray-100 border-gray-300 text-gray-500' : 'border-gray-200 text-gray-500 hover:text-red-600 hover:border-red-200']">
                  <svg class="w-3.5 h-3.5" fill="none" stroke="currentColor" viewBox="0 0 24 24" stroke-width="2">
                    <path stroke-linecap="round" stroke-linejoin="round" d="M18.364 18.364A9 9 0 005.636 5.636m12.728 12.728A9 9 0 015.636 5.636m12.728 12.728L5.636 5.636"></path>
                  </svg>
                  <span>{{ post.artisanBlocked ? '已拉黑' : '拉黑' }}</span>
                </button>
                <span class="text-xs text-gray-400">评论 {{ post.comments || 0 }}</span>
              </div>
            </div>
          </article>
        </div>
      </div>
    </div>
  </div>
</template>
