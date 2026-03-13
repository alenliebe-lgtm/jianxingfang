<script setup>
import { ref } from 'vue'
import { onAvatarError, onImageError } from '../services/imageFallback.js'

const props = defineProps({
  product: { type: Object, required: true },
  userRole: { type: String, default: 'consumer' },
})

const emit = defineEmits(['back', 'addToCart', 'customizeSimilar', 'viewArtisan'])

const activeImage = ref(props.product.images[0])
const isZoomed = ref(false)
</script>

<template>
  <div class="bg-white rounded-2xl shadow-xl overflow-hidden animate-fade-in min-h-[80vh] flex flex-col md:flex-row">
    <!-- 左侧：图片区 -->
    <div class="w-full md:w-3/5 bg-gray-50 p-6 flex flex-col">
      <button @click="emit('back')" class="self-start mb-4 flex items-center text-gray-500 hover:text-gray-800 transition-colors">
        <svg class="w-5 h-5 mr-1" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M10 19l-7-7m0 0l7-7m-7 7h18"></path></svg>
        返回市集
      </button>
      <div
        :class="['flex-1 relative rounded-xl overflow-hidden cursor-zoom-in group border border-gray-200 bg-white', isZoomed ? 'fixed inset-0 z-50 m-0 rounded-none cursor-zoom-out' : '']"
        @click="isZoomed = !isZoomed"
      >
        <img :src="activeImage" @error="onImageError" :class="['w-full h-full transition-all', isZoomed ? 'object-contain bg-black' : 'object-cover']" :alt="product.name" />
        <div v-if="!isZoomed" class="absolute bottom-4 right-4 bg-black/50 text-white text-xs px-2 py-1 rounded backdrop-blur opacity-0 group-hover:opacity-100 transition-opacity">点击放大</div>
      </div>
      <div class="flex mt-4 space-x-3 overflow-x-auto pb-2 scrollbar-hide">
        <button
          v-for="(img, idx) in product.images"
          :key="idx"
          @click="activeImage = img"
          :class="['w-20 h-20 flex-shrink-0 rounded-lg overflow-hidden border-2 transition-all', activeImage === img ? 'border-artisan-500 shadow-md scale-105' : 'border-transparent opacity-70 hover:opacity-100']"
        >
          <img :src="img" @error="onImageError" class="w-full h-full object-cover" />
        </button>
      </div>
    </div>

    <!-- 右侧：信息区 -->
    <div class="w-full md:w-2/5 p-8 overflow-y-auto max-h-[90vh]">
      <div class="flex items-center space-x-2 text-sm text-gray-500 mb-3">
        <span>{{ product.category }}</span>
        <span>•</span>
        <span>{{ product.style }}</span>
        <span v-if="product.stock < 5" class="text-red-500 font-bold">• 仅剩 {{ product.stock }} 件</span>
      </div>

      <h1 class="text-3xl font-serif font-bold text-gray-900 mb-2">{{ product.name }}</h1>
      <div class="flex items-center space-x-2 mb-6">
        <div class="flex text-yellow-400 text-sm">
          {{ '★'.repeat(Math.round(product.rating)) }}<span class="text-gray-300">{{ '★'.repeat(5 - Math.round(product.rating)) }}</span>
        </div>
        <span class="text-xs text-gray-400 underline cursor-pointer">{{ product.reviewCount }} 条评价</span>
      </div>

      <div class="border-b border-gray-100 pb-6 mb-6">
        <div class="flex justify-between items-end mb-4">
          <div class="text-3xl font-bold text-artisan-600">¥{{ product.price.toLocaleString() }}</div>
          <div class="flex space-x-2">
            <button class="p-2 text-gray-400 hover:text-red-500 border border-gray-200 rounded-full">
              <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4.318 6.318a4.5 4.5 0 000 6.364L12 20.364l7.682-7.682a4.5 4.5 0 00-6.364-6.364L12 7.636l-1.318-1.318a4.5 4.5 0 00-6.364 0z"></path></svg>
            </button>
            <button class="p-2 text-gray-400 hover:text-blue-500 border border-gray-200 rounded-full">
              <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8.684 13.342C8.886 12.938 9 12.482 9 12c0-.482-.114-.938-.316-1.342m0 2.684a3 3 0 110-2.684m0 2.684l6.632 3.316m-6.632-6l6.632-3.316m0 0a3 3 0 105.367-2.684 3 3 0 00-5.367 2.684zm0 9.316a3 3 0 105.368 2.684 3 3 0 00-5.368-2.684z"></path></svg>
            </button>
          </div>
        </div>
        <div class="space-y-3">
          <button v-if="userRole === 'visitor'" @click="emit('addToCart', product)" class="w-full bg-gray-200 text-gray-600 py-3.5 rounded-lg font-bold hover:bg-gray-300 transition-colors shadow-sm flex items-center justify-center">
            <svg class="w-5 h-5 mr-2" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M11 16l-4-4m0 0l4-4m-4 4h14m-5 4v1a3 3 0 01-3 3H6a3 3 0 01-3-3V7a3 3 0 013-3h7a3 3 0 013 3v1"></path></svg>
            登录后购买
          </button>
          <button v-else @click="emit('addToCart', product)" class="w-full bg-gray-900 text-white py-3.5 rounded-lg font-bold hover:bg-black transition-colors shadow-lg">
            加入购物车
          </button>
          <button @click="emit('customizeSimilar', product)" class="w-full border-2 border-artisan-500 text-artisan-600 py-3.5 rounded-lg font-bold hover:bg-artisan-50 transition-colors">
            {{ userRole === 'visitor' ? '快速定制咨询' : '定制同款 (联系匠人)' }}
          </button>
        </div>
      </div>

      <!-- 匠人信息 -->
      <div class="flex items-center space-x-3 p-4 bg-gray-50 rounded-lg mb-8">
        <img :src="product.artisanAvatar" @error="onAvatarError" class="w-12 h-12 rounded-full border border-white shadow-sm" />
        <div class="flex-1">
          <div class="text-xs text-gray-500 uppercase tracking-wider">创作者</div>
          <div class="font-bold text-gray-800">{{ product.artisanName }}</div>
        </div>
        <button @click="emit('viewArtisan', product.artisanId)" class="text-xs border border-gray-300 px-3 py-1.5 rounded hover:bg-white hover:border-gray-400 transition-colors">
          查看主页
        </button>
      </div>

      <!-- 详情 -->
      <div class="space-y-6">
        <div>
          <h3 class="font-bold text-gray-800 mb-2">作品简介</h3>
          <p class="text-gray-600 text-sm leading-relaxed">{{ product.description }}</p>
        </div>
        <div v-if="product.story">
          <h3 class="font-bold text-gray-800 mb-2 flex items-center">
            <svg class="w-4 h-4 mr-2 text-artisan-500" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 6.253v13m0-13C10.832 5.477 9.246 5 7.5 5S4.168 5.477 3 6.253v13C4.168 18.477 5.754 18 7.5 18s3.332.477 4.5 1.253m0-13C13.168 5.477 14.754 5 16.5 5c1.747 0 3.332.477 4.5 1.253v13C19.832 18.477 18.247 18 16.5 18c-1.746 0-3.332.477-4.5 1.253"></path></svg>
            创作背后的故事
          </h3>
          <div class="bg-orange-50/50 p-4 rounded-lg text-sm text-gray-700 italic border-l-4 border-artisan-200">
            "{{ product.story }}"
          </div>
        </div>
        <div>
          <h3 class="font-bold text-gray-800 mb-2">材质与工艺</h3>
          <div class="flex flex-wrap gap-2">
            <span v-for="m in product.material" :key="m" class="bg-gray-100 text-gray-600 px-2 py-1 rounded text-xs">{{ m }}</span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>
