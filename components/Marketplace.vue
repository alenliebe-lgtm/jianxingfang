<script setup>
import { ref, watch, onMounted, computed } from 'vue'
import { getProducts, getPopularArtisans, getCategories } from '../services/apiService.js'
import { onAvatarError, onImageError } from '../services/imageFallback.js'

const props = defineProps({
  userRole: { type: String, default: 'consumer' },
})

const emit = defineEmits(['productClick', 'addToCart', 'customize'])

const products = ref([])
const artisans = ref([])
const loading = ref(true)
const category = ref('0')
const searchQuery = ref('')
const activeSort = ref('default')
const categoryList = ref([])

const isVisitor = computed(() => props.userRole === 'visitor')

// 加载分类列表
onMounted(async () => {
  try {
    const cats = await getCategories()
    categoryList.value = [{ id: 0, name: '全部' }, ...cats]
  } catch (error) {
    console.error('获取分类失败', error)
    categoryList.value = [{ id: 0, name: '全部' }]
  }
  loadData()
})

watch([category, searchQuery], () => { loadData() })

const loadData = async () => {
  loading.value = true
  try {
    const categoryParam = category.value !== '0' ? parseInt(category.value) : undefined
    const [prodsPage, arts] = await Promise.all([
      getProducts({ category: categoryParam, search: searchQuery.value || undefined }),
      getPopularArtisans()
    ])

    let sorted = [...(prodsPage.content || [])]
    if (activeSort.value === 'priceAsc') sorted.sort((a, b) => a.price - b.price)
    if (activeSort.value === 'priceDesc') sorted.sort((a, b) => b.price - a.price)
    if (activeSort.value === 'newest') sorted.sort((a, b) => b.createdAt - a.createdAt)

    products.value = sorted
    artisans.value = arts
  } catch (error) {
    console.error('加载数据失败', error)
  } finally {
    loading.value = false
  }
}

const handleSortChange = (sortType) => {
  activeSort.value = sortType
  let sorted = [...products.value]
  if (sortType === 'priceAsc') sorted.sort((a, b) => a.price - b.price)
  if (sortType === 'priceDesc') sorted.sort((a, b) => b.price - a.price)
  if (sortType === 'newest') sorted.sort((a, b) => b.createdAt - a.createdAt)
  products.value = sorted
}

const scrollToGrid = () => {
  document.getElementById('market-grid')?.scrollIntoView({ behavior: 'smooth' })
}

const clearFilters = () => {
  category.value = '0'
  searchQuery.value = ''
}

const heroContent = computed(() => isVisitor.value ? {
  title_1: '发现 • 连接 • 创造',
  title_2: '加入匠心坊，开启手作之旅',
  subtitle: '汇聚顶尖手工艺人，为您提供安全、透明的定制交易平台。',
  primaryBtn: '立即加入体验',
  secondaryBtn: '浏览精选作品'
} : {
  title_1: '独具匠心，',
  title_2: '为您定制专属温度',
  subtitle: '连接全球顶尖手工艺人，让每一个灵感都变为现实。',
  primaryBtn: '开始定制',
  secondaryBtn: '探索市集'
})
</script>

<template>
  <div class="space-y-12 animate-fade-in pb-20">

    <!-- Hero -->
    <div class="relative rounded-2xl overflow-hidden shadow-2xl h-96 group">
      <img
        :src="isVisitor
          ? 'https://images.unsplash.com/photo-1501004318641-b39e6451bec6?ixlib=rb-1.2.1&auto=format&fit=crop&w=1950&q=80'
          : 'https://images.unsplash.com/photo-1459411552884-841db9b3cc2a?ixlib=rb-1.2.1&auto=format&fit=crop&w=1950&q=80'
        "
        alt="Craft Hero"
        class="w-full h-full object-cover transition-transform duration-700 group-hover:scale-105"
      />
      <div class="absolute inset-0 bg-gradient-to-r from-gray-900/90 via-gray-900/50 to-transparent flex items-center p-8 sm:p-16">
        <div class="max-w-xl text-white space-y-6">
          <h1 class="text-4xl sm:text-5xl font-serif font-bold leading-tight">
            {{ heroContent.title_1 }}<br />{{ heroContent.title_2 }}
          </h1>
          <p class="text-gray-200 text-lg sm:text-xl font-light">{{ heroContent.subtitle }}</p>
          <div class="flex space-x-4 pt-4">
            <button @click="emit('customize')" class="bg-artisan-500 hover:bg-artisan-600 text-white px-8 py-3 rounded-full font-medium transition-all shadow-lg hover:shadow-orange-500/30 transform hover:-translate-y-1">
              {{ heroContent.primaryBtn }}
            </button>
            <button @click="scrollToGrid" class="bg-white/10 hover:bg-white/20 backdrop-blur-sm text-white border border-white/30 px-8 py-3 rounded-full font-medium transition-all">
              {{ heroContent.secondaryBtn }}
            </button>
          </div>
        </div>
      </div>
    </div>

    <!-- 游客专属：平台特色 -->
    <div v-if="isVisitor" class="grid grid-cols-1 md:grid-cols-3 gap-8 py-4">
      <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100 text-center hover:-translate-y-1 transition-transform">
        <div class="w-14 h-14 bg-orange-100 text-orange-600 rounded-full flex items-center justify-center mx-auto mb-4 text-2xl">🛡️</div>
        <h3 class="font-bold text-gray-800 text-lg mb-2">交易保障</h3>
        <p class="text-gray-500 text-sm">平台全程托管资金，确认收货后付款，保障您的每一笔定制交易。</p>
      </div>
      <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100 text-center hover:-translate-y-1 transition-transform">
        <div class="w-14 h-14 bg-blue-100 text-blue-600 rounded-full flex items-center justify-center mx-auto mb-4 text-2xl">✨</div>
        <h3 class="font-bold text-gray-800 text-lg mb-2">严选匠人</h3>
        <p class="text-gray-500 text-sm">每一位手工艺人都经过实名认证与作品审核，确保精湛技艺。</p>
      </div>
      <div class="bg-white p-6 rounded-xl shadow-sm border border-gray-100 text-center hover:-translate-y-1 transition-transform">
        <div class="w-14 h-14 bg-purple-100 text-purple-600 rounded-full flex items-center justify-center mx-auto mb-4 text-2xl">💬</div>
        <h3 class="font-bold text-gray-800 text-lg mb-2">直接沟通</h3>
        <p class="text-gray-500 text-sm">打破中间环节，直接与创作者对话，完美还原您的设计灵感。</p>
      </div>
    </div>

    <!-- 热门匠人 -->
    <div>
      <div class="flex justify-between items-end mb-6">
        <h2 class="text-2xl font-serif font-bold text-gray-800">
          热门匠人
          <span class="text-sm font-sans font-normal text-gray-500 ml-3">本周最受欢迎的手艺大师</span>
        </h2>
        <button class="text-artisan-600 text-sm font-medium hover:underline">查看全部 &rarr;</button>
      </div>
      <div class="grid grid-cols-2 md:grid-cols-4 gap-4">
        <div v-for="artisan in artisans" :key="artisan.id" class="bg-white p-4 rounded-xl shadow-sm hover:shadow-md transition-shadow border border-gray-100 flex items-center space-x-4 cursor-pointer group">
          <div class="relative">
            <img :src="artisan.avatar" @error="onAvatarError" class="w-14 h-14 rounded-full object-cover border-2 border-white shadow-sm group-hover:border-artisan-200 transition-colors" :alt="artisan.name" />
            <div class="absolute -bottom-1 -right-1 bg-yellow-400 text-white text-[10px] font-bold px-1.5 py-0.5 rounded-full border border-white">V</div>
          </div>
          <div class="flex-1 min-w-0">
            <h4 class="font-bold text-gray-800 truncate">{{ artisan.name }}</h4>
            <p class="text-xs text-gray-500 truncate mb-1">{{ artisan.title }}</p>
            <div class="flex flex-wrap gap-1">
              <span v-for="skill in artisan.skills.slice(0, 2)" :key="skill" class="text-[10px] bg-gray-100 text-gray-600 px-1.5 rounded">{{ skill }}</span>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 商品网格 -->
    <div id="market-grid" class="scroll-mt-24">
      <!-- 筛选栏 -->
      <div class="sticky top-20 z-30 bg-white/90 backdrop-blur-md rounded-xl shadow-sm border border-gray-200 p-4 mb-8">
        <div class="flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div class="flex space-x-2 overflow-x-auto pb-2 md:pb-0 scrollbar-hide">
            <button
              v-for="cat in categoryList"
              :key="cat.id"
              @click="category = cat.id.toString()"
              :class="['px-4 py-1.5 rounded-full text-sm font-medium whitespace-nowrap transition-colors', category === cat.id.toString() ? 'bg-gray-900 text-white shadow-lg' : 'bg-gray-100 text-gray-600 hover:bg-gray-200']"
            >
              {{ cat.name }}
            </button>
          </div>
          <div class="flex items-center space-x-4">
            <div class="relative group">
              <input
                type="text"
                placeholder="搜索作品、材质..."
                v-model="searchQuery"
                class="pl-9 pr-4 py-1.5 rounded-full bg-gray-50 border border-gray-200 focus:bg-white focus:ring-2 focus:ring-artisan-500 focus:border-transparent outline-none text-sm w-40 md:w-56 transition-all"
              />
              <svg class="w-4 h-4 text-gray-400 absolute left-3 top-2.5 group-focus-within:text-artisan-500" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"></path></svg>
            </div>
            <select :value="activeSort" @change="handleSortChange($event.target.value)" class="text-sm border-none bg-transparent font-medium text-gray-600 focus:ring-0 cursor-pointer">
              <option value="default">综合排序</option>
              <option value="newest">最新上架</option>
              <option value="priceAsc">价格: 低到高</option>
              <option value="priceDesc">价格: 高到低</option>
            </select>
          </div>
        </div>
      </div>

      <!-- 加载骨架 -->
      <div v-if="loading" class="grid grid-cols-2 md:grid-cols-4 gap-6">
        <div v-for="i in 4" :key="i" class="bg-gray-100 rounded-xl h-72 animate-pulse"></div>
      </div>
      <!-- 空数据 -->
      <div v-else-if="products.length === 0" class="text-center py-20 bg-white rounded-xl border border-dashed border-gray-200">
        <svg class="w-16 h-16 text-gray-300 mx-auto mb-4" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"></path></svg>
        <p class="text-gray-500">没有找到相关工艺品</p>
        <button @click="clearFilters" class="mt-2 text-artisan-600 text-sm hover:underline">清除筛选</button>
      </div>
      <!-- 商品列表 -->
      <div v-else class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-6">
        <div v-for="product in products" :key="product.id" class="bg-white rounded-xl shadow-sm hover:shadow-xl transition-all duration-300 border border-gray-100 overflow-hidden group flex flex-col h-full">
          <div class="h-64 overflow-hidden relative cursor-pointer" @click="emit('productClick', product)">
            <img :src="product.images[0]" @error="onImageError" class="w-full h-full object-cover group-hover:scale-105 transition-transform duration-700" :alt="product.name" />
            <div class="absolute inset-0 bg-black/0 group-hover:bg-black/10 transition-colors"></div>
            <span class="absolute top-3 left-3 bg-white/90 backdrop-blur text-gray-800 text-xs font-bold px-2 py-1 rounded shadow-sm">{{ product.category }}</span>
            <span v-if="product.stock < 5" class="absolute bottom-3 left-3 bg-red-500 text-white text-xs font-bold px-2 py-0.5 rounded">仅剩 {{ product.stock }} 件</span>
          </div>
          <div class="p-4 flex-1 flex flex-col">
            <div class="cursor-pointer" @click="emit('productClick', product)">
              <h3 class="text-lg font-bold text-gray-800 line-clamp-1 group-hover:text-artisan-600 transition-colors">{{ product.name }}</h3>
              <div class="flex items-center space-x-2 mt-1 mb-2">
                <img :src="product.artisanAvatar" @error="onAvatarError" class="w-5 h-5 rounded-full" />
                <span class="text-xs text-gray-500">{{ product.artisanName }}</span>
              </div>
            </div>
            <p class="text-sm text-gray-600 mb-4 line-clamp-2 flex-1">{{ product.description }}</p>
            <div class="flex justify-between items-center mt-auto pt-4 border-t border-gray-50">
              <div>
                <span class="text-xs text-gray-400 block">价格</span>
                <span class="text-artisan-600 font-bold text-lg">¥{{ product.price }}</span>
              </div>
              <button v-if="isVisitor" @click="emit('addToCart', product)" class="px-4 py-2 bg-gray-100 text-gray-600 text-xs rounded-full hover:bg-artisan-500 hover:text-white transition-colors" title="登录后购买">
                登录购买
              </button>
              <button v-else @click="emit('addToCart', product)" class="p-2.5 bg-gray-900 text-white rounded-full hover:bg-artisan-500 transition-colors shadow-lg hover:shadow-orange-500/30" title="加入购物车">
                <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 4v16m8-8H4"></path></svg>
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>
