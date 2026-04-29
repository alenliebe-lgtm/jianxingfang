<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import {
  confirmOrder,
  getCustomOrders,
  getOrders,
  markCustomOrderDelivered,
  requestCustomOrderRefund,
  requestOrderRefund,
  shipOrder,
  submitOrderReview,
  updateCustomOrderStage,
  updateCustomOrderLogistics,
} from '../services/apiService.js'
import { onImageError } from '../services/imageFallback.js'
import { useDialogFeedback } from '../services/useDialogFeedback.js'
import FeedbackDialog from './FeedbackDialog.vue'
import PaymentModal from './PaymentModal.vue'

const props = defineProps({
  userRole: { type: String, default: 'consumer' },
  currentUser: { type: Object, default: () => ({}) },
})

const emit = defineEmits(['showNotification'])

const orders = ref([])
const loading = ref(true)
const processingId = ref(null)
const payingOrder = ref(null)
const shippingOrder = ref(null)
const reviewOrderId = ref(null)
const reviewRating = ref(5)
const reviewContent = ref('')
const expandedOrderId = ref(null)
const selectedOrderIds = ref([])
const batchShipping = ref(false)
const { dialog, showConfirm, closeDialog, handleDialogConfirm } = useDialogFeedback()

const filter = ref('all')
const orderPerspective = ref(props.userRole === 'artisan' ? 'seller' : 'buyer')
const keyword = ref('')
const startDate = ref('')
const endDate = ref('')
const shippingForm = reactive({
  company: '',
  trackingNo: '',
})

const page = ref(0)
const size = ref(10)
const totalPages = ref(0)
const totalElements = ref(0)

const fallbackItemImage = 'https://ui-avatars.com/api/?name=Custom&background=F3F4F6&color=6B7280'

const statusMap = {
  refund_requested: { label: '待管理员退款', color: 'bg-orange-100 text-orange-700' },
  pending_payment: { label: '待支付', color: 'bg-red-100 text-red-600' },
  paid: { label: '待发货', color: 'bg-yellow-100 text-yellow-700' },
  shipped: { label: '待收货', color: 'bg-blue-100 text-blue-700' },
  completed: { label: '已完成', color: 'bg-green-100 text-green-700' },
  refunded: { label: '已退款', color: 'bg-gray-200 text-gray-700' },
}

const customStageLabelMap = {
  COMMUNICATING: '沟通中',
  PRODUCING: '制作中',
  SHIPPED: '已发货',
  COMPLETED: '已完成',
}

const filterTabs = [
  { id: 'refund_requested', label: '待退款' },
  { id: 'all', label: '全部' },
  { id: 'pending_payment', label: '待支付' },
  { id: 'paid', label: '待发货' },
  { id: 'shipped', label: '待收货' },
  { id: 'completed', label: '已完成' },
  { id: 'refunded', label: '已退款' },
]

const canPrev = computed(() => page.value > 0)
const canNext = computed(() => page.value + 1 < totalPages.value)
const selectedShipCount = computed(() => selectedOrderIds.value.length)
const allSelectableOnPageSelected = computed(() => {
  const selectableIds = orders.value.filter(canSelectForShipping).map((order) => order.id)
  return selectableIds.length > 0 && selectableIds.every((id) => selectedOrderIds.value.includes(id))
})
const currentUserId = computed(() => String(props.currentUser?.id || ''))
const perspectiveTabs = computed(() => {
  if (props.userRole === 'artisan') {
    return [
      { id: 'buyer', label: '买方订单', hint: '我购买的商品' },
      { id: 'seller', label: '卖方订单', hint: '我售出的商品' },
    ]
  }
  return [{ id: 'buyer', label: '买方订单', hint: '我购买的商品' }]
})

const getStatusInfo = (status) => statusMap[status] || { label: status, color: 'bg-gray-100 text-gray-600' }
const isCustomOrder = (order) => order?.orderType === 'custom'
const isStandardOrder = (order) => !isCustomOrder(order)

// 判断订单是否为买方视角（消费者购买的订单）
const isBuyerOrder = (order) => {
  if (props.userRole !== 'artisan') {
    return true
  }

  if (currentUserId.value) {
    const buyerId = order?.buyerId || order?.buyer?.id
    if (buyerId !== undefined && buyerId !== null && String(buyerId) === currentUserId.value) {
      return true
    }
    const artisanId = order?.artisanId || order?.artisan?.id
    if (artisanId !== undefined && artisanId !== null && String(artisanId) === currentUserId.value) {
      return false
    }
    if (order.items && order.items.some(item => item.artisanId !== undefined && item.artisanId !== null)) {
      return !order.items.every(item => String(item.artisanId) === currentUserId.value)
    }
  }

  if (order.orderType === 'custom') {
    // 定制订单：如果没有artisanId或artisanId为空，则为买方视角
    return !order.artisanId;
  }

  // 标准订单：如果商品不属于当前用户，则为买方视角
  if (order.items && order.items.length > 0) {
    const hasArtisanInfo = order.items.every(item => item.artisanId !== undefined);
    if (!hasArtisanInfo) return true; // 安全保守：信息不完整时视为买方订单

    const firstArtisanId = order.items[0].artisanId;
    const allSameArtisan = order.items.every(item => item.artisanId === firstArtisanId);

    // 如果所有商品都属于同一个匠人，但匠人信息存在，则为卖方视角
    // 否则为买方视角
    return !allSameArtisan || firstArtisanId === undefined || firstArtisanId === null;
  }

  return true // 默认视为买方订单
}

// 判断订单是否为卖方视角（工匠销售的订单）
const isSellerOrder = (order) => {
  return !isBuyerOrder(order)
}
const canActAsBuyer = (order) => props.userRole === 'consumer' || isBuyerOrder(order)
const matchesOrderPerspective = (order) => {
  if (orderPerspective.value === 'seller') {
    return isSellerOrder(order)
  }
  return isBuyerOrder(order)
}
const canSelectForShipping = (order) => {
  if (props.userRole !== 'artisan' || order?.status !== 'paid') {
    return false
  }
  if (!isSellerOrder(order)) {
    return false
  }

  // 区分买方订单和卖方订单
  // 如果是定制订单，检查是否为卖方视角
  if (order.orderType === 'custom') {
    // 定制订单：只有卖方（工匠）可以发货
    // 假设定制订单中有artisanId字段表示负责工匠
    return order.artisanId !== undefined && order.artisanId !== null;
  }

  // 标准订单：检查商品归属
  if (order.items && order.items.length > 0) {
    // 安全保守策略：如果订单数据中没有明确的商品匠人信息，
    // 则不允许发货，防止用户身份转换后操作错误订单
    const hasArtisanInfo = order.items.every(item => item.artisanId !== undefined);
    if (!hasArtisanInfo) return false;

    // 确保所有商品属于同一个匠人（防止混合订单）
    const firstArtisanId = order.items[0].artisanId;
    if (firstArtisanId === undefined || firstArtisanId === null) return false;

    // 所有商品必须属于同一个匠人
    return order.items.every(item => item.artisanId === firstArtisanId);
  }

  return false
}
const isSelected = (orderId) => selectedOrderIds.value.includes(orderId)

const toggleSelect = (order) => {
  if (!canSelectForShipping(order)) return
  if (isSelected(order.id)) {
    selectedOrderIds.value = selectedOrderIds.value.filter((id) => id !== order.id)
    return
  }
  selectedOrderIds.value = [...selectedOrderIds.value, order.id]
}

const toggleSelectAllOnPage = () => {
  const selectableIds = orders.value.filter(canSelectForShipping).map((order) => order.id)
  if (selectableIds.length === 0) {
    selectedOrderIds.value = []
    return
  }
  const allSelected = selectableIds.every((id) => selectedOrderIds.value.includes(id))
  selectedOrderIds.value = allSelected ? [] : selectableIds
}

const clearSelection = () => {
  selectedOrderIds.value = []
}

const getCustomStageLabel = (stage) => {
  if (!stage) return '-'
  return customStageLabelMap[stage] || stage
}

const isNumberLike = (value) => value !== null && value !== undefined && value !== '' && !Number.isNaN(Number(value))

const formatDateTime = (timestamp) => {
  if (!timestamp) return '-'
  return new Date(timestamp).toLocaleString()
}

const displayAmount = (amount) => {
  if (!isNumberLike(amount)) return '-'
  return `¥${Number(amount).toFixed(2)}`
}

const itemTotalAmount = (item) => {
  if (!isNumberLike(item?.price) || !isNumberLike(item?.quantity)) return null
  return Number(item.price) * Number(item.quantity)
}

const buildQuery = () => {
  const query = { status: filter.value }
  if (keyword.value.trim()) query.keyword = keyword.value.trim()
  if (startDate.value) query.startTime = `${startDate.value}T00:00:00`
  if (endDate.value) query.endTime = `${endDate.value}T23:59:59`
  return query
}

const mapCustomStageToStatus = (customOrder) => {
  const subStatus = (customOrder?.subStatus || '').toUpperCase()
  if (subStatus === 'REFUND_REQUESTED') return 'refund_requested'
  if (subStatus === 'REFUNDED') return 'refunded'
  const stage = (customOrder?.stage || '').toUpperCase()
  if (stage === 'SHIPPED') return customOrder?.deliveredAt ? 'completed' : 'shipped'
  if (stage === 'COMPLETED') return 'completed'
  return 'paid'
}

const parseTraceHistory = (rawTrace) => {
  if (!Array.isArray(rawTrace)) return []
  return rawTrace
    .map((entry) => ({
      time: entry?.time || entry?.latestTime || '',
      status: entry?.status || entry?.latestStatus || '',
    }))
    .filter((entry) => entry.time || entry.status)
}

const buildCustomTimeline = (customOrder) => {
  const timeline = []
  if (customOrder.createdAt) timeline.push({ key: 'created', label: '订单创建', timestamp: customOrder.createdAt })
  if (customOrder.confirmedAt) timeline.push({ key: 'confirmed', label: '方案确认', timestamp: customOrder.confirmedAt })
  if (customOrder.producingStartedAt) timeline.push({ key: 'producing', label: '开始制作', timestamp: customOrder.producingStartedAt })
  if (customOrder.shippedAt) timeline.push({ key: 'shipped', label: '已发货', timestamp: customOrder.shippedAt })
  if (customOrder.deliveredAt) timeline.push({ key: 'delivered', label: '确认收货', timestamp: customOrder.deliveredAt })
  if (customOrder.completedAt) timeline.push({ key: 'completed', label: '订单完成', timestamp: customOrder.completedAt })
  return timeline.sort((a, b) => (a.timestamp || 0) - (b.timestamp || 0))
}

const normalizeTimelineLabel = (label) => {
  if (!label) return label
  const normalized = label.toLowerCase()
  if (normalized.includes('order created')) return '订单创建'
  if (normalized.includes('payment completed')) return '支付完成'
  if (normalized.includes('order shipped')) return '商家发货'
  if (normalized.includes('order completed')) return '订单完成'
  if (normalized.includes('order refunded')) return '订单退款'
  if (normalized.includes('review submitted')) return '提交评价'
  return label
}

const normalizeCustomOrder = (customOrder) => {
  const traceHistory = parseTraceHistory(customOrder?.logistics?.rawTrace)
  const fallbackHistory = customOrder?.logistics?.latestStatus
    ? [{
      time: customOrder?.logistics?.latestTime ? formatDateTime(customOrder.logistics.latestTime) : '-',
      status: customOrder.logistics.latestStatus,
    }]
    : []

  const title = customOrder?.requirementTitle
    || customOrder?.requirementDescription
    || `定制需求订单 #${customOrder.requirementId}`

  const estimatedAmount = customOrder?.quotedPrice ?? customOrder?.budgetMax ?? customOrder?.budgetMin ?? null

  return {
    id: `custom-${customOrder.id}`,
    sourceId: customOrder.id,
    orderType: 'custom',
    orderNo: `CUST-${customOrder.id}`,
    createdAt: customOrder.createdAt || Date.now(),
    items: [
      {
        productId: customOrder.requirementId,
        name: title,
        price: estimatedAmount,
        quantity: estimatedAmount ? 1 : null,
        image: fallbackItemImage,
      },
    ],
    totalAmount: estimatedAmount,
    status: mapCustomStageToStatus(customOrder),
    paymentMethod: '定制协商',
    shippedAt: customOrder.shippedAt || null,
    completedAt: customOrder.completedAt || customOrder.deliveredAt || null,
    logistics: customOrder.logistics
      ? {
        company: customOrder.logistics.company,
        trackingNo: customOrder.logistics.trackingNo,
        history: traceHistory.length > 0 ? traceHistory : fallbackHistory,
      }
      : null,
    review: null,
    timeline: buildCustomTimeline(customOrder),
    customStage: customOrder.stage || null,
    customSubStatus: customOrder.subStatus || null,
    buyer: customOrder.buyerName
      ? {
        id: customOrder.buyerId,
        name: customOrder.buyerName,
        mobileMasked: customOrder.buyerMobileMasked || '',
      }
      : null,
    artisan: customOrder.artisanName
      ? {
        id: customOrder.artisanId,
        name: customOrder.artisanName,
      }
      : null,
    shippingAddress: null,
  }
}

const matchesCustomOrderFilters = (order) => {
  if (filter.value !== 'all' && order.status !== filter.value) return false

  const search = keyword.value.trim().toLowerCase()
  if (search) {
    const orderNoMatched = (order.orderNo || '').toLowerCase().includes(search)
    const itemMatched = (order.items || []).some((item) => (item.name || '').toLowerCase().includes(search))
    const buyerMatched = (order.buyer?.name || '').toLowerCase().includes(search)
    const artisanMatched = (order.artisan?.name || '').toLowerCase().includes(search)
    if (!orderNoMatched && !itemMatched && !buyerMatched && !artisanMatched) return false
  }

  if (startDate.value) {
    const startTimestamp = new Date(`${startDate.value}T00:00:00`).getTime()
    if ((order.createdAt || 0) < startTimestamp) return false
  }

  if (endDate.value) {
    const endTimestamp = new Date(`${endDate.value}T23:59:59`).getTime()
    if ((order.createdAt || 0) > endTimestamp) return false
  }

  return true
}

const toTimeline = (order) => {
  if (order.timeline && order.timeline.length > 0) {
    return [...order.timeline]
      .map((node) => ({ ...node, label: normalizeTimelineLabel(node.label) }))
      .sort((a, b) => (a.timestamp || 0) - (b.timestamp || 0))
  }

  const fallback = []
  if (order.createdAt) fallback.push({ key: 'created', label: '订单创建', timestamp: order.createdAt })
  if (order.paymentTime) fallback.push({ key: 'paid', label: '支付完成', timestamp: order.paymentTime })
  if (order.shippedAt) fallback.push({ key: 'shipped', label: '商家发货', timestamp: order.shippedAt })
  if (order.completedAt) fallback.push({ key: 'completed', label: '订单完成', timestamp: order.completedAt })
  if (order.refundedAt) fallback.push({ key: 'refunded', label: '订单退款', timestamp: order.refundedAt })
  if (order.review?.timestamp) fallback.push({ key: 'reviewed', label: '提交评价', timestamp: order.review.timestamp })
  return fallback
}

const loadOrders = async () => {
  loading.value = true
  try {
    const [standardResult, customResult] = await Promise.all([
      getOrders({ ...buildQuery(), page: 0, size: 200 }),
      getCustomOrders(),
    ])

    const standardOrders = (standardResult?.content || []).map((order) => ({
      ...order,
      orderType: 'standard',
      sourceId: order.id,
    }))

    const customOrders = (customResult || [])
      .map(normalizeCustomOrder)
      .filter(matchesCustomOrderFilters)

    const merged = [...standardOrders, ...customOrders]
      .filter(matchesOrderPerspective)
      .sort((a, b) => (b.createdAt || 0) - (a.createdAt || 0))

    totalElements.value = merged.length
    totalPages.value = merged.length === 0 ? 0 : Math.ceil(merged.length / size.value)

    const maxPage = Math.max(totalPages.value - 1, 0)
    if (page.value > maxPage) page.value = maxPage

    const startIndex = page.value * size.value
    const endIndex = startIndex + size.value
    orders.value = merged.slice(startIndex, endIndex)
    clearSelection()
  } catch (error) {
    console.error('获取订单列表失败', error)
    orders.value = []
    totalPages.value = 0
    totalElements.value = 0
    emit('showNotification', error.message || '获取订单失败')
  } finally {
    loading.value = false
  }
}

const handleSearch = async () => {
  page.value = 0
  await loadOrders()
}

const clearSearch = async () => {
  keyword.value = ''
  startDate.value = ''
  endDate.value = ''
  page.value = 0
  await loadOrders()
}

const toggleExpanded = (orderId) => {
  expandedOrderId.value = expandedOrderId.value === orderId ? null : orderId
}

const handlePay = (orderId, amount) => {
  payingOrder.value = { id: orderId, amount }
}

const handlePaySuccess = async ({ paymentMethod }) => {
  payingOrder.value = null
  emit('showNotification', `已通过${paymentMethod === 'alipay' ? '支付宝' : '微信支付'}完成支付，等待商家发货`)
  await loadOrders()
}

const shipOneOrder = async (order, logistics = {}) => {
  if (isCustomOrder(order)) {
    if (logistics.company || logistics.trackingNo) {
      await updateCustomOrderLogistics(order.sourceId, {
        company: logistics.company,
        trackingNo: logistics.trackingNo,
        latestStatus: '商家已发货',
        latestTime: new Date().toISOString().slice(0, 19),
      })
    }
    await updateCustomOrderStage(order.sourceId, 'SHIPPED')
    return
  }
  await shipOrder(order.sourceId, logistics)
}

const handleShip = async (order) => {
  shippingOrder.value = order
  shippingForm.company = order.logistics?.company || ''
  shippingForm.trackingNo = order.logistics?.trackingNo || ''
  return
  showConfirm(
    '确认发货该订单？将自动生成物流单号。',
    async () => {
      processingId.value = order.id
      try {
        await shipOneOrder(order)
        selectedOrderIds.value = selectedOrderIds.value.filter((id) => id !== order.id)
        emit('showNotification', '发货成功，物流信息已更新')
        await loadOrders()
      } catch (error) {
        console.error('发货失败', error)
        emit('showNotification', error.message || '发货失败')
      } finally {
        processingId.value = null
      }
    },
    { title: '确认发货', confirmText: '确认发货' },
  )
}

const closeShippingDialog = () => {
  if (processingId.value) return
  shippingOrder.value = null
  shippingForm.company = ''
  shippingForm.trackingNo = ''
}

const submitShipping = async () => {
  const order = shippingOrder.value
  if (!order || processingId.value) return

  const company = shippingForm.company.trim()
  const trackingNo = shippingForm.trackingNo.trim()
  if (!company || !trackingNo) {
    emit('showNotification', '请填写物流公司和运单号')
    return
  }

  processingId.value = order.id
  try {
    await shipOneOrder(order, { company, trackingNo })
    selectedOrderIds.value = selectedOrderIds.value.filter((id) => id !== order.id)
    emit('showNotification', '发货成功，物流信息已更新')
    closeShippingDialog()
    await loadOrders()
  } catch (error) {
    console.error('发货失败', error)
    emit('showNotification', error.message || '发货失败')
  } finally {
    processingId.value = null
  }
}

const handleBatchShip = async () => {
  if (batchShipping.value) return
  const targetOrders = orders.value.filter((order) => isSelected(order.id) && canSelectForShipping(order))
  if (targetOrders.length === 0) {
    emit('showNotification', '请先选择待发货订单')
    return
  }
  showConfirm(
    `确认发货已选中的 ${targetOrders.length} 个订单吗？`,
    async () => {
      batchShipping.value = true
      let success = 0
      let failed = 0
      try {
        for (const order of targetOrders) {
          processingId.value = order.id
          try {
            await shipOneOrder(order)
            success += 1
          } catch (error) {
            failed += 1
            console.error('批量发货失败', order.id, error)
          }
        }
        await loadOrders()
        if (failed > 0) {
          emit('showNotification', `批量发货完成：成功 ${success}，失败 ${failed}`)
        } else {
          emit('showNotification', `已发货 ${success} 个订单`)
        }
      } finally {
        processingId.value = null
        batchShipping.value = false
      }
    },
    { title: '批量发货', confirmText: '确认发货' },
  )
}

const handleConfirm = async (order) => {
  showConfirm(
    '确认已收到货物吗？',
    async () => {
      processingId.value = order.id
      try {
        if (isCustomOrder(order)) {
          await markCustomOrderDelivered(order.sourceId)
        } else {
          await confirmOrder(order.sourceId)
        }
        emit('showNotification', '确认收货成功')
        await loadOrders()
      } catch (error) {
        console.error('确认收货失败', error)
        emit('showNotification', error.message || '确认收货失败')
      } finally {
        processingId.value = null
      }
    },
    { title: '确认收货', confirmText: '确认收货' },
  )
}

const handleRejectReceipt = async (order) => {
  showConfirm(
    '确认拒绝收货并申请退款吗？提交后将由管理员审核并退款。',
    async () => {
      processingId.value = order.id
      try {
        if (isCustomOrder(order)) {
          await requestCustomOrderRefund(order.sourceId)
        } else {
          await requestOrderRefund(order.sourceId)
        }
        emit('showNotification', '已提交拒绝收货申请，等待管理员退款')
        await loadOrders()
      } catch (error) {
        console.error('拒绝收货失败', error)
        emit('showNotification', error.message || '拒绝收货失败')
      } finally {
        processingId.value = null
      }
    },
    { title: '拒绝收货', confirmText: '提交申请', tone: 'danger' },
  )
}

const handleSubmitReview = async () => {
  if (!reviewOrderId.value) return
  try {
    await submitOrderReview(reviewOrderId.value, {
      rating: reviewRating.value,
      content: reviewContent.value,
    })
    reviewOrderId.value = null
    reviewRating.value = 5
    reviewContent.value = ''
    emit('showNotification', '评价已提交')
    await loadOrders()
  } catch (error) {
    console.error('提交评价失败', error)
    emit('showNotification', error.message || '评价提交失败')
  }
}

const goPrev = async () => {
  if (!canPrev.value) return
  page.value -= 1
  await loadOrders()
}

const goNext = async () => {
  if (!canNext.value) return
  page.value += 1
  await loadOrders()
}

watch(filter, async () => {
  page.value = 0
  await loadOrders()
})

watch(orderPerspective, async () => {
  page.value = 0
  clearSelection()
  await loadOrders()
})

watch(() => props.userRole, async () => {
  orderPerspective.value = props.userRole === 'artisan' ? 'seller' : 'buyer'
  page.value = 0
  await loadOrders()
})

onMounted(async () => {
  await loadOrders()
})
</script>

<template>
  <div class="space-y-6 animate-fade-in">
    <div class="flex items-center justify-between">
      <h2 class="text-2xl font-serif font-bold text-gray-800">
        {{ orderPerspective === 'seller' ? '卖方订单' : '买方订单' }}
      </h2>
      <div class="text-sm text-gray-500">共 {{ totalElements }} 条</div>
    </div>

    <div v-if="perspectiveTabs.length > 1" class="grid gap-3 md:grid-cols-2">
      <button
        v-for="tab in perspectiveTabs"
        :key="tab.id"
        @click="orderPerspective = tab.id"
        :class="[
          'rounded-2xl border p-4 text-left transition-all',
          orderPerspective === tab.id
            ? 'border-artisan-500 bg-artisan-50 text-artisan-700 shadow-sm'
            : 'border-gray-200 bg-white text-gray-600 hover:border-artisan-200 hover:bg-orange-50/40',
        ]"
      >
        <span class="block text-base font-bold">{{ tab.label }}</span>
        <span class="mt-1 block text-sm opacity-75">{{ tab.hint }}</span>
      </button>
    </div>

    <div v-if="false" class="flex items-center justify-between">
      <h2 class="text-2xl font-serif font-bold text-gray-800">
        {{ userRole === 'artisan' ? '店铺订单管理' : '我的订单' }}
      </h2>
      <div class="text-sm text-gray-500">共 {{ totalElements }} 条</div>
    </div>

    <div class="rounded-xl border border-gray-200 bg-white p-4">
      <div class="grid grid-cols-1 gap-3 md:grid-cols-4">
        <input
          v-model="keyword"
          @keydown.enter="handleSearch"
          type="text"
          placeholder="搜索订单号 / 商品名 / 买家 / 定制订单"
          class="border border-gray-200 rounded-lg px-3 py-2 text-sm outline-none focus:ring-2 focus:ring-artisan-500 md:col-span-2"
        />
        <input
          v-model="startDate"
          type="date"
          class="border border-gray-200 rounded-lg px-3 py-2 text-sm outline-none focus:ring-2 focus:ring-artisan-500"
        />
        <input
          v-model="endDate"
          type="date"
          class="border border-gray-200 rounded-lg px-3 py-2 text-sm outline-none focus:ring-2 focus:ring-artisan-500"
        />
      </div>
      <div class="mt-3 flex gap-2">
        <button @click="handleSearch" class="rounded-lg bg-artisan-500 px-4 py-2 text-sm text-white hover:bg-artisan-600">查询</button>
        <button @click="clearSearch" class="rounded-lg border border-gray-300 px-4 py-2 text-sm text-gray-600 hover:bg-gray-50">重置</button>
      </div>
    </div>

    <div class="flex space-x-1 overflow-x-auto rounded-lg border border-gray-200 bg-white p-1">
      <button
        v-for="tab in filterTabs"
        :key="tab.id"
        @click="filter = tab.id"
        :class="['whitespace-nowrap rounded-md px-4 py-2 text-sm font-medium transition-colors', filter === tab.id ? 'bg-artisan-500 text-white shadow-sm' : 'text-gray-600 hover:bg-gray-50']"
      >
        {{ tab.label }}
      </button>
    </div>

    <div v-if="userRole === 'artisan' && orderPerspective === 'seller'" class="flex items-center justify-between gap-3 rounded-xl border border-gray-200 bg-white p-3">
      <label class="inline-flex items-center gap-2 text-sm text-gray-600">
        <input
          type="checkbox"
          :checked="allSelectableOnPageSelected"
          @change="toggleSelectAllOnPage"
          class="h-4 w-4 rounded border-gray-300 text-artisan-500 focus:ring-artisan-500"
        />
        全选本页待发货订单
      </label>
      <button
        @click="handleBatchShip"
        :disabled="selectedShipCount === 0 || batchShipping"
        class="rounded-lg bg-artisan-500 px-4 py-2 text-sm text-white hover:bg-artisan-600 disabled:cursor-not-allowed disabled:opacity-50"
      >
        {{ batchShipping ? '发货中...' : `批量发货（${selectedShipCount}）` }}
      </button>
    </div>

    <div v-if="loading" class="p-12 text-center text-gray-400">加载订单中...</div>
    <div v-else-if="orders.length === 0" class="rounded-xl border border-gray-100 bg-white p-12 text-center text-gray-500 shadow-sm">
      没有找到相关订单
    </div>

    <div v-else class="space-y-4">
      <div v-for="order in orders" :key="order.id" class="overflow-hidden rounded-xl border border-gray-100 bg-white shadow-sm">
        <div class="flex items-center justify-between border-b border-gray-100 bg-gray-50 px-6 py-3 text-xs text-gray-500">
          <div class="flex items-center gap-3">
            <span>{{ formatDateTime(order.createdAt) }}</span>
            <span>订单号：{{ order.orderNo || order.id }}</span>
            <span v-if="isCustomOrder(order)" class="rounded bg-blue-100 px-2 py-0.5 text-blue-700">定制</span>
            <span v-if="isCustomOrder(order) && order.customStage" class="rounded bg-indigo-100 px-2 py-0.5 text-indigo-700">
              {{ getCustomStageLabel(order.customStage) }}
            </span>
            <!-- 订单视角标识 -->
            <span v-if="props.userRole === 'artisan'" :class="[
              'rounded px-2 py-0.5 text-xs',
              isSellerOrder(order) ? 'bg-green-100 text-green-700' : 'bg-orange-100 text-orange-700'
            ]">
              {{ isSellerOrder(order) ? '卖方订单' : '买方订单' }}
            </span>
          </div>
          <div class="flex items-center gap-3">
            <label v-if="canSelectForShipping(order)" class="inline-flex cursor-pointer select-none items-center gap-1.5">
              <input
                type="checkbox"
                :checked="isSelected(order.id)"
                @change="toggleSelect(order)"
                class="h-4 w-4 rounded border-gray-300 text-artisan-500 focus:ring-artisan-500"
              />
              <span class="text-xs text-gray-600">选择发货</span>
            </label>
            <span :class="['rounded-full px-3 py-1 text-xs font-bold', getStatusInfo(order.status).color]">{{ getStatusInfo(order.status).label }}</span>
          </div>
        </div>

        <div class="p-6">
          <div v-for="(item, idx) in (order.items || [])" :key="idx" class="mb-4 flex items-center last:mb-0">
            <img :src="item.image || fallbackItemImage" @error="(event) => onImageError(event, fallbackItemImage)" class="mr-4 h-16 w-16 rounded border border-gray-100 object-cover" :alt="item.name" />
            <div class="flex-1">
              <h4 class="text-sm font-bold text-gray-800">{{ item.name }}</h4>
              <p class="text-xs text-gray-500">数量：{{ item.quantity || '-' }}</p>
            </div>
            <div class="text-sm font-medium">{{ displayAmount(itemTotalAmount(item)) }}</div>
          </div>
        </div>

        <div class="flex flex-wrap items-center justify-between gap-3 border-t border-gray-100 px-6 py-4">
          <div class="text-sm">
            {{ orderPerspective === 'seller' ? '订单金额：' : '实付：' }}
            <span class="text-lg font-bold text-artisan-600">{{ displayAmount(order.totalAmount) }}</span>
          </div>
          <div class="flex flex-wrap items-center gap-2">
            <button
              @click="toggleExpanded(order.id)"
              class="rounded border border-gray-300 px-3 py-2 text-sm text-gray-600 hover:bg-gray-50"
            >
              {{ expandedOrderId === order.id ? '收起详情' : '查看详情' }}
            </button>

            <button
              v-if="canActAsBuyer(order) && isStandardOrder(order) && order.status === 'pending_payment'"
              @click="handlePay(order.sourceId, Number(order.totalAmount || 0))"
              class="rounded bg-artisan-500 px-4 py-2 text-sm text-white hover:bg-artisan-600"
            >
              立即支付
            </button>

            <button
              v-if="canActAsBuyer(order) && order.status === 'shipped'"
              @click="handleConfirm(order)"
              :disabled="processingId === order.id || batchShipping"
              class="rounded bg-gray-800 px-4 py-2 text-sm text-white hover:bg-gray-900 disabled:opacity-50"
            >
              {{ processingId === order.id ? '处理中...' : '确认收货' }}
            </button>

            <button
              v-if="canActAsBuyer(order) && order.status === 'shipped'"
              @click="handleRejectReceipt(order)"
              :disabled="processingId === order.id || batchShipping"
              class="rounded border border-red-200 px-4 py-2 text-sm text-red-600 hover:bg-red-50 disabled:opacity-50"
            >
              拒绝收货
            </button>

            <button
              v-if="canActAsBuyer(order) && isStandardOrder(order) && order.status === 'completed' && !order.review"
              @click="reviewOrderId = order.sourceId"
              class="rounded border border-artisan-500 px-4 py-2 text-sm text-artisan-600 hover:bg-artisan-50"
            >
              评价商品
            </button>

            <button
              v-if="canSelectForShipping(order)"
              @click="handleShip(order)"
              :disabled="processingId === order.id"
              class="rounded bg-artisan-500 px-4 py-2 text-sm text-white hover:bg-artisan-600 disabled:opacity-50"
            >
              {{ processingId === order.id ? '处理中...' : '立即发货' }}
            </button>

            <span v-if="userRole === 'artisan' && isSellerOrder(order) && order.status === 'shipped'" class="rounded border border-gray-200 px-4 py-2 text-sm text-gray-400">
              已发货
            </span>
          </div>
        </div>

        <div v-if="expandedOrderId === order.id" class="border-t border-dashed border-gray-200 bg-gray-50/60 px-6 pb-6 pt-2">
          <div class="grid grid-cols-1 gap-4 lg:grid-cols-2">
            <div class="rounded-lg border border-gray-100 bg-white p-4">
              <h4 class="mb-3 font-semibold text-gray-800">订单信息</h4>
              <div class="space-y-1 text-sm text-gray-600">
                <div v-if="!isSellerOrder(order) && order.artisan">匠人：{{ order.artisan.name }}</div>
                <div>订单号：{{ order.orderNo || order.id }}</div>
                <div>订单类型：{{ isCustomOrder(order) ? '定制订单' : '商城订单' }}</div>
                <div>状态：{{ getStatusInfo(order.status).label }}</div>
                <div>创建时间：{{ formatDateTime(order.createdAt) }}</div>
                <div>支付方式：{{ order.paymentMethod || '-' }}</div>
                <div v-if="isCustomOrder(order) && order.customStage">定制阶段：{{ getCustomStageLabel(order.customStage) }}</div>
                <div v-if="isCustomOrder(order) && order.customSubStatus">子状态：{{ order.customSubStatus }}</div>
                <div v-if="isSellerOrder(order) && order.buyer">买家：{{ order.buyer.name }}（{{ order.buyer.mobileMasked || '-' }}）</div>
              </div>
            </div>

            <div class="rounded-lg border border-gray-100 bg-white p-4">
              <h4 class="mb-3 font-semibold text-gray-800">物流信息</h4>
              <div class="space-y-1 text-sm text-gray-600">
                <div v-if="order.shippingAddress?.receiverName">收货人：{{ order.shippingAddress.receiverName }}（{{ order.shippingAddress.receiverMobile || '-' }}）</div>
                <div v-if="order.shippingAddress?.fullAddress">收货地址：{{ order.shippingAddress.fullAddress }}</div>
                <div>物流公司：{{ order.logistics?.company || '-' }}</div>
                <div>运单号：{{ order.logistics?.trackingNo || '-' }}</div>
                <div v-if="order.logistics?.history?.[0]">最新状态：{{ order.logistics.history[0].status }}（{{ order.logistics.history[0].time }}）</div>
              </div>
            </div>

            <div class="rounded-lg border border-gray-100 bg-white p-4 lg:col-span-2">
              <h4 class="mb-3 font-semibold text-gray-800">订单时间线</h4>
              <div class="grid grid-cols-1 gap-2 text-sm text-gray-600 md:grid-cols-2">
                <div
                  v-for="node in toTimeline(order)"
                  :key="`${order.id}-${node.key}`"
                  class="flex justify-between rounded border border-gray-100 bg-gray-50 px-3 py-2"
                >
                  <span>{{ node.label }}</span>
                  <span>{{ formatDateTime(node.timestamp) }}</span>
                </div>
              </div>
            </div>

            <div v-if="order.review" class="rounded-lg border border-gray-100 bg-white p-4 lg:col-span-2">
              <h4 class="mb-3 font-semibold text-gray-800">买家评价</h4>
              <div class="text-sm text-gray-700">
                <div class="mb-1">评分：{{ order.review.rating }}/5</div>
                <div class="mb-1">内容：{{ order.review.content }}</div>
                <div class="text-gray-500">时间：{{ formatDateTime(order.review.timestamp) }}</div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div v-if="totalPages > 1" class="flex items-center justify-end gap-2">
      <button @click="goPrev" :disabled="!canPrev" class="rounded border border-gray-300 px-3 py-1.5 text-sm hover:bg-gray-50 disabled:opacity-40">上一页</button>
      <span class="text-sm text-gray-600">第 {{ page + 1 }} / {{ totalPages }} 页</span>
      <button @click="goNext" :disabled="!canNext" class="rounded border border-gray-300 px-3 py-1.5 text-sm hover:bg-gray-50 disabled:opacity-40">下一页</button>
    </div>

    <div v-if="reviewOrderId && (userRole === 'consumer' || userRole === 'artisan')" class="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4">
      <div class="w-full max-w-md rounded-xl bg-white p-6 shadow-xl animate-fade-in-up">
        <h3 class="mb-4 text-xl font-bold">评价订单</h3>
        <div class="mb-4">
          <label class="mb-2 block text-sm font-medium text-gray-700">评分</label>
          <div class="flex space-x-2">
            <button
              v-for="star in 5"
              :key="star"
              @click="reviewRating = star"
              :class="['text-2xl', star <= reviewRating ? 'text-yellow-400' : 'text-gray-300']"
            >
              ★
            </button>
          </div>
        </div>
        <div class="mb-6">
          <label class="mb-2 block text-sm font-medium text-gray-700">评价内容</label>
          <textarea v-model="reviewContent" :rows="4" class="w-full rounded-lg border border-gray-300 p-3 text-sm outline-none focus:ring-2 focus:ring-artisan-500" placeholder="分享你的购物体验..."></textarea>
        </div>
        <div class="flex justify-end space-x-3">
          <button @click="reviewOrderId = null" class="rounded px-4 py-2 text-gray-500 hover:bg-gray-100">取消</button>
          <button @click="handleSubmitReview" class="rounded bg-artisan-500 px-4 py-2 text-white hover:bg-artisan-600">提交评价</button>
        </div>
      </div>
    </div>

    <div v-if="shippingOrder" class="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4">
      <div class="w-full max-w-md rounded-xl bg-white p-6 shadow-xl animate-fade-in-up">
        <div class="mb-5">
          <div class="text-xs uppercase tracking-[0.18em] text-artisan-500">Shipping</div>
          <h3 class="mt-1 text-xl font-bold text-gray-900">填写物流信息</h3>
          <p class="mt-1 text-sm text-gray-500">订单 {{ shippingOrder.orderNo || shippingOrder.id }} 发货前请录入物流公司和运单号。</p>
        </div>

        <div class="space-y-4">
          <label class="block">
            <span class="mb-1 block text-sm font-medium text-gray-700">物流公司</span>
            <input
              v-model="shippingForm.company"
              type="text"
              class="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm outline-none focus:border-artisan-500 focus:ring-2 focus:ring-artisan-100"
              placeholder="例如：顺丰速运 / 中通快递"
            />
          </label>
          <label class="block">
            <span class="mb-1 block text-sm font-medium text-gray-700">运单号</span>
            <input
              v-model="shippingForm.trackingNo"
              type="text"
              class="w-full rounded-lg border border-gray-300 px-3 py-2 text-sm outline-none focus:border-artisan-500 focus:ring-2 focus:ring-artisan-100"
              placeholder="请输入快递运单号"
            />
          </label>
        </div>

        <div class="mt-6 flex justify-end gap-3">
          <button
            @click="closeShippingDialog"
            :disabled="Boolean(processingId)"
            class="rounded px-4 py-2 text-gray-500 hover:bg-gray-100 disabled:opacity-50"
          >
            取消
          </button>
          <button
            @click="submitShipping"
            :disabled="Boolean(processingId)"
            class="rounded bg-artisan-500 px-4 py-2 text-white hover:bg-artisan-600 disabled:opacity-50"
          >
            {{ processingId ? '发货中...' : '确认发货' }}
          </button>
        </div>
      </div>
    </div>

    <PaymentModal
      v-if="payingOrder"
      :orderId="String(payingOrder.id)"
      :totalAmount="Number(payingOrder.amount || 0)"
      @success="handlePaySuccess"
      @close="payingOrder = null"
    />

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
