<script setup>
const props = defineProps({
  open: { type: Boolean, default: false },
  mode: { type: String, default: 'alert' },
  title: { type: String, default: '提示' },
  message: { type: String, default: '' },
  confirmText: { type: String, default: '确定' },
  cancelText: { type: String, default: '取消' },
  tone: { type: String, default: 'primary' },
})

const emit = defineEmits(['confirm', 'close'])

const toneClassMap = {
  primary: 'bg-artisan-500 hover:bg-artisan-600 text-white',
  danger: 'bg-red-500 hover:bg-red-600 text-white',
}

const handleOverlayClick = (event) => {
  if (event.target === event.currentTarget) {
    emit('close')
  }
}
</script>

<template>
  <div v-if="open" class="fixed inset-0 z-[110] flex items-center justify-center bg-black/50 p-4" @click="handleOverlayClick">
    <div class="w-full max-w-md rounded-2xl bg-white shadow-2xl animate-fade-in-up">
      <div class="border-b border-gray-100 px-6 py-4">
        <h3 class="text-lg font-bold text-gray-800">{{ title }}</h3>
      </div>

      <div class="px-6 py-5">
        <p class="whitespace-pre-wrap text-sm leading-6 text-gray-600">{{ message }}</p>
      </div>

      <div class="flex justify-end gap-3 border-t border-gray-100 px-6 py-4">
        <button
          v-if="mode === 'confirm'"
          @click="emit('close')"
          class="rounded-lg border border-gray-200 px-4 py-2 text-sm text-gray-600 hover:bg-gray-50"
        >
          {{ cancelText }}
        </button>
        <button
          @click="emit('confirm')"
          :class="['rounded-lg px-4 py-2 text-sm font-medium transition-colors', toneClassMap[tone] || toneClassMap.primary]"
        >
          {{ confirmText }}
        </button>
      </div>
    </div>
  </div>
</template>
