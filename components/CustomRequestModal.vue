<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { submitCustomRequest, submitVisitorRequest } from '../services/apiService.js'

const props = defineProps({
  isOpen: { type: Boolean, default: false },
  userRole: { type: String, default: 'consumer' },
  preferredArtisan: { type: Object, default: null },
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
  contact: '',
})

const isSubmitting = ref(false)
const previewUrls = ref([])
const fileInputRef = ref(null)
const submitError = ref('')
const todayDate = new Date().toISOString().split('T')[0]

const isVisitor = computed(() => props.userRole === 'visitor')
const hasPreferredArtisan = computed(() => Boolean(props.preferredArtisan?.id))
const preferredArtisanName = computed(() => props.preferredArtisan?.name || '该匠人')

const modalTitle = computed(() => {
  if (isVisitor.value) return '游客快速定制'
  return '提交定制需求'
})

const subtitle = computed(() => {
  if (hasPreferredArtisan.value) {
    return `这次需求会优先发送给 ${preferredArtisanName.value}，后续可直接在消息中心继续沟通。`
  }
  return '描述你的想法、预算和交付时间，平台会为你匹配合适的匠人。'
})

const descriptionPlaceholder = computed(() => {
  if (hasPreferredArtisan.value) {
    return `例如：我想和匠人「${preferredArtisanName.value}」沟通一件可定制作品，材质希望更轻一些，颜色改成暖白色。`
  }
  return '例如：我想定制一件复古风格的手工皮具，希望可以刻字，并适配 13 寸笔记本电脑。'
})

const resetForm = () => {
  formData.description = ''
  formData.budgetMin = ''
  formData.budgetMax = ''
  formData.deadline = ''
  formData.referenceImages = []
  visitorContact.name = ''
  visitorContact.contact = ''
  previewUrls.value.forEach((url) => URL.revokeObjectURL(url))
  previewUrls.value = []
  submitError.value = ''
}

const closeModal = () => {
  if (isSubmitting.value) return
  emit('close')
}

const prefillDescriptionForArtisan = () => {
  if (!props.isOpen || !hasPreferredArtisan.value || formData.description.trim()) return
  formData.description = `我想与匠人「${preferredArtisanName.value}」沟通定制需求：\n`
}

watch(() => props.isOpen, (isOpen) => {
  if (isOpen) {
    submitError.value = ''
    prefillDescriptionForArtisan()
    return
  }
  resetForm()
})

watch(() => props.preferredArtisan?.id, () => {
  prefillDescriptionForArtisan()
})

const handleInputChange = (event) => {
  const { name, value } = event.target
  formData[name] = value
}

const handleVisitorContactChange = (event) => {
  const { name, value } = event.target
  visitorContact[name] = value
}

const handleFileChange = (event) => {
  const files = Array.from(event.target.files || [])
  if (files.length === 0) return

  formData.referenceImages.push(...files)
  previewUrls.value.push(...files.map((file) => URL.createObjectURL(file)))
  event.target.value = ''
}

const removeImage = (index) => {
  const targetUrl = previewUrls.value[index]
  if (targetUrl) {
    URL.revokeObjectURL(targetUrl)
  }
  formData.referenceImages.splice(index, 1)
  previewUrls.value.splice(index, 1)
}

const handleSubmit = async (event) => {
  event.preventDefault()
  submitError.value = ''

  if (!formData.description.trim() || !formData.budgetMin || !formData.deadline) {
    submitError.value = '请填写完整的需求描述、预算下限和期望交付日期。'
    return
  }

  if (isVisitor.value && (!visitorContact.name.trim() || !visitorContact.contact.trim())) {
    submitError.value = '游客提交需求时，请填写称呼和联系方式，方便匠人联系你。'
    return
  }

  isSubmitting.value = true
  try {
    const requestData = {
      description: formData.description.trim(),
      budgetMin: Number(formData.budgetMin),
      budgetMax: Number(formData.budgetMax) || Number(formData.budgetMin),
      deadline: formData.deadline,
      preferredArtisanId: hasPreferredArtisan.value ? props.preferredArtisan.id : undefined,
      preferredArtisanName: hasPreferredArtisan.value ? preferredArtisanName.value : undefined,
    }
    let result = null

    if (isVisitor.value) {
      result = await submitVisitorRequest({
        ...requestData,
        visitorInfo: {
          name: visitorContact.name.trim(),
          contact: visitorContact.contact.trim(),
        },
      })
    } else {
      result = await submitCustomRequest(requestData)
    }

    const requestId = typeof result === 'object' && result !== null ? result.id : result
    const assignedArtisan = result?.assignedArtisan

    emit('success', {
      requestId,
      preferredArtisan: hasPreferredArtisan.value ? props.preferredArtisan : null,
      assignedArtisan,
    })
    emit('close')
    resetForm()
  } catch (error) {
    console.error('提交定制需求失败', error)
    submitError.value = error.message || '提交定制需求失败，请稍后重试。'
  } finally {
    isSubmitting.value = false
  }
}
</script>

<template>
  <div v-if="isOpen" class="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-sm">
    <div class="w-full max-w-2xl overflow-hidden rounded-2xl bg-white shadow-2xl animate-fade-in-up">
      <div class="sticky top-0 z-10 flex items-start justify-between border-b border-gray-100 bg-white px-6 py-5">
        <div>
          <h2 class="text-2xl font-serif font-bold text-gray-800">{{ modalTitle }}</h2>
          <p class="mt-1 max-w-xl text-sm text-gray-500">{{ subtitle }}</p>
        </div>
        <button @click="closeModal" class="rounded-full p-2 text-gray-400 transition-colors hover:bg-gray-100 hover:text-gray-600">
          <svg class="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path></svg>
        </button>
      </div>

      <form @submit="handleSubmit" class="max-h-[80vh] space-y-6 overflow-y-auto px-6 py-6">
        <div v-if="hasPreferredArtisan" class="rounded-2xl border border-artisan-100 bg-artisan-50/60 p-4">
          <div class="text-xs uppercase tracking-[0.18em] text-artisan-500">Preferred Artisan</div>
          <div class="mt-2 flex items-center gap-3">
            <img
              v-if="preferredArtisan?.avatar"
              :src="preferredArtisan.avatar"
              :alt="preferredArtisanName"
              class="h-12 w-12 rounded-2xl border border-white object-cover shadow-sm"
            />
            <div>
              <div class="font-semibold text-gray-800">{{ preferredArtisanName }}</div>
              <div class="mt-1 text-sm text-gray-500">提交后会直接进入这位匠人的定制沟通链路。</div>
            </div>
          </div>
        </div>

        <div v-if="isVisitor" class="space-y-4 rounded-2xl border border-orange-100 bg-orange-50 p-4">
          <div class="flex items-center gap-2 text-sm font-medium text-orange-800">
            <svg class="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M13 16h-1v-4h-1m1-4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z"></path></svg>
            <span>当前为游客模式，请留下称呼和联系方式。</span>
          </div>
          <div class="grid gap-4 md:grid-cols-2">
            <div>
              <label class="mb-2 block text-sm font-medium text-gray-700">你的称呼 <span class="text-red-500">*</span></label>
              <input type="text" name="name" :value="visitorContact.name" @input="handleVisitorContactChange" placeholder="例如：王女士" class="w-full rounded-xl border border-gray-200 bg-white px-4 py-2.5 outline-none transition focus:border-transparent focus:ring-2 focus:ring-artisan-500" />
            </div>
            <div>
              <label class="mb-2 block text-sm font-medium text-gray-700">联系方式 <span class="text-red-500">*</span></label>
              <input type="text" name="contact" :value="visitorContact.contact" @input="handleVisitorContactChange" placeholder="手机号或微信号" class="w-full rounded-xl border border-gray-200 bg-white px-4 py-2.5 outline-none transition focus:border-transparent focus:ring-2 focus:ring-artisan-500" />
            </div>
          </div>
        </div>

        <div>
          <label class="mb-2 block text-sm font-medium text-gray-700">需求描述 <span class="text-red-500">*</span></label>
          <textarea
            name="description"
            :value="formData.description"
            @input="handleInputChange"
            rows="5"
            :placeholder="descriptionPlaceholder"
            class="w-full rounded-2xl border border-gray-200 bg-gray-50 px-4 py-3 text-sm leading-7 outline-none transition focus:border-transparent focus:bg-white focus:ring-2 focus:ring-artisan-500"
          ></textarea>
        </div>

        <div class="grid gap-6 md:grid-cols-2">
          <div>
            <label class="mb-2 block text-sm font-medium text-gray-700">预算区间（元） <span class="text-red-500">*</span></label>
            <div class="flex items-center gap-2">
              <input type="number" name="budgetMin" :value="formData.budgetMin" @input="handleInputChange" placeholder="最低预算" class="w-full rounded-xl border border-gray-200 px-4 py-2.5 outline-none transition focus:border-transparent focus:ring-2 focus:ring-artisan-500" />
              <span class="text-gray-400">-</span>
              <input type="number" name="budgetMax" :value="formData.budgetMax" @input="handleInputChange" placeholder="最高预算（可选）" class="w-full rounded-xl border border-gray-200 px-4 py-2.5 outline-none transition focus:border-transparent focus:ring-2 focus:ring-artisan-500" />
            </div>
          </div>
          <div>
            <label class="mb-2 block text-sm font-medium text-gray-700">期望交付日期 <span class="text-red-500">*</span></label>
            <input type="date" name="deadline" :value="formData.deadline" :min="todayDate" @input="handleInputChange" class="w-full rounded-xl border border-gray-200 px-4 py-2.5 text-gray-600 outline-none transition focus:border-transparent focus:ring-2 focus:ring-artisan-500" />
          </div>
        </div>

        <div>
          <div class="mb-2 flex items-center justify-between">
            <label class="block text-sm font-medium text-gray-700">参考图片</label>
            <span class="text-xs text-gray-400">用于辅助描述需求，不上传也可以提交</span>
          </div>
          <div class="grid grid-cols-3 gap-4 sm:grid-cols-4">
            <div v-for="(url, idx) in previewUrls" :key="`${url}-${idx}`" class="group relative aspect-square overflow-hidden rounded-xl border border-gray-200">
              <img :src="url" alt="参考图预览" class="h-full w-full object-cover" />
              <button type="button" @click="removeImage(idx)" class="absolute right-2 top-2 rounded-full bg-black/65 p-1 text-white opacity-0 transition-opacity group-hover:opacity-100">
                <svg class="h-3.5 w-3.5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path></svg>
              </button>
            </div>
            <button type="button" @click="fileInputRef?.click()" class="flex aspect-square flex-col items-center justify-center rounded-xl border-2 border-dashed border-gray-300 text-gray-400 transition-colors hover:border-artisan-400 hover:bg-artisan-50 hover:text-artisan-600">
              <svg class="mb-1 h-8 w-8" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 4v16m8-8H4"></path></svg>
              <span class="text-xs">添加图片</span>
            </button>
          </div>
          <input ref="fileInputRef" type="file" multiple accept="image/*" class="hidden" @change="handleFileChange" />
        </div>

        <div v-if="submitError" class="rounded-xl border border-red-100 bg-red-50 px-4 py-3 text-sm text-red-600">
          {{ submitError }}
        </div>

        <div class="flex justify-end gap-3 border-t border-gray-100 pt-4">
          <button type="button" @click="closeModal" class="rounded-xl px-5 py-2.5 text-sm font-medium text-gray-500 transition-colors hover:bg-gray-100 hover:text-gray-700">
            取消
          </button>
          <button
            type="submit"
            :disabled="isSubmitting"
            :class="['rounded-xl px-6 py-2.5 text-sm font-medium text-white transition-all', isSubmitting ? 'cursor-not-allowed bg-gray-400' : 'bg-gray-900 hover:bg-artisan-600']"
          >
            {{ isSubmitting ? '提交中...' : (isVisitor ? '提交游客需求' : '提交需求') }}
          </button>
        </div>
      </form>
    </div>
  </div>
</template>
