<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import {
  getCategories,
  getCommunityPosts,
  getPopularArtisans,
  getProductFilters,
  getProducts,
  getAdContentsByCode,
} from '../services/apiService.js'
import { onAvatarError, onImageError } from '../services/imageFallback.js'
import AiRecommendCard from './AiRecommendCard.vue'

const props = defineProps({
  userRole: { type: String, default: 'consumer' },
  artisanFilter: { type: Object, default: null },
  followedArtisanIds: { type: Array, default: () => [] },
})

const emit = defineEmits(['productClick', 'addToCart', 'customize', 'clearArtisanFilter', 'viewArtisanCommunity', 'viewArtisanCatalog', 'toggleArtisanFollow'])

const products = ref([])
const artisans = ref([])
const artisanCommunityPosts = ref([])
const loading = ref(true)
const currentPage = ref(0)
const pageSize = ref(12)
const totalProducts = ref(0)
const totalPages = ref(0)

// 轮播图广告
const bannerAds = ref([])
const currentBannerIndex = ref(0)
let bannerInterval = null
const category = ref('0')
const searchQuery = ref('')
const activeSort = ref('default')
const categoryList = ref([])
const filterOptions = ref({ materials: [], styles: [], tags: [] })
const selectedMaterial = ref('')
const selectedStyle = ref('')
const selectedTag = ref('')
const selectedPriceRange = ref('')

const isVisitor = computed(() => props.userRole === 'visitor')
const canFollowArtisan = computed(() => props.userRole === 'consumer' || props.userRole === 'artisan')
const hasPinnedArtisanFilter = computed(() => Boolean(props.artisanFilter?.id))
const pinnedArtisanName = computed(() => props.artisanFilter?.name || '该匠人')
const pinnedArtisanMeta = computed(() =>
  artisans.value.find((item) => String(item.id) === String(props.artisanFilter?.id || '')) || null,
)

const artisanPortfolioStats = computed(() => {
  if (!hasPinnedArtisanFilter.value) {
    return {
      productCount: 0,
      averageRating: 0,
      totalSales: 0,
      totalReviews: 0,
    }
  }

  const productCount = totalProducts.value || products.value.length
  const totalSales = products.value.reduce((sum, product) => sum + Number(product.salesCount || 0), 0)
  const totalReviews = products.value.reduce((sum, product) => sum + Number(product.reviewCount || 0), 0)
  const ratingScore = products.value.reduce((sum, product) => {
    const reviewCount = Number(product.reviewCount || 0)
    const rating = Number(product.rating || 0)
    return sum + (reviewCount > 0 ? rating * reviewCount : rating)
  }, 0)
  const ratingDivisor = totalReviews > 0 ? totalReviews : productCount || 1
  const averageRating = productCount > 0 ? ratingScore / ratingDivisor : 0

  return {
    productCount,
    averageRating,
    totalSales,
    totalReviews,
  }
})

const artisanProfileTags = computed(() => {
  if (!hasPinnedArtisanFilter.value) return []

  const tags = new Set()
  products.value.forEach((product) => {
    if (product.category) tags.add(product.category)
    if (product.style) tags.add(product.style)
    ;(product.tags || []).slice(0, 2).forEach((tag) => tags.add(tag))
  })
  return [...tags].slice(0, 6)
})

const artisanProfileSummary = computed(() => {
  if (!hasPinnedArtisanFilter.value) return ''

  const segments = []
  if (pinnedArtisanMeta.value?.title) {
    segments.push(pinnedArtisanMeta.value.title)
  } else {
    segments.push('认证手工艺人')
  }

  if (artisanPortfolioStats.value.totalSales > 0) {
    segments.push(`累计成交 ${artisanPortfolioStats.value.totalSales} 单`)
  } else if (artisanPortfolioStats.value.totalReviews > 0) {
    segments.push(`累计获得 ${artisanPortfolioStats.value.totalReviews} 条评价`)
  } else {
    segments.push('支持一对一定制沟通')
  }

  return segments.join(' · ')
})

const latestCommunityPosts = computed(() => artisanCommunityPosts.value.slice(0, 2))
const canPrevPage = computed(() => currentPage.value > 0)
const canNextPage = computed(() => currentPage.value + 1 < totalPages.value)
const isFollowingArtisan = (artisanId) => props.followedArtisanIds.map((id) => String(id)).includes(String(artisanId))
const paginationPages = computed(() => {
  const total = totalPages.value
  if (total <= 1) return []

  const page = currentPage.value
  const start = Math.max(0, Math.min(page - 2, total - 5))
  const end = Math.min(total, start + 5)
  return Array.from({ length: end - start }, (_, index) => start + index)
})
const productRangeStart = computed(() => totalProducts.value === 0 ? 0 : currentPage.value * pageSize.value + 1)
const productRangeEnd = computed(() => Math.min((currentPage.value + 1) * pageSize.value, totalProducts.value))

const priceRangeOptions = [
  { value: '', label: '全部价格' },
  { value: '0-300', label: '300 元以内' },
  { value: '300-800', label: '300 - 800 元' },
  { value: '800-1500', label: '800 - 1500 元' },
  { value: '1500+', label: '1500 元以上' },
]

// 默认 hero 内容（当没有广告时使用）
const defaultHeroContent = computed(() => (isVisitor.value
  ? {
    title1: '发现手作温度',
    title2: '连接真实匠人创作',
    subtitle: '汇聚优质手工艺人，为你提供安全、透明、可沟通的定制与交易体验。',
    primaryBtn: '立即开始体验',
    secondaryBtn: '浏览精选作品',
    imageUrl: 'https://images.unsplash.com/photo-1501004318641-b39e6451bec6?ixlib=rb-1.2.1&auto=format&fit=crop&w=1950&q=80',
  }
  : {
    title1: '独具匠心',
    title2: '为你定制专属作品',
    subtitle: '连接优秀手工艺人，让每一个灵感都能被认真打磨并真正落地。',
    primaryBtn: '开始定制',
    secondaryBtn: '探索市集',
    imageUrl: 'https://images.unsplash.com/photo-1459411552884-841db9b3cc2a?ixlib=rb-1.2.1&auto=format&fit=crop&w=1950&q=80',
  }))

// 当前显示的 banner 内容
const currentBanner = computed(() => {
  if (bannerAds.value.length === 0) {
    return defaultHeroContent.value
  }
  const ad = bannerAds.value[currentBannerIndex.value]
  if (!ad) return defaultHeroContent.value
  return {
    title1: ad.title,
    title2: '',
    subtitle: '',
    primaryBtn: '了解更多',
    secondaryBtn: '浏览精选作品',
    imageUrl: ad.imageUrl,
    linkUrl: ad.linkUrl,
    linkType: ad.linkType,
    linkTarget: ad.linkTarget,
  }
})

const parsePriceRange = () => {
  if (!selectedPriceRange.value) {
    return { minPrice: undefined, maxPrice: undefined }
  }
  if (selectedPriceRange.value.endsWith('+')) {
    return { minPrice: Number(selectedPriceRange.value.replace('+', '')), maxPrice: undefined }
  }
  const [min, max] = selectedPriceRange.value.split('-').map(Number)
  return { minPrice: Number.isFinite(min) ? min : undefined, maxPrice: Number.isFinite(max) ? max : undefined }
}

const loadData = async () => {
  loading.value = true
  try {
    const categoryParam = category.value !== '0' ? Number.parseInt(category.value, 10) : undefined
    const { minPrice, maxPrice } = parsePriceRange()
    const [prodsPage, arts] = await Promise.all([
      getProducts({
        artisanId: props.artisanFilter?.id || undefined,
        category: categoryParam,
        search: searchQuery.value || undefined,
        minPrice,
        maxPrice,
        material: selectedMaterial.value || undefined,
        style: selectedStyle.value || undefined,
        tag: selectedTag.value || undefined,
        page: currentPage.value,
        size: pageSize.value,
      }),
      getPopularArtisans(),
    ])

    const sorted = [...(prodsPage.content || [])]
    if (activeSort.value === 'priceAsc') sorted.sort((a, b) => Number(a.price) - Number(b.price))
    if (activeSort.value === 'priceDesc') sorted.sort((a, b) => Number(b.price) - Number(a.price))
    if (activeSort.value === 'rating') sorted.sort((a, b) => (b.rating || 0) - (a.rating || 0))
    if (activeSort.value === 'newest') sorted.sort((a, b) => (b.createdAt || 0) - (a.createdAt || 0))

    products.value = sorted
    totalProducts.value = Number(prodsPage.totalElements ?? sorted.length)
    totalPages.value = Number(prodsPage.totalPages ?? 1)
    if (totalPages.value > 0 && currentPage.value >= totalPages.value) {
      currentPage.value = totalPages.value - 1
      await loadData()
      return
    }
    artisans.value = arts || []
  } catch (error) {
    console.error('加载商城数据失败', error)
    products.value = []
    totalProducts.value = 0
    totalPages.value = 0
  } finally {
    loading.value = false
  }
}

const loadArtisanCommunityPosts = async () => {
  if (!props.artisanFilter?.id) {
    artisanCommunityPosts.value = []
    return
  }

  try {
    artisanCommunityPosts.value = await getCommunityPosts({ artisanId: props.artisanFilter.id })
  } catch (error) {
    console.error('加载匠人社区内容失败', error)
    artisanCommunityPosts.value = []
  }
}

const loadFilters = async () => {
  try {
    const [cats, filters] = await Promise.all([getCategories(), getProductFilters()])
    categoryList.value = [{ id: 0, name: '全部' }, ...(cats || [])]
    filterOptions.value = filters || { materials: [], styles: [], tags: [] }
  } catch (error) {
    console.error('获取筛选项失败', error)
    categoryList.value = [{ id: 0, name: '全部' }]
    filterOptions.value = { materials: [], styles: [], tags: [] }
  }
}

onMounted(async () => {
  await loadFilters()
  await Promise.all([loadData(), loadArtisanCommunityPosts(), loadBannerAds()])
  startBannerAutoPlay()
})

onUnmounted(() => {
  stopBannerAutoPlay()
})

watch([category, searchQuery, selectedMaterial, selectedStyle, selectedTag, selectedPriceRange], () => {
  currentPage.value = 0
  loadData()
})

watch(() => props.artisanFilter?.id, () => {
  currentPage.value = 0
  loadData()
  loadArtisanCommunityPosts()
})

const handleSortChange = (sortType) => {
  activeSort.value = sortType
  currentPage.value = 0
  loadData()
}

const goToPage = (page) => {
  if (page < 0 || page >= totalPages.value || page === currentPage.value || loading.value) return
  currentPage.value = page
  loadData()
  document.getElementById('market-grid')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

const goPrevPage = () => {
  if (canPrevPage.value) goToPage(currentPage.value - 1)
}

const goNextPage = () => {
  if (canNextPage.value) goToPage(currentPage.value + 1)
}

const scrollToGrid = () => {
  document.getElementById('market-grid')?.scrollIntoView({ behavior: 'smooth' })
}

const clearFilters = () => {
  category.value = '0'
  searchQuery.value = ''
  selectedMaterial.value = ''
  selectedStyle.value = ''
  selectedTag.value = ''
  selectedPriceRange.value = ''
  activeSort.value = 'default'
  currentPage.value = 0
}

const hasActiveFilter = computed(() => Boolean(
  category.value !== '0'
  || searchQuery.value
  || selectedMaterial.value
  || selectedStyle.value
  || selectedTag.value
  || selectedPriceRange.value,
))

// 加载轮播图广告
const loadBannerAds = async () => {
  try {
    const ads = await getAdContentsByCode('HOME_BANNER')
    bannerAds.value = ads || []
  } catch (error) {
    console.error('加载轮播图广告失败', error)
    bannerAds.value = []
  }
}

// 轮播图自动播放
const startBannerAutoPlay = () => {
  if (bannerAds.value.length <= 1) return
  stopBannerAutoPlay()
  bannerInterval = setInterval(() => {
    nextBanner()
  }, 5000)
}

const stopBannerAutoPlay = () => {
  if (bannerInterval) {
    clearInterval(bannerInterval)
    bannerInterval = null
  }
}

const nextBanner = () => {
  if (bannerAds.value.length === 0) return
  currentBannerIndex.value = (currentBannerIndex.value + 1) % bannerAds.value.length
}

const prevBanner = () => {
  if (bannerAds.value.length === 0) return
  currentBannerIndex.value = (currentBannerIndex.value - 1 + bannerAds.value.length) % bannerAds.value.length
}

const goToBanner = (index) => {
  currentBannerIndex.value = index
  // 重置自动播放计时器
  startBannerAutoPlay()
}

// 点击广告
const handleBannerClick = () => {
  const banner = currentBanner.value
  if (!banner?.linkUrl) return
  
  // 根据链接类型处理跳转
  if (banner.linkType === 'product' && banner.linkTarget) {
    emit('productClick', { id: banner.linkTarget })
  } else if (banner.linkType === 'artisan' && banner.linkTarget) {
    emit('viewArtisanCatalog', { id: banner.linkTarget })
  } else if (banner.linkUrl) {
    window.open(banner.linkUrl, '_blank')
  }
}
</script>

<template>
  <div class="space-y-8 animate-fade-in pb-20">
    <!-- 轮播图广告区域 -->
    <div class="group relative h-96 overflow-hidden rounded-2xl shadow-2xl">
      <!-- 图片背景 -->
      <transition name="fade" mode="out-in">
        <img
          :key="currentBanner.imageUrl"
          :src="currentBanner.imageUrl"
          :alt="currentBanner.title1"
          class="h-full w-full object-cover transition-transform duration-700 group-hover:scale-105"
          @error="onImageError"
        />
      </transition>
      
      <!-- 遮罩和内容 -->
      <div class="absolute inset-0 flex items-center bg-gradient-to-r from-gray-900/90 via-gray-900/50 to-transparent p-8 sm:p-16">
        <div class="max-w-xl space-y-6 text-white">
          <h1 class="font-serif text-4xl font-bold leading-tight sm:text-5xl">
            {{ currentBanner.title1 }}<br v-if="currentBanner.title2" />{{ currentBanner.title2 }}
          </h1>
          <p v-if="currentBanner.subtitle" class="text-lg font-light text-gray-200 sm:text-xl">{{ currentBanner.subtitle }}</p>
          <div class="flex space-x-4 pt-4">
            <button 
              @click="currentBanner.linkUrl ? handleBannerClick() : emit('customize')" 
              class="transform rounded-full bg-artisan-500 px-8 py-3 font-medium text-white shadow-lg transition-all hover:-translate-y-1 hover:bg-artisan-600 hover:shadow-orange-500/30"
            >
              {{ currentBanner.primaryBtn }}
            </button>
            <button @click="scrollToGrid" class="rounded-full border border-white/30 bg-white/10 px-8 py-3 font-medium text-white backdrop-blur-sm transition-all hover:bg-white/20">
              {{ currentBanner.secondaryBtn }}
            </button>
          </div>
        </div>
      </div>
      
      <!-- 轮播指示器 -->
      <div 
        v-if="bannerAds.length > 1" 
        class="absolute bottom-6 left-1/2 -translate-x-1/2 flex items-center gap-2"
      >
        <button
          v-for="(ad, index) in bannerAds"
          :key="ad.id"
          @click="goToBanner(index)"
          :class="[
            'h-2 rounded-full transition-all duration-300',
            index === currentBannerIndex ? 'w-8 bg-white' : 'w-2 bg-white/50 hover:bg-white/70'
          ]"
        />
      </div>
      
      <!-- 左右切换按钮 -->
      <button
        v-if="bannerAds.length > 1"
        @click="prevBanner"
        class="absolute left-4 top-1/2 -translate-y-1/2 h-10 w-10 rounded-full bg-black/30 text-white flex items-center justify-center opacity-0 group-hover:opacity-100 transition-opacity hover:bg-black/50"
      >
        <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 19l-7-7 7-7" /></svg>
      </button>
      <button
        v-if="bannerAds.length > 1"
        @click="nextBanner"
        class="absolute right-4 top-1/2 -translate-y-1/2 h-10 w-10 rounded-full bg-black/30 text-white flex items-center justify-center opacity-0 group-hover:opacity-100 transition-opacity hover:bg-black/50"
      >
        <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 5l7 7-7 7" /></svg>
      </button>
    </div>

    <div v-if="isVisitor" class="grid grid-cols-1 gap-8 py-4 md:grid-cols-3">
      <div class="rounded-xl border border-gray-100 bg-white p-6 text-center shadow-sm transition-transform hover:-translate-y-1">
        <div class="mx-auto mb-4 flex h-14 w-14 items-center justify-center rounded-full bg-orange-100 text-2xl text-orange-600">保</div>
        <h3 class="mb-2 text-lg font-bold text-gray-800">交易保障</h3>
        <p class="text-sm text-gray-500">平台托管交易流程，确认收货后再结算，让每一次定制与购买都更安心。</p>
      </div>
      <div class="rounded-xl border border-gray-100 bg-white p-6 text-center shadow-sm transition-transform hover:-translate-y-1">
        <div class="mx-auto mb-4 flex h-14 w-14 items-center justify-center rounded-full bg-blue-100 text-2xl text-blue-600">匠</div>
        <h3 class="mb-2 text-lg font-bold text-gray-800">严选匠人</h3>
        <p class="text-sm text-gray-500">每位手工艺人都经过实名与作品审核，确保创作能力与服务质量都经得起检验。</p>
      </div>
      <div class="rounded-xl border border-gray-100 bg-white p-6 text-center shadow-sm transition-transform hover:-translate-y-1">
        <div class="mx-auto mb-4 flex h-14 w-14 items-center justify-center rounded-full bg-emerald-100 text-2xl text-emerald-600">聊</div>
        <h3 class="mb-2 text-lg font-bold text-gray-800">直接沟通</h3>
        <p class="text-sm text-gray-500">与创作者直接交流，把材质、尺寸、风格诉求准确传递给对方。</p>
      </div>
    </div>

    <AiRecommendCard
      v-if="props.userRole === 'consumer' || props.userRole === 'artisan'"
      @product-click="emit('productClick', $event)"
      @select-artisan="emit('viewArtisanCatalog', $event)"
    />

    <div>
      <div class="mb-6 flex items-end justify-between">
        <h2 class="font-serif text-2xl font-bold text-gray-800">
          热门匠人
          <span class="ml-3 font-sans text-sm font-normal text-gray-500">本周最受欢迎的手艺创作者</span>
        </h2>
        <button class="text-sm font-medium text-artisan-600 hover:underline">查看全部 &rarr;</button>
      </div>
      <div class="grid grid-cols-2 gap-4 md:grid-cols-4">
        <article
          v-for="artisan in artisans"
          :key="artisan.id"
          class="group overflow-hidden rounded-2xl border border-gray-100 bg-white shadow-sm transition-all hover:-translate-y-1 hover:shadow-md"
        >
          <button
            @click="emit('viewArtisanCatalog', artisan)"
            class="flex w-full items-center space-x-4 p-4 text-left"
          >
            <div class="relative">
              <img :src="artisan.avatar" @error="onAvatarError" class="h-14 w-14 rounded-full border-2 border-white object-cover shadow-sm transition-colors group-hover:border-artisan-200" :alt="artisan.name" />
              <div class="absolute -bottom-1 -right-1 rounded-full border border-white bg-yellow-400 px-1.5 py-0.5 text-[10px] font-bold text-white">V</div>
            </div>
            <div class="min-w-0 flex-1">
              <div class="flex items-center justify-between gap-2">
                <h4 class="truncate font-bold text-gray-800">{{ artisan.name }}</h4>
                <span class="text-[10px] font-medium text-artisan-500">查看作品</span>
              </div>
              <p class="mb-1 mt-1 truncate text-xs text-gray-500">{{ artisan.title }}</p>
              <div class="flex flex-wrap gap-1">
                <span v-for="skill in artisan.skills.slice(0, 2)" :key="skill" class="rounded bg-gray-100 px-1.5 text-[10px] text-gray-600">{{ skill }}</span>
              </div>
              <div class="mt-2 text-[11px] text-gray-400">
                {{ artisan.followerCount || 0 }} 位关注者
              </div>
            </div>
          </button>

          <div class="flex items-center justify-between border-t border-gray-100 bg-gray-50/80 px-4 py-3">
            <span class="text-[11px] text-gray-400">从作品和内容两条线认识这位匠人</span>
            <div class="flex items-center gap-2">
              <button
                v-if="canFollowArtisan"
                @click="emit('toggleArtisanFollow', artisan.id)"
                class="rounded-full border border-gray-200 bg-white px-3 py-1.5 text-xs font-medium text-gray-700 transition-colors hover:border-artisan-300 hover:text-artisan-700"
              >
                {{ isFollowingArtisan(artisan.id) ? '已关注' : '关注' }}
              </button>
              <button
                @click="emit('viewArtisanCommunity', artisan)"
                class="rounded-full border border-artisan-200 bg-white px-3 py-1.5 text-xs font-medium text-artisan-700 transition-colors hover:bg-artisan-50"
              >
                看社区
              </button>
            </div>
          </div>
        </article>
      </div>
    </div>

    <div id="market-grid" class="scroll-mt-24">
      <div
        v-if="hasPinnedArtisanFilter"
        class="mb-6 overflow-hidden rounded-[2rem] border border-orange-100 bg-[linear-gradient(135deg,#fff7ed_0%,#ffffff_45%,#f8fafc_100%)] shadow-sm"
      >
        <div class="grid gap-6 p-6 lg:grid-cols-[1.2fr_0.8fr] lg:items-center">
          <div class="flex items-start gap-4">
            <img
              v-if="props.artisanFilter?.avatar"
              :src="props.artisanFilter.avatar"
              @error="onAvatarError"
              :alt="pinnedArtisanName"
              class="h-16 w-16 rounded-3xl border border-white object-cover shadow-sm"
            />
            <div class="min-w-0">
              <div class="text-xs uppercase tracking-[0.18em] text-artisan-500">Artisan Showcase</div>
              <div class="mt-1 text-2xl font-bold text-gray-900">正在查看 {{ pinnedArtisanName }} 的全部商品</div>
              <div class="mt-2 text-sm text-gray-500">
                {{ artisanProfileSummary }}
              </div>
              <div
                v-if="pinnedArtisanMeta?.skills?.length || artisanProfileTags.length"
                class="mt-4 flex flex-wrap gap-2"
              >
                <span
                  v-for="skill in (pinnedArtisanMeta?.skills || []).slice(0, 3)"
                  :key="`skill-${skill}`"
                  class="rounded-full bg-white px-3 py-1 text-xs font-medium text-gray-600 shadow-sm ring-1 ring-gray-100"
                >
                  {{ skill }}
                </span>
                <span
                  v-for="tag in artisanProfileTags"
                  :key="`profile-tag-${tag}`"
                  class="rounded-full bg-artisan-50 px-3 py-1 text-xs font-medium text-artisan-700"
                >
                  {{ tag }}
                </span>
              </div>
            </div>
          </div>

          <div class="grid grid-cols-3 gap-3">
            <div class="rounded-2xl border border-white bg-white/90 p-4 text-center shadow-sm">
              <div class="text-xs uppercase tracking-[0.16em] text-gray-400">作品数</div>
              <div class="mt-2 text-2xl font-bold text-gray-900">{{ artisanPortfolioStats.productCount }}</div>
              <div class="mt-1 text-[11px] text-gray-400">当前筛选结果</div>
            </div>
            <div class="rounded-2xl border border-white bg-white/90 p-4 text-center shadow-sm">
              <div class="text-xs uppercase tracking-[0.16em] text-gray-400">平均评分</div>
              <div class="mt-2 text-2xl font-bold text-gray-900">{{ artisanPortfolioStats.averageRating.toFixed(1) }}</div>
              <div class="mt-1 text-[11px] text-gray-400">{{ artisanPortfolioStats.totalReviews }} 条评价</div>
            </div>
            <div class="rounded-2xl border border-white bg-white/90 p-4 text-center shadow-sm">
              <div class="text-xs uppercase tracking-[0.16em] text-gray-400">接单数</div>
              <div class="mt-2 text-2xl font-bold text-gray-900">{{ artisanPortfolioStats.totalSales }}</div>
              <div class="mt-1 text-[11px] text-gray-400">累计成交热度</div>
            </div>
          </div>
        </div>

        <div class="flex flex-col gap-3 border-t border-orange-100/70 bg-white/70 px-6 py-4 md:flex-row md:items-center md:justify-between">
          <div class="flex-1">
            <div class="text-sm text-gray-500">
              当前筛选会继续基于这位匠人的作品细分，你可以挑作品，也可以顺着他的社区内容继续了解创作过程。
            </div>
            <div class="mt-4 rounded-2xl border border-gray-100 bg-white p-4 shadow-sm">
              <div class="flex flex-col gap-3 md:flex-row md:items-center md:justify-between">
                <div>
                  <div class="text-xs uppercase tracking-[0.18em] text-artisan-500">Recent Community</div>
                  <div class="mt-1 text-lg font-bold text-gray-900">最近社区内容</div>
                </div>
                <button
                  @click="emit('viewArtisanCommunity', props.artisanFilter)"
                  class="inline-flex items-center justify-center rounded-full border border-artisan-200 bg-artisan-50 px-4 py-2 text-sm font-medium text-artisan-700 transition-colors hover:bg-artisan-100"
                >
                  进入社区查看
                </button>
              </div>

              <div v-if="latestCommunityPosts.length === 0" class="mt-4 rounded-xl border border-dashed border-gray-200 bg-gray-50 px-4 py-8 text-center text-sm text-gray-400">
                这位匠人暂时还没有公开社区内容。
              </div>
              <div v-else class="mt-4 grid gap-3 md:grid-cols-2">
                <button
                  v-for="post in latestCommunityPosts"
                  :key="`market-community-${post.id}`"
                  @click="emit('viewArtisanCommunity', props.artisanFilter)"
                  class="rounded-2xl border border-gray-100 bg-gray-50/80 p-4 text-left transition-colors hover:bg-artisan-50"
                >
                  <div class="flex items-center justify-between gap-3">
                    <span class="rounded-full bg-white px-2.5 py-1 text-[11px] font-medium text-gray-600 shadow-sm">
                      {{ post.type === 'dynamic' ? '动态' : post.type === 'article' ? '文章' : '教程' }}
                    </span>
                    <span class="text-xs text-gray-400">{{ post.createdAt ? new Date(post.createdAt).toLocaleDateString() : '' }}</span>
                  </div>
                  <div class="mt-3 line-clamp-2 text-sm font-semibold text-gray-800">
                    {{ post.title || post.content }}
                  </div>
                  <div class="mt-2 line-clamp-2 text-xs leading-5 text-gray-500">
                    {{ post.content }}
                  </div>
                </button>
              </div>
            </div>
          </div>
          <button
            @click="emit('clearArtisanFilter')"
            class="inline-flex items-center justify-center rounded-full border border-gray-200 bg-white px-5 py-2 text-sm font-medium text-gray-600 transition-colors hover:border-artisan-300 hover:text-artisan-700"
          >
            返回全部市集
          </button>
        </div>
      </div>

      <div class="sticky top-20 z-30 mb-8 rounded-xl border border-gray-200 bg-white/90 p-4 shadow-sm backdrop-blur-md">
        <div class="flex flex-col gap-4">
          <div class="scrollbar-hide flex space-x-2 overflow-x-auto pb-2">
            <button
              v-for="cat in categoryList"
              :key="cat.id"
              @click="category = cat.id.toString()"
              :class="['whitespace-nowrap rounded-full px-4 py-1.5 text-sm font-medium transition-colors', category === cat.id.toString() ? 'bg-gray-900 text-white shadow-lg' : 'bg-gray-100 text-gray-600 hover:bg-gray-200']"
            >
              {{ cat.name }}
            </button>
          </div>

          <div class="grid grid-cols-1 gap-3 lg:grid-cols-[minmax(0,1.2fr)_repeat(4,minmax(0,0.8fr))_auto]">
            <div class="group relative">
              <input
                v-model="searchQuery"
                type="text"
                placeholder="搜索作品、材质、风格或匠人"
                class="w-full rounded-full border border-gray-200 bg-gray-50 py-2 pl-10 pr-4 text-sm outline-none transition-all focus:border-transparent focus:bg-white focus:ring-2 focus:ring-artisan-500"
              />
              <svg class="absolute left-3 top-2.5 h-4 w-4 text-gray-400 group-focus-within:text-artisan-500" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"></path></svg>
            </div>

            <select v-model="selectedMaterial" class="rounded-full border border-gray-200 bg-gray-50 px-4 py-2 text-sm text-gray-600 outline-none focus:border-transparent focus:ring-2 focus:ring-artisan-500">
              <option value="">全部材质</option>
              <option v-for="material in filterOptions.materials" :key="material" :value="material">{{ material }}</option>
            </select>

            <select v-model="selectedStyle" class="rounded-full border border-gray-200 bg-gray-50 px-4 py-2 text-sm text-gray-600 outline-none focus:border-transparent focus:ring-2 focus:ring-artisan-500">
              <option value="">全部风格</option>
              <option v-for="style in filterOptions.styles" :key="style" :value="style">{{ style }}</option>
            </select>

            <select v-model="selectedTag" class="rounded-full border border-gray-200 bg-gray-50 px-4 py-2 text-sm text-gray-600 outline-none focus:border-transparent focus:ring-2 focus:ring-artisan-500">
              <option value="">全部标签</option>
              <option v-for="tag in filterOptions.tags" :key="tag" :value="tag">{{ tag }}</option>
            </select>

            <select v-model="selectedPriceRange" class="rounded-full border border-gray-200 bg-gray-50 px-4 py-2 text-sm text-gray-600 outline-none focus:border-transparent focus:ring-2 focus:ring-artisan-500">
              <option v-for="option in priceRangeOptions" :key="option.value || 'all'" :value="option.value">{{ option.label }}</option>
            </select>

            <select :value="activeSort" @change="handleSortChange($event.target.value)" class="rounded-full border border-gray-200 bg-gray-50 px-4 py-2 text-sm text-gray-600 outline-none focus:border-transparent focus:ring-2 focus:ring-artisan-500">
              <option value="default">综合排序</option>
              <option value="newest">最新上架</option>
              <option value="rating">评分优先</option>
              <option value="priceAsc">价格：低到高</option>
              <option value="priceDesc">价格：高到低</option>
            </select>

            <button v-if="hasActiveFilter" @click="clearFilters" class="rounded-full border border-gray-200 px-4 py-2 text-sm text-gray-500 transition-colors hover:border-artisan-300 hover:text-artisan-600">
              清空
            </button>
          </div>
        </div>
      </div>

      <div class="mb-4 flex flex-col gap-2 text-sm text-gray-500 sm:flex-row sm:items-center sm:justify-between">
        <div>
          共 {{ totalProducts }} 件作品
          <span v-if="totalProducts > 0">，当前显示 {{ productRangeStart }}-{{ productRangeEnd }}</span>
        </div>
        <div v-if="totalPages > 1" class="text-xs text-gray-400">
          第 {{ currentPage + 1 }} / {{ totalPages }} 页
        </div>
      </div>

      <div v-if="loading" class="grid grid-cols-2 gap-6 md:grid-cols-4">
        <div v-for="i in 4" :key="i" class="h-72 animate-pulse rounded-xl bg-gray-100"></div>
      </div>

      <div v-else-if="products.length === 0" class="rounded-xl border border-dashed border-gray-200 bg-white py-20 text-center">
        <svg class="mx-auto mb-4 h-16 w-16 text-gray-300" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"></path></svg>
        <p class="text-gray-500">没有找到符合条件的工艺品</p>
        <button @click="clearFilters" class="mt-2 text-sm text-artisan-600 hover:underline">清除筛选</button>
      </div>

      <div v-else class="grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-4">
        <div v-for="product in products" :key="product.id" class="group flex h-full flex-col overflow-hidden rounded-xl border border-gray-100 bg-white shadow-sm transition-all duration-300 hover:-translate-y-1 hover:shadow-xl">
          <div class="relative h-64 cursor-pointer overflow-hidden" @click="emit('productClick', product)">
            <img :src="product.images[0]" @error="onImageError" class="h-full w-full object-cover transition-transform duration-700 group-hover:scale-105" :alt="product.name" />
            <div class="absolute inset-0 bg-black/0 transition-colors group-hover:bg-black/10"></div>
            <span class="absolute left-3 top-3 rounded bg-white/90 px-2 py-1 text-xs font-bold text-gray-800 shadow-sm backdrop-blur">{{ product.category }}</span>
            <span v-if="product.stock < 5" class="absolute bottom-3 left-3 rounded bg-red-500 px-2 py-0.5 text-xs font-bold text-white">仅剩 {{ product.stock }} 件</span>
          </div>
          <div class="flex flex-1 flex-col p-4">
            <div class="cursor-pointer" @click="emit('productClick', product)">
              <h3 class="line-clamp-1 text-lg font-bold text-gray-800 transition-colors group-hover:text-artisan-600">{{ product.name }}</h3>
              <div class="mb-2 mt-1 flex items-center space-x-2">
                <img :src="product.artisanAvatar" @error="onAvatarError" class="h-5 w-5 rounded-full" alt="匠人头像" />
                <span class="text-xs text-gray-500">{{ product.artisanName }}</span>
              </div>
            </div>
            <p class="mb-3 line-clamp-2 text-sm text-gray-600">{{ product.description }}</p>
            <div class="mb-4 flex flex-wrap gap-2">
              <span v-for="tag in (product.tags || []).slice(0, 2)" :key="`${product.id}-${tag}`" class="rounded-full bg-gray-100 px-2 py-1 text-[11px] text-gray-600">{{ tag }}</span>
              <span v-if="product.style" class="rounded-full bg-orange-50 px-2 py-1 text-[11px] text-artisan-700">{{ product.style }}</span>
            </div>
            <div class="mt-auto flex items-center justify-between border-t border-gray-50 pt-4">
              <div>
                <span class="block text-xs text-gray-400">价格</span>
                <span class="text-lg font-bold text-artisan-600">¥{{ Number(product.price || 0).toLocaleString() }}</span>
                <div class="mt-1 text-xs text-gray-500">{{ (product.rating || 0).toFixed(1) }} 分 · {{ product.reviewCount || 0 }} 条评价</div>
              </div>
              <button
                v-if="isVisitor"
                @click="emit('addToCart', product)"
                class="rounded-full bg-gray-100 px-4 py-2 text-xs text-gray-600 transition-colors hover:bg-artisan-500 hover:text-white"
                title="登录后购买"
              >
                登录购买
              </button>
              <button
                v-else
                @click="emit('addToCart', product)"
                class="rounded-full bg-gray-900 p-2.5 text-white shadow-lg transition-colors hover:bg-artisan-500 hover:shadow-orange-500/30"
                title="加入购物车"
              >
                <svg class="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 4v16m8-8H4"></path></svg>
              </button>
            </div>
          </div>
        </div>
      </div>

      <div v-if="!loading && totalPages > 1" class="mt-8 flex flex-col items-center justify-between gap-4 rounded-2xl border border-gray-100 bg-white px-4 py-4 shadow-sm sm:flex-row">
        <div class="text-sm text-gray-500">
          共 {{ totalProducts }} 件作品，当前第 {{ currentPage + 1 }} 页
        </div>
        <div class="flex items-center gap-2">
          <button
            @click="goPrevPage"
            :disabled="!canPrevPage"
            class="rounded-full border border-gray-200 px-4 py-2 text-sm text-gray-600 transition-colors hover:border-artisan-300 hover:text-artisan-600 disabled:cursor-not-allowed disabled:opacity-40"
          >
            上一页
          </button>
          <button
            v-for="page in paginationPages"
            :key="page"
            @click="goToPage(page)"
            :class="[
              'h-9 min-w-9 rounded-full px-3 text-sm font-medium transition-colors',
              page === currentPage ? 'bg-gray-900 text-white shadow-sm' : 'border border-gray-200 text-gray-600 hover:border-artisan-300 hover:text-artisan-600'
            ]"
          >
            {{ page + 1 }}
          </button>
          <button
            @click="goNextPage"
            :disabled="!canNextPage"
            class="rounded-full border border-gray-200 px-4 py-2 text-sm text-gray-600 transition-colors hover:border-artisan-300 hover:text-artisan-600 disabled:cursor-not-allowed disabled:opacity-40"
          >
            下一页
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.5s ease;
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}
</style>
