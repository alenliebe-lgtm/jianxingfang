<script setup>
import { ref, onMounted } from 'vue'
import {
  getFinanceTransactions,
  getSettlements,
  getFinanceOverview,
  confirmSettlement,
} from '../services/apiService.js'
import FeedbackDialog from './FeedbackDialog.vue'
import { useDialogFeedback } from '../services/useDialogFeedback.js'

const emit = defineEmits(['back'])

const activeTab = ref('overview')
const loading = ref(false)
const notice = ref({ type: 'success', message: '' })

// 财务概览
const overview = ref(null)

// 资金流水
const transactions = ref([])
const transactionPage = ref({ page: 0, size: 10, totalElements: 0 })
const transactionType = ref(null)

// 结算记录
const settlements = ref([])
const settlementPage = ref({ page: 0, size: 10, totalElements: 0 })
const settlementStatus = ref(null)

const { dialog, showAlert, showConfirm, closeDialog, handleDialogConfirm } = useDialogFeedback()

const setNotice = (message, type = 'success') => {
  notice.value = { message, type }
  window.clearTimeout(setNotice.timer)
  setNotice.timer = window.setTimeout(() => {
    notice.value = { type: 'success', message: '' }
  }, 2800)
}
setNotice.timer = null

const loadOverview = async () => {
  loading.value = true
  try {
    overview.value = await getFinanceOverview()
  } catch (error) {
    showAlert(error.message || '加载财务概览失败')
  } finally {
    loading.value = false
  }
}

const loadTransactions = async () => {
  loading.value = true
  try {
    const params = new URLSearchParams()
    if (transactionType.value) params.append('type', transactionType.value)
    params.append('page', transactionPage.value.page)
    params.append('size', transactionPage.value.size)
    const data = await getFinanceTransactions(params)
    transactions.value = data.content || []
    transactionPage.value.totalElements = data.totalElements || 0
  } catch (error) {
    showAlert(error.message || '加载流水失败')
  } finally {
    loading.value = false
  }
}

const loadSettlements = async () => {
  loading.value = true
  try {
    const params = new URLSearchParams()
    if (settlementStatus.value) params.append('status', settlementStatus.value)
    params.append('page', settlementPage.value.page)
    params.append('size', settlementPage.value.size)
    const data = await getSettlements(params)
    settlements.value = data.content || []
    settlementPage.value.totalElements = data.totalElements || 0
  } catch (error) {
    showAlert(error.message || '加载结算记录失败')
  } finally {
    loading.value = false
  }
}

const handleConfirmSettlement = (settlement) => {
  showConfirm(`确认结算「${settlement.artisanName}」的 ¥${settlement.amount} 吗？`, async () => {
    try {
      await confirmSettlement(settlement.id)
      setNotice('结算已确认完成')
      loadSettlements()
      loadOverview()
    } catch (error) {
      showAlert(error.message || '操作失败')
    }
  }, { title: '确认结算' })
}

const formatAmount = (amount) => {
  if (!amount) return '¥0.00'
  const num = typeof amount === 'number' ? amount : parseFloat(amount)
  return '¥' + num.toLocaleString('zh-CN', { minimumFractionDigits: 2 })
}

const formatDate = (timestamp) => {
  if (!timestamp) return '-'
  return new Date(timestamp).toLocaleString()
}

const typeLabel = (type) => {
  const labels = {
    ORDER_INCOME: '订单收入',
    SETTLEMENT_OUT: '匠人结算',
    PLATFORM_FEE: '平台服务费',
    REFUND: '退款',
  }
  return labels[type] || type
}

const typeClass = (type) => {
  if (type === 'ORDER_INCOME' || type === 'PLATFORM_FEE') {
    return 'text-emerald-600'
  }
  return 'text-rose-600'
}

const statusLabel = (status) => {
  const labels = { PENDING: '待处理', PROCESSING: '处理中', COMPLETED: '已完成' }
  return labels[status] || status
}

const statusClass = (status) => {
  const classes = {
    PENDING: 'bg-amber-100 text-amber-700',
    PROCESSING: 'bg-blue-100 text-blue-700',
    COMPLETED: 'bg-emerald-100 text-emerald-700',
  }
  return classes[status] || 'bg-gray-100 text-gray-700'
}

const loadData = () => {
  if (activeTab.value === 'overview') {
    loadOverview()
  } else if (activeTab.value === 'transactions') {
    loadTransactions()
  } else if (activeTab.value === 'settlements') {
    loadSettlements()
  }
}

onMounted(() => {
  loadData()
})
</script>

<template>
  <div class="space-y-6">
    <div class="flex items-center justify-between">
      <div>
        <h2 class="text-2xl font-bold text-gray-800">财务对账</h2>
        <p class="mt-1 text-sm text-gray-500">查看平台资金流水，管理匠人结算</p>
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
      <button v-for="tab in ['overview', 'transactions', 'settlements']" :key="tab"
              @click="activeTab = tab; loadData()"
              :class="['rounded-full px-4 py-2 text-sm transition-colors', activeTab === tab ? 'bg-gray-900 text-white' : 'text-gray-500 hover:text-gray-700']">
        {{ tab === 'overview' ? '统计概览' : tab === 'transactions' ? '资金流水' : '匠人结算' }}
      </button>
    </div>

    <!-- 统计概览 -->
    <section v-if="activeTab === 'overview' && overview" class="space-y-6">
      <div class="grid grid-cols-2 md:grid-cols-4 gap-4">
        <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
          <span class="mb-2 block text-sm font-medium text-gray-500">平台总收入</span>
          <span class="text-2xl font-bold text-emerald-600">{{ formatAmount(overview.totalIncome) }}</span>
        </div>
        <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
          <span class="mb-2 block text-sm font-medium text-gray-500">平台服务费</span>
          <span class="text-2xl font-bold text-blue-600">{{ formatAmount(overview.totalFee) }}</span>
        </div>
        <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
          <span class="mb-2 block text-sm font-medium text-gray-500">待结算金额</span>
          <span class="text-2xl font-bold text-artisan-600">{{ formatAmount(overview.pendingSettlement) }}</span>
        </div>
        <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
          <span class="mb-2 block text-sm font-medium text-gray-500">已结算金额</span>
          <span class="text-2xl font-bold text-gray-600">{{ formatAmount(overview.completedSettlement) }}</span>
        </div>
      </div>

      <div class="grid grid-cols-1 md:grid-cols-2 gap-6">
        <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
          <h3 class="mb-4 text-lg font-bold text-gray-800">收支明细</h3>
          <div class="space-y-3 text-sm">
            <div class="flex justify-between py-2 border-b border-gray-100">
              <span class="text-gray-500">订单收入</span>
              <span class="font-medium text-emerald-600">{{ formatAmount(overview.totalIncome) }}</span>
            </div>
            <div class="flex justify-between py-2 border-b border-gray-100">
              <span class="text-gray-500">平台服务费</span>
              <span class="font-medium text-blue-600">{{ formatAmount(overview.totalFee) }}</span>
            </div>
            <div class="flex justify-between py-2 border-b border-gray-100">
              <span class="text-gray-500">已结算支出</span>
              <span class="font-medium text-rose-600">-{{ formatAmount(overview.totalSettlement) }}</span>
            </div>
            <div class="flex justify-between py-2 border-b border-gray-100">
              <span class="text-gray-500">退款支出</span>
              <span class="font-medium text-rose-600">-{{ formatAmount(overview.totalRefund) }}</span>
            </div>
            <div class="flex justify-between py-2 font-bold">
              <span class="text-gray-700">平台余额</span>
              <span :class="overview.platformBalance >= 0 ? 'text-emerald-600' : 'text-rose-600'">
                {{ formatAmount(overview.platformBalance) }}
              </span>
            </div>
          </div>
        </div>

        <div class="rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
          <h3 class="mb-4 text-lg font-bold text-gray-800">结算统计</h3>
          <div class="space-y-3 text-sm">
            <div class="flex justify-between py-2 border-b border-gray-100">
              <span class="text-gray-500">待处理结算</span>
              <span class="font-medium text-amber-600">{{ formatAmount(overview.pendingSettlement) }}</span>
            </div>
            <div class="flex justify-between py-2 border-b border-gray-100">
              <span class="text-gray-500">已完成结算</span>
              <span class="font-medium text-gray-600">{{ formatAmount(overview.completedSettlement) }}</span>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- 资金流水 -->
    <section v-if="activeTab === 'transactions'" class="space-y-4">
      <div class="flex items-center gap-3">
        <select v-model="transactionType" @change="loadTransactions" class="rounded-lg border border-gray-200 px-3 py-2 text-sm">
          <option :value="null">全部类型</option>
          <option value="ORDER_INCOME">订单收入</option>
          <option value="SETTLEMENT_OUT">匠人结算</option>
          <option value="PLATFORM_FEE">平台服务费</option>
          <option value="REFUND">退款</option>
        </select>
      </div>

      <div class="rounded-xl border border-gray-100 bg-white shadow-sm overflow-hidden">
        <table class="w-full text-left text-sm">
          <thead class="bg-gray-50 text-gray-500">
            <tr>
              <th class="p-4">类型</th>
              <th class="p-4">金额</th>
              <th class="p-4">匠人</th>
              <th class="p-4">订单号</th>
              <th class="p-4">时间</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-gray-100">
            <tr v-for="item in transactions" :key="item.id">
              <td class="p-4">
                <span class="rounded-full bg-gray-100 px-2 py-1 text-xs">{{ typeLabel(item.type) }}</span>
              </td>
              <td class="p-4 font-bold" :class="typeClass(item.type)">
                {{ item.amount >= 0 ? '+' : '' }}{{ formatAmount(item.amount) }}
              </td>
              <td class="p-4 text-gray-600">{{ item.artisanName || '-' }}</td>
              <td class="p-4 text-gray-400 font-mono text-xs">{{ item.orderNo || '-' }}</td>
              <td class="p-4 text-gray-500">{{ formatDate(item.createdAt) }}</td>
            </tr>
          </tbody>
        </table>
        <div v-if="transactions.length === 0 && !loading" class="py-12 text-center text-gray-400">
          暂无流水记录
        </div>
      </div>
    </section>

    <!-- 匠人结算 -->
    <section v-if="activeTab === 'settlements'" class="space-y-4">
      <div class="flex items-center gap-3">
        <select v-model="settlementStatus" @change="loadSettlements" class="rounded-lg border border-gray-200 px-3 py-2 text-sm">
          <option :value="null">全部状态</option>
          <option value="PENDING">待处理</option>
          <option value="PROCESSING">处理中</option>
          <option value="COMPLETED">已完成</option>
        </select>
      </div>

      <div class="rounded-xl border border-gray-100 bg-white shadow-sm overflow-hidden">
        <table class="w-full text-left text-sm">
          <thead class="bg-gray-50 text-gray-500">
            <tr>
              <th class="p-4">结算单号</th>
              <th class="p-4">匠人</th>
              <th class="p-4">金额</th>
              <th class="p-4">订单数</th>
              <th class="p-4">状态</th>
              <th class="p-4">申请时间</th>
              <th class="p-4 text-right">操作</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-gray-100">
            <tr v-for="item in settlements" :key="item.id">
              <td class="p-4 text-gray-400 font-mono text-xs">{{ item.settlementNo }}</td>
              <td class="p-4 font-medium text-gray-800">{{ item.artisanName }}</td>
              <td class="p-4 font-bold text-artisan-600">{{ formatAmount(item.amount) }}</td>
              <td class="p-4 text-gray-500">{{ item.orderCount || 0 }}</td>
              <td class="p-4">
                <span :class="['rounded-full px-2 py-1 text-xs font-medium', statusClass(item.status)]">
                  {{ statusLabel(item.status) }}
                </span>
              </td>
              <td class="p-4 text-gray-500">{{ formatDate(item.appliedAt) }}</td>
              <td class="p-4 text-right">
                <button v-if="item.status === 'PENDING'" @click="handleConfirmSettlement(item)"
                        class="rounded bg-emerald-500 px-3 py-1 text-xs text-white hover:bg-emerald-600">
                  确认结算
                </button>
                <span v-else class="text-xs text-gray-400">-</span>
              </td>
            </tr>
          </tbody>
        </table>
        <div v-if="settlements.length === 0 && !loading" class="py-12 text-center text-gray-400">
          暂无结算记录
        </div>
      </div>
    </section>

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
