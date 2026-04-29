<script setup>
import { ref, computed, watch, onMounted, onUnmounted } from 'vue'
import ChatWindow from './components/ChatWindow.vue'
import CustomRequestModal from './components/CustomRequestModal.vue'
import LoginScreen from './components/LoginScreen.vue'
import CartView from './components/CartView.vue'
import OrderList from './components/OrderList.vue'
import PaymentModal from './components/PaymentModal.vue'
import ArtisanDashboard from './components/ArtisanDashboard.vue'
import AdminDashboard from './components/AdminDashboard.vue'
import Marketplace from './components/Marketplace.vue'
import CommunityFeed from './components/CommunityFeed.vue'
import ProductDetail from './components/ProductDetail.vue'
import ArtisanApplyModal from './components/ArtisanApplyModal.vue'
import {
  getCustomRequests,
  getCart,
  addToCart,
  addFavoriteProduct,
  followArtisan,
  getFavoriteProducts,
  getFollowedArtisanIds,
  getProductById,
  getAddresses,
  createOrder,
  logout,
  getChatInbox,
  recordProductView,
  rejectCustomRequestInvitation,
  removeFavoriteProduct,
  unfollowArtisan,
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
const marketplaceArtisanFilter = ref(null)
const communityArtisanFocus = ref(null)
const preferredArtisanForRequest = ref(null)
const isBuyNowOpen = ref(false)
const buyNowProduct = ref(null)
const buyNowAddresses = ref([])
const buyNowAddressId = ref('')
const buyNowQuantity = ref(1)
const isLoadingBuyNowAddresses = ref(false)
const isSubmittingBuyNow = ref(false)
const payingOrder = ref(null)
const ordersViewKey = ref(0)
const favoriteProductIds = ref([])
const followedArtisanIds = ref([])

const activeRequestId = ref(undefined)
const activeArtisanId = ref(undefined)
const conversations = ref([])
const isLoadingConversations = ref(false)
let conversationFetchSeq = 0
let inboxPollingTimer = null

const canUseConsumerFeatures = computed(() => userRole.value === 'consumer' || userRole.value === 'artisan')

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
  startInboxPolling()
})

onUnmounted(() => {
  stopInboxPolling()
})

const handleLogin = (role, username, userInfo) => {
  const normalizedRole = normalizeRole(role)
  userRole.value = normalizedRole
  customUsername.value = username || null
  loggedInUserInfo.value = userInfo || null
  isLoggedIn.value = true
  currentView.value = 'home'
  sessionStorage.setItem(AUTH_USER_KEY, JSON.stringify({ role: normalizedRole, username, userInfo }))
}

const handleLogout = () => {
  stopInboxPolling()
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
  activeArtisanId.value = undefined
  conversations.value = []
  marketplaceArtisanFilter.value = null
  communityArtisanFocus.value = null
  preferredArtisanForRequest.value = null
  selectedProduct.value = null
  favoriteProductIds.value = []
  followedArtisanIds.value = []
}

const updateCartCount = async () => {
  if (!canUseConsumerFeatures.value) {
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

const loadFavoriteProducts = async () => {
  if (!canUseConsumerFeatures.value || !isLoggedIn.value) {
    favoriteProductIds.value = []
    return
  }

  try {
    const ids = await getFavoriteProducts()
    favoriteProductIds.value = (ids || []).map((id) => String(id))
  } catch (error) {
    console.error('获取收藏列表失败', error)
    favoriteProductIds.value = []
  }
}

const loadFollowedArtisans = async () => {
  if (!canUseConsumerFeatures.value || !isLoggedIn.value) {
    followedArtisanIds.value = []
    return
  }

  try {
    const ids = await getFollowedArtisanIds()
    followedArtisanIds.value = (ids || []).map((id) => String(id))
  } catch (error) {
    console.error('获取关注匠人列表失败', error)
    followedArtisanIds.value = []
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
      visitorInfo: item.visitorInfo,
      assignedArtisanId: item.assignedArtisanId,
      assignedArtisanName: item.assignedArtisanName,
      assignedArtisanAvatar: item.assignedArtisanAvatar,
      createdAt: item.createdAt || Date.now(),
    }))
  } catch (error) {
    console.error('获取定制需求失败', error)
    requests.value = []
  } finally {
    isLoadingRequests.value = false
  }
}

const resolveConversationSelection = (items) => {
  if (!Array.isArray(items) || items.length === 0) return null

  if (activeRequestId.value) {
    const currentMatch = items.find((item) =>
      String(item.requirementId) === String(activeRequestId.value)
      && String(item.artisanId) === String(activeArtisanId.value || ''),
    )
    if (currentMatch) return currentMatch

    const requestMatch = items.find((item) => String(item.requirementId) === String(activeRequestId.value))
    if (requestMatch) return requestMatch
  }

  if (currentView.value === 'chat') {
    return items[0]
  }

  return null
}

const applyConversationSelection = (conversation) => {
  if (!conversation) return
  activeRequestId.value = conversation.requirementId
  activeArtisanId.value = conversation.artisanId
}

const fetchConversations = async () => {
  const seq = ++conversationFetchSeq
  isLoadingConversations.value = true
  try {
    const data = await getChatInbox()
    if (seq !== conversationFetchSeq) return
    conversations.value = data || []

    const selectedConversation = resolveConversationSelection(conversations.value)
    if (selectedConversation) {
      applyConversationSelection(selectedConversation)
    } else if (conversations.value.length === 0 && currentView.value === 'chat') {
      activeArtisanId.value = undefined
      activeRequestId.value = undefined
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

const totalUnreadCount = computed(() =>
  conversations.value.reduce((sum, item) => sum + Number(item?.unreadCount || 0), 0),
)

const stopInboxPolling = () => {
  if (inboxPollingTimer) {
    clearInterval(inboxPollingTimer)
    inboxPollingTimer = null
  }
}

const startInboxPolling = () => {
  stopInboxPolling()
  if (!isLoggedIn.value || !['consumer', 'artisan'].includes(userRole.value)) return
  inboxPollingTimer = setInterval(() => {
    fetchConversations()
  }, 8000)
}


watch([isLoggedIn, userRole], () => {
  if (isLoggedIn.value && canUseConsumerFeatures.value) {
    updateCartCount()
    loadFavoriteProducts()
    loadFollowedArtisans()
  }
  if (isLoggedIn.value && ['consumer', 'artisan'].includes(userRole.value)) {
    fetchConversations()
  } else {
    conversations.value = []
    activeRequestId.value = undefined
    activeArtisanId.value = undefined
    favoriteProductIds.value = []
    followedArtisanIds.value = []
  }
  startInboxPolling()
})

watch([currentView, userRole, activeRequestId], () => {
  if (currentView.value === 'custom') {
    fetchRequests()
  }
  if (currentView.value !== 'cart' && canUseConsumerFeatures.value) {
    updateCartCount()
  }
  if (currentView.value === 'chat') {
    fetchConversations()
  }
})

const handleOpenChat = (request) => {
  const requestId = typeof request === 'object' ? request.id : request
  activeRequestId.value = requestId
  activeArtisanId.value = typeof request === 'object' && request.assignedArtisanId
    ? String(request.assignedArtisanId)
    : undefined
  currentView.value = 'chat'
  fetchConversations()
}

const handleConversationUpdated = () => {
  fetchConversations()
}

const handleAddToCart = async (product) => {
  if (userRole.value === 'visitor') {
    showNotification('请先登录后再购买')
    return
  }
  if (userRole.value === 'admin') {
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

const handleProductClick = async (product) => {
  const productId = product?.id || product?.productId
  if (!productId) {
    showNotification('商品信息异常，无法打开详情')
    return
  }

  try {
    const detail = await getProductById(productId)
    selectedProduct.value = detail
    currentView.value = 'product-detail'

    if (canUseConsumerFeatures.value) {
      try {
        await recordProductView(productId)
      } catch (error) {
        console.error('记录浏览行为失败', error)
      }
    }
  } catch (error) {
    console.error('获取商品详情失败', error)
    showNotification(error.message || '获取商品详情失败')
  }
}

const isSelectedProductFavorite = computed(() =>
  selectedProduct.value?.id != null
  && favoriteProductIds.value.includes(String(selectedProduct.value.id)),
)

const isSelectedArtisanFollowed = computed(() =>
  selectedProduct.value?.artisanId != null
  && followedArtisanIds.value.includes(String(selectedProduct.value.artisanId)),
)

const handleToggleFavorite = async (product) => {
  if (!canUseConsumerFeatures.value) {
    showNotification('当前身份不能收藏商品')
    return
  }

  const productId = product?.id || product?.productId
  if (!productId) {
    showNotification('商品信息异常，无法收藏')
    return
  }

  const exists = favoriteProductIds.value.includes(String(productId))
  try {
    if (exists) {
      await removeFavoriteProduct(productId)
      favoriteProductIds.value = favoriteProductIds.value.filter((id) => id !== String(productId))
      showNotification('已取消收藏该作品')
    } else {
      await addFavoriteProduct(productId)
      favoriteProductIds.value = [...favoriteProductIds.value, String(productId)]
      showNotification('已加入收藏，后续推荐会更懂你')
    }
  } catch (error) {
    console.error('更新收藏失败', error)
    showNotification(error.message || '更新收藏失败')
  }
}

const handleToggleArtisanFollow = async (artisanId) => {
  if (!canUseConsumerFeatures.value) {
    showNotification('当前身份不能关注匠人')
    return
  }

  if (!artisanId) {
    showNotification('匠人信息异常，无法关注')
    return
  }

  const artisanKey = String(artisanId)
  const exists = followedArtisanIds.value.includes(artisanKey)

  try {
    const status = exists ? await unfollowArtisan(artisanId) : await followArtisan(artisanId)
    if (status?.followed) {
      if (!followedArtisanIds.value.includes(artisanKey)) {
        followedArtisanIds.value = [...followedArtisanIds.value, artisanKey]
      }
      showNotification('已关注匠人')
    } else {
      followedArtisanIds.value = followedArtisanIds.value.filter((id) => id !== artisanKey)
      showNotification('已取消关注')
    }

    if (selectedProduct.value && String(selectedProduct.value.artisanId) === artisanKey) {
      selectedProduct.value = {
        ...selectedProduct.value,
        artisanFollowerCount: Number(status?.followerCount ?? selectedProduct.value.artisanFollowerCount ?? 0),
      }
    }
  } catch (error) {
    console.error('更新关注匠人失败', error)
    showNotification(error.message || '更新关注匠人失败')
  }
}

const loadBuyNowAddresses = async () => {
  isLoadingBuyNowAddresses.value = true
  try {
    const data = await getAddresses()
    buyNowAddresses.value = data || []
    const defaultAddress = buyNowAddresses.value.find((item) => item.isDefault)
    buyNowAddressId.value = defaultAddress?.id || buyNowAddresses.value[0]?.id || ''
  } catch (error) {
    console.error('获取立即购买地址失败', error)
    buyNowAddresses.value = []
    buyNowAddressId.value = ''
    showNotification(error.message || '获取地址失败')
  } finally {
    isLoadingBuyNowAddresses.value = false
  }
}

const closeBuyNow = () => {
  isBuyNowOpen.value = false
  buyNowProduct.value = null
  buyNowAddresses.value = []
  buyNowAddressId.value = ''
  buyNowQuantity.value = 1
  isLoadingBuyNowAddresses.value = false
  isSubmittingBuyNow.value = false
}

const handleBuyNow = async (product) => {
  if (!canUseConsumerFeatures.value) {
    showNotification('当前身份不能直接购买商品')
    return
  }
  if (!product?.id) {
    showNotification('商品信息异常，无法立即购买')
    return
  }

  buyNowProduct.value = product
  buyNowQuantity.value = 1
  isBuyNowOpen.value = true
  await loadBuyNowAddresses()
}

const changeBuyNowQuantity = (delta) => {
  const next = Number(buyNowQuantity.value || 1) + delta
  buyNowQuantity.value = next < 1 ? 1 : next
}

const handleBuyNowConfirm = async () => {
  if (!buyNowProduct.value?.id) return
  if (!buyNowAddressId.value) {
    showNotification('请先去购物车新增或选择收货地址')
    return
  }

  isSubmittingBuyNow.value = true
  try {
    const fallbackAmount = Number(buyNowProduct.value?.price || 0) * Number(buyNowQuantity.value || 1)
    const orders = await createOrder({
      addressId: buyNowAddressId.value,
      productId: buyNowProduct.value.id,
      quantity: buyNowQuantity.value,
    })
    const createdOrder = Array.isArray(orders) ? orders[0] : orders
    closeBuyNow()
    await handleCheckoutSuccess(Array.isArray(orders) ? orders.length : 0)
    if (createdOrder?.id) {
      payingOrder.value = {
        id: createdOrder.id,
        amount: Number(createdOrder.totalAmount ?? fallbackAmount),
      }
    }
  } catch (error) {
    console.error('立即购买失败', error)
    showNotification(error.message || '立即购买失败')
  } finally {
    isSubmittingBuyNow.value = false
  }
}

const closePaymentModal = () => {
  payingOrder.value = null
}

const handlePaymentSuccess = ({ paymentMethod }) => {
  payingOrder.value = null
  ordersViewKey.value += 1
  const methodLabel = paymentMethod === 'alipay' ? '支付宝' : '微信支付'
  showNotification(`已通过${methodLabel}完成支付，等待商家发货`)
}

const normalizeArtisanProfile = (artisan) => {
  if (!artisan) return null

  if (typeof artisan === 'object') {
    const id = artisan.id ?? artisan.artisanId
    if (!id) return null
    return {
      id: String(id),
      name: artisan.name || artisan.artisanName || `匠人 #${id}`,
      avatar: artisan.avatar || artisan.artisanAvatar || '',
    }
  }

  return {
    id: String(artisan),
    name: selectedProduct.value?.artisanName || `匠人 #${artisan}`,
    avatar: selectedProduct.value?.artisanAvatar || '',
  }
}

const openCustomRequest = (artisan = null) => {
  preferredArtisanForRequest.value = normalizeArtisanProfile(artisan)
  isRequestModalOpen.value = true
}

const closeCustomRequestModal = () => {
  isRequestModalOpen.value = false
  preferredArtisanForRequest.value = null
}

const handleCustomizeSimilar = () => {
  if (selectedProduct.value?.artisanId) {
    openCustomRequest({
      id: selectedProduct.value.artisanId,
      name: selectedProduct.value.artisanName,
      avatar: selectedProduct.value.artisanAvatar,
    })
    return
  }
  openCustomRequest()
}

const clearMarketplaceArtisanFilter = () => {
  marketplaceArtisanFilter.value = null
}

const handleViewArtisan = (artisan) => {
  const artisanProfile = normalizeArtisanProfile(artisan)
  if (!artisanProfile) {
    showNotification('暂时无法打开匠人商品页')
    return
  }

  marketplaceArtisanFilter.value = artisanProfile
  selectedProduct.value = null
  currentView.value = 'home'
  showNotification(`正在查看 ${artisanProfile.name} 的全部商品`)
}

const clearCommunityArtisanFocus = () => {
  communityArtisanFocus.value = null
}

const handleViewArtisanCommunity = (artisan) => {
  const artisanProfile = normalizeArtisanProfile(artisan)
  if (!artisanProfile) {
    showNotification('暂时无法打开该匠人的社区内容')
    return
  }

  communityArtisanFocus.value = artisanProfile
  currentView.value = 'community'
  showNotification(`正在查看 ${artisanProfile.name} 的社区内容`)
}

const handleStartCustomRequest = (artisan) => {
  if (userRole.value === 'admin') {
    showNotification('当前身份不能发起定制需求')
    return
  }

  const artisanProfile = normalizeArtisanProfile(artisan)
  if (!artisanProfile) {
    showNotification('暂时无法锁定该匠人')
    return
  }

  openCustomRequest(artisanProfile)
  showNotification(`已为你锁定匠人 ${artisanProfile.name}`)
}

const currentUser = computed(() => {
  const defaultName = customUsername.value || '用户'
  return {
    id: loggedInUserInfo.value?.id || 'unknown',
    name: loggedInUserInfo.value?.name || defaultName,
    avatar: loggedInUserInfo.value?.avatar || `https://ui-avatars.com/api/?name=${encodeURIComponent(defaultName)}&background=random`,
    role: userRole.value === 'artisan' ? 'artisan' : (userRole.value === 'admin' ? 'admin' : 'consumer'),
    status: 'active',
    joinDate: Date.now(),
  }
})

const targetUser = computed(() => {
  if (activeArtisanId.value && conversations.value.length > 0) {
    const conversation = conversations.value.find(item => String(item.artisanId) === String(activeArtisanId.value))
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
    role: 'consumer',
    status: 'active',
    joinDate: Date.now(),
  }
})

const activeConversation = computed(() => {
  if (!activeRequestId.value || conversations.value.length === 0) return null

  const exactMatch = conversations.value.find((item) =>
    String(item.requirementId) === String(activeRequestId.value)
    && String(item.artisanId || '') === String(activeArtisanId.value || ''),
  )
  if (exactMatch) return exactMatch

  return conversations.value.find((item) => String(item.requirementId) === String(activeRequestId.value)) || null
})

const canReturnToActiveArtisanCatalog = computed(() =>
  canUseConsumerFeatures.value
  && activeConversation.value?.targetRole === 'artisan'
  && Boolean(activeConversation.value?.artisanId || activeArtisanId.value),
)

const handleReturnToActiveArtisanCatalog = () => {
  if (!canReturnToActiveArtisanCatalog.value) {
    showNotification('当前会话没有可返回的匠人商品页')
    return
  }

  handleViewArtisan({
    id: activeConversation.value?.artisanId || activeArtisanId.value,
    name: activeConversation.value?.targetName,
    avatar: activeConversation.value?.targetAvatar,
  })
}

const navItems = computed(() => {
  const items = []
  items.push({
    view: 'home',
    label: userRole.value === 'artisan' ? '工作台' : '市集',
    iconType: userRole.value === 'artisan' ? 'dashboard' : 'market',
  })
  if (userRole.value === 'artisan') {
    items.push({ view: 'marketplace', label: '市集', iconType: 'market' })
  }
  items.push({
    view: 'custom',
    label: userRole.value === 'artisan' ? '定制管理' : '我的定制',
    iconType: 'custom',
  })
  items.push({
    view: 'community',
    label: '社区',
    iconType: 'community',
  })
  if (userRole.value === 'consumer' || userRole.value === 'artisan') {
    items.push({ view: 'chat', label: '消息', iconType: 'chat', badge: totalUnreadCount.value })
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
    showNotification(error.message || '更新定制阶段失败')
  } finally {
    updatingRequestId.value = null
  }
}

const handleRejectCustomRequest = async (request) => {
  if (!request?.id || updatingRequestId.value) return
  if (!window.confirm('确认拒绝这个定制需求吗？系统会尝试重新分配给其他匠人。')) return

  updatingRequestId.value = request.id
  try {
    await rejectCustomRequestInvitation(request.id)
    showNotification('已拒绝该定制需求，系统将尝试重新分配')
    await fetchRequests()
    await fetchConversations()
  } catch (error) {
    console.error('拒绝定制需求失败', error)
    showNotification(error.message || '拒绝定制需求失败')
  } finally {
    updatingRequestId.value = null
  }
}

const handleRequestSuccess = async (payload) => {
  const targetArtisan = payload?.preferredArtisan || payload?.assignedArtisan
  const artisanName = targetArtisan?.name
  const requestId = payload?.requestId
  const targetArtisanId = targetArtisan?.id
  preferredArtisanForRequest.value = null

  if (artisanName && canUseConsumerFeatures.value && requestId && targetArtisanId) {
    activeRequestId.value = String(requestId)
    activeArtisanId.value = String(targetArtisanId)
    currentView.value = 'chat'
    showNotification(`定制需求已发送给 ${artisanName}，正在进入沟通会话`)
    await fetchConversations()
    return
  }

  if (artisanName) {
    showNotification(`定制需求已发送给 ${artisanName}，可在消息中继续沟通`)
  } else {
    showNotification(userRole.value === 'visitor' ? '需求已提交，匠人会尽快联系你' : '需求提交成功')
  }
  currentView.value = 'custom'
  fetchRequests()
}

const handleCheckoutSuccess = async (ordersOrCount = 0) => {
  const createdOrders = Array.isArray(ordersOrCount) ? ordersOrCount : []
  const orderCount = createdOrders.length || Number(ordersOrCount || 0)
  showNotification('订单提交成功，请尽快支付')
  if (orderCount > 1) {
    showNotification(`已按匠人拆分生成 ${orderCount} 个订单，请尽快支付`)
  }
  await updateCartCount()
  ordersViewKey.value += 1
  currentView.value = 'orders'

  const firstPayableOrder = createdOrders.find((order) => order?.id)
  if (firstPayableOrder) {
    payingOrder.value = {
      id: firstPayableOrder.id,
      amount: Number(firstPayableOrder.totalAmount || 0),
    }
    if (orderCount > 1) {
      showNotification(`已生成 ${orderCount} 个订单，先支付第一笔，剩余订单可在我的订单中继续支付`)
    }
  }
}

const handleCloseChat = () => {
  currentView.value = 'custom'
  activeRequestId.value = undefined
  activeArtisanId.value = undefined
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
                :class="['relative flex items-center space-x-2 px-4 py-2 rounded-lg transition-all duration-200', isNavActive(nav.view) ? 'bg-artisan-500 text-white shadow-md' : 'text-gray-500 hover:bg-gray-100 hover:text-gray-700']"
              >
                <svg v-if="nav.iconType === 'market'" class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 11H5m14 0a2 2 0 012 2v6a2 2 0 01-2 2H5a2 2 0 01-2-2v-6a2 2 0 012-2m14 0V9a2 2 0 00-2-2M5 11V9a2 2 0 012-2m0 0V5a2 2 0 012-2h6a2 2 0 012 2v2M7 7h10"></path></svg>
                <svg v-if="nav.iconType === 'dashboard'" class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4 6a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2H6a2 2 0 01-2-2V6zM14 6a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2h-2a2 2 0 01-2-2V6zM4 16a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2H6a2 2 0 01-2-2v-2zM14 16a2 2 0 012-2h2a2 2 0 012 2v2a2 2 0 01-2 2h-2a2 2 0 01-2-2v-2z"></path></svg>
                <svg v-if="nav.iconType === 'custom'" class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M11 5H6a2 2 0 00-2 2v11a2 2 0 002 2h11a2 2 0 002-2v-5m-1.414-9.414a2 2 0 112.828 2.828L11.828 15H9v-2.828l8.586-8.586z"></path></svg>
                <svg v-if="nav.iconType === 'community'" class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M7 8h10M7 12h6m-8 8h14a2 2 0 002-2V6a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z"></path></svg>
                <svg v-if="nav.iconType === 'chat'" class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 10h.01M12 10h.01M16 10h.01M9 16H5a2 2 0 01-2-2V6a2 2 0 012-2h14a2 2 0 012 2v8a2 2 0 01-2 2h-5l-5 5v-5z"></path></svg>
                <svg v-if="nav.iconType === 'orders'" class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2m-3 7h3m-3 4h3m-6-4h.01M9 16h.01"></path></svg>
                <span class="font-medium">{{ nav.label }}</span>
                <span
                  v-if="nav.badge > 0"
                  :class="['inline-flex min-w-[1.25rem] items-center justify-center rounded-full px-1.5 py-0.5 text-[10px] font-bold', isNavActive(nav.view) ? 'bg-white/20 text-white' : 'bg-red-500 text-white']"
                >
                  {{ nav.badge > 99 ? '99+' : nav.badge }}
                </span>
              </button>
            </div>

            <button
              v-if="canUseConsumerFeatures"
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
        v-if="currentView === 'home' && (userRole === 'consumer' || userRole === 'visitor') || currentView === 'marketplace'"
        :userRole="userRole"
        :artisan-filter="marketplaceArtisanFilter"
        :followed-artisan-ids="followedArtisanIds"
        @product-click="handleProductClick"
        @add-to-cart="handleAddToCart"
        @customize="openCustomRequest"
        @clear-artisan-filter="clearMarketplaceArtisanFilter"
        @view-artisan-catalog="handleViewArtisan"
        @view-artisan-community="handleViewArtisanCommunity"
        @toggle-artisan-follow="handleToggleArtisanFollow"
      />

      <ProductDetail
        v-if="currentView === 'product-detail' && selectedProduct"
        :product="selectedProduct"
        :userRole="userRole"
        :isFavorite="isSelectedProductFavorite"
        :isArtisanFollowed="isSelectedArtisanFollowed"
        :artisanFollowerCount="Number(selectedProduct?.artisanFollowerCount || 0)"
        @back="currentView = userRole === 'artisan' ? 'marketplace' : 'home'"
        @add-to-cart="handleAddToCart"
        @buy-now="handleBuyNow"
        @customize-similar="handleCustomizeSimilar"
        @view-artisan="handleViewArtisan"
        @toggle-favorite="handleToggleFavorite"
        @toggle-artisan-follow="handleToggleArtisanFollow"
      />

      <ArtisanDashboard v-if="currentView === 'home' && userRole === 'artisan'" :user="currentUser" />

      <CommunityFeed
        v-if="currentView === 'community'"
        :artisan-focus="communityArtisanFocus"
        @product-click="handleProductClick"
        @view-artisan-catalog="handleViewArtisan"
        @start-custom-request="handleStartCustomRequest"
        @clear-artisan-focus="clearCommunityArtisanFocus"
      />

      <div v-if="currentView === 'custom'" class="animate-fade-in pb-20">
        <div class="flex justify-between items-center mb-8">
          <h2 class="text-3xl font-serif font-bold text-gray-800">
            {{ userRole === 'artisan' ? '定制需求管理' : '我的定制单' }}
          </h2>
          <button
            v-if="userRole !== 'visitor'"
            @click="openCustomRequest"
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
                        游客：{{ request.visitorInfo.name }}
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
                  <button
                    v-if="userRole === 'artisan' && String(request.assignedArtisanId || '') === String(currentUser.id || '') && ['communicating', 'artisan_invited', 'init'].includes(request.status)"
                    @click="handleRejectCustomRequest(request)"
                    :disabled="updatingRequestId === request.id"
                    class="text-sm font-medium text-red-600 bg-white hover:bg-red-50 disabled:opacity-50 px-4 py-1.5 rounded-lg transition-colors border border-red-200"
                  >
                    {{ updatingRequestId === request.id ? '处理中...' : '拒绝' }}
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
            <div class="p-4 border-b border-gray-100">
              <div class="font-bold text-gray-700">消息中心</div>
              <div class="mt-1 text-xs text-gray-400">
                {{ totalUnreadCount > 0 ? `共有 ${totalUnreadCount} 条未读消息` : '消息会按最近更新时间排序' }}
              </div>
            </div>
            <div class="flex-1 overflow-y-auto">
              <div v-if="isLoadingConversations" class="p-4 text-center text-gray-400">加载中...</div>
              <template v-else-if="conversations.length > 0">
                <div
                  v-for="conversation in conversations"
                  :key="`${conversation.requirementId}-${conversation.artisanId}`"
                  @click="applyConversationSelection(conversation)"
                  :class="['p-4 cursor-pointer hover:bg-orange-50/50 transition-colors border-b border-b-gray-50', activeRequestId === conversation.requirementId && activeArtisanId === conversation.artisanId ? 'border-l-4 border-artisan-500 bg-orange-50/50' : 'border-l-4 border-transparent']"
                >
                  <div class="flex items-start space-x-3">
                    <img :src="conversation.targetAvatar || `https://ui-avatars.com/api/?name=${encodeURIComponent(conversation.targetName)}&background=ccc`" class="mt-0.5 w-10 h-10 rounded-full" :alt="conversation.targetName" />
                    <div class="flex-1 min-w-0">
                      <div class="flex items-center justify-between gap-2">
                        <h4 class="font-bold text-gray-800 truncate">{{ conversation.targetName }}</h4>
                        <span class="text-[11px] text-gray-400 whitespace-nowrap">
                          {{ conversation.lastMessageTimestamp ? new Date(conversation.lastMessageTimestamp).toLocaleDateString() : '' }}
                        </span>
                      </div>
                      <p class="mt-0.5 text-xs text-artisan-600 truncate">
#{{ conversation.requirementId }} {{ conversation.requirementTitle || '定制需求' }}
                      </p>
                      <p class="mt-1 text-xs text-gray-500 truncate">{{ conversation.lastMessagePreview || '点击开始沟通' }}</p>
                    </div>
                    <span
                      v-if="conversation.unreadCount > 0"
                      class="min-w-[1.25rem] rounded-full bg-red-500 px-1.5 py-0.5 text-center text-[10px] font-bold text-white"
                    >
                      {{ conversation.unreadCount > 99 ? '99+' : conversation.unreadCount }}
                    </span>
                  </div>
                  <div class="mt-2 flex items-center justify-between text-[11px] text-gray-400">
                    <span>{{ conversation.targetRole === 'artisan' ? '匠人' : '客户' }}</span>
                    <span>{{ conversation.requirementStatus || '' }}</span>
                  </div>
                </div>
              </template>
              <div v-else class="p-4 text-center text-gray-400 text-sm">暂无沟通中的消息</div>
            </div>
          </div>

          <div class="flex-1 h-full flex flex-col gap-4">
            <div
              v-if="canReturnToActiveArtisanCatalog"
              class="flex flex-col gap-4 rounded-2xl border border-orange-100 bg-[linear-gradient(135deg,#fff7ed_0%,#ffffff_55%,#f8fafc_100%)] px-5 py-4 shadow-sm md:flex-row md:items-center md:justify-between"
            >
              <div class="min-w-0">
                <div class="text-xs uppercase tracking-[0.18em] text-artisan-500">Conversation Shortcut</div>
                <div class="mt-1 text-lg font-bold text-gray-900 truncate">
                  正在与 {{ activeConversation?.targetName || '当前匠人' }} 沟通
                </div>
                <div class="mt-1 text-sm text-gray-500 truncate">
                  {{ activeConversation?.requirementTitle ? `需求：${activeConversation.requirementTitle}` : '你可以随时返回该匠人的商品页继续挑选作品。' }}
                </div>
              </div>
              <button
                @click="handleReturnToActiveArtisanCatalog"
                class="inline-flex items-center justify-center rounded-full bg-gray-900 px-5 py-2.5 text-sm font-medium text-white transition-colors hover:bg-artisan-600"
              >
                返回匠人商品页
              </button>
            </div>

            <ChatWindow
              v-if="activeRequestId"
              :key="`${activeRequestId}-${activeArtisanId || 'default'}`"
              :requestId="activeRequestId"
              :artisanId="activeArtisanId"
              :currentUser="currentUser"
              :targetUser="targetUser"
              @close="handleCloseChat"
              @conversation-updated="handleConversationUpdated"
              @show-notification="showNotification"
            />
            <div v-else class="h-full flex items-center justify-center bg-white rounded-2xl border border-gray-100 shadow-sm text-gray-400">
              请选择一个会话开始沟通
            </div>
          </div>
        </div>
      </div>

      <div v-if="currentView === 'cart' && canUseConsumerFeatures" class="animate-fade-in pb-20">
        <CartView @checkout-success="handleCheckoutSuccess" @continue-shopping="currentView = userRole === 'artisan' ? 'marketplace' : 'home'" />
      </div>

      <div v-if="currentView === 'orders' && userRole !== 'visitor'" class="animate-fade-in pb-20">
        <OrderList :key="ordersViewKey" @show-notification="showNotification" :userRole="userRole === 'artisan' ? 'artisan' : 'consumer'" :currentUser="currentUser" />
      </div>
    </main>

    <CustomRequestModal
      :isOpen="isRequestModalOpen"
      :userRole="userRole"
      :preferredArtisan="preferredArtisanForRequest"
      @close="closeCustomRequestModal"
      @success="handleRequestSuccess"
    />
    <ArtisanApplyModal
      :isOpen="isArtisanApplyOpen"
      @close="isArtisanApplyOpen = false"
      @success="() => { showNotification('入驻申请已提交，请等待管理员审核。审核通过后请重新登录。'); handleLogout(); }"
    />

    <div v-if="isBuyNowOpen" class="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4">
      <div class="w-full max-w-2xl overflow-hidden rounded-2xl bg-white shadow-2xl">
        <div class="flex items-center justify-between border-b border-gray-100 px-6 py-4">
          <div>
            <h3 class="text-xl font-bold text-gray-800">立即购买</h3>
            <p v-if="buyNowProduct" class="mt-1 text-sm text-gray-500">{{ buyNowProduct.name }}</p>
          </div>
          <button @click="closeBuyNow" class="text-gray-400 hover:text-gray-600">
            <svg class="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path></svg>
          </button>
        </div>

        <div class="grid grid-cols-1 lg:grid-cols-2">
          <div class="border-b border-gray-100 p-6 lg:border-b-0 lg:border-r">
            <div class="flex items-center gap-4">
              <img
                v-if="buyNowProduct?.images?.[0]"
                :src="buyNowProduct.images[0]"
                class="h-24 w-24 rounded-xl border border-gray-100 object-cover"
                :alt="buyNowProduct?.name"
              />
              <div class="min-w-0 flex-1">
                <div class="truncate text-lg font-bold text-gray-800">{{ buyNowProduct?.name }}</div>
                <div class="mt-1 text-sm text-gray-500">{{ buyNowProduct?.artisanName }}</div>
                <div class="mt-3 text-2xl font-bold text-artisan-600">¥{{ Number(buyNowProduct?.price || 0).toLocaleString() }}</div>
              </div>
            </div>

            <div class="mt-6">
              <div class="mb-2 text-sm font-medium text-gray-700">购买数量</div>
              <div class="inline-flex items-center overflow-hidden rounded-lg border border-gray-200">
                <button @click="changeBuyNowQuantity(-1)" class="px-4 py-2 text-gray-600 hover:bg-gray-50">-</button>
                <input v-model="buyNowQuantity" type="number" min="1" class="w-16 border-x border-gray-200 py-2 text-center outline-none" />
                <button @click="changeBuyNowQuantity(1)" class="px-4 py-2 text-gray-600 hover:bg-gray-50">+</button>
              </div>
            </div>

            <div class="mt-6 rounded-xl bg-gray-50 p-4">
              <div class="text-sm text-gray-500">应付金额</div>
              <div class="mt-1 text-3xl font-bold text-artisan-600">
                ¥{{ (Number(buyNowProduct?.price || 0) * Number(buyNowQuantity || 1)).toFixed(2) }}
              </div>
            </div>
          </div>

          <div class="p-6">
            <div class="mb-4 flex items-center justify-between gap-3">
              <div class="text-sm font-medium text-gray-700">选择收货地址</div>
              <button @click="currentView = 'cart'; closeBuyNow()" class="text-sm text-artisan-600 hover:text-artisan-700">
                去购物车管理地址
              </button>
            </div>

            <div v-if="isLoadingBuyNowAddresses" class="py-8 text-center text-sm text-gray-400">加载地址中...</div>
            <div v-else-if="buyNowAddresses.length === 0" class="rounded-xl border border-dashed border-gray-200 p-6 text-center">
              <p class="text-sm text-gray-500">还没有收货地址，请先去购物车新增地址</p>
            </div>
            <div v-else class="max-h-80 space-y-3 overflow-y-auto pr-1">
              <label
                v-for="address in buyNowAddresses"
                :key="address.id"
                :class="[
                  'block cursor-pointer rounded-xl border p-4 transition-all',
                  String(buyNowAddressId) === String(address.id)
                    ? 'border-artisan-500 bg-artisan-50/40 ring-2 ring-artisan-100'
                    : 'border-gray-200 hover:border-gray-300'
                ]"
              >
                <input v-model="buyNowAddressId" type="radio" :value="address.id" class="sr-only" />
                <div class="flex flex-wrap items-center gap-2">
                  <span class="font-semibold text-gray-800">{{ address.receiverName }}</span>
                  <span class="text-sm text-gray-500">{{ address.mobile }}</span>
                  <span v-if="address.isDefault" class="rounded-full bg-artisan-100 px-2 py-0.5 text-xs text-artisan-700">默认</span>
                </div>
                <div class="mt-2 text-sm leading-6 text-gray-600">{{ address.fullAddress }}</div>
              </label>
            </div>

            <div class="mt-6 flex justify-end gap-3">
              <button @click="closeBuyNow" class="px-4 py-2 text-sm text-gray-500 hover:text-gray-700">取消</button>
              <button
                @click="handleBuyNowConfirm"
                :disabled="isSubmittingBuyNow || !buyNowAddressId"
                class="rounded-lg bg-artisan-500 px-5 py-2 text-sm text-white hover:bg-artisan-600 disabled:cursor-not-allowed disabled:opacity-50"
              >
                {{ isSubmittingBuyNow ? '下单中...' : '提交订单' }}
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>

    <PaymentModal
      v-if="payingOrder"
      :orderId="String(payingOrder.id)"
      :totalAmount="Number(payingOrder.amount || 0)"
      @success="handlePaymentSuccess"
      @close="closePaymentModal"
    />
  </div>
</template>



