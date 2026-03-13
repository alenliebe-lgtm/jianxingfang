<script setup>
import { ref } from 'vue'
import { getAiRecommendation } from '../services/apiService.js'

const props = defineProps({
  onSelectArtisan: { type: Function, default: null },
})

const requirement = ref('')
const result = ref(null)
const loading = ref(false)
const error = ref(null)

const handleRecommend = async () => {
  if (!requirement.value.trim()) {
    error.value = '请输入您的需求描述'
    return
  }
  loading.value = true
  error.value = null
  result.value = null

  try {
    const data = await getAiRecommendation(requirement.value)
    result.value = data
  } catch (err) {
    error.value = err.message || 'AI 推荐服务暂不可用'
  } finally {
    loading.value = false
  }
}

const getScoreColor = (score) => {
  if (score >= 85) return 'text-green-600 bg-green-50 border-green-200'
  if (score >= 70) return 'text-blue-600 bg-blue-50 border-blue-200'
  return 'text-yellow-600 bg-yellow-50 border-yellow-200'
}

const getScoreBarColor = (score) => {
  if (score >= 85) return 'bg-green-500'
  if (score >= 70) return 'bg-blue-500'
  return 'bg-yellow-500'
}

const getRankClass = (idx) => {
  if (idx === 0) return 'bg-yellow-100 text-yellow-700'
  if (idx === 1) return 'bg-gray-100 text-gray-600'
  return 'bg-orange-50 text-orange-600'
}

const getRankEmoji = (idx) => {
  if (idx === 0) return '🥇'
  if (idx === 1) return '🥈'
  return '🥉'
}
</script>

<template>
  <div class="bg-gradient-to-br from-indigo-50 via-white to-purple-50 rounded-2xl border border-indigo-100 shadow-sm overflow-hidden">
    <!-- 头部 -->
    <div class="px-6 py-4 bg-gradient-to-r from-indigo-500 to-purple-600 text-white">
      <div class="flex items-center space-x-3">
        <div class="w-10 h-10 rounded-xl bg-white/20 backdrop-blur flex items-center justify-center">
          <svg class="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9.663 17h4.673M12 3v1m6.364 1.636l-.707.707M21 12h-1M4 12H3m3.343-5.657l-.707-.707m2.828 9.9a5 5 0 117.072 0l-.548.547A3.374 3.374 0 0014 18.469V19a2 2 0 11-4 0v-.531c0-.895-.356-1.754-.988-2.386l-.548-.547z" />
          </svg>
        </div>
        <div>
          <h3 class="font-bold text-lg">AI 智能推荐</h3>
          <p class="text-indigo-100 text-xs">描述您的需求，AI 为您匹配最佳匠人</p>
        </div>
      </div>
    </div>

    <!-- 输入区域 -->
    <div class="px-6 py-4">
      <div class="relative">
        <textarea v-model="requirement" placeholder="例如：我想定制一个陶瓷花瓶，青花瓷风格，高度30cm左右，用于客厅摆设..." :rows="3" class="w-full border border-gray-200 rounded-xl p-4 text-sm resize-none focus:ring-2 focus:ring-indigo-500 focus:border-transparent outline-none transition-all placeholder:text-gray-400"></textarea>
        <div class="absolute bottom-3 right-3 text-xs text-gray-400">{{ requirement.length }}/200</div>
      </div>
      <button @click="handleRecommend" :disabled="loading || !requirement.trim()" :class="['mt-3 w-full py-3 rounded-xl font-bold text-sm transition-all duration-200 flex items-center justify-center space-x-2', loading ? 'bg-indigo-400 text-white cursor-wait' : requirement.trim() ? 'bg-gradient-to-r from-indigo-500 to-purple-600 text-white hover:shadow-lg hover:shadow-indigo-200 active:scale-[0.98]' : 'bg-gray-200 text-gray-400 cursor-not-allowed']">
        <template v-if="loading">
          <svg class="animate-spin w-5 h-5" viewBox="0 0 24 24"><circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4" fill="none" /><path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z" /></svg>
          <span>AI 分析中...</span>
        </template>
        <template v-else>
          <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M13 10V3L4 14h7v7l9-11h-7z" /></svg>
          <span>智能推荐</span>
        </template>
      </button>
      <div v-if="error" class="mt-3 p-3 bg-red-50 border border-red-200 rounded-lg text-red-600 text-sm">{{ error }}</div>
    </div>

    <!-- AI 思考动画 -->
    <div v-if="loading" class="px-6 pb-4">
      <div class="bg-white rounded-xl p-4 border border-indigo-100">
        <div class="flex items-center space-x-3 mb-3">
          <div class="w-8 h-8 rounded-full bg-gradient-to-r from-indigo-500 to-purple-600 flex items-center justify-center">
            <svg class="w-4 h-4 text-white animate-pulse" fill="currentColor" viewBox="0 0 20 20"><path d="M9.663 17h4.673M12 3v1m6.364 1.636l-.707.707M21 12h-1M4 12H3m3.343-5.657l-.707-.707m2.828 9.9a5 5 0 117.072 0l-.548.547A3.374 3.374 0 0014 18.469V19a2 2 0 11-4 0v-.531c0-.895-.356-1.754-.988-2.386l-.548-.547z" /></svg>
          </div>
          <div class="flex-1">
            <div class="text-sm font-medium text-gray-800">AI 正在分析您的需求</div>
            <div class="flex space-x-1 mt-1">
              <span class="w-2 h-2 bg-indigo-400 rounded-full animate-bounce" style="animation-delay: 0ms"></span>
              <span class="w-2 h-2 bg-indigo-500 rounded-full animate-bounce" style="animation-delay: 150ms"></span>
              <span class="w-2 h-2 bg-purple-500 rounded-full animate-bounce" style="animation-delay: 300ms"></span>
            </div>
          </div>
        </div>
        <div class="space-y-2">
          <div class="h-2 bg-gray-100 rounded-full overflow-hidden">
            <div class="h-full bg-gradient-to-r from-indigo-400 to-purple-500 rounded-full animate-pulse" style="width: 70%"></div>
          </div>
          <p class="text-xs text-gray-400">正在匹配匠人技能、商品和销量数据...</p>
        </div>
      </div>
    </div>

    <!-- 推荐结果 -->
    <div v-if="result && !loading" class="px-6 pb-6">
      <div class="bg-gradient-to-r from-indigo-50 to-purple-50 rounded-xl p-4 mb-4 border border-indigo-100">
        <div class="flex items-start space-x-2">
          <span class="text-lg">🤖</span>
          <div>
            <span class="text-xs font-bold text-indigo-600 uppercase tracking-wide">AI 推荐总结</span>
            <p class="text-sm text-gray-700 mt-1">{{ result.summary }}</p>
          </div>
        </div>
      </div>
      <div v-if="result.recommendations.length === 0" class="text-center text-gray-500 py-4 text-sm">暂无匹配的匠人，请尝试调整需求描述</div>
      <div v-else class="space-y-3">
        <div v-for="(rec, idx) in result.recommendations" :key="rec.artisanId" class="bg-white rounded-xl border border-gray-100 shadow-sm hover:shadow-md transition-all duration-200 overflow-hidden">
          <div class="p-4">
            <div class="flex items-start space-x-4">
              <div :class="['w-8 h-8 rounded-full flex items-center justify-center font-bold text-sm flex-shrink-0', getRankClass(idx)]">{{ getRankEmoji(idx) }}</div>
              <img :src="rec.avatar || `https://ui-avatars.com/api/?name=${encodeURIComponent(rec.artisanName)}&background=random&size=80`" :alt="rec.artisanName" class="w-12 h-12 rounded-full border-2 border-gray-100 flex-shrink-0 object-cover" />
              <div class="flex-1 min-w-0">
                <div class="flex items-center justify-between mb-1">
                  <h4 class="font-bold text-gray-800">{{ rec.artisanName }}</h4>
                  <span :class="['px-2 py-0.5 rounded-full text-xs font-bold border', getScoreColor(rec.matchScore)]">匹配 {{ rec.matchScore }}%</span>
                </div>
                <div class="w-full h-1.5 bg-gray-100 rounded-full mb-2">
                  <div :class="['h-full rounded-full transition-all duration-700', getScoreBarColor(rec.matchScore)]" :style="{ width: `${rec.matchScore}%` }"></div>
                </div>
                <p class="text-sm text-gray-600 mb-2">💡 {{ rec.reason }}</p>
                <div class="flex flex-wrap gap-2 text-xs">
                  <span class="px-2 py-1 bg-gray-50 text-gray-600 rounded-md">📦 {{ rec.productCount }} 款商品</span>
                  <span class="px-2 py-1 bg-gray-50 text-gray-600 rounded-md">🔥 销量 {{ rec.totalSales }}</span>
                  <span v-if="rec.productNames.length > 0" class="px-2 py-1 bg-indigo-50 text-indigo-600 rounded-md">🎨 {{ rec.productNames.join('、') }}</span>
                </div>
              </div>
            </div>
          </div>
          <div v-if="onSelectArtisan" class="px-4 py-3 border-t border-gray-50 bg-gray-50/50">
            <button @click="onSelectArtisan(rec.artisanId)" class="w-full py-2 text-sm font-medium text-indigo-600 hover:bg-indigo-50 rounded-lg transition-colors">选择该匠人沟通 →</button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>
