<script setup>
import { ref, reactive } from 'vue'
import { submitCustomRequest, submitVisitorRequest } from '../services/apiService.js'

const props = defineProps({
  isOpen: { type: Boolean, default: false },
  userRole: { type: String, default: 'consumer' },
})

const emit = defineEmits(['close', 'success'])

const formData = reactive({
  description: '',
  budgetMin: '',
  budgetMax: '',
  deadline: '',
  referenceImages: [],
})

const visitorContact = reactive({
  name: '',
  contact: ''
})

const isSubmitting = ref(false)
const previewUrls = ref([])
const fileInputRef = ref(null)

// 计算今天的日期字符串作最小日期限制
const todayDate = new Date().toISOString().split('T')[0]

const handleInputChange = (e) => {
  const { name, value } = e.target
  formData[name] = value
}

const handleVisitorContactChange = (e) => {
  const { name, value } = e.target
  visitorContact[name] = value
}

const handleFileChange = (e) => {
  if (e.target.files) {
    const files = Array.from(e.target.files)
    formData.referenceImages.push(...files)
    const newPreviews = files.map(file => URL.createObjectURL(file))
    previewUrls.value.push(...newPreviews)
  }
}

const removeImage = (index) => {
  formData.referenceImages.splice(index, 1)
  previewUrls.value.splice(index, 1)
}

const handleSubmit = async (e) => {
  e.preventDefault()

  if (!formData.description || !formData.budgetMin || !formData.deadline) {
    alert('请填写所有必填项。')
    return
  }

  if (props.userRole === 'visitor') {
    if (!visitorContact.name || !visitorContact.contact) {
      alert('游客身份请务必填写您的称呼和联系方式，以便匠人联系您。')
      return
    }
  }

  isSubmitting.value = true
  try {
    const requestData = {
      description: formData.description,
      budgetMin: Number(formData.budgetMin),
      budgetMax: Number(formData.budgetMax) || Number(formData.budgetMin),
      deadline: formData.deadline,
    }

    if (props.userRole === 'visitor') {
      await submitVisitorRequest({
        ...requestData,
        visitorInfo: { ...visitorContact },
      })
    } else {
      await submitCustomRequest(requestData)
    }

    emit('success')

    // 重置表单
    formData.description = ''
    formData.budgetMin = ''
    formData.budgetMax = ''
    formData.deadline = ''
    formData.referenceImages = []
    visitorContact.name = ''
    visitorContact.contact = ''
    previewUrls.value = []
    emit('close')
  } catch (error) {
    console.error('提交失败', error)
    alert(error.message || '提交定制需求失败，请重试。')
  } finally {
    isSubmitting.value = false
  }
}
</script>

<template>
  <div v-if="isOpen" class="fixed inset-0 z-50 flex items-center justify-center bg-black/50 backdrop-blur-sm p-4">
    <div class="bg-white rounded-xl shadow-2xl w-full max-w-2xl max-h-[90vh] overflow-y-auto transform transition-all animate-fade-in-up">

      <!-- 头部 -->
      <div class="sticky top-0 bg-white border-b border-gray-100 p-6 flex justify-between items-center z-10">
        <div>
          <h2 class="text-2xl font-serif font-bold text-gray-800">
            {{ userRole === 'visitor' ? '游客快速定制' : '定制需求' }}
          </h2>
          <p class="text-sm text-gray-500 mt-1">描述您心仪的手工艺品，我们将为您匹配合适的匠人。</p>
        </div>
        <button @click="emit('close')" class="text-gray-400 hover:text-gray-600 transition-colors">
          <svg class="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path></svg>
        </button>
      </div>

      <!-- 表单 -->
      <form @submit="handleSubmit" class="p-6 space-y-6">

        <!-- 游客联系方式 -->
        <div v-if="userRole === 'visitor'" class="bg-orange-50 p-4 rounded-lg border border-orange-100 space-y-4">
          <div class="flex items-center space-x-2 text-orange-800 font-medium text-sm mb-2">
            <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M13 16h-1v-4h-1m1-4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z"></path></svg>
            <span>您当前为游客身份，请填写联系方式</span>
          </div>
          <div class="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div>
              <label class="block text-sm font-medium text-gray-700 mb-2">您的称呼 <span class="text-red-500">*</span></label>
              <input type="text" name="name" :value="visitorContact.name" @input="handleVisitorContactChange" placeholder="例如：王先生" class="w-full px-4 py-2 rounded-lg border border-gray-200 focus:ring-2 focus:ring-artisan-500 outline-none bg-white" />
            </div>
            <div>
              <label class="block text-sm font-medium text-gray-700 mb-2">联系方式 <span class="text-red-500">*</span></label>
              <input type="text" name="contact" :value="visitorContact.contact" @input="handleVisitorContactChange" placeholder="手机号或微信号" class="w-full px-4 py-2 rounded-lg border border-gray-200 focus:ring-2 focus:ring-artisan-500 outline-none bg-white" />
            </div>
          </div>
        </div>

        <!-- 需求描述 -->
        <div>
          <label class="block text-sm font-medium text-gray-700 mb-2">需求描述 <span class="text-red-500">*</span></label>
          <textarea name="description" :value="formData.description" @input="handleInputChange" :rows="4" placeholder="例如：我需要一个手工制作的复古风格皮革手提包，能装下13寸笔记本电脑..." class="w-full px-4 py-3 rounded-lg border border-gray-200 focus:ring-2 focus:ring-artisan-500 focus:border-transparent transition-all outline-none resize-none bg-gray-50"></textarea>
        </div>

        <!-- 预算和日期 -->
        <div class="grid grid-cols-1 md:grid-cols-2 gap-6">
          <div>
            <label class="block text-sm font-medium text-gray-700 mb-2">预算范围 (元) <span class="text-red-500">*</span></label>
            <div class="flex items-center space-x-2">
              <input type="number" name="budgetMin" :value="formData.budgetMin" @input="handleInputChange" placeholder="最低" class="w-full px-4 py-2 rounded-lg border border-gray-200 focus:ring-2 focus:ring-artisan-500 outline-none" />
              <span class="text-gray-400">-</span>
              <input type="number" name="budgetMax" :value="formData.budgetMax" @input="handleInputChange" placeholder="最高" class="w-full px-4 py-2 rounded-lg border border-gray-200 focus:ring-2 focus:ring-artisan-500 outline-none" />
            </div>
          </div>
          <div>
            <label class="block text-sm font-medium text-gray-700 mb-2">期望交付日期 <span class="text-red-500">*</span></label>
            <input type="date" name="deadline" :value="formData.deadline" :min="todayDate" @input="handleInputChange" class="w-full px-4 py-2 rounded-lg border border-gray-200 focus:ring-2 focus:ring-artisan-500 outline-none text-gray-600" />
          </div>
        </div>

        <!-- 参考图片 -->
        <div>
          <label class="block text-sm font-medium text-gray-700 mb-2">参考图片</label>
          <div class="grid grid-cols-3 sm:grid-cols-4 gap-4 mt-2">
            <div v-for="(url, idx) in previewUrls" :key="idx" class="relative group aspect-square rounded-lg overflow-hidden border border-gray-200">
              <img :src="url" alt="Preview" class="w-full h-full object-cover" />
              <button type="button" @click="removeImage(idx)" class="absolute top-1 right-1 bg-red-500 text-white rounded-full p-1 opacity-0 group-hover:opacity-100 transition-opacity">
                <svg class="w-3 h-3" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path></svg>
              </button>
            </div>
            <button type="button" @click="fileInputRef?.click()" class="flex flex-col items-center justify-center aspect-square rounded-lg border-2 border-dashed border-gray-300 hover:border-artisan-500 hover:bg-artisan-50 transition-colors text-gray-400 hover:text-artisan-600">
              <svg class="w-8 h-8 mb-1" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 4v16m8-8H4"></path></svg>
              <span class="text-xs">添加照片</span>
            </button>
          </div>
          <input type="file" ref="fileInputRef" @change="handleFileChange" multiple accept="image/*" class="hidden" />
        </div>

        <!-- 操作按钮 -->
        <div class="flex justify-end pt-4 border-t border-gray-100">
          <button type="button" @click="emit('close')" class="px-6 py-2 rounded-lg text-gray-600 hover:bg-gray-100 transition-colors mr-3">取消</button>
          <button type="submit" :disabled="isSubmitting" :class="['px-8 py-2 rounded-lg text-white font-medium shadow-lg shadow-orange-500/20 transition-all transform hover:scale-105', isSubmitting ? 'bg-gray-400 cursor-not-allowed' : 'bg-gradient-to-r from-orange-500 to-amber-600 hover:from-orange-600 hover:to-amber-700']">
            {{ isSubmitting ? '提交中...' : userRole === 'visitor' ? '提交申请 (游客)' : '提交需求' }}
          </button>
        </div>
      </form>
    </div>
  </div>
</template>
