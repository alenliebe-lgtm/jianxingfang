<script setup>
import { onMounted, ref } from 'vue'
import { getAiRecommendation } from '../services/apiService.js'
import { onAvatarError, onImageError } from '../services/imageFallback.js'

const emit = defineEmits(['productClick', 'selectArtisan'])

const requirement = ref('')
const result = ref(null)
const loading = ref(false)
const error = ref('')

const loadRecommendation = async () => {
  loading.value = true
  error.value = ''
  try {
    result.value = await getAiRecommendation(requirement.value)
  } catch (err) {
    error.value = err.message || '暂时无法获取推荐结果'
  } finally {
    loading.value = false
  }
}

const handleSubmit = async () => {
  await loadRecommendation()
}

onMounted(() => {
  loadRecommendation()
})
</script>

<template>
  <section class="overflow-hidden rounded-[1.5rem] border border-orange-100 bg-[linear-gradient(135deg,#fffaf5_0%,#ffffff_48%,#f8fafc_100%)] shadow-sm">
    <div class="grid items-start gap-5 p-5 lg:grid-cols-[0.9fr_1.1fr]">
      <div class="self-start">
        <div class="text-xs uppercase tracking-[0.2em] text-artisan-500">Smart Recommendation</div>
        <h2 class="mt-2 font-serif text-3xl font-bold text-gray-900">更懂你的推荐</h2>
        <p class="mt-3 text-sm leading-6 text-gray-500">
          我们会综合你的浏览记录、收藏偏好和下单行为，优先推荐更接近兴趣的作品；如果你补充一句需求描述，结果还会进一步收敛。
        </p>

        <div v-if="result?.behaviorSummary" class="mt-5 grid grid-cols-3 gap-3">
          <div class="rounded-2xl bg-white/90 p-4 shadow-sm ring-1 ring-orange-50">
            <div class="text-xs text-gray-400">浏览次数</div>
            <div class="mt-2 text-2xl font-bold text-gray-900">{{ result.behaviorSummary.viewedProducts || 0 }}</div>
          </div>
          <div class="rounded-2xl bg-white/90 p-4 shadow-sm ring-1 ring-orange-50">
            <div class="text-xs text-gray-400">收藏作品</div>
            <div class="mt-2 text-2xl font-bold text-gray-900">{{ result.behaviorSummary.favoriteProducts || 0 }}</div>
          </div>
          <div class="rounded-2xl bg-white/90 p-4 shadow-sm ring-1 ring-orange-50">
            <div class="text-xs text-gray-400">历史下单</div>
            <div class="mt-2 text-2xl font-bold text-gray-900">{{ result.behaviorSummary.orderedProducts || 0 }}</div>
          </div>
        </div>

        <div v-if="result?.behaviorSummary?.preferenceTags?.length" class="mt-4 flex flex-wrap gap-2">
          <span
            v-for="tag in result.behaviorSummary.preferenceTags"
            :key="tag"
            class="rounded-full bg-artisan-50 px-3 py-1 text-xs font-medium text-artisan-700"
          >
            {{ tag }}
          </span>
        </div>

        <div class="mt-4 rounded-2xl border border-gray-100 bg-white p-4 shadow-sm">
          <div class="text-sm font-medium text-gray-700">补充你的当前需求</div>
          <textarea
            v-model="requirement"
            rows="3"
            placeholder="例如：最近想找偏东方雅致的陶瓷花器，颜色更克制一些。"
            class="mt-3 w-full rounded-2xl border border-gray-200 bg-gray-50 px-4 py-3 text-sm leading-6 outline-none transition focus:border-transparent focus:bg-white focus:ring-2 focus:ring-artisan-500"
          ></textarea>
          <div class="mt-3 flex items-center justify-between gap-3">
            <p class="text-xs text-gray-400">不填写也可以，系统会先用你的行为记录生成推荐。</p>
            <button
              @click="handleSubmit"
              :disabled="loading"
              class="rounded-full bg-gray-900 px-5 py-2 text-sm font-medium text-white transition-colors hover:bg-artisan-600 disabled:cursor-wait disabled:opacity-60"
            >
              {{ loading ? '分析中...' : '刷新推荐' }}
            </button>
          </div>
        </div>
      </div>

      <div class="self-start">
        <div v-if="loading" class="flex h-full min-h-[18rem] items-center justify-center rounded-[1.5rem] border border-dashed border-gray-200 bg-white/70 text-sm text-gray-400">
          正在整理你的兴趣画像与推荐结果...
        </div>
        <div v-else class="space-y-3">
          <div class="rounded-[1.25rem] border border-white/70 bg-white/90 p-4 shadow-sm">
            <div class="flex items-start justify-between gap-4">
              <div>
                <div class="text-xs uppercase tracking-[0.18em] text-artisan-500">Recommendation Summary</div>
                <div class="mt-2 text-base font-semibold text-gray-900">{{ result?.summary || '还没有可展示的推荐总结。' }}</div>
              </div>
              <div class="rounded-full bg-artisan-50 px-3 py-1 text-xs font-medium text-artisan-700">
                行为驱动
              </div>
            </div>
          </div>

          <div v-if="error" class="rounded-2xl border border-red-100 bg-red-50 px-4 py-3 text-sm text-red-600">
            {{ error }}
          </div>

          <div class="rounded-[1.25rem] border border-gray-100 bg-white p-4 shadow-sm">
            <div class="flex items-center justify-between gap-3">
              <div>
                <div class="text-xs uppercase tracking-[0.18em] text-artisan-500">Top Products</div>
                <div class="mt-1 text-lg font-bold text-gray-900">推荐作品</div>
              </div>
              <div class="text-xs text-gray-400">优先展示更像你会下单的作品</div>
            </div>

            <div v-if="!result?.productRecommendations?.length" class="mt-3 rounded-xl border border-dashed border-gray-200 bg-gray-50 px-4 py-7 text-center text-sm text-gray-400">
              先浏览或收藏一些作品，推荐会越来越贴近你的偏好。
            </div>
            <div v-else class="mt-4 grid gap-3 md:grid-cols-2">
              <button
                v-for="product in result.productRecommendations"
                :key="product.productId"
                @click="emit('productClick', product)"
                class="group rounded-2xl border border-gray-100 bg-gray-50/80 p-3 text-left transition-all hover:-translate-y-0.5 hover:bg-white hover:shadow-md"
              >
                <div class="flex gap-3">
                  <img
                    :src="product.image"
                    @error="onImageError"
                    :alt="product.name"
                    class="h-20 w-20 rounded-2xl border border-white object-cover shadow-sm"
                  />
                  <div class="min-w-0 flex-1">
                    <div class="flex items-start justify-between gap-3">
                      <div class="line-clamp-2 font-semibold text-gray-900">{{ product.name }}</div>
                      <span class="rounded-full bg-artisan-50 px-2.5 py-1 text-[11px] font-medium text-artisan-700">
                        {{ product.matchScore }}%
                      </span>
                    </div>
                    <div class="mt-1 text-xs text-gray-500">{{ product.artisanName }} · {{ product.category }}</div>
                    <div class="mt-2 text-sm font-bold text-artisan-600">¥{{ Number(product.price || 0).toLocaleString() }}</div>
                    <div class="mt-2 line-clamp-2 text-xs leading-5 text-gray-500">{{ product.reason }}</div>
                  </div>
                </div>
              </button>
            </div>
          </div>

          <div class="rounded-[1.25rem] border border-gray-100 bg-white p-4 shadow-sm">
            <div class="flex items-center justify-between gap-3">
              <div>
                <div class="text-xs uppercase tracking-[0.18em] text-artisan-500">Top Artisans</div>
                <div class="mt-1 text-lg font-bold text-gray-900">推荐匠人</div>
              </div>
              <div class="text-xs text-gray-400">适合进一步沟通与定制</div>
            </div>

            <div v-if="!result?.recommendations?.length" class="mt-3 rounded-xl border border-dashed border-gray-200 bg-gray-50 px-4 py-7 text-center text-sm text-gray-400">
              暂时还没有明显偏好的匠人画像。
            </div>
            <div v-else class="mt-4 space-y-3">
              <div
                v-for="artisan in result.recommendations"
                :key="artisan.artisanId"
                class="rounded-2xl border border-gray-100 bg-gray-50/80 p-4"
              >
                <div class="flex items-start gap-3">
                  <img
                    :src="artisan.avatar || `https://ui-avatars.com/api/?name=${encodeURIComponent(artisan.artisanName)}&background=random`"
                    @error="onAvatarError"
                    :alt="artisan.artisanName"
                    class="h-12 w-12 rounded-full border border-white object-cover shadow-sm"
                  />
                  <div class="min-w-0 flex-1">
                    <div class="flex items-center justify-between gap-3">
                      <div class="font-semibold text-gray-900">{{ artisan.artisanName }}</div>
                      <span class="rounded-full bg-gray-900 px-2.5 py-1 text-[11px] font-medium text-white">{{ artisan.matchScore }}%</span>
                    </div>
                    <div class="mt-1 text-xs text-gray-500">{{ artisan.productCount }} 件作品 · 累计成交 {{ artisan.totalSales }}</div>
                    <div class="mt-2 text-sm leading-6 text-gray-600">{{ artisan.reason }}</div>
                    <div v-if="artisan.productNames?.length" class="mt-2 flex flex-wrap gap-2">
                      <span
                        v-for="name in artisan.productNames"
                        :key="`${artisan.artisanId}-${name}`"
                        class="rounded-full bg-white px-2.5 py-1 text-[11px] text-gray-500 shadow-sm ring-1 ring-gray-100"
                      >
                        {{ name }}
                      </span>
                    </div>
                  </div>
                </div>
                <div class="mt-4 flex justify-end">
                  <button
                    @click="emit('selectArtisan', { id: artisan.artisanId, name: artisan.artisanName, avatar: artisan.avatar })"
                    class="rounded-full border border-artisan-200 bg-white px-4 py-2 text-sm font-medium text-artisan-700 transition-colors hover:bg-artisan-50"
                  >
                    查看这位匠人
                  </button>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </section>
</template>
