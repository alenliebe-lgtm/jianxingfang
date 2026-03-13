<script setup>
import { ref, watch, computed } from 'vue'
import {
  getAdminStats,
  getPendingArtisans,
  getUsers,
  getOrders,
  getAllProductsAdmin,
  verifyArtisan,
  updateUserStatus,
  updateProductStatus,
  refundOrder,
} from '../services/apiService.js'
import { onAvatarError, onImageError } from '../services/imageFallback.js'

const emit = defineEmits(['logout'])

const activeTab = ref('overview')
const stats = ref(null)
const pendingArtisans = ref([])
const allProducts = ref([])
const allOrders = ref([])
const users = ref([])
const userSearch = ref('')

const filteredUsers = computed(() =>
  users.value.filter(user => (user.name || '').toLowerCase().includes(userSearch.value.toLowerCase()))
)

const loadData = async () => {
  try {
    if (activeTab.value === 'overview' || activeTab.value === 'ops') {
      stats.value = await getAdminStats()
      return
    }

    if (activeTab.value === 'users') {
      const [artisans, userList] = await Promise.all([getPendingArtisans(), getUsers()])
      pendingArtisans.value = artisans || []
      users.value = userList || []
      return
    }

    if (activeTab.value === 'commerce') {
      const [productsPage, ordersPage] = await Promise.all([
        getAllProductsAdmin(),
        getOrders({ page: 0, size: 100 }),
      ])
      allProducts.value = productsPage?.content || productsPage || []
      allOrders.value = ordersPage?.content || []
    }
  } catch (error) {
    console.error('加载管理数据失败', error)
  }
}

watch(activeTab, () => {
  loadData()
}, { immediate: true })

const handleVerifyArtisan = async (id, approved) => {
  if (!window.confirm(`确认${approved ? '通过' : '拒绝'}该申请吗？`)) return
  try {
    await verifyArtisan(id, approved)
    pendingArtisans.value = pendingArtisans.value.filter(item => item.id !== id)
  } catch (error) {
    console.error('审核失败', error)
  }
}

const handleUserStatusChange = async (id, newStatus) => {
  if (!window.confirm(`确定要${newStatus === 'banned' ? '封禁' : '解封'}该用户吗？`)) return
  try {
    await updateUserStatus(id, newStatus)
    users.value = users.value.map(user => user.id === id ? { ...user, status: newStatus } : user)
  } catch (error) {
    console.error('更新用户状态失败', error)
  }
}

const handleBanProduct = async (id) => {
  if (!window.confirm('确定下架该商品吗？')) return
  try {
    await updateProductStatus(id, 0)
    await loadData()
  } catch (error) {
    console.error('下架商品失败', error)
  }
}

const handleActivateProduct = async (id) => {
  if (!window.confirm('确定恢复上架该商品吗？')) return
  try {
    await updateProductStatus(id, 1)
    await loadData()
  } catch (error) {
    console.error('恢复商品失败', error)
  }
}

const handleRefundOrder = async (id) => {
  if (!window.confirm('确定对该订单执行退款吗？')) return
  try {
    await refundOrder(id)
    await loadData()
  } catch (error) {
    console.error('退款失败', error)
  }
}

const barColors = ['bg-blue-500', 'bg-artisan-500', 'bg-green-500', 'bg-yellow-500', 'bg-gray-400']

const sidebarItems = [
  { id: 'overview', label: '概览', icon: 'M4 6a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2H6a2 2 0 01-2-2V6zM14 6a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2h-2a2 2 0 01-2-2V6zM4 16a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2H6a2 2 0 01-2-2v-2zM14 16a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2h-2a2 2 0 01-2-2v-2z' },
  { id: 'users', label: '用户与审核', icon: 'M12 4.354a4 4 0 110 5.292M15 21H3v-1a6 6 0 0112 0v1zm0 0h6v-1a6 6 0 00-9-5.197M13 7a4 4 0 11-8 0 4 4 0 018 0z' },
  { id: 'commerce', label: '商品与订单', icon: 'M16 11V7a4 4 0 00-8 0v4M5 9h14l1 12H4L5 9z' },
  { id: 'ops', label: '运营财务', icon: 'M9 19v-6a2 2 0 00-2-2H5a2 2 0 00-2 2v6a2 2 0 002 2h2a2 2 0 002-2zm0 0V9a2 2 0 012-2h2a2 2 0 012 2v10m-6 0a2 2 0 002 2h2a2 2 0 002-2m0 0V5a2 2 0 012-2h2a2 2 0 012 2v14a2 2 0 01-2 2h-2a2 2 0 01-2-2z' },
]
</script>

<template>
  <div class="min-h-screen bg-gray-50 flex flex-col">
    <header class="bg-gray-900 text-white px-8 py-4 flex justify-between items-center shadow-md">
      <div class="flex items-center space-x-3">
        <div class="bg-artisan-500 p-1.5 rounded text-xs font-bold">ADMIN</div>
        <h1 class="text-xl font-bold tracking-wide">匠心坊后台管理系统</h1>
      </div>
      <button @click="emit('logout')" class="text-sm text-red-300 hover:text-red-200 flex items-center">
        <svg class="w-4 h-4 mr-1" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M17 16l4-4m0 0l-4-4m4 4H7m6 4v1a3 3 0 01-3 3H6a3 3 0 01-3-3V7a3 3 0 013-3h4a3 3 0 013 3v1"></path></svg>
        退出
      </button>
    </header>

    <div class="flex flex-1 overflow-hidden">
      <aside class="w-64 bg-white border-r border-gray-200 flex flex-col">
        <nav class="p-4 space-y-1">
          <button v-for="item in sidebarItems" :key="item.id" @click="activeTab = item.id" :class="['w-full flex items-center space-x-3 px-4 py-3 rounded-lg transition-colors', activeTab === item.id ? 'bg-artisan-50 text-artisan-600 font-bold' : 'text-gray-600 hover:bg-gray-50']">
            <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" :d="item.icon"></path></svg>
            <span>{{ item.label }}</span>
          </button>
        </nav>
      </aside>

      <main class="flex-1 overflow-y-auto p-8 animate-fade-in">
        <div v-if="activeTab === 'overview' && stats" class="space-y-8">
          <h2 class="text-2xl font-bold text-gray-800">平台概览</h2>
          <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6">
            <div class="bg-white p-6 rounded-xl border border-gray-100 shadow-sm"><span class="text-gray-500 text-sm font-medium mb-2 block">总交易额</span><span class="text-3xl font-bold text-green-600">¥{{ Number(stats.totalGMV || 0).toLocaleString() }}</span></div>
            <div class="bg-white p-6 rounded-xl border border-gray-100 shadow-sm"><span class="text-gray-500 text-sm font-medium mb-2 block">累计用户</span><span class="text-3xl font-bold text-blue-600">{{ stats.totalUsers }}</span></div>
            <div class="bg-white p-6 rounded-xl border border-gray-100 shadow-sm"><span class="text-gray-500 text-sm font-medium mb-2 block">活跃匠人</span><span class="text-3xl font-bold text-artisan-600">{{ stats.activeArtisans }}</span></div>
            <div class="bg-white p-6 rounded-xl border border-gray-100 shadow-sm"><span class="text-gray-500 text-sm font-medium mb-2 block">总订单量</span><span class="text-3xl font-bold text-purple-600">{{ stats.totalOrders }}</span></div>
          </div>
          <div class="bg-white p-6 rounded-xl border border-gray-100 shadow-sm">
            <h3 class="font-bold text-gray-800 mb-6">热门品类分布</h3>
            <div class="h-64 flex items-end justify-between px-8 border-b border-gray-200">
              <div v-for="(cat, idx) in stats.hotCategories || []" :key="idx" class="flex flex-col items-center group w-full max-w-[80px] relative">
                <div class="mb-2 opacity-0 group-hover:opacity-100 transition-opacity bg-gray-800 text-white text-xs py-1 px-2 rounded absolute bottom-full whitespace-nowrap z-10">{{ cat.value }}%</div>
                <div class="w-12 sm:w-16 flex flex-col justify-end h-64">
                  <div :class="['w-full rounded-t-sm transition-all duration-700', barColors[idx % barColors.length]]" :style="{ height: `${cat.value * 2.5}%` }"></div>
                </div>
              </div>
            </div>
            <div class="flex justify-between px-8 mt-4">
              <div v-for="(cat, idx) in stats.hotCategories || []" :key="idx" class="w-full max-w-[80px] text-center text-sm font-medium text-gray-500">{{ cat.name }}</div>
            </div>
          </div>
        </div>

        <div v-if="activeTab === 'users'" class="space-y-8">
          <div class="bg-white p-6 rounded-xl border border-gray-100 shadow-sm">
            <div class="flex justify-between items-center mb-6">
              <h3 class="font-bold text-gray-800 text-lg">匠人入驻审核</h3>
              <span class="bg-orange-100 text-orange-600 px-2 py-1 rounded text-xs font-bold">{{ pendingArtisans.length }} 待处理</span>
            </div>
            <div v-if="pendingArtisans.length === 0" class="text-gray-400 text-center py-8">暂无待审核申请</div>
            <table v-else class="w-full text-left text-sm">
              <thead class="bg-gray-50 text-gray-500"><tr><th class="p-3">申请人</th><th class="p-3">技能</th><th class="p-3">作品集</th><th class="p-3">申请时间</th><th class="p-3 text-right">操作</th></tr></thead>
              <tbody class="divide-y divide-gray-100">
                <tr v-for="item in pendingArtisans" :key="item.id">
                  <td class="p-3 font-medium">{{ item.name }}</td>
                  <td class="p-3">{{ item.skills }}</td>
                  <td class="p-3"><a :href="item.portfolio" target="_blank" rel="noopener noreferrer" class="text-blue-500 hover:underline">查看</a></td>
                  <td class="p-3 text-gray-500">{{ new Date(item.applyTime).toLocaleDateString() }}</td>
                  <td class="p-3 text-right space-x-2">
                    <button @click="handleVerifyArtisan(item.id, false)" class="text-red-500 hover:bg-red-50 px-2 py-1 rounded">拒绝</button>
                    <button @click="handleVerifyArtisan(item.id, true)" class="bg-green-500 text-white px-3 py-1 rounded hover:bg-green-600">通过</button>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>

          <div class="bg-white p-6 rounded-xl border border-gray-100 shadow-sm">
            <div class="flex justify-between items-center mb-6">
              <h3 class="font-bold text-gray-800 text-lg">用户管理</h3>
              <div class="relative">
                <input type="text" placeholder="搜索用户..." v-model="userSearch" class="pl-9 pr-4 py-1.5 border border-gray-200 rounded-lg text-sm focus:ring-2 focus:ring-artisan-500 outline-none" />
                <svg class="w-4 h-4 text-gray-400 absolute left-3 top-2.5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"></path></svg>
              </div>
            </div>
            <table class="w-full text-left text-sm">
              <thead class="bg-gray-50 text-gray-500"><tr><th class="p-3">用户</th><th class="p-3">角色</th><th class="p-3">注册时间</th><th class="p-3">状态</th><th class="p-3 text-right">操作</th></tr></thead>
              <tbody class="divide-y divide-gray-100">
                <tr v-for="user in filteredUsers" :key="user.id">
                  <td class="p-3 flex items-center">
                    <img v-if="user.avatar" :src="user.avatar" @error="onAvatarError" class="w-8 h-8 rounded-full mr-3 border border-gray-200" :alt="user.name" />
                    <div v-else class="w-8 h-8 rounded-full mr-3 border border-gray-200 bg-gray-100"></div>
                    <div><div class="font-medium text-gray-800">{{ user.name }}</div><div class="text-xs text-gray-400">ID: {{ user.id }}</div></div>
                  </td>
                  <td class="p-3 text-gray-600">{{ user.role }}</td>
                  <td class="p-3 text-gray-500">{{ new Date(user.joinDate || Date.now()).toLocaleDateString() }}</td>
                  <td class="p-3"><span :class="['px-2 py-0.5 rounded text-xs font-medium', user.status === 'banned' ? 'bg-red-100 text-red-600' : 'bg-green-100 text-green-600']">{{ user.status === 'banned' ? '已封禁' : '正常' }}</span></td>
                  <td class="p-3 text-right">
                    <template v-if="user.role !== 'admin'">
                      <button v-if="user.status === 'banned'" @click="handleUserStatusChange(user.id, 'active')" class="text-green-600 hover:bg-green-50 px-3 py-1 rounded border border-green-200 text-xs">解封</button>
                      <button v-else @click="handleUserStatusChange(user.id, 'banned')" class="text-red-600 hover:bg-red-50 px-3 py-1 rounded border border-red-200 text-xs">封禁</button>
                    </template>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>

        <div v-if="activeTab === 'commerce'" class="space-y-8">
          <div class="bg-white p-6 rounded-xl border border-gray-100 shadow-sm">
            <h3 class="font-bold text-gray-800 mb-6">商品管理</h3>
            <div class="overflow-x-auto">
              <table class="w-full text-left text-sm">
                <thead class="bg-gray-50 text-gray-500"><tr><th class="p-3">商品 ID</th><th class="p-3">名称</th><th class="p-3">匠人</th><th class="p-3">价格</th><th class="p-3">状态</th><th class="p-3 text-right">操作</th></tr></thead>
                <tbody class="divide-y divide-gray-100">
                  <tr v-for="product in allProducts" :key="product.id">
                    <td class="p-3 text-gray-400">#{{ product.id }}</td>
                    <td class="p-3 font-medium flex items-center"><img v-if="product.images?.[0]" :src="product.images[0]" @error="onImageError" class="w-8 h-8 rounded mr-2" :alt="product.name" />{{ product.name }}</td>
                    <td class="p-3 text-gray-600">{{ product.artisanName }}</td>
                    <td class="p-3 font-bold">¥{{ product.price }}</td>
                    <td class="p-3"><span :class="['px-2 py-0.5 rounded text-xs', product.status === 'active' ? 'bg-green-100 text-green-700' : 'bg-red-100 text-red-700']">{{ product.status === 'active' ? '上架中' : '已下架' }}</span></td>
                    <td class="p-3 text-right">
                      <button v-if="product.status === 'active'" @click="handleBanProduct(product.id)" class="text-red-500 hover:underline">下架</button>
                      <button v-else @click="handleActivateProduct(product.id)" class="text-green-500 hover:underline">恢复</button>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>

          <div class="bg-white p-6 rounded-xl border border-gray-100 shadow-sm">
            <h3 class="font-bold text-gray-800 mb-6">订单管理</h3>
            <div class="overflow-x-auto">
              <table class="w-full text-left text-sm">
                <thead class="bg-gray-50 text-gray-500"><tr><th class="p-3">订单号</th><th class="p-3">金额</th><th class="p-3">状态</th><th class="p-3 text-right">操作</th></tr></thead>
                <tbody class="divide-y divide-gray-100">
                  <tr v-for="order in allOrders" :key="order.id">
                    <td class="p-3 text-gray-400">{{ order.id }}</td>
                    <td class="p-3 font-bold">¥{{ order.totalAmount }}</td>
                    <td class="p-3">{{ order.status }}</td>
                    <td class="p-3 text-right">
                      <button v-if="order.status !== 'refunded' && order.status !== 'completed'" @click="handleRefundOrder(order.id)" class="text-red-500 border border-red-200 px-2 py-1 rounded text-xs hover:bg-red-50">退款</button>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        </div>

        <div v-if="activeTab === 'ops' && stats" class="grid grid-cols-1 lg:grid-cols-2 gap-8">
          <div class="bg-white p-6 rounded-xl border border-gray-100 shadow-sm">
            <h3 class="font-bold text-gray-800 mb-4">财务概览</h3>
            <div class="space-y-4">
              <div class="flex justify-between items-center p-3 bg-gray-50 rounded-lg">
                <div><div class="text-sm font-bold text-gray-700">待结算金额</div><div class="text-xs text-gray-500">按当前统计计算</div></div>
                <div class="text-xl font-bold text-artisan-600">¥{{ Number(stats.pendingSettlement || 0).toLocaleString() }}</div>
              </div>
              <div class="flex justify-between items-center p-3 bg-gray-50 rounded-lg">
                <div><div class="text-sm font-bold text-gray-700">手续费收入</div><div class="text-xs text-gray-500">平台累计</div></div>
                <div class="text-xl font-bold text-green-600">¥{{ Number(stats.feeIncome || 0).toLocaleString() }}</div>
              </div>
            </div>
          </div>
          <div class="bg-white p-6 rounded-xl border border-gray-100 shadow-sm">
            <h3 class="font-bold text-gray-800 mb-4">说明</h3>
            <p class="text-sm text-gray-600 leading-6">本页保留管理后台核心能力：查看统计、审核匠人、管理商品和处理订单退款。广告位和内容运营工具不在本轮补齐范围内。</p>
          </div>
        </div>
      </main>
    </div>
  </div>
</template>
