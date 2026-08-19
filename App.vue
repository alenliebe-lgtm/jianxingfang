<script setup>
import { ref, computed, watch, onMounted, onUnmounted } from 'vue'
import ChatWindow from './components/ChatWindow.vue'
import CustomRequestModal from './components/CustomRequestModal.vue'
import LoginScreen from './components/LoginScreen.vue'
import CartView from './components/CartView.vue'
import OrderList from './components/OrderList.vue'
import ArtisanDashboard from './components/ArtisanDashboard.vue'
import AdminDashboard from './components/AdminDashboard.vue'
import Marketplace from './components/Marketplace.vue'
import ProductDetail from './components/ProductDetail.vue'
import ArtisanApplyModal from './components/ArtisanApplyModal.vue'
import {
  getCustomRequests,
  getCart,
  addToCart,
  logout,
  getConversations,
  getUnreadTotal,
  getOrCreateConversation,
  markConversationRead,
  updateCustomRequestStatus,
} from './services/apiService.js'

const currentView = ref('home')
const userRole = ref('consumer')
const isLoggedIn = ref(false)
const customUsername = ref(null)
const loggedInUserInfo = ref(null)

const isRequestModalOpen = ref(false)
const isArtisanApplyOpen = ref(false)
const notification = ref(null)

const requests = ref([])
const cartCount = ref(0)
const isLoadingRequests = ref(false)
const selectedProduct = ref(null)
const updatingRequestId = ref(null)

const activeRequestId = ref(undefined)
const activeConversationId = ref(undefined)
const conversations = ref([])
const isLoadingConversations = ref(false)
const unreadTotal = ref(0)
let conversationFetchSeq = 0
let unreadPollTimer = null

const showNotification = (message) => {
  notification.value = message
  setTimeout(() => {
    notification.value = null
  }, 3000)
}

const normalizeRole = (role) => {
  if (role === 'user') return 'consumer'
  return role || 'consumer'
}

const AUTH_TOKEN_KEY = 'auth_token'
const AUTH_USER_KEY = 'auth_user'

const readSessionWithLegacyMigration = (key) => {
  const sessionValue = sessionStorage.getItem(key)
  if (sessionValue !== null) return sessionValue

  const legacyValue = localStorage.getItem(key)
  if (legacyValue !== null) {
    sessionStorage.setItem(key, legacyValue)
    localStorage.removeItem(key)
    return legacyValue
  }
  return null
}

const mapTokenRoleToAppRole = (role) => {
  if (role === 'artisan') return 'artisan'
  if (role === 'admin') return 'admin'
  return 'consumer'
}

const parseTokenClaims = (token) => {
  try {
    const payload = token.split('.')[1]
    if (!payload) return null
    const base64 = payload.replace(/-/g, '+').replace(/_/g, '/')
    const padded = `${base64}${'='.repeat((4 - (base64.length % 4)) % 4)}`
    const binary = atob(padded)
    const bytes = Uint8Array.from(binary, (char) => char.charCodeAt(0))
    return JSON.parse(new TextDecoder().decode(bytes))
  } catch (error) {
    console.error('解析 token 失败', error)
    return null
  }
}

const resetAuthState = () => {
  isLoggedIn.value = false
  userRole.value = 'consumer'
  customUsername.value = null
  loggedInUserInfo.value = null
  currentView.value = 'home'
}

const syncAuthStateFromStorage = () => {
  const token = readSessionWithLegacyMigration(AUTH_TOKEN_KEY)
  const savedUserStr = readSessionWithLegacyMigration(AUTH_USER_KEY)

  if (!token && !savedUserStr) {
    resetAuthState()
    return
  }

  if (!token) {
    sessionStorage.removeItem(AUTH_USER_KEY)
    localStorage.removeItem(AUTH_USER_KEY)
    resetAuthState()
    return
  }

  const claims = parseTokenClaims(token)
  if (!claims) {
    sessionStorage.removeItem(AUTH_TOKEN_KEY)
    sessionStorage.removeItem(AUTH_USER_KEY)
    localStorage.removeItem(AUTH_TOKEN_KEY)
    localStorage.removeItem(AUTH_USER_KEY)
    resetAuthState()
    return
  }

  const tokenRole = mapTokenRoleToAppRole(claims.role)
  const tokenUserId = claims.userId != null ? String(claims.userId) : null
  const tokenUsername = claims.sub || null

  let savedUser = null
  if (savedUserStr) {
    try {
      savedUser = JSON.parse(savedUserStr)
    } catch (error) {
      console.error('解析用户信息失败', error)
    }
  }

  const savedUserId = savedUser?.userInfo?.id != null ? String(savedUser.userInfo.id) : null
  const needRebuild = !savedUser || !savedUser.userInfo || (tokenUserId && savedUserId && tokenUserId !== savedUserId)
  const normalizedUser = needRebuild
    ? {
      role: tokenRole,
      username: tokenUsername,
      userInfo: {
        id: tokenUserId || 'unknown',
        name: tokenUsername || '用户',
        avatar: `https://ui-avatars.com/api/?name=${encodeURIComponent(tokenUsername || 'User')}&background=random`,
      },
    }
    : {
      ...savedUser,
      role: tokenRole,
      username: savedUser.username || tokenUsername,
      userInfo: {
        ...savedUser.userInfo,
        id: tokenUserId || savedUser.userInfo.id || 'unknown',
        name: savedUser.userInfo.name || tokenUsername || savedUser.username || '用户',
      },
    }

  sessionStorage.setItem(AUTH_USER_KEY, JSON.stringify(normalizedUser))
  userRole.value = normalizeRole(normalizedUser.role)
  customUsername.value = normalizedUser.username || normalizedUser.userInfo?.name || null
  loggedInUserInfo.value = normalizedUser.userInfo || null
  isLoggedIn.value = true
}

onMounted(() => {
  syncAuthStateFromStorage()
  if (isLoggedIn.value && (userRole.value === 'consumer' || userRole.value === 'artisan')) {
    startUnreadPolling()
  }
})

onUnmounted(() => {
  stopUnreadPolling()
})

const handleLogin = (role, username, userInfo) => {
  const normalizedRole = normalizeRole(role)
  userRole.value = normalizedRole
  customUsername.value = username || null
  loggedInUserInfo.value = userInfo || null
  isLoggedIn.value = true
  currentView.value = 'home'
  sessionStorage.setItem(AUTH_USER_KEY, JSON.stringify({ role: normalizedRole, username, userInfo }))
  if (normalizedRole === 'consumer' || normalizedRole === 'artisan') {
    startUnreadPolling()
  }
}

const handleLogout = () => {
  logout()
  sessionStorage.removeItem(AUTH_USER_KEY)
  localStorage.removeItem(AUTH_USER_KEY)
  isLoggedIn.value = false
  userRole.value = 'consumer'
  customUsername.value = null
  loggedInUserInfo.value = null
  currentView.value = 'home'
  notification.value = null
  activeRequestId.value = undefined
  activeConversationId.value = undefined
  conversations.value = []
  unreadTotal.value = 0
  stopUnreadPolling()
}

const updateCartCount = async () => {
  if (userRole.value !== 'consumer') {
    cartCount.value = 0
    return
  }

  try {
    const cart = await getCart()
    cartCount.value = (cart || []).reduce((sum, item) => sum + item.quantity, 0)
  } catch (error) {
    console.error('获取购物车失败', error)
  }
}

const fetchRequests = async () => {
  isLoadingRequests.value = true
  try {
    const data = await getCustomRequests()
    requests.value = (data || []).map((item) => ({
      id: item.id,
      description: item.description || '',
      budgetMin: item.budgetMin || '0',
      budgetMax: item.budgetMax || '0',
      deadline: item.deadline || '',
      referenceImages: [],
      status: item.status || 'communicating',
      assignedArtisanId: item.assignedArtisanId || null,
      visitorInfo: item.visitorInfo,
      createdAt: item.createdAt || Date.now(),
    }))
  } catch (error) {
    console.error('获取定制需求失败', error)
    requests.value = []
  } finally {
    isLoadingRequests.value = false
  }
}

const fetchConversations = async () => {
  const seq = ++conversationFetchSeq
  isLoadingConversations.value = true
  try {
    const data = await getConversations()
    if (seq !== conversationFetchSeq) return
    conversations.value = data || []
    // 若当前激活会话已不在列表中（如对方删除），清空
    if (activeConversationId.value && !conversations.value.find(c => c.id === activeConversationId.value)) {
      activeConversationId.value = conversations.value[0]?.id
    }
  } catch (error) {
    if (seq !== conversationFetchSeq) return
    console.error('获取会话列表失败', error)
    showNotification(error.message || '获取会话列表失败')
  } finally {
    if (seq !== conversationFetchSeq) return
    isLoadingConversations.value = false
  }
}

const fetchUnreadTotal = async () => {
  if (!isLoggedIn.value || userRole.value === 'admin' || userRole.value === 'visitor') {
    unreadTotal.value = 0
    return
  }
  try {
    unreadTotal.value = await getUnreadTotal()
  } catch (error) {
    // 静默失败，红点不阻塞主流程
  }
}

const openConversation = (conversationId) => {
  activeConversationId.value = conversationId
  // 进入会话即标记已读
  if (conversationId) {
    markConversationRead(conversationId).then(() => {
      fetchUnreadTotal()
      // 本地立即清零该会话未读红点
      const c = conversations.value.find(item => item.id === conversationId)
      if (c) c.unreadCount = 0
    }).catch(() => {})
  }
}

const startUnreadPolling = () => {
  stopUnreadPolling()
  unreadPollTimer = setInterval(() => {
    fetchUnreadTotal()
    // 在消息视图时同步刷新会话列表
    if (currentView.value === 'chat') fetchConversations()
  }, 30000)
  fetchUnreadTotal()
}

const stopUnreadPolling = () => {
  if (unreadPollTimer) {
    clearInterval(unreadPollTimer)
    unreadPollTimer = null
  }
}

watch([isLoggedIn, userRole], () => {
  if (isLoggedIn.value && userRole.value === 'consumer') {
    updateCartCount()
  }
})

watch([currentView, userRole, activeRequestId], () => {
  if (currentView.value === 'custom') {
    fetchRequests()
  }
  if (currentView.value !== 'cart' && userRole.value === 'consumer') {
    updateCartCount()
  }
  if (currentView.value === 'chat') {
    fetchConversations()
  }
})

const handleOpenChat = async (request) => {
  // 从定制需求进入：需要匠人已分配，先获取或创建会话，再跳到消息视图
  const requestId = typeof request === 'object' ? request?.id : request
  const artisanId = typeof request === 'object' ? request?.assignedArtisanId : null
  if (!requestId) {
    showNotification('缺少需求信息，无法打开聊天')
    return
  }
  if (!artisanId) {
    showNotification('该需求尚未分配匠人，暂无法沟通')
    return
  }
  try {
    const conv = await getOrCreateConversation({ artisanId: String(artisanId), requirementId: String(requestId) })
    activeRequestId.value = requestId
    activeConversationId.value = conv?.id
    currentView.value = 'chat'
    await fetchConversations()
    openConversation(conv?.id)
  } catch (error) {
    console.error('打开聊天失败', error)
    showNotification(error.message || '打开聊天失败')
  }
}

const handleAddToCart = async (product) => {
  if (userRole.value === 'visitor') {
    showNotification('请先登录后再购买')
    return
  }
  if (userRole.value === 'artisan' || userRole.value === 'admin') {
    showNotification('当前身份不能购买商品')
    return
  }
  if (!product) {
    showNotification('商品信息异常，无法加入购物车')
    return
  }

  try {
    await addToCart(product)
    await updateCartCount()
    showNotification(`已将“${product.name}”加入购物车`)
  } catch (error) {
    console.error('加入购物车失败', error)
    showNotification(error.message || '加入购物车失败')
  }
}

const handleProductClick = (product) => {
  selectedProduct.value = product
  currentView.value = 'product-detail'
}

const handleCustomizeSimilar = () => {
  isRequestModalOpen.value = true
}

const handleViewArtisan = (artisanId) => {
  showNotification(`匠人主页暂未开放，当前匠人 ID: ${artisanId}`)
}

const currentUser = computed(() => {
  const defaultName = customUsername.value || '用户'
  return {
    id: loggedInUserInfo.value?.id || 'unknown',
    name: loggedInUserInfo.value?.name || defaultName,
    avatar: loggedInUserInfo.value?.avatar || `https://ui-avatars.com/api/?name=${encodeURIComponent(defaultName)}&background=random`,
    role: userRole.value === 'artisan' ? 'artisan' : 'user',
    status: 'active',
    joinDate: Date.now(),
  }
})

const targetUser = computed(() => {
  if (activeConversationId.value && conversations.value.length > 0) {
    const conversation = conversations.value.find(item => String(item.id) === String(activeConversationId.value))
    if (conversation) {
      return {
        id: conversation.targetId,
        name: conversation.targetName,
        avatar: conversation.targetAvatar || `https://ui-avatars.com/api/?name=${encodeURIComponent(conversation.targetName)}&background=ccc`,
        role: conversation.targetRole,
        status: 'active',
        joinDate: Date.now(),
      }
    }
  }

  return {
    id: 'chat-target',
    name: '聊天对象',
    avatar: 'https://ui-avatars.com/api/?name=Chat&background=ccc',
    role: 'user',
    status: 'active',
    joinDate: Date.now(),
  }
})

const activeConversationRequirementId = computed(() => {
  if (!activeConversationId.value) return undefined
  const c = conversations.value.find(item => String(item.id) === String(activeConversationId.value))
  return c?.requirementId
})

const navItems = computed(() => {
  const items = []
  items.push({
    view: 'home',
    label: userRole.value === 'artisan' ? '工作台' : '市集',
    iconType: userRole.value === 'artisan' ? 'dashboard' : 'market',
  })
  items.push({
    view: 'custom',
    label: userRole.value === 'artisan' ? '定制管理' : '我的定制',
    iconType: 'custom',
  })
  if (userRole.value === 'consumer' || userRole.value === 'artisan') {
    items.push({ view: 'chat', label: '消息', iconType: 'chat' })
  }
  if (userRole.value !== 'visitor') {
    items.push({ view: 'orders', label: '订单', iconType: 'orders' })
  }
  return items
})

const isNavActive = (view) => currentView.value === view || (view === 'home' && currentView.value === 'product-detail')

const stages = [
  { key: 'communicating', label: '沟通中', icon: 'C' },
  { key: 'producing', label: '制作中', icon: 'P' },
  { key: 'shipped', label: '已发货', icon: 'S' },
  { key: 'completed', label: '已完成', icon: 'D' },
]

const getStageIndex = (status) => stages.findIndex(stage => stage.key === status)
const getProgressPercent = (status) => {
  const index = getStageIndex(status)
  return index >= 0 ? ((index + 1) / stages.length) * 100 : 25
}

const stageTransitionMap = {
  communicating: 'producing',
  producing: 'shipped',
  shipped: 'completed',
}

const stageActionLabelMap = {
  producing: '进入制作',
  shipped: '标记发货',
  completed: '标记完成',
}

const getNextStage = (status) => stageTransitionMap[status]
const getStageActionLabel = (status) => stageActionLabelMap[status] || '推进阶段'
const canAdvanceStage = (request) => userRole.value === 'artisan' && Boolean(getNextStage(request.status))

const handleAdvanceStage = async (request) => {
  const nextStage = getNextStage(request.status)
  if (!nextStage || updatingRequestId.value) return

  updatingRequestId.value = request.id
  try {
    await updateCustomRequestStatus(request.id, nextStage)
    request.status = nextStage
    showNotification(`阶段已更新为：${nextStage}`)
  } catch (error) {
    console.error('更新定制阶段失败', error)
    showNotification(error.message || '阶段更新失败')
  } finally {
    updatingRequestId.value = null
  }
}

const handleRequestSuccess = () => {
  showNotification(userRole.value === 'visitor' ? '需求已提交，匠人会尽快联系你' : '需求提交成功')
  currentView.value = 'custom'
  fetchRequests()
}

const handleCheckoutSuccess = async (orderCount = 0) => {
  showNotification('订单提交成功，请尽快支付')
  if (orderCount > 1) {
    showNotification(`已按匠人拆分生成 ${orderCount} 个订单，请尽快支付`)
  }
  await updateCartCount()
  currentView.value = 'orders'
}

const handleCloseChat = () => {
  currentView.value = 'custom'
  activeRequestId.value = undefined
  activeConversationId.value = undefined
}
</script>

<template>
  <LoginScreen v-if="!isLoggedIn" @login="handleLogin" />
  <AdminDashboard v-else-if="userRole === 'admin'" @logout="handleLogout" />

  <div v-else class="min-h-screen bg-primary-50 text-gray-800 font-sans selection:bg-orange-200">
    <div v-if="notification" class="fixed top-4 right-4 bg-gray-800 text-white px-6 py-3 rounded-lg shadow-xl z-[100] animate-fade-in-down flex items-center">
      <svg class="w-5 h-5 mr-2 text-green-400" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M5 13l4 4L19 7"></path></svg>
      {{ notification }}
    </div>

    <nav class="sticky top-0 z-40 bg-white/80 backdrop-blur-md border-b border-gray-200 shadow-sm">
      <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div class="flex justify-between h-16">
          <div class="flex items-center cursor-pointer" @click="currentView = 'home'">
            <div class="w-8 h-8 bg-artisan-500 rounded-lg flex items-center justify-center text-white font-serif font-bold mr-2 shadow-sm">匠</div>
            <span class="font-serif text-xl font-bold text-gray-800 tracking-tight">匠心坊</span>
            <span v-if="userRole === 'artisan'" class="ml-2 px-2 py-0.5 bg-gray-800 text-white text-xs rounded">匠人端</span>
            <span v-if="userRole === 'visitor'" class="ml-2 px-2 py-0.5 bg-gray-200 text-gray-600 text-xs rounded">游客模式</span>
          </div>

          <div class="flex items-center space-x-2">
            <div class="hidden md:flex items-center space-x-1 mr-4">
              <button
                v-for="nav in navItems"
                :key="nav.view"
                @click="currentView = nav.view"
                :class="['flex items-center space-x-2 px-4 py-2 rounded-lg transition-all duration-200', isNavActive(nav.view) ? 'bg-artisan-500 text-white shadow-md' : 'text-gray-500 hover:bg-gray-100 hover:text-gray-700']"
              >
                <svg v-if="nav.iconType === 'market'" class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 11H5m14 0a2 2 0 012 2v6a2 2 0 01-2 2H5a2 2 0 01-2-2v-6a2 2 0 012-2m14 0V9a2 2 0 00-2-2M5 11V9a2 2 0 012-2m0 0V5a2 2 0 012-2h6a2 2 0 012 2v2M7 7h10"></path></svg>
                <svg v-if="nav.iconType === 'dashboard'" class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4 6a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2H6a2 2 0 01-2-2V6zM14 6a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2h-2a2 2 0 01-2-2V6zM4 16a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2H6a2 2 0 01-2-2v-2zM14 16a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2h-2a2 2 0 01-2-2v-2z"></path></svg>
                <svg v-if="nav.iconType === 'custom'" class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M11 5H6a2 2 0 00-2 2v11a2 2 0 002 2h11a2 2 0 002-2v-5m-1.414-9.414a2 2 0 112.828 2.828L11.828 15H9v-2.828l8.586-8.586z"></path></svg>
                <svg v-if="nav.iconType === 'chat'" class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 10h.01M12 10h.01M16 10h.01M9 16H5a2 2 0 01-2-2V6a2 2 0 012-2h14a2 2 0 012 2v8a2 2 0 01-2 2h-5l-5 5v-5z"></path></svg>
                <svg v-if="nav.iconType === 'orders'" class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2m-3 7h3m-3 4h3m-6-4h.01M9 16h.01"></path></svg>
                <span class="font-medium">{{ nav.label }}</span>
                <span v-if="nav.iconType === 'chat' && unreadTotal > 0" class="inline-flex items-center justify-center px-1.5 py-0.5 text-[10px] font-bold leading-none text-white bg-red-500 rounded-full">
                  {{ unreadTotal > 99 ? '99+' : unreadTotal }}
                </span>
              </button>
            </div>

            <button
              v-if="userRole === 'consumer'"
              @click="currentView = 'cart'"
              :class="['relative p-2 rounded-full transition-colors mr-2', currentView === 'cart' ? 'bg-artisan-100 text-artisan-600' : 'text-gray-600 hover:bg-gray-100']"
            >
              <svg class="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M3 3h2l.4 2M7 13h10l4-8H5.4M7 13L5.4 5M7 13l-2.293 2.293c-.63.63-.184 1.707.707 1.707H17m0 0a2 2 0 100 4 2 2 0 000-4zm-8 2a2 2 0 11-4 0 2 2 0 014 0z"></path></svg>
              <span v-if="cartCount > 0" class="absolute top-0 right-0 inline-flex items-center justify-center px-1.5 py-0.5 text-xs font-bold leading-none text-white transform translate-x-1/4 -translate-y-1/4 bg-red-500 rounded-full">
                {{ cartCount }}
              </span>
            </button>

            <button
              v-if="userRole === 'consumer'"
              @click="isArtisanApplyOpen = true"
              class="flex items-center space-x-1 px-3 py-1.5 bg-gradient-to-r from-amber-500 to-orange-500 text-white text-sm font-bold rounded-lg hover:from-amber-600 hover:to-orange-600 transition-all shadow-sm hover:shadow-md mr-2"
              title="申请成为认证匠人"
            >
              <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 12l2 2 4-4M7.835 4.697a3.42 3.42 0 001.946-.806 3.42 3.42 0 014.438 0 3.42 3.42 0 001.946.806 3.42 3.42 0 013.138 3.138 3.42 3.42 0 00.806 1.946 3.42 3.42 0 010 4.438 3.42 3.42 0 00-.806 1.946 3.42 3.42 0 01-3.138 3.138 3.42 3.42 0 00-1.946.806 3.42 3.42 0 01-4.438 0 3.42 3.42 0 00-1.946-.806 3.42 3.42 0 01-3.138-3.138 3.42 3.42 0 00-.806-1.946 3.42 3.42 0 010-4.438 3.42 3.42 0 00.806-1.946 3.42 3.42 0 013.138-3.138z" /></svg>
              <span class="hidden lg:inline">入驻申请</span>
            </button>

            <div class="flex items-center pl-4 border-l border-gray-200">
              <button @click="handleLogout" class="text-gray-500 hover:text-red-600 text-sm font-medium transition-colors flex items-center" title="退出登录">
                <span class="mr-2 text-xs font-bold bg-gray-100 px-2 py-1 rounded hidden md:inline-block">{{ currentUser.name }}</span>
                <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M17 16l4-4m0 0l-4-4m4 4H7m6 4v1a3 3 0 01-3 3H6a3 3 0 01-3-3V7a3 3 0 013-3h4a3 3 0 013 3v1"></path></svg>
              </button>
            </div>
          </div>
        </div>
      </div>
    </nav>

    <main class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8 h-[calc(100vh-4rem)] overflow-y-auto scrollbar-hide">
      <Marketplace
        v-if="currentView === 'home' && (userRole === 'consumer' || userRole === 'visitor')"
        :userRole="userRole"
        @product-click="handleProductClick"
        @add-to-cart="handleAddToCart"
        @customize="isRequestModalOpen = true"
      />

      <ProductDetail
        v-if="currentView === 'product-detail' && selectedProduct"
        :product="selectedProduct"
        :userRole="userRole"
        @back="currentView = 'home'"
        @add-to-cart="handleAddToCart"
        @customize-similar="handleCustomizeSimilar"
        @view-artisan="handleViewArtisan"
      />

      <ArtisanDashboard v-if="currentView === 'home' && userRole === 'artisan'" :user="currentUser" />

      <div v-if="currentView === 'custom'" class="animate-fade-in pb-20">
        <div class="flex justify-between items-center mb-8">
          <h2 class="text-3xl font-serif font-bold text-gray-800">
            {{ userRole === 'artisan' ? '定制需求管理' : '我的定制单' }}
          </h2>
          <button
            v-if="userRole !== 'artisan'"
            @click="isRequestModalOpen = true"
            class="bg-gray-900 text-white px-6 py-2 rounded-lg hover:bg-gray-800 transition-colors flex items-center"
          >
            <svg class="w-5 h-5 mr-2" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 4v16m8-8H4"></path></svg>
            {{ userRole === 'visitor' ? '提交新需求' : '新建需求' }}
          </button>
        </div>

        <div class="min-h-[400px]">
          <div v-if="isLoadingRequests" class="flex justify-center items-center h-64">
            <svg class="animate-spin h-8 w-8 text-artisan-500" xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24">
              <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"></circle>
              <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"></path>
            </svg>
          </div>

          <div v-else-if="requests.length > 0" class="space-y-4">
            <div v-for="request in requests" :key="request.id" class="bg-white rounded-xl shadow-sm border border-gray-100 overflow-hidden hover:shadow-md transition-shadow">
              <div class="p-5">
                <div class="flex justify-between items-start mb-4">
                  <div class="flex-1">
                    <div class="flex items-center space-x-3 mb-2">
                      <span class="text-xs text-gray-400 bg-gray-50 px-2 py-0.5 rounded">#{{ request.id }}</span>
                      <span v-if="request.visitorInfo" class="text-xs text-orange-600 bg-orange-50 px-2 py-0.5 rounded font-medium">
                        游客: {{ request.visitorInfo.name }}
                      </span>
                    </div>
                    <p class="text-gray-800 font-medium text-base leading-relaxed">{{ request.description }}</p>
                  </div>
                  <div class="ml-4 text-right flex-shrink-0">
                    <div class="text-artisan-600 font-bold text-lg">¥{{ request.budgetMin }} - ¥{{ request.budgetMax }}</div>
                    <div class="text-xs text-gray-400 mt-1">期望 {{ request.deadline }}</div>
                  </div>
                </div>

                <div class="mt-4">
                  <div class="relative h-1.5 bg-gray-100 rounded-full mb-3">
                    <div class="absolute h-full rounded-full bg-gradient-to-r from-artisan-400 to-artisan-600 transition-all duration-500" :style="{ width: getProgressPercent(request.status) + '%' }"></div>
                  </div>
                  <div class="flex justify-between">
                    <div v-for="(stage, index) in stages" :key="stage.key" class="flex flex-col items-center">
                      <div :class="['w-7 h-7 rounded-full flex items-center justify-center text-xs mb-1 transition-all', index === getStageIndex(request.status) ? 'bg-artisan-500 text-white shadow-md shadow-artisan-500/30 ring-2 ring-artisan-200' : index <= getStageIndex(request.status) ? 'bg-artisan-100 text-artisan-700' : 'bg-gray-100 text-gray-400']">
                        {{ stage.icon }}
                      </div>
                      <span :class="['text-xs font-medium', index === getStageIndex(request.status) ? 'text-artisan-600' : index <= getStageIndex(request.status) ? 'text-gray-600' : 'text-gray-400']">
                        {{ stage.label }}
                      </span>
                    </div>
                  </div>
                </div>
              </div>

              <div class="bg-gray-50 px-5 py-3 flex justify-between items-center border-t border-gray-100">
                <span class="text-xs text-gray-400">{{ new Date(request.createdAt).toLocaleDateString() }}</span>
                <div class="flex items-center gap-2">
                  <button
                    v-if="false"
                    @click="handleAdvanceStage(request)"
                    :disabled="updatingRequestId === request.id"
                    class="text-sm font-medium text-white bg-gray-800 hover:bg-gray-900 disabled:opacity-50 px-4 py-1.5 rounded-lg transition-colors"
                  >
                    {{ updatingRequestId === request.id ? '更新中...' : getStageActionLabel(getNextStage(request.status)) }}
                  </button>
                  <button @click="handleOpenChat(request)" class="text-sm font-medium text-white bg-artisan-500 hover:bg-artisan-600 px-4 py-1.5 rounded-lg transition-colors flex items-center shadow-sm">
                    <svg class="w-4 h-4 mr-1.5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 10h.01M12 10h.01M16 10h.01M9 16H5a2 2 0 01-2-2V6a2 2 0 012-2h14a2 2 0 012 2v8a2 2 0 01-2 2h-5l-5 5v-5z"></path></svg>
                    {{ userRole === 'artisan' ? '处理需求' : '沟通详情' }}
                  </button>
                </div>
              </div>
            </div>
          </div>

          <div v-else class="bg-white rounded-xl shadow-sm border border-gray-100 flex flex-col items-center justify-center h-64 text-gray-400">
            <svg class="w-16 h-16 mb-4 text-gray-200" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2m-3 7h3m-3 4h3m-6-4h.01M9 16h.01"></path></svg>
            <p>暂无相关需求</p>
          </div>
        </div>
      </div>

      <div v-if="currentView === 'chat'" class="h-full pb-4 animate-fade-in">
        <div class="h-full flex gap-6">
          <div class="hidden md:flex w-80 flex-col bg-white rounded-2xl shadow-sm border border-gray-100 overflow-hidden">
            <div class="p-4 border-b border-gray-100 font-bold text-gray-700">消息</div>
            <div class="flex-1 overflow-y-auto">
              <div v-if="isLoadingConversations" class="p-4 text-center text-gray-400">加载中...</div>
              <template v-else-if="conversations.length > 0">
                <div
                  v-for="conversation in conversations"
                  :key="conversation.id"
                  @click="openConversation(conversation.id)"
                  :class="['p-4 cursor-pointer hover:bg-orange-50/50 transition-colors', activeConversationId === conversation.id ? 'border-l-4 border-artisan-500 bg-orange-50/50' : 'border-l-4 border-transparent border-b border-b-gray-50']"
                >
                  <div class="flex items-center space-x-3">
                    <img :src="conversation.targetAvatar || `https://ui-avatars.com/api/?name=${encodeURIComponent(conversation.targetName)}&background=ccc`" class="w-10 h-10 rounded-full flex-shrink-0" :alt="conversation.targetName" />
                    <div class="flex-1 min-w-0">
                      <div class="flex items-center justify-between">
                        <h4 class="font-bold text-gray-800 truncate">{{ conversation.targetName }}</h4>
                        <span v-if="conversation.unreadCount > 0" class="inline-flex items-center justify-center px-1.5 py-0.5 text-[10px] font-bold leading-none text-white bg-red-500 rounded-full flex-shrink-0 ml-2">{{ conversation.unreadCount > 99 ? '99+' : conversation.unreadCount }}</span>
                      </div>
                      <p class="text-xs text-gray-500 truncate mt-0.5">{{ conversation.lastMessagePreview || (conversation.targetRole === 'artisan' ? '匠人' : '客户') }}</p>
                      <p v-if="conversation.lastMessageAt" class="text-[10px] text-gray-400 mt-0.5">{{ new Date(conversation.lastMessageAt).toLocaleString([], { month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' }) }}</p>
                    </div>
                  </div>
                </div>
              </template>
              <div v-else class="p-4 text-center text-gray-400 text-sm">暂无会话，从定制需求或商品页发起沟通</div>
            </div>
          </div>

          <div class="flex-1 h-full">
            <ChatWindow
              v-if="activeConversationId"
              :key="activeConversationId"
              :conversationId="activeConversationId"
              :requirementId="activeConversationRequirementId"
              :currentUser="currentUser"
              :targetUser="targetUser"
              @close="handleCloseChat"
              @messages-read="fetchUnreadTotal"
            />
            <div v-else class="h-full flex items-center justify-center bg-white rounded-2xl border border-gray-100 shadow-sm text-gray-400">
              请选择左侧一个会话开始沟通
            </div>
          </div>
        </div>
      </div>

      <div v-if="currentView === 'cart' && userRole === 'consumer'" class="animate-fade-in pb-20">
        <CartView @checkout-success="handleCheckoutSuccess" @continue-shopping="currentView = 'home'" />
      </div>

      <div v-if="currentView === 'orders' && userRole !== 'visitor'" class="animate-fade-in pb-20">
        <OrderList @show-notification="showNotification" :userRole="userRole === 'artisan' ? 'artisan' : 'consumer'" />
      </div>
    </main>

    <CustomRequestModal :isOpen="isRequestModalOpen" @close="isRequestModalOpen = false" :userRole="userRole" @success="handleRequestSuccess" />
    <ArtisanApplyModal
      :isOpen="isArtisanApplyOpen"
      @close="isArtisanApplyOpen = false"
      @success="() => { showNotification('入驻申请已提交，请等待管理员审核。审核通过后请重新登录。'); handleLogout(); }"
    />
  </div>
</template>
