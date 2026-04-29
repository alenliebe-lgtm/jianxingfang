<script setup>
import { computed, ref, watch } from 'vue'
import { onAvatarError, onImageError } from '../services/imageFallback.js'

const props = defineProps({
  product: { type: Object, required: true },
  userRole: { type: String, default: 'consumer' },
  isFavorite: { type: Boolean, default: false },
  isArtisanFollowed: { type: Boolean, default: false },
  artisanFollowerCount: { type: Number, default: 0 },
})

const emit = defineEmits(['back', 'addToCart', 'buyNow', 'customizeSimilar', 'viewArtisan', 'toggleFavorite', 'toggleArtisanFollow'])

const activeImage = ref('')
const isZoomed = ref(false)

watch(() => props.product, (product) => {
  activeImage.value = product?.images?.[0] || ''
  isZoomed.value = false
}, { immediate: true })

const isVisitor = computed(() => props.userRole === 'visitor')
const canFavorite = computed(() => props.userRole === 'consumer' || props.userRole === 'artisan')
const canFollowArtisan = computed(() => props.userRole === 'consumer' || props.userRole === 'artisan')
const reviewList = computed(() => props.product?.reviews || [])
const safeRating = computed(() => Number(props.product?.rating || 0))
const filledStars = computed(() => Math.round(safeRating.value))
const displayedFollowerCount = computed(() => Number(props.artisanFollowerCount || props.product?.artisanFollowerCount || 0))
</script>

<template>
  <div class="flex min-h-[80vh] flex-col overflow-hidden rounded-2xl bg-white shadow-xl md:flex-row">
    <div class="flex w-full flex-col bg-gray-50 p-6 md:w-3/5">
      <button @click="emit('back')" class="mb-4 flex items-center self-start text-gray-500 transition-colors hover:text-gray-800">
        <svg class="mr-1 h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M10 19l-7-7m0 0l7-7m-7 7h18"></path></svg>
        返回市集
      </button>

      <div
        :class="['relative flex-1 cursor-zoom-in overflow-hidden rounded-xl border border-gray-200 bg-white group', isZoomed ? 'fixed inset-0 z-50 m-0 rounded-none cursor-zoom-out' : '']"
        @click="isZoomed = !isZoomed"
      >
        <img :src="activeImage" @error="onImageError" :class="['h-full w-full transition-all', isZoomed ? 'object-contain bg-black' : 'object-cover']" :alt="product.name" />
        <div v-if="!isZoomed" class="absolute bottom-4 right-4 rounded bg-black/50 px-2 py-1 text-xs text-white opacity-0 backdrop-blur transition-opacity group-hover:opacity-100">
          点击放大
        </div>
      </div>

      <div class="scrollbar-hide mt-4 flex space-x-3 overflow-x-auto pb-2">
        <button
          v-for="(img, idx) in product.images"
          :key="idx"
          @click="activeImage = img"
          :class="['h-20 w-20 flex-shrink-0 overflow-hidden rounded-lg border-2 transition-all', activeImage === img ? 'scale-105 border-artisan-500 shadow-md' : 'border-transparent opacity-70 hover:opacity-100']"
        >
          <img :src="img" @error="onImageError" class="h-full w-full object-cover" :alt="`${product.name}-${idx}`" />
        </button>
      </div>
    </div>

    <div class="max-h-[90vh] w-full overflow-y-auto p-8 md:w-2/5">
      <div class="mb-3 flex flex-wrap items-center gap-2 text-sm text-gray-500">
        <span>{{ product.category }}</span>
        <span>·</span>
        <span>{{ product.style || '匠心原创' }}</span>
        <span v-if="product.stock < 5" class="font-bold text-red-500">· 仅剩 {{ product.stock }} 件</span>
      </div>

      <h1 class="mb-2 text-3xl font-serif font-bold text-gray-900">{{ product.name }}</h1>
      <div class="mb-6 flex items-center space-x-3">
        <div class="flex text-sm text-yellow-400">
          <span v-for="star in 5" :key="star">{{ star <= filledStars ? '★' : '☆' }}</span>
        </div>
        <span class="text-sm font-medium text-gray-700">{{ safeRating.toFixed(1) }}</span>
        <span class="cursor-pointer text-xs text-gray-400 underline">{{ product.reviewCount || 0 }} 条评价</span>
      </div>

      <div class="mb-6 border-b border-gray-100 pb-6">
        <div class="mb-4 flex items-end justify-between">
          <div class="text-3xl font-bold text-artisan-600">¥{{ Number(product.price || 0).toLocaleString() }}</div>
          <div class="flex space-x-2">
            <button
              @click="emit('toggleFavorite', product)"
              :disabled="!canFavorite"
              :class="[
                'rounded-full border p-2 transition-colors',
                props.isFavorite ? 'border-red-200 bg-red-50 text-red-500' : 'border-gray-200 text-gray-400',
                canFavorite ? 'hover:text-red-500' : 'cursor-not-allowed opacity-50'
              ]"
              :title="canFavorite ? (props.isFavorite ? '取消收藏' : '加入收藏') : '仅消费者可收藏'"
            >
              <svg class="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4.318 6.318a4.5 4.5 0 000 6.364L12 20.364l7.682-7.682a4.5 4.5 0 00-6.364-6.364L12 7.636l-1.318-1.318a4.5 4.5 0 00-6.364 0z"></path></svg>
            </button>
            <button class="rounded-full border border-gray-200 p-2 text-gray-400 transition-colors hover:text-blue-500">
              <svg class="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8.684 13.342C8.886 12.938 9 12.482 9 12c0-.482-.114-.938-.316-1.342m0 2.684a3 3 0 110-2.684m0 2.684l6.632 3.316m-6.632-6l6.632-3.316m0 0a3 3 0 105.367-2.684 3 3 0 00-5.367 2.684zm0 9.316a3 3 0 105.368 2.684 3 3 0 00-5.368-2.684z"></path></svg>
            </button>
          </div>
        </div>

        <div class="space-y-3">
          <button
            v-if="isVisitor"
            @click="emit('addToCart', product)"
            class="flex w-full items-center justify-center rounded-lg bg-gray-200 py-3.5 font-bold text-gray-600 transition-colors hover:bg-gray-300"
          >
            <svg class="mr-2 h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M11 16l-4-4m0 0l4-4m-4 4h14m-5 4v1a3 3 0 01-3 3H6a3 3 0 01-3-3V7a3 3 0 013-3h7a3 3 0 013 3v1"></path></svg>
            登录后购买
          </button>

          <div v-else class="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <button @click="emit('buyNow', product)" class="w-full rounded-lg bg-artisan-500 py-3.5 font-bold text-white shadow-lg transition-colors hover:bg-artisan-600">
              立即购买
            </button>
            <button @click="emit('addToCart', product)" class="w-full rounded-lg bg-gray-900 py-3.5 font-bold text-white shadow-lg transition-colors hover:bg-black">
              加入购物车
            </button>
          </div>

          <button @click="emit('customizeSimilar', product)" class="w-full rounded-lg border-2 border-artisan-500 py-3.5 font-bold text-artisan-600 transition-colors hover:bg-artisan-50">
            {{ isVisitor ? '快速定制咨询' : '定制同款（联系匠人）' }}
          </button>
        </div>
      </div>

      <div class="mb-8 flex items-center space-x-3 rounded-lg bg-gray-50 p-4">
        <img :src="product.artisanAvatar" @error="onAvatarError" class="h-12 w-12 rounded-full border border-white shadow-sm" :alt="product.artisanName" />
        <div class="flex-1">
          <div class="text-xs uppercase tracking-wider text-gray-500">创作者</div>
          <div class="font-bold text-gray-800">{{ product.artisanName }}</div>
          <div class="mt-0.5 text-xs text-gray-400">{{ displayedFollowerCount }} 人关注</div>
        </div>
        <button
          @click="emit('toggleArtisanFollow', product.artisanId)"
          :disabled="!canFollowArtisan"
          :class="[
            'rounded px-3 py-1.5 text-xs font-semibold transition-colors',
            props.isArtisanFollowed ? 'bg-artisan-50 text-artisan-700' : 'bg-gray-900 text-white hover:bg-black',
            canFollowArtisan ? '' : 'cursor-not-allowed opacity-50'
          ]"
        >
          {{ props.isArtisanFollowed ? '已关注' : '关注' }}
        </button>
        <button @click="emit('viewArtisan', product.artisanId)" class="rounded border border-gray-300 px-3 py-1.5 text-xs transition-colors hover:border-gray-400 hover:bg-white">
          查看主页
        </button>
      </div>

      <div class="space-y-6">
        <section>
          <h3 class="mb-2 font-bold text-gray-800">作品简介</h3>
          <p class="text-sm leading-relaxed text-gray-600">{{ product.description || '暂无简介' }}</p>
        </section>

        <section v-if="product.story">
          <h3 class="mb-2 flex items-center font-bold text-gray-800">
            <svg class="mr-2 h-4 w-4 text-artisan-500" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 6.253v13m0-13C10.832 5.477 9.246 5 7.5 5S4.168 5.477 3 6.253v13C4.168 18.477 5.754 18 7.5 18s3.332.477 4.5 1.253m0-13C13.168 5.477 14.754 5 16.5 5c1.747 0 3.332.477 4.5 1.253v13C19.832 18.477 18.247 18 16.5 18c-1.746 0-3.332.477-4.5 1.253"></path></svg>
            创作故事
          </h3>
          <div class="rounded-lg border-l-4 border-artisan-200 bg-orange-50/50 p-4 text-sm italic text-gray-700">
            {{ product.story }}
          </div>
        </section>

        <section>
          <h3 class="mb-2 font-bold text-gray-800">材质与工艺</h3>
          <div class="flex flex-wrap gap-2">
            <span v-for="material in product.material" :key="material" class="rounded bg-gray-100 px-2 py-1 text-xs text-gray-600">{{ material }}</span>
            <span v-if="!product.material || product.material.length === 0" class="rounded bg-gray-100 px-2 py-1 text-xs text-gray-500">以详情描述为准</span>
          </div>
        </section>

        <section>
          <h3 class="mb-2 font-bold text-gray-800">作品标签</h3>
          <div class="flex flex-wrap gap-2">
            <span v-for="tag in product.tags" :key="tag" class="rounded-full bg-artisan-50 px-2.5 py-1 text-xs text-artisan-700">{{ tag }}</span>
            <span v-if="!product.tags || product.tags.length === 0" class="rounded-full bg-gray-100 px-2.5 py-1 text-xs text-gray-500">暂无标签</span>
          </div>
        </section>

        <section>
          <div class="mb-3 flex items-center justify-between">
            <h3 class="font-bold text-gray-800">用户评价</h3>
            <span class="text-xs text-gray-400">共 {{ product.reviewCount || 0 }} 条</span>
          </div>

          <div v-if="reviewList.length === 0" class="rounded-xl border border-dashed border-gray-200 bg-gray-50 p-5 text-sm text-gray-500">
            暂无评价，首位下单用户的反馈会展示在这里。
          </div>

          <div v-else class="space-y-3">
            <article v-for="(review, index) in reviewList" :key="`${review.buyerName}-${index}`" class="rounded-xl border border-gray-100 bg-gray-50/70 p-4">
              <div class="flex items-center justify-between gap-3">
                <div>
                  <div class="font-medium text-gray-800">{{ review.buyerName }}</div>
                  <div class="mt-1 text-xs text-gray-400">{{ review.reviewedAt ? new Date(review.reviewedAt).toLocaleString() : '近期评价' }}</div>
                </div>
                <div class="text-sm text-yellow-400">
                  {{ '★'.repeat(review.rating || 0) }}<span class="text-gray-300">{{ '★'.repeat(5 - (review.rating || 0)) }}</span>
                </div>
              </div>
              <p class="mt-3 text-sm leading-6 text-gray-600">{{ review.content || '买家没有留下文字评价。' }}</p>
            </article>
          </div>
        </section>
      </div>
    </div>
  </div>
</template>
