<script setup>
import { ref, reactive } from 'vue'
import { applyArtisan } from '../services/apiService.js'

const props = defineProps({
  isOpen: { type: Boolean, default: false }
})

const emit = defineEmits(['close', 'success'])

const formData = reactive({
  skills: '',
  portfolio: '',
  bio: ''
})

const isSubmitting = ref(false)
const errors = ref({})

const validate = () => {
  const e = {}
  if (!formData.skills.trim()) e.skills = '请填写您擅长的工艺领域'
  if (!formData.portfolio.trim()) e.portfolio = '请提供您的作品集链接或资质证明'
  if (!formData.bio.trim()) e.bio = '请填写个人简介，以便管理员评估'
  errors.value = e
  return Object.keys(e).length === 0
}

const handleSubmit = async () => {
  if (!validate()) return
  isSubmitting.value = true
  try {
    await applyArtisan({
      skills: formData.skills,
      portfolio: formData.portfolio,
      bio: formData.bio
    })
    emit('success')
    formData.skills = ''
    formData.portfolio = ''
    formData.bio = ''
    errors.value = {}
    emit('close')
  } catch (err) {
    alert(err.message || '提交申请失败，请重试')
  } finally {
    isSubmitting.value = false
  }
}

const clearError = (field) => {
  if (errors.value[field]) {
    const copy = { ...errors.value }
    delete copy[field]
    errors.value = copy
  }
}
</script>

<template>
  <div v-if="isOpen" class="fixed inset-0 z-50 flex items-center justify-center bg-black/50 backdrop-blur-sm p-4">
    <div class="bg-white rounded-2xl shadow-2xl w-full max-w-xl max-h-[90vh] overflow-y-auto transform transition-all animate-fade-in-up">

      <!-- 头部 -->
      <div class="relative bg-gradient-to-r from-amber-500 to-orange-600 px-6 py-8 text-white rounded-t-2xl overflow-hidden">
        <div class="absolute inset-0 opacity-10">
          <svg class="w-full h-full" viewBox="0 0 400 200"><circle cx="350" cy="30" r="80" fill="white"/><circle cx="60" cy="180" r="60" fill="white"/></svg>
        </div>
        <div class="relative z-10">
          <div class="flex items-center space-x-3 mb-2">
            <div class="w-12 h-12 bg-white/20 backdrop-blur rounded-xl flex items-center justify-center">
              <svg class="w-7 h-7" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 12l2 2 4-4M7.835 4.697a3.42 3.42 0 001.946-.806 3.42 3.42 0 014.438 0 3.42 3.42 0 001.946.806 3.42 3.42 0 013.138 3.138 3.42 3.42 0 00.806 1.946 3.42 3.42 0 010 4.438 3.42 3.42 0 00-.806 1.946 3.42 3.42 0 01-3.138 3.138 3.42 3.42 0 00-1.946.806 3.42 3.42 0 01-4.438 0 3.42 3.42 0 00-1.946-.806 3.42 3.42 0 01-3.138-3.138 3.42 3.42 0 00-.806-1.946 3.42 3.42 0 010-4.438 3.42 3.42 0 00.806-1.946 3.42 3.42 0 013.138-3.138z" /></svg>
            </div>
            <div>
              <h2 class="text-xl font-bold">手工艺人入驻申请</h2>
              <p class="text-amber-100 text-sm">成为认证艺术家，展示您的手艺才华</p>
            </div>
          </div>
        </div>
        <button @click="emit('close')" class="absolute top-4 right-4 text-white/70 hover:text-white transition-colors">
          <svg class="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12" /></svg>
        </button>
      </div>

      <!-- 申请流程说明 -->
      <div class="px-6 py-4 bg-amber-50 border-b border-amber-100">
        <div class="flex items-start space-x-3">
          <svg class="w-5 h-5 text-amber-600 mt-0.5 flex-shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M13 16h-1v-4h-1m1-4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z" /></svg>
          <div class="text-sm text-amber-800">
            <p class="font-medium mb-1">审核流程说明</p>
            <ol class="list-decimal list-inside space-y-0.5 text-amber-700">
              <li>填写您的擅长领域、作品集及个人简介</li>
              <li>提交后，平台管理员将在 1-3 个工作日内完成审核</li>
              <li>审核通过后，您将获得认证艺术家身份，可以发布商品和接受定制</li>
            </ol>
          </div>
        </div>
      </div>

      <!-- 表单 -->
      <div class="p-6 space-y-5">
        <!-- 擅长领域 -->
        <div>
          <label class="block text-sm font-bold text-gray-700 mb-2">
            擅长工艺领域 <span class="text-red-500">*</span>
          </label>
          <input
            type="text"
            v-model="formData.skills"
            @input="clearError('skills')"
            placeholder="例如：陶瓷、木雕、皮具、刺绣、金属锻造..."
            :class="['w-full px-4 py-3 rounded-xl border transition-all outline-none text-sm',
              errors.skills ? 'border-red-400 bg-red-50 focus:ring-2 focus:ring-red-300' : 'border-gray-200 bg-gray-50 focus:ring-2 focus:ring-amber-400 focus:border-transparent']"
          />
          <p v-if="errors.skills" class="text-red-500 text-xs mt-1">{{ errors.skills }}</p>
        </div>

        <!-- 作品集/资质证明 -->
        <div>
          <label class="block text-sm font-bold text-gray-700 mb-2">
            作品集 / 资质证明 <span class="text-red-500">*</span>
          </label>
          <input
            type="text"
            v-model="formData.portfolio"
            @input="clearError('portfolio')"
            placeholder="请提供您的作品集链接、个人网站或社交媒体主页"
            :class="['w-full px-4 py-3 rounded-xl border transition-all outline-none text-sm',
              errors.portfolio ? 'border-red-400 bg-red-50 focus:ring-2 focus:ring-red-300' : 'border-gray-200 bg-gray-50 focus:ring-2 focus:ring-amber-400 focus:border-transparent']"
          />
          <p v-if="errors.portfolio" class="text-red-500 text-xs mt-1">{{ errors.portfolio }}</p>
          <p class="text-gray-400 text-xs mt-1">支持个人网站、微博、抖音、小红书等平台链接</p>
        </div>

        <!-- 个人简介 -->
        <div>
          <label class="block text-sm font-bold text-gray-700 mb-2">
            个人简介 / 从业经历 <span class="text-red-500">*</span>
          </label>
          <textarea
            v-model="formData.bio"
            @input="clearError('bio')"
            :rows="4"
            placeholder="请介绍您的手工艺从业经历、获得的荣誉或资质认证，以及您的创作理念..."
            :class="['w-full px-4 py-3 rounded-xl border transition-all outline-none resize-none text-sm',
              errors.bio ? 'border-red-400 bg-red-50 focus:ring-2 focus:ring-red-300' : 'border-gray-200 bg-gray-50 focus:ring-2 focus:ring-amber-400 focus:border-transparent']"
          ></textarea>
          <p v-if="errors.bio" class="text-red-500 text-xs mt-1">{{ errors.bio }}</p>
        </div>

        <!-- 操作按钮 -->
        <div class="flex justify-end space-x-3 pt-4 border-t border-gray-100">
          <button
            @click="emit('close')"
            class="px-6 py-2.5 rounded-xl text-gray-600 hover:bg-gray-100 transition-colors font-medium text-sm"
          >取消</button>
          <button
            @click="handleSubmit"
            :disabled="isSubmitting"
            :class="['px-8 py-2.5 rounded-xl text-white font-bold text-sm shadow-lg transition-all transform hover:scale-105',
              isSubmitting
                ? 'bg-gray-400 cursor-not-allowed shadow-none'
                : 'bg-gradient-to-r from-amber-500 to-orange-600 hover:from-amber-600 hover:to-orange-700 shadow-orange-300/40']"
          >
            {{ isSubmitting ? '提交中...' : '提交入驻申请' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>
