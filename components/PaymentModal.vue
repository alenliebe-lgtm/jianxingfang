<script setup>
import { computed, onUnmounted, ref } from 'vue'
import FeedbackDialog from './FeedbackDialog.vue'
import { useDialogFeedback } from '../services/useDialogFeedback.js'
import { payOrder as submitOrderPayment, prepareOrderPayment } from '../services/apiService.js'

const props = defineProps({
  orderId: { type: String, required: true },
  totalAmount: { type: Number, required: true },
})

const emit = defineEmits(['success', 'close'])

const step = ref('select')
const selectedMethod = ref(null)
const paymentSession = ref(null)
const expiresIn = ref(0)
const isPreparing = ref(false)
const isConfirming = ref(false)
let timer = null
const { dialog, showAlert, closeDialog, handleDialogConfirm } = useDialogFeedback()

const methods = {
  wechat: {
    name: '微信支付',
    color: '#07C160',
    bgColor: 'bg-[#07C160]',
    bgLight: 'bg-green-50',
    borderColor: 'border-[#07C160]',
    ringColor: 'ring-[#07C160]/20',
    helper: '请使用微信扫描二维码完成支付',
  },
  alipay: {
    name: '支付宝',
    color: '#1677FF',
    bgColor: 'bg-[#1677FF]',
    bgLight: 'bg-blue-50',
    borderColor: 'border-[#1677FF]',
    ringColor: 'ring-[#1677FF]/20',
    helper: '请使用支付宝扫描二维码完成支付',
  },
}

const currentMethod = computed(() => (selectedMethod.value ? methods[selectedMethod.value] : null))
const isExpired = computed(() => step.value === 'scanning' && expiresIn.value <= 0)
const canClose = computed(() => !isPreparing.value && !isConfirming.value)
const formattedExpireTime = computed(() => {
  const minutes = Math.max(0, Math.floor(expiresIn.value / 60))
  const seconds = Math.max(0, expiresIn.value % 60)
  return `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`
})

const qrCells = Array.from({ length: 64 }).map(() => ({
  filled: Math.random() > 0.38,
  opacity: Math.random() * 0.4 + 0.6,
}))

const clearTimer = () => {
  if (timer) {
    clearInterval(timer)
    timer = null
  }
}

const startExpireCountdown = () => {
  clearTimer()
  timer = setInterval(() => {
    if (expiresIn.value > 0) {
      expiresIn.value -= 1
      return
    }
    clearTimer()
  }, 1000)
}

const resetToSelect = () => {
  clearTimer()
  step.value = 'select'
  paymentSession.value = null
  expiresIn.value = 0
}

const handleSelectMethod = (method) => {
  selectedMethod.value = method
}

const handleStartPay = async () => {
  if (!selectedMethod.value || isPreparing.value) return

  isPreparing.value = true
  try {
    const session = await prepareOrderPayment(props.orderId, selectedMethod.value)
    paymentSession.value = session
    expiresIn.value = Number(session?.expiresInSeconds || 0)
    step.value = 'scanning'
    startExpireCountdown()
  } catch (error) {
    showAlert(error.message || '生成支付二维码失败，请稍后重试。')
  } finally {
    isPreparing.value = false
  }
}

const handleConfirmPaid = async () => {
  if (isExpired.value || !selectedMethod.value || isConfirming.value) return

  isConfirming.value = true
  try {
    await submitOrderPayment(props.orderId, selectedMethod.value)
    clearTimer()
    step.value = 'success'
  } catch (error) {
    showAlert(error.message || '支付确认失败，请稍后重试。')
  } finally {
    isConfirming.value = false
  }
}

const handleDone = () => {
  emit('success', {
    orderId: props.orderId,
    paymentMethod: selectedMethod.value,
  })
  emit('close')
}

const handleOverlayClick = (event) => {
  if (event.target === event.currentTarget && canClose.value) {
    emit('close')
  }
}

onUnmounted(() => {
  clearTimer()
})
</script>

<template>
  <div class="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4 backdrop-blur-sm" @click="handleOverlayClick">
    <div class="w-full max-w-md overflow-hidden rounded-2xl bg-white shadow-2xl animate-fade-in-up">
      <template v-if="step === 'select'">
        <div class="flex items-center justify-between border-b border-gray-100 px-6 py-5">
          <div>
            <h3 class="text-xl font-bold text-gray-800">选择支付方式</h3>
            <p class="mt-1 text-xs text-gray-400">支付会先生成专属二维码，再由你确认支付完成。</p>
          </div>
          <button @click="emit('close')" class="text-gray-400 transition-colors hover:text-gray-600">
            <svg class="h-6 w-6" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path></svg>
          </button>
        </div>

        <div class="px-6 pb-3 pt-5 text-center">
          <p class="mb-1 text-sm text-gray-500">订单金额</p>
          <p class="text-4xl font-bold text-gray-900"><span class="mr-0.5 text-lg">¥</span>{{ totalAmount.toFixed(2) }}</p>
        </div>

        <div class="space-y-3 px-6 pb-4">
          <button
            @click="handleSelectMethod('wechat')"
            :class="['flex w-full items-center rounded-xl border-2 p-4 transition-all duration-200', selectedMethod === 'wechat' ? `${methods.wechat.borderColor} ${methods.wechat.bgLight} ring-4 ${methods.wechat.ringColor}` : 'border-gray-200 hover:border-gray-300 hover:bg-gray-50']"
          >
            <div class="mr-4 flex-shrink-0">
              <svg viewBox="0 0 50 50" class="h-8 w-8" fill="#07C160"><path d="M19.1 17.2c-1.6 0-2.8-1-2.8-2.4 0-1.4 1.3-2.4 2.8-2.4 1.6 0 2.8 1 2.8 2.4C21.9 16.2 20.7 17.2 19.1 17.2zM30.9 17.2c-1.6 0-2.8-1-2.8-2.4 0-1.4 1.3-2.4 2.8-2.4 1.6 0 2.8 1 2.8 2.4C33.7 16.2 32.5 17.2 30.9 17.2zM25 1C11.2 1 0 10.5 0 22.2c0 6.5 3.4 12.3 8.7 16.2l-2.2 6.6 7.6-3.8c3.4 1.1 7.1 1.8 10.9 1.8 13.8 0 25-9.5 25-21.2C50 10.5 38.8 1 25 1z" /></svg>
            </div>
            <div class="flex-1 text-left">
              <span class="text-base font-bold text-gray-800">微信支付</span>
              <p class="mt-0.5 text-xs text-gray-400">推荐 · 微信扫码支付</p>
            </div>
            <div :class="['flex h-5 w-5 items-center justify-center rounded-full border-2 transition-colors', selectedMethod === 'wechat' ? `${methods.wechat.borderColor} ${methods.wechat.bgColor}` : 'border-gray-300']">
              <svg v-if="selectedMethod === 'wechat'" class="h-3 w-3 text-white" fill="currentColor" viewBox="0 0 20 20"><path fill-rule="evenodd" d="M16.707 5.293a1 1 0 010 1.414l-8 8a1 1 0 01-1.414 0l-4-4a1 1 0 011.414-1.414L8 12.586l7.293-7.293a1 1 0 011.414 0z" clip-rule="evenodd"></path></svg>
            </div>
          </button>

          <button
            @click="handleSelectMethod('alipay')"
            :class="['flex w-full items-center rounded-xl border-2 p-4 transition-all duration-200', selectedMethod === 'alipay' ? `${methods.alipay.borderColor} ${methods.alipay.bgLight} ring-4 ${methods.alipay.ringColor}` : 'border-gray-200 hover:border-gray-300 hover:bg-gray-50']"
          >
            <div class="mr-4 flex-shrink-0">
              <svg viewBox="0 0 50 50" class="h-8 w-8" fill="#1677FF"><path d="M25 0C11.2 0 0 11.2 0 25s11.2 25 25 25 25-11.2 25-25S38.8 0 25 0zm8.7 33.6c-3.8-1.5-8.9-3.8-12.5-5.8 -2.3 2.8-5.3 5-9.3 5s-6.7-2.5-6.3-5.6c0.3-2.2 2-4.3 5-4.9 3.8-0.8 6.7 0.8 9 2.1 0.8-1.5 1.4-3.2 1.9-5H13.1v-1.8h6.6V15h-8.3v-1.8h8.3v-3.1l2.4 0v3.1h8.5V15h-8.5v2.5h6.9v1.8h-8.3c-0.5 2.1-1.2 4-2.2 5.8 4.3 2.3 11.6 5.5 13.7 6.1 0 0 1.2 0.4 0.5 2.4z" /></svg>
            </div>
            <div class="flex-1 text-left">
              <span class="text-base font-bold text-gray-800">支付宝</span>
              <p class="mt-0.5 text-xs text-gray-400">支付宝扫码支付</p>
            </div>
            <div :class="['flex h-5 w-5 items-center justify-center rounded-full border-2 transition-colors', selectedMethod === 'alipay' ? `${methods.alipay.borderColor} ${methods.alipay.bgColor}` : 'border-gray-300']">
              <svg v-if="selectedMethod === 'alipay'" class="h-3 w-3 text-white" fill="currentColor" viewBox="0 0 20 20"><path fill-rule="evenodd" d="M16.707 5.293a1 1 0 010 1.414l-8 8a1 1 0 01-1.414 0l-4-4a1 1 0 011.414-1.414L8 12.586l7.293-7.293a1 1 0 011.414 0z" clip-rule="evenodd"></path></svg>
            </div>
          </button>
        </div>

        <div class="px-6 pb-6">
          <button
            @click="handleStartPay"
            :disabled="!selectedMethod || isPreparing"
            :class="['w-full rounded-xl py-3.5 text-base font-bold text-white transition-all duration-200', selectedMethod && !isPreparing ? `${currentMethod.bgColor} shadow-lg hover:opacity-90 active:scale-[0.98]` : 'cursor-not-allowed bg-gray-300']"
          >
            {{ isPreparing ? '生成支付二维码...' : `生成${currentMethod?.name || '支付'}二维码` }}
          </button>
        </div>
      </template>

      <template v-else-if="step === 'scanning' && currentMethod">
        <div class="flex items-center justify-between border-b border-gray-100 px-6 py-5">
          <div>
            <h3 class="text-xl font-bold text-gray-800">扫码支付</h3>
            <p class="mt-1 text-xs text-gray-400">二维码有效期 {{ formattedExpireTime }}</p>
          </div>
          <span class="rounded-full px-2 py-1 text-xs" :style="{ backgroundColor: `${currentMethod.color}15`, color: currentMethod.color }">{{ currentMethod.name }}</span>
        </div>

        <div class="flex flex-col items-center px-6 py-8">
          <p class="mb-2 text-3xl font-bold text-gray-900"><span class="mr-0.5 text-base">¥</span>{{ totalAmount.toFixed(2) }}</p>
          <p class="mb-6 text-xs text-gray-500">{{ currentMethod.helper }}</p>

          <div class="relative mb-6">
            <div class="relative flex h-48 w-48 items-center justify-center overflow-hidden rounded-xl border-4" :style="{ borderColor: currentMethod.color }">
              <div class="grid h-full w-full grid-cols-8 gap-0.5 p-3">
                <div v-for="(cell, index) in qrCells" :key="index" class="rounded-sm" :style="{ backgroundColor: cell.filled ? currentMethod.color : 'transparent', opacity: cell.opacity }"></div>
              </div>
              <div class="absolute inset-0 flex items-center justify-center">
                <div class="flex h-12 w-12 items-center justify-center rounded-lg bg-white shadow-sm">
                  <svg v-if="selectedMethod === 'wechat'" viewBox="0 0 50 50" class="h-8 w-8" fill="#07C160"><path d="M19.1 17.2c-1.6 0-2.8-1-2.8-2.4 0-1.4 1.3-2.4 2.8-2.4 1.6 0 2.8 1 2.8 2.4C21.9 16.2 20.7 17.2 19.1 17.2zM30.9 17.2c-1.6 0-2.8-1-2.8-2.4 0-1.4 1.3-2.4 2.8-2.4 1.6 0 2.8 1 2.8 2.4C33.7 16.2 32.5 17.2 30.9 17.2zM25 1C11.2 1 0 10.5 0 22.2c0 6.5 3.4 12.3 8.7 16.2l-2.2 6.6 7.6-3.8c3.4 1.1 7.1 1.8 10.9 1.8 13.8 0 25-9.5 25-21.2C50 10.5 38.8 1 25 1z" /></svg>
                  <svg v-else viewBox="0 0 50 50" class="h-8 w-8" fill="#1677FF"><path d="M25 0C11.2 0 0 11.2 0 25s11.2 25 25 25 25-11.2 25-25S38.8 0 25 0zm8.7 33.6c-3.8-1.5-8.9-3.8-12.5-5.8 -2.3 2.8-5.3 5-9.3 5s-6.7-2.5-6.3-5.6c0.3-2.2 2-4.3 5-4.9 3.8-0.8 6.7 0.8 9 2.1 0.8-1.5 1.4-3.2 1.9-5H13.1v-1.8h6.6V15h-8.3v-1.8h8.3v-3.1l2.4 0v3.1h8.5V15h-8.5v2.5h6.9v1.8h-8.3c-0.5 2.1-1.2 4-2.2 5.8 4.3 2.3 11.6 5.5 13.7 6.1 0 0 1.2 0.4 0.5 2.4z" /></svg>
                </div>
              </div>
            </div>
          </div>

          <div class="w-full rounded-2xl border border-gray-100 bg-gray-50 px-4 py-4 text-sm text-gray-600">
            <div class="flex items-center justify-between gap-3">
              <span>支付单号</span>
              <span class="font-medium text-gray-800">{{ paymentSession?.paymentNo || '-' }}</span>
            </div>
            <div class="mt-2 flex items-center justify-between gap-3">
              <span>订单编号</span>
              <span class="font-medium text-gray-800">{{ paymentSession?.orderNo || '-' }}</span>
            </div>
            <div class="mt-2 flex items-start justify-between gap-3">
              <span>扫码内容</span>
              <span class="max-w-[220px] break-all text-right text-xs text-gray-500">{{ paymentSession?.qrCodeText || '-' }}</span>
            </div>
          </div>

          <div v-if="isExpired" class="mt-5 w-full rounded-xl border border-amber-100 bg-amber-50 px-4 py-3 text-sm text-amber-700">
            当前二维码已过期，请重新生成支付二维码。
          </div>
          <div v-else class="mt-5 w-full rounded-xl border border-emerald-100 bg-emerald-50 px-4 py-3 text-sm text-emerald-700">
            完成扫码后，请点击下方“我已完成支付”提交支付确认。
          </div>
        </div>

        <div class="grid grid-cols-1 gap-3 border-t border-gray-100 px-6 py-5 sm:grid-cols-2">
          <button
            @click="resetToSelect"
            class="rounded-xl border border-gray-200 px-4 py-3 text-sm font-medium text-gray-600 transition-colors hover:bg-gray-50"
          >
            {{ isExpired ? '重新生成二维码' : '更换支付方式' }}
          </button>
          <button
            @click="handleConfirmPaid"
            :disabled="isExpired || isConfirming"
            :class="['rounded-xl px-4 py-3 text-sm font-medium text-white transition-colors', !isExpired && !isConfirming ? `${currentMethod.bgColor} hover:opacity-90` : 'cursor-not-allowed bg-gray-300']"
          >
            {{ isConfirming ? '确认中...' : '我已完成支付' }}
          </button>
        </div>
      </template>

      <template v-else-if="step === 'success' && currentMethod">
        <div class="flex flex-col items-center px-6 py-10">
          <div class="mb-5 flex h-20 w-20 items-center justify-center rounded-full animate-bounce-in" :style="{ backgroundColor: `${currentMethod.color}15` }">
            <svg class="h-10 w-10" :fill="currentMethod.color" viewBox="0 0 20 20"><path fill-rule="evenodd" d="M16.707 5.293a1 1 0 010 1.414l-8 8a1 1 0 01-1.414 0l-4-4a1 1 0 011.414-1.414L8 12.586l7.293-7.293a1 1 0 011.414 0z" clip-rule="evenodd" /></svg>
          </div>
          <h3 class="mb-2 text-2xl font-bold text-gray-800">支付成功</h3>
          <p class="mb-1 text-sm text-gray-500">已通过 <span class="font-medium" :style="{ color: currentMethod.color }">{{ currentMethod.name }}</span> 完成支付</p>
          <p class="mb-1 text-xs text-gray-400">订单编号：{{ paymentSession?.orderNo || orderId }}</p>
          <p class="mb-6 text-3xl font-bold text-gray-900"><span class="mr-0.5 text-sm">¥</span>{{ totalAmount.toFixed(2) }}</p>
          <button @click="handleDone" class="w-full rounded-xl py-3 text-base font-bold text-white transition-all hover:opacity-90 active:scale-[0.98]" :style="{ backgroundColor: currentMethod.color }">完成</button>
        </div>
      </template>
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
</template>

<style scoped>
@keyframes bounceIn {
  0% { transform: scale(0); opacity: 0; }
  50% { transform: scale(1.2); }
  100% { transform: scale(1); opacity: 1; }
}

.animate-bounce-in {
  animation: bounceIn 0.5s ease-out;
}
</style>
