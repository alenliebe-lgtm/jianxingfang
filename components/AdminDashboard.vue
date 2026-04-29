<script setup>
import { computed, ref, watch } from 'vue'
import {
  getAdminCommunityPosts,
  getAdminStats,
  getAllProductsAdmin,
  getCustomOrders,
  getOrders,
  getPendingArtisans,
  getUsers,
  refundCustomOrder,
  refundOrder,
  reviewCommunityPost,
  updateProductStatus,
  updateUserStatus,
  verifyArtisan,
} from '../services/apiService.js'
import { onAvatarError, onImageError } from '../services/imageFallback.js'
import FeedbackDialog from './FeedbackDialog.vue'
import { useDialogFeedback } from '../services/useDialogFeedback.js'
import AdManagement from './AdManagement.vue'
import CategoryManagement from './CategoryManagement.vue'
import TagManagement from './TagManagement.vue'
import FinanceManagement from './FinanceManagement.vue'

const emit = defineEmits(['logout'])

const activeTab = ref('overview')
const stats = ref(null)
const pendingArtisans = ref([])
const allProducts = ref([])
const allOrders = ref([])
const users = ref([])
const userSearch = ref('')
const communityPosts = ref([])
const communityStatus = ref('PENDING')
const reviewComment = ref('')
const reviewingPostId = ref(null)
const notice = ref({ type: 'success', message: '' })

const { dialog, showAlert, showConfirm, closeDialog, handleDialogConfirm } = useDialogFeedback()

const sidebarItems = [
  { id: 'overview', label: '概览', icon: 'M4 6a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2H6a2 2 0 01-2-2V6zM14 6a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2h-2a2 2 0 01-2-2V6zM4 16a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2H6a2 2 0 01-2-2v-2zM14 16a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2h-2a2 2 0 01-2-2v-2z' },
  { id: 'users', label: '用户与审核', icon: 'M12 4.354a4 4 0 110 5.292M15 21H3v-1a6 6 0 0112 0v1zm0 0h6v-1a6 6 0 00-9-5.197M13 7a4 4 0 11-8 0 4 4 0 018 0z' },
  { id: 'commerce', label: '商品与订单', icon: 'M16 11V7a4 4 0 00-8 0v4M5 9h14l1 12H4L5 9z' },
  { id: 'community', label: '内容审核', icon: 'M7 8h10M7 12h6m-8 8h14a2 2 0 002-2V6a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z' },
  { id: 'ads', label: '广告位管理', icon: 'M19 11H5m14 0a2 2 0 012 2v6a2 2 0 01-2 2H5a2 2 0 01-2-2v-6a2 2 0 012-2m14 0V9a2 2 0 00-2-2M5 11V9a2 2 0 012-2m0 0V5a2 2 0 012-2h6a2 2 0 012 2v2M7 7h10' },
  { id: 'category', label: '分类管理', icon: 'M19 11H5m14 0a2 2 0 012 2v6a2 2 0 01-2 2H5a2 2 0 01-2-2v-6a2 2 0 012-2m14 0V9a2 2 0 00-2-2M5 11V9a2 2 0 012-2m0 0V5a2 2 0 012-2h6a2 2 0 012 2v2M7 7h10' },
  { id: 'tag', label: '标签管理', icon: 'M7 7h.01M7 3h5c.512 0 1.024.195 1.414.586l7 7a2 2 0 010 2.828l-7 7a2 2 0 01-2.828 0l-7-7A1.994 1.994 0 013 12V7a4 4 0 014-4z' },
  { id: 'finance', label: '财务对账', icon: 'M9 19v-6a2 2 0 00-2-2H5a2 2 0 00-2 2v6a2 2 0 002 2h2a2 2 0 002-2zm0 0V9a2 2 0 012-2h2a2 2 0 012 2v10m-6 0a2 2 0 002 2h2a2 2 0 002-2m0 0V5a2 2 0 012-2h2a2 2 0 012 2v14a2 2 0 01-2 2h-2a2 2 0 01-2-2z' },
]

const filteredUsers = computed(() =>
  users.value.filter((user) => (user.name || '').toLowerCase().includes(userSearch.value.toLowerCase())),
)

const pendingCommunityCount = computed(() => communityPosts.value.filter((post) => post.auditStatus === 'PENDING').length)

const setNotice = (message, type = 'success') => {
  notice.value = { message, type }
  window.clearTimeout(setNotice.timer)
  setNotice.timer = window.setTimeout(() => {
    notice.value = { type: 'success', message: '' }
  }, 2800)
}
setNotice.timer = null

const loadData = async () => {
  try {
    if (activeTab.value === 'overview') {
      const [statsData, artisans, posts] = await Promise.all([
        getAdminStats(),
        getPendingArtisans(),
        getAdminCommunityPosts('PENDING'),
      ])
      stats.value = statsData
      pendingArtisans.value = artisans || []
      communityPosts.value = posts || []
      return
    }

    if (activeTab.value === 'users') {
      const [artisans, userList] = await Promise.all([getPendingArtisans(), getUsers()])
      pendingArtisans.value = artisans || []
      users.value = userList || []
      return
    }

    if (activeTab.value === 'commerce') {
      const [productsPage, ordersPage, customOrders] = await Promise.all([
        getAllProductsAdmin(),
        getOrders({ page: 0, size: 100 }),
        getCustomOrders(),
      ])
      allProducts.value = productsPage?.content || productsPage || []
      const standardOrders = (ordersPage?.content || []).map((order) => ({ ...order, orderType: 'standard', sourceId: order.id }))
      const normalizedCustomOrders = (customOrders || []).map((order) => ({
        id: `custom-${order.id}`,
        sourceId: order.id,
        orderType: 'custom',
        orderNo: `CUST-${order.id}`,
        totalAmount: order.quotedPrice ?? order.budgetMax ?? order.budgetMin ?? '-',
        status: order.subStatus === 'REFUND_REQUESTED' ? 'refund_requested' : (order.subStatus === 'REFUNDED' ? 'refunded' : 'custom'),
        buyer: { name: order.buyerName || '-' },
      }))
      allOrders.value = [...standardOrders, ...normalizedCustomOrders]
      return
    }

    if (activeTab.value === 'community') {
      communityPosts.value = await getAdminCommunityPosts(communityStatus.value)
    }

    // 广告位、分类、标签、财务 tab 由各自组件自行管理数据
    if (activeTab.value === 'ads' || activeTab.value === 'category' || activeTab.value === 'tag' || activeTab.value === 'finance') {
      return
    }
  } catch (error) {
    console.error('加载管理后台数据失败', error)
    showAlert(error.message || '加载管理后台数据失败')
  }
}

watch(activeTab, () => {
  loadData()
}, { immediate: true })

watch(communityStatus, () => {
  if (activeTab.value === 'community') {
    loadData()
  }
})

const handleVerifyArtisan = async (id, approved) => {
  showConfirm(`确认${approved ? '通过' : '拒绝'}该匠人申请吗？`, async () => {
    try {
      await verifyArtisan(id, approved)
      pendingArtisans.value = pendingArtisans.value.filter((item) => item.id !== id)
      setNotice(approved ? '匠人申请已通过' : '匠人申请已驳回')
    } catch (error) {
      showAlert(error.message || '审核失败')
    }
  }, { title: '处理匠人审核' })
}

const handleUserStatusChange = async (id, newStatus) => {
  showConfirm(`确定要${newStatus === 'banned' ? '封禁' : '解封'}该用户吗？`, async () => {
    try {
      await updateUserStatus(id, newStatus)
      users.value = users.value.map((user) => (user.id === id ? { ...user, status: newStatus } : user))
      setNotice('用户状态已更新')
    } catch (error) {
      showAlert(error.message || '更新用户状态失败')
    }
  }, { title: '更新用户状态', tone: newStatus === 'banned' ? 'danger' : 'primary' })
}

const handleProductStatus = async (id, status) => {
  const label = status === 0 ? '下架' : '恢复上架'
  showConfirm(`确定要${label}该商品吗？`, async () => {
    try {
      await updateProductStatus(id, status)
      await loadData()
      setNotice(`商品已${label}`)
    } catch (error) {
      showAlert(error.message || `${label}失败`)
    }
  }, { title: '商品状态调整', tone: status === 0 ? 'danger' : 'primary' })
}

const handleRefundOrder = async (order) => {
  showConfirm('确定对该订单执行退款吗？', async () => {
    try {
      if (order.orderType === 'custom') {
        await refundCustomOrder(order.sourceId)
      } else {
        await refundOrder(order.sourceId || order.id)
      }
      await loadData()
      setNotice('订单已退款')
    } catch (error) {
      showAlert(error.message || '退款失败')
    }
  }, { title: '订单退款', tone: 'danger' })
}

const openPostReview = (postId) => {
  reviewingPostId.value = postId
  reviewComment.value = ''
}

const submitPostReview = async (approved) => {
  if (!reviewingPostId.value) return
  try {
    await reviewCommunityPost(reviewingPostId.value, {
      approved,
      comment: reviewComment.value.trim() || undefined,
    })
    reviewingPostId.value = null
    reviewComment.value = ''
    await loadData()
    setNotice(approved ? '内容已通过审核' : '内容已驳回')
  } catch (error) {
    showAlert(error.message || '审核帖子失败')
  }
}

const statusLabelMap = {
  PENDING: '待审核',
  APPROVED: '已通过',
  REJECTED: '已驳回',
}

const postTypeLabelMap = {
  dynamic: '动态',
  article: '文章',
  course: '教程',
}

const statusClassMap = {
  PENDING: 'bg-amber-100 text-amber-700',
  APPROVED: 'bg-emerald-100 text-emerald-700',
  REJECTED: 'bg-rose-100 text-rose-700',
}

const productStatusLabel = (status) => (status === 'active' ? '在售' : '已下架')
const productStatusClass = (status) => (status === 'active' ? 'bg-emerald-100 text-emerald-700' : 'bg-rose-100 text-rose-700')
const displayOrderStatus = (status) => (status === 'refund_requested' ? '待退款' : orderStatusLabel(status))
const orderStatusLabel = (status) => ({ pending_payment: '待支付', paid: '待发货', shipped: '已发货', completed: '已完成', refunded: '已退款' }[status] || status)
</script>

<template>
  <div class="flex min-h-screen flex-col bg-gray-50">
    <header class="flex items-center justify-between bg-gray-900 px-8 py-4 text-white shadow-md">
      <div class="flex items-center space-x-3">
        <div class="rounded bg-artisan-500 px-2 py-1 text-xs font-bold">ADMIN</div>
        <h1 class="text-xl font-bold tracking-wide">匠心坊后台管理系统</h1>
      </div>
      <button @click="emit('logout')" class="flex items-center text-sm text-red-300 hover:text-red-200">
        <svg class="mr-1 h-4 w-4" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M17 16l4-4m0 0l-4-4m4 4H7m6 4v1a3 3 0 01-3 3H6a3 3 0 01-3-3V7a3 3 0 013-3h4a3 3 0 013 3v1"></path></svg>
        退出登录
      </button>
    </header>

    <div class="flex flex-1 overflow-hidden">
      <aside class="flex w-64 flex-col border-r border-gray-200 bg-white">
        <nav class="space-y-1 p-4">
          <button
            v-for="item in sidebarItems"
            :key="item.id"
            @click="activeTab = item.id"
            :class="['flex w-full items-center space-x-3 rounded-lg px-4 py-3 transition-colors', activeTab === item.id ? 'bg-artisan-50 font-bold text-artisan-600' : 'text-gray-600 hover:bg-gray-50']"
          >
            <svg class="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" :d="item.icon"></path></svg>
            <span>{{ item.label }}</span>
          </button>
        </nav>
      </aside>

      <main class="flex-1 overflow-y-auto p-8">
        <div v-if="notice.message" :class="['mb-6 rounded-xl border px-4 py-3 text-sm', notice.type === 'success' ? 'border-emerald-200 bg-emerald-50 text-emerald-700' : 'border-rose-200 bg-rose-50 text-rose-700']">
          {{ notice.message }}
        </div>

        <section v-if="activeTab === 'overview' && stats" class="space-y-8">
          <h2 class="text-2xl font-bold text-gray-800">平台概览</h2>
          <div class="grid grid-cols-1 gap-6 md:grid-cols-2 lg:grid-cols-4">
            <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm"><span class="mb-2 block text-sm font-medium text-gray-500">总交易额</span><span class="text-3xl font-bold text-emerald-600">¥{{ Number(stats.totalGMV || 0).toLocaleString() }}</span></div>
            <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm"><span class="mb-2 block text-sm font-medium text-gray-500">累计用户</span><span class="text-3xl font-bold text-blue-600">{{ stats.totalUsers }}</span></div>
            <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm"><span class="mb-2 block text-sm font-medium text-gray-500">活跃匠人</span><span class="text-3xl font-bold text-artisan-600">{{ stats.activeArtisans }}</span></div>
            <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm"><span class="mb-2 block text-sm font-medium text-gray-500">订单总量</span><span class="text-3xl font-bold text-violet-600">{{ stats.totalOrders }}</span></div>
          </div>

          <div class="grid grid-cols-1 gap-6 xl:grid-cols-[1.4fr_0.9fr]">
            <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
              <h3 class="mb-6 text-lg font-bold text-gray-800">热门品类分布</h3>
              <div class="flex h-64 items-end justify-between border-b border-gray-200 px-8">
                <div v-for="(cat, idx) in stats.hotCategories || []" :key="idx" class="group relative flex w-full max-w-[88px] flex-col items-center">
                  <div class="absolute bottom-full mb-2 rounded bg-gray-800 px-2 py-1 text-xs text-white opacity-0 transition-opacity group-hover:opacity-100">{{ cat.value }}%</div>
                  <div class="flex h-64 w-14 flex-col justify-end sm:w-16">
                    <div :class="['w-full rounded-t-sm transition-all duration-700', ['bg-blue-500', 'bg-artisan-500', 'bg-green-500', 'bg-yellow-500', 'bg-gray-400'][idx % 5]]" :style="{ height: `${cat.value * 2.5}%` }"></div>
                  </div>
                </div>
              </div>
              <div class="mt-4 flex justify-between px-8">
                <div v-for="(cat, idx) in stats.hotCategories || []" :key="idx" class="w-full max-w-[88px] text-center text-sm font-medium text-gray-500">{{ cat.name }}</div>
              </div>
            </div>

            <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
              <h3 class="mb-4 text-lg font-bold text-gray-800">审核提醒</h3>
              <div class="space-y-4 text-sm text-gray-600">
                <div class="rounded-xl bg-amber-50 p-4">
                  <div class="font-semibold text-amber-700">待审核匠人</div>
                  <div class="mt-2 text-2xl font-bold text-gray-800">{{ pendingArtisans.length }}</div>
                </div>
                <div class="rounded-xl bg-blue-50 p-4">
                  <div class="font-semibold text-blue-700">待审核内容</div>
                  <div class="mt-2 text-2xl font-bold text-gray-800">{{ pendingCommunityCount }}</div>
                </div>
                <p class="leading-6 text-gray-500">后台现已覆盖：数据概览、匠人审核、用户管理、商品上下架、订单退款和社区内容审核。</p>
              </div>
            </div>
          </div>
        </section>

        <section v-if="activeTab === 'users'" class="space-y-8">
          <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
            <div class="mb-6 flex items-center justify-between">
              <h3 class="text-lg font-bold text-gray-800">匠人入驻审核</h3>
              <span class="rounded bg-amber-100 px-2 py-1 text-xs font-bold text-amber-700">{{ pendingArtisans.length }} 条待处理</span>
            </div>
            <div v-if="pendingArtisans.length === 0" class="py-8 text-center text-gray-400">暂无待审核申请</div>
            <table v-else class="w-full text-left text-sm">
              <thead class="bg-gray-50 text-gray-500"><tr><th class="p-3">申请人</th><th class="p-3">技能</th><th class="p-3">作品集</th><th class="p-3">申请时间</th><th class="p-3 text-right">操作</th></tr></thead>
              <tbody class="divide-y divide-gray-100">
                <tr v-for="item in pendingArtisans" :key="item.id">
                  <td class="p-3 font-medium">{{ item.name }}</td>
                  <td class="p-3 text-gray-600">{{ item.skills }}</td>
                  <td class="p-3"><a :href="item.portfolio" target="_blank" rel="noopener noreferrer" class="text-blue-500 hover:underline">查看</a></td>
                  <td class="p-3 text-gray-500">{{ new Date(item.applyTime).toLocaleDateString() }}</td>
                  <td class="space-x-2 p-3 text-right">
                    <button @click="handleVerifyArtisan(item.id, false)" class="rounded px-2 py-1 text-red-500 hover:bg-red-50">驳回</button>
                    <button @click="handleVerifyArtisan(item.id, true)" class="rounded bg-green-500 px-3 py-1 text-white hover:bg-green-600">通过</button>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>

          <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
            <div class="mb-6 flex items-center justify-between">
              <h3 class="text-lg font-bold text-gray-800">用户管理</h3>
              <div class="relative">
                <input v-model="userSearch" type="text" placeholder="搜索用户..." class="rounded-lg border border-gray-200 py-1.5 pl-9 pr-4 text-sm outline-none focus:ring-2 focus:ring-artisan-500" />
                <svg class="absolute left-3 top-2.5 h-4 w-4 text-gray-400" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"></path></svg>
              </div>
            </div>
            <table class="w-full text-left text-sm">
              <thead class="bg-gray-50 text-gray-500"><tr><th class="p-3">用户</th><th class="p-3">角色</th><th class="p-3">注册时间</th><th class="p-3">状态</th><th class="p-3 text-right">操作</th></tr></thead>
              <tbody class="divide-y divide-gray-100">
                <tr v-for="user in filteredUsers" :key="user.id">
                  <td class="flex items-center p-3">
                    <img v-if="user.avatar" :src="user.avatar" @error="onAvatarError" class="mr-3 h-8 w-8 rounded-full border border-gray-200" :alt="user.name" />
                    <div v-else class="mr-3 h-8 w-8 rounded-full border border-gray-200 bg-gray-100"></div>
                    <div><div class="font-medium text-gray-800">{{ user.name }}</div><div class="text-xs text-gray-400">ID: {{ user.id }}</div></div>
                  </td>
                  <td class="p-3 text-gray-600">{{ user.role }}</td>
                  <td class="p-3 text-gray-500">{{ new Date(user.joinDate || Date.now()).toLocaleDateString() }}</td>
                  <td class="p-3"><span :class="['rounded px-2 py-0.5 text-xs font-medium', user.status === 'banned' ? 'bg-rose-100 text-rose-700' : 'bg-emerald-100 text-emerald-700']">{{ user.status === 'banned' ? '已封禁' : '正常' }}</span></td>
                  <td class="p-3 text-right">
                    <template v-if="user.role !== 'admin'">
                      <button v-if="user.status === 'banned'" @click="handleUserStatusChange(user.id, 'active')" class="rounded border border-green-200 px-3 py-1 text-xs text-green-600 hover:bg-green-50">解封</button>
                      <button v-else @click="handleUserStatusChange(user.id, 'banned')" class="rounded border border-red-200 px-3 py-1 text-xs text-red-600 hover:bg-red-50">封禁</button>
                    </template>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </section>

        <section v-if="activeTab === 'commerce'" class="space-y-8">
          <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
            <h3 class="mb-6 text-lg font-bold text-gray-800">商品管理</h3>
            <div class="overflow-x-auto">
              <table class="w-full text-left text-sm">
                <thead class="bg-gray-50 text-gray-500"><tr><th class="p-3">商品 ID</th><th class="p-3">名称</th><th class="p-3">匠人</th><th class="p-3">价格</th><th class="p-3">评分</th><th class="p-3">状态</th><th class="p-3 text-right">操作</th></tr></thead>
                <tbody class="divide-y divide-gray-100">
                  <tr v-for="product in allProducts" :key="product.id">
                    <td class="p-3 text-gray-400">#{{ product.id }}</td>
                    <td class="p-3 font-medium">
                      <div class="flex items-center gap-2">
                        <img v-if="product.images?.[0]" :src="product.images[0]" @error="onImageError" class="h-8 w-8 rounded object-cover" :alt="product.name" />
                        <div>
                          <div>{{ product.name }}</div>
                          <div class="text-xs text-gray-400">{{ product.style || '匠心原创' }}</div>
                        </div>
                      </div>
                    </td>
                    <td class="p-3 text-gray-600">{{ product.artisanName }}</td>
                    <td class="p-3 font-bold">¥{{ product.price }}</td>
                    <td class="p-3 text-gray-500">{{ (product.rating || 0).toFixed(1) }} / {{ product.reviewCount || 0 }} 条</td>
                    <td class="p-3"><span :class="['rounded px-2 py-0.5 text-xs font-medium', productStatusClass(product.status)]">{{ productStatusLabel(product.status) }}</span></td>
                    <td class="p-3 text-right">
                      <button v-if="product.status === 'active'" @click="handleProductStatus(product.id, 0)" class="text-red-500 hover:underline">下架</button>
                      <button v-else @click="handleProductStatus(product.id, 1)" class="text-green-500 hover:underline">恢复</button>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>

          <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
            <h3 class="mb-6 text-lg font-bold text-gray-800">订单管理</h3>
            <div class="overflow-x-auto">
              <table class="w-full text-left text-sm">
                <thead class="bg-gray-50 text-gray-500"><tr><th class="p-3">订单号</th><th class="p-3">金额</th><th class="p-3">状态</th><th class="p-3">买家</th><th class="p-3 text-right">操作</th></tr></thead>
                <tbody class="divide-y divide-gray-100">
                  <tr v-for="order in allOrders" :key="order.id">
                    <td class="p-3 text-gray-400">{{ order.orderNo || order.id }}</td>
                    <td class="p-3 font-bold">¥{{ order.totalAmount }}</td>
                    <td class="p-3">{{ displayOrderStatus(order.status) }}</td>
                    <td class="p-3 text-gray-600">{{ order.buyer?.name || '-' }}</td>
                    <td class="p-3 text-right">
                      <button v-if="order.status === 'refund_requested'" @click="handleRefundOrder(order)" class="rounded border border-red-200 px-2 py-1 text-xs text-red-500 hover:bg-red-50">退款</button>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        </section>

        <section v-if="activeTab === 'community'" class="space-y-6">
          <div class="flex flex-wrap items-center justify-between gap-4">
            <div>
              <h2 class="text-2xl font-bold text-gray-800">内容审核</h2>
              <p class="mt-1 text-sm text-gray-500">审核匠人发布的动态、文章和教程，确保公开内容合规。</p>
            </div>
            <div class="flex gap-2 rounded-full bg-white p-1 shadow-sm ring-1 ring-gray-200">
              <button v-for="status in ['PENDING', 'APPROVED', 'REJECTED', 'all']" :key="status" @click="communityStatus = status" :class="['rounded-full px-4 py-2 text-sm transition-colors', communityStatus === status ? 'bg-gray-900 text-white' : 'text-gray-500 hover:text-gray-700']">
                {{ status === 'all' ? '全部' : statusLabelMap[status] }}
              </button>
            </div>
          </div>

          <div v-if="communityPosts.length === 0" class="rounded-xl border border-dashed border-gray-200 bg-white py-16 text-center text-gray-400">
            当前筛选下没有内容。
          </div>

          <div v-else class="space-y-4">
            <article v-for="post in communityPosts" :key="post.id" class="overflow-hidden rounded-xl border border-gray-100 bg-white shadow-sm">
              <div class="grid gap-0 lg:grid-cols-[1.5fr_0.8fr]">
                <div class="p-6">
                  <div class="mb-3 flex flex-wrap items-center gap-2">
                    <span class="rounded-full bg-artisan-100 px-2.5 py-1 text-xs font-medium text-artisan-700">{{ postTypeLabelMap[post.type] || post.type }}</span>
                    <span :class="['rounded-full px-2.5 py-1 text-xs font-medium', statusClassMap[post.auditStatus] || 'bg-gray-100 text-gray-600']">{{ statusLabelMap[post.auditStatus] || post.auditStatus }}</span>
                    <span class="text-xs text-gray-400">{{ post.createdAt ? new Date(post.createdAt).toLocaleString() : '-' }}</span>
                  </div>
                  <div class="mb-4 flex items-center gap-3">
                    <img v-if="post.artisanAvatar" :src="post.artisanAvatar" @error="onAvatarError" class="h-10 w-10 rounded-full border border-gray-100 object-cover" :alt="post.artisanName" />
                    <div>
                      <div class="font-semibold text-gray-800">{{ post.artisanName }}</div>
                      <div class="text-xs text-gray-400">作者 ID: {{ post.artisanId }}</div>
                    </div>
                  </div>
                  <h3 class="text-lg font-bold text-gray-800">{{ post.title || '未命名内容' }}</h3>
                  <p class="mt-3 whitespace-pre-line text-sm leading-6 text-gray-600">{{ post.content }}</p>
                  <div v-if="post.tags?.length" class="mt-4 flex flex-wrap gap-2">
                    <span v-for="tag in post.tags" :key="`${post.id}-${tag}`" class="rounded-full bg-gray-100 px-2.5 py-1 text-xs text-gray-600">#{{ tag }}</span>
                  </div>
                  <div v-if="post.images?.length" class="mt-4 grid grid-cols-1 gap-3 md:grid-cols-2">
                    <img v-for="(image, index) in post.images" :key="`${post.id}-${index}`" :src="image" @error="onImageError" :alt="post.title || post.id" class="h-48 w-full rounded-lg border border-gray-100 object-cover" />
                  </div>
                </div>

                <aside class="border-t border-gray-100 bg-gray-50/70 p-6 lg:border-l lg:border-t-0">
                  <div class="space-y-4 text-sm text-gray-600">
                    <div>
                      <div class="text-xs uppercase tracking-wide text-gray-400">互动数据</div>
                      <div class="mt-2">点赞 {{ post.likes || 0 }} · 评论 {{ post.comments || 0 }}</div>
                    </div>
                    <div v-if="post.price">
                      <div class="text-xs uppercase tracking-wide text-gray-400">内容定价</div>
                      <div class="mt-2 font-semibold text-artisan-600">¥{{ Number(post.price).toFixed(2) }}</div>
                    </div>
                    <div v-if="post.auditComment">
                      <div class="text-xs uppercase tracking-wide text-gray-400">审核备注</div>
                      <div class="mt-2 rounded-lg bg-white p-3 text-gray-600">{{ post.auditComment }}</div>
                    </div>
                    <div v-if="post.reviewedByName || post.reviewedAt">
                      <div class="text-xs uppercase tracking-wide text-gray-400">审核信息</div>
                      <div class="mt-2">{{ post.reviewedByName || '管理员' }}</div>
                      <div class="text-xs text-gray-400">{{ post.reviewedAt ? new Date(post.reviewedAt).toLocaleString() : '-' }}</div>
                    </div>
                  </div>

                  <div class="mt-6 space-y-3" v-if="post.auditStatus === 'PENDING'">
                    <button @click="openPostReview(post.id)" class="w-full rounded-lg bg-emerald-500 px-4 py-2.5 text-sm font-medium text-white transition-colors hover:bg-emerald-600">审核处理</button>
                  </div>
                </aside>
              </div>
            </article>
          </div>
        </section>

        <!-- 广告位管理 -->
        <section v-if="activeTab === 'ads'">
          <AdManagement @back="activeTab = 'overview'" />
        </section>

        <!-- 分类管理 -->
        <section v-if="activeTab === 'category'">
          <CategoryManagement @back="activeTab = 'overview'" />
        </section>

        <!-- 标签管理 -->
        <section v-if="activeTab === 'tag'">
          <TagManagement @back="activeTab = 'overview'" />
        </section>

        <!-- 财务对账 -->
        <section v-if="activeTab === 'finance'">
          <FinanceManagement @back="activeTab = 'overview'" />
        </section>
      </main>
    </div>

    <div v-if="reviewingPostId" class="fixed inset-0 z-50 flex items-center justify-center bg-black/45 p-4">
      <div class="w-full max-w-lg rounded-2xl bg-white p-6 shadow-2xl">
        <h3 class="text-xl font-bold text-gray-800">审核社区内容</h3>
        <p class="mt-2 text-sm text-gray-500">可以填写审核备注，说明通过原因或驳回建议。</p>
        <div class="mt-4">
          <label class="mb-2 block text-sm font-medium text-gray-700">审核备注</label>
          <textarea v-model="reviewComment" rows="4" class="w-full rounded-xl border border-gray-200 px-4 py-3 text-sm outline-none focus:ring-2 focus:ring-artisan-500" placeholder="例如：图片清晰、内容合规；或请补充更完整的教程说明。"></textarea>
        </div>
        <div class="mt-6 flex justify-end gap-3">
          <button @click="reviewingPostId = null" class="rounded-lg px-4 py-2 text-sm text-gray-500 hover:bg-gray-100">取消</button>
          <button @click="submitPostReview(false)" class="rounded-lg border border-rose-200 px-4 py-2 text-sm text-rose-600 hover:bg-rose-50">驳回</button>
          <button @click="submitPostReview(true)" class="rounded-lg bg-emerald-500 px-4 py-2 text-sm text-white hover:bg-emerald-600">通过</button>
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
