<script setup>
import { ref, watch, computed } from 'vue'

const props = defineProps({
  orderId: { type: String, required: true },
  totalAmount: { type: Number, required: true },
})

const emit = defineEmits(['pay', 'close'])

const step = ref('select') // 'select' | 'scanning' | 'success'
const selectedMethod = ref(null) // 'wechat' | 'alipay'
const countdown = ref(3)
const isProcessing = ref(false)
let timer = null

// 倒计时自动完成支付
watch([step, countdown], () => {
  if (step.value !== 'scanning') return
  if (countdown.value <= 0) {
    handlePayComplete()
  }
})

const startCountdown = () => {
  if (timer) clearInterval(timer)
  timer = setInterval(() => {
    if (countdown.value > 0) {
      countdown.value--
    } else {
      clearInterval(timer)
    }
  }, 1000)
}

const handleSelectMethod = (method) => {
  selectedMethod.value = method
}

const handleStartPay = () => {
  if (!selectedMethod.value) return
  countdown.value = 3
  step.value = 'scanning'
  startCountdown()
}

const handlePayComplete = async () => {
  if (isProcessing.value || !selectedMethod.value) return
  isProcessing.value = true
  if (timer) clearInterval(timer)
  try {
    await emit('pay', props.orderId, selectedMethod.value)
    step.value = 'success'
  } catch (error) {
    alert('支付失败，请重试')
    step.value = 'select'
  } finally {
    isProcessing.value = false
  }
}

const handleOverlayClick = (e) => {
  if (e.target === e.currentTarget && step.value !== 'scanning') {
    emit('close')
  }
}

const methods = {
  wechat: {
    name: '微信支付',
    color: '#07C160',
    bgColor: 'bg-[#07C160]',
    bgLight: 'bg-green-50',
    borderColor: 'border-[#07C160]',
    ringColor: 'ring-[#07C160]/20',
  },
  alipay: {
    name: '支付宝',
    color: '#1677FF',
    bgColor: 'bg-[#1677FF]',
    bgLight: 'bg-blue-50',
    borderColor: 'border-[#1677FF]',
    ringColor: 'ring-[#1677FF]/20',
  }
}

const currentMethod = computed(() => selectedMethod.value ? methods[selectedMethod.value] : null)

// 生成模拟二维码格子
const qrCells = Array.from({ length: 64 }).map(() => ({
  filled: Math.random() > 0.4,
  opacity: Math.random() * 0.5 + 0.5
}))
</script>

<template>
  <div class="fixed inset-0 z-50 flex items-center justify-center bg-black/60 backdrop-blur-sm p-4" @click="handleOverlayClick">
    <div class="bg-white rounded-2xl shadow-2xl w-full max-w-md overflow-hidden animate-fade-in-up">

      <!-- 步骤一：选择支付方式 -->
      <template v-if="step === 'select'">
        <div class="px-6 py-5 border-b border-gray-100 flex justify-between items-center">
          <h3 class="text-xl font-bold text-gray-800">选择支付方式</h3>
          <button @click="emit('close')" class="text-gray-400 hover:text-gray-600 transition-colors">
            <svg class="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path></svg>
          </button>
        </div>
        <div class="px-6 pt-5 pb-3 text-center">
          <p class="text-gray-500 text-sm mb-1">订单金额</p>
          <p class="text-4xl font-bold text-gray-900"><span class="text-lg mr-0.5">¥</span>{{ totalAmount.toFixed(2) }}</p>
        </div>
        <div class="px-6 pb-4 space-y-3">
          <!-- 微信支付 -->
          <button @click="handleSelectMethod('wechat')" :class="['w-full flex items-center p-4 rounded-xl border-2 transition-all duration-200', selectedMethod === 'wechat' ? `${methods.wechat.borderColor} ${methods.wechat.bgLight} ring-4 ${methods.wechat.ringColor}` : 'border-gray-200 hover:border-gray-300 hover:bg-gray-50']">
            <div class="flex-shrink-0 mr-4">
              <svg viewBox="0 0 50 50" class="w-8 h-8" fill="#07C160"><path d="M19.1 17.2c-1.6 0-2.8-1-2.8-2.4 0-1.4 1.3-2.4 2.8-2.4 1.6 0 2.8 1 2.8 2.4C21.9 16.2 20.7 17.2 19.1 17.2zM30.9 17.2c-1.6 0-2.8-1-2.8-2.4 0-1.4 1.3-2.4 2.8-2.4 1.6 0 2.8 1 2.8 2.4C33.7 16.2 32.5 17.2 30.9 17.2zM25 1C11.2 1 0 10.5 0 22.2c0 6.5 3.4 12.3 8.7 16.2l-2.2 6.6 7.6-3.8c3.4 1.1 7.1 1.8 10.9 1.8 13.8 0 25-9.5 25-21.2C50 10.5 38.8 1 25 1z" /></svg>
            </div>
            <div class="flex-1 text-left">
              <span class="font-bold text-gray-800 text-base">微信支付</span>
              <p class="text-xs text-gray-400 mt-0.5">推荐 · 微信扫码支付</p>
            </div>
            <div :class="['w-5 h-5 rounded-full border-2 flex items-center justify-center transition-colors', selectedMethod === 'wechat' ? `${methods.wechat.borderColor} ${methods.wechat.bgColor}` : 'border-gray-300']">
              <svg v-if="selectedMethod === 'wechat'" class="w-3 h-3 text-white" fill="currentColor" viewBox="0 0 20 20"><path fill-rule="evenodd" d="M16.707 5.293a1 1 0 010 1.414l-8 8a1 1 0 01-1.414 0l-4-4a1 1 0 011.414-1.414L8 12.586l7.293-7.293a1 1 0 011.414 0z" clip-rule="evenodd"></path></svg>
            </div>
          </button>
          <!-- 支付宝 -->
          <button @click="handleSelectMethod('alipay')" :class="['w-full flex items-center p-4 rounded-xl border-2 transition-all duration-200', selectedMethod === 'alipay' ? `${methods.alipay.borderColor} ${methods.alipay.bgLight} ring-4 ${methods.alipay.ringColor}` : 'border-gray-200 hover:border-gray-300 hover:bg-gray-50']">
            <div class="flex-shrink-0 mr-4">
              <svg viewBox="0 0 50 50" class="w-8 h-8" fill="#1677FF"><path d="M25 0C11.2 0 0 11.2 0 25s11.2 25 25 25 25-11.2 25-25S38.8 0 25 0zm8.7 33.6c-3.8-1.5-8.9-3.8-12.5-5.8 -2.3 2.8-5.3 5-9.3 5s-6.7-2.5-6.3-5.6c0.3-2.2 2-4.3 5-4.9 3.8-0.8 6.7 0.8 9 2.1 0.8-1.5 1.4-3.2 1.9-5H13.1v-1.8h6.6V15h-8.3v-1.8h8.3v-3.1l2.4 0v3.1h8.5V15h-8.5v2.5h6.9v1.8h-8.3c-0.5 2.1-1.2 4-2.2 5.8 4.3 2.3 11.6 5.5 13.7 6.1 0 0 1.2 0.4 0.5 2.4z" /></svg>
            </div>
            <div class="flex-1 text-left">
              <span class="font-bold text-gray-800 text-base">支付宝</span>
              <p class="text-xs text-gray-400 mt-0.5">支付宝扫码支付</p>
            </div>
            <div :class="['w-5 h-5 rounded-full border-2 flex items-center justify-center transition-colors', selectedMethod === 'alipay' ? `${methods.alipay.borderColor} ${methods.alipay.bgColor}` : 'border-gray-300']">
              <svg v-if="selectedMethod === 'alipay'" class="w-3 h-3 text-white" fill="currentColor" viewBox="0 0 20 20"><path fill-rule="evenodd" d="M16.707 5.293a1 1 0 010 1.414l-8 8a1 1 0 01-1.414 0l-4-4a1 1 0 011.414-1.414L8 12.586l7.293-7.293a1 1 0 011.414 0z" clip-rule="evenodd"></path></svg>
            </div>
          </button>
        </div>
        <div class="px-6 pb-6">
          <button @click="handleStartPay" :disabled="!selectedMethod" :class="['w-full py-3.5 rounded-xl text-white font-bold text-base transition-all duration-200', selectedMethod ? `${currentMethod.bgColor} hover:opacity-90 shadow-lg active:scale-[0.98]` : 'bg-gray-300 cursor-not-allowed']">
            确认支付 ¥{{ totalAmount.toFixed(2) }}
          </button>
          <p class="text-center text-[11px] text-gray-400 mt-3">🔒 支付环境安全 · 模拟支付演示</p>
        </div>
      </template>

      <!-- 步骤二：扫码支付中 -->
      <template v-if="step === 'scanning' && currentMethod">
        <div class="px-6 py-5 border-b border-gray-100 flex justify-between items-center">
          <h3 class="text-xl font-bold text-gray-800">扫码支付</h3>
          <span class="text-xs px-2 py-1 rounded-full" :style="{ backgroundColor: `${currentMethod.color}15`, color: currentMethod.color }">{{ currentMethod.name }}</span>
        </div>
        <div class="flex flex-col items-center py-8 px-6">
          <p class="text-3xl font-bold text-gray-900 mb-6"><span class="text-base mr-0.5">¥</span>{{ totalAmount.toFixed(2) }}</p>
          <div class="relative mb-6">
            <div class="w-48 h-48 rounded-xl border-4 flex items-center justify-center relative overflow-hidden" :style="{ borderColor: currentMethod.color }">
              <div class="grid grid-cols-8 gap-0.5 p-3 w-full h-full">
                <div v-for="(cell, i) in qrCells" :key="i" class="rounded-sm" :style="{ backgroundColor: cell.filled ? currentMethod.color : 'transparent', opacity: cell.opacity }"></div>
              </div>
              <div class="absolute inset-0 flex items-center justify-center">
                <div class="w-12 h-12 bg-white rounded-lg flex items-center justify-center shadow-sm">
                  <svg v-if="selectedMethod === 'wechat'" viewBox="0 0 50 50" class="w-8 h-8" fill="#07C160"><path d="M19.1 17.2c-1.6 0-2.8-1-2.8-2.4 0-1.4 1.3-2.4 2.8-2.4 1.6 0 2.8 1 2.8 2.4C21.9 16.2 20.7 17.2 19.1 17.2zM30.9 17.2c-1.6 0-2.8-1-2.8-2.4 0-1.4 1.3-2.4 2.8-2.4 1.6 0 2.8 1 2.8 2.4C33.7 16.2 32.5 17.2 30.9 17.2zM25 1C11.2 1 0 10.5 0 22.2c0 6.5 3.4 12.3 8.7 16.2l-2.2 6.6 7.6-3.8c3.4 1.1 7.1 1.8 10.9 1.8 13.8 0 25-9.5 25-21.2C50 10.5 38.8 1 25 1z" /></svg>
                  <svg v-else viewBox="0 0 50 50" class="w-8 h-8" fill="#1677FF"><path d="M25 0C11.2 0 0 11.2 0 25s11.2 25 25 25 25-11.2 25-25S38.8 0 25 0zm8.7 33.6c-3.8-1.5-8.9-3.8-12.5-5.8 -2.3 2.8-5.3 5-9.3 5s-6.7-2.5-6.3-5.6c0.3-2.2 2-4.3 5-4.9 3.8-0.8 6.7 0.8 9 2.1 0.8-1.5 1.4-3.2 1.9-5H13.1v-1.8h6.6V15h-8.3v-1.8h8.3v-3.1l2.4 0v3.1h8.5V15h-8.5v2.5h6.9v1.8h-8.3c-0.5 2.1-1.2 4-2.2 5.8 4.3 2.3 11.6 5.5 13.7 6.1 0 0 1.2 0.4 0.5 2.4z" /></svg>
                </div>
              </div>
              <div class="absolute left-0 right-0 h-0.5 animate-scan" :style="{ backgroundColor: currentMethod.color, boxShadow: `0 0 8px ${currentMethod.color}` }"></div>
            </div>
          </div>
          <p class="text-gray-600 text-sm font-medium mb-1">请使用{{ currentMethod.name }}扫描二维码</p>
          <p class="text-gray-400 text-xs mb-4">模拟支付将在 <span class="font-bold text-lg" :style="{ color: currentMethod.color }">{{ countdown }}</span> 秒后自动完成</p>
          <div class="relative w-10 h-10">
            <svg class="w-10 h-10 transform -rotate-90" viewBox="0 0 36 36">
              <circle class="text-gray-200" stroke-width="3" stroke="currentColor" fill="transparent" r="15.9155" cx="18" cy="18" />
              <circle stroke-width="3" :stroke="currentMethod.color" fill="transparent" r="15.9155" cx="18" cy="18" :style="{ strokeDasharray: '100', strokeDashoffset: `${(countdown / 3) * 100}`, transition: 'stroke-dashoffset 1s linear', strokeLinecap: 'round' }" />
            </svg>
          </div>
        </div>
      </template>

      <!-- 步骤三：支付成功 -->
      <template v-if="step === 'success' && currentMethod">
        <div class="flex flex-col items-center py-10 px-6">
          <div class="w-20 h-20 rounded-full flex items-center justify-center mb-5 animate-bounce-in" :style="{ backgroundColor: `${currentMethod.color}15` }">
            <svg class="w-10 h-10" :fill="currentMethod.color" viewBox="0 0 20 20"><path fill-rule="evenodd" d="M16.707 5.293a1 1 0 010 1.414l-8 8a1 1 0 01-1.414 0l-4-4a1 1 0 011.414-1.414L8 12.586l7.293-7.293a1 1 0 011.414 0z" clip-rule="evenodd" /></svg>
          </div>
          <h3 class="text-2xl font-bold text-gray-800 mb-2">支付成功</h3>
          <p class="text-gray-500 text-sm mb-1">已通过 <span class="font-medium" :style="{ color: currentMethod.color }">{{ currentMethod.name }}</span> 支付</p>
          <p class="text-3xl font-bold text-gray-900 mb-6"><span class="text-sm mr-0.5">¥</span>{{ totalAmount.toFixed(2) }}</p>
          <button @click="emit('close')" class="w-full py-3 rounded-xl text-white font-bold text-base transition-all hover:opacity-90 active:scale-[0.98]" :style="{ backgroundColor: currentMethod.color }">完成</button>
        </div>
      </template>
    </div>
  </div>
</template>

<style scoped>
@keyframes scan {
  0% { top: 10%; }
  50% { top: 85%; }
  100% { top: 10%; }
}
.animate-scan {
  animation: scan 2s ease-in-out infinite;
}
@keyframes bounceIn {
  0% { transform: scale(0); opacity: 0; }
  50% { transform: scale(1.2); }
  100% { transform: scale(1); opacity: 1; }
}
.animate-bounce-in {
  animation: bounceIn 0.5s ease-out;
}
</style>
