<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { getCommunityPosts, getProducts, togglePostLike } from '../services/apiService.js'
import { onAvatarError, onImageError } from '../services/imageFallback.js'

const props = defineProps({
  artisanFocus: { type: Object, default: null },
})

const emit = defineEmits(['productClick', 'viewArtisanCatalog', 'startCustomRequest', 'clearArtisanFocus', 'showNotification'])

const posts = ref([])
const loading = ref(true)
const searchQuery = ref('')
const activeType = ref('all')
const selectedPost = ref(null)
const activeImage = ref('')
const artisanShowcase = ref(null)
const artisanShowcaseLoading = ref(false)
const showArtisanProfile = ref(false)

const typeOptions = [
  { value: 'all', label: '全部内容' },
  { value: 'dynamic', label: '动态' },
  { value: 'article', label: '文章' },
  { value: 'course', label: '教程' },
]

const typeLabelMap = {
  dynamic: '动态',
  article: '文章',
  course: '教程',
}

const typeClassMap = {
  dynamic: 'bg-orange-100 text-orange-700',
  article: 'bg-sky-100 text-sky-700',
  course: 'bg-emerald-100 text-emerald-700',
}

const hasArtisanFocus = computed(() => Boolean(props.artisanFocus?.id))
const focusedArtisanName = computed(() => props.artisanFocus?.name || '该匠人')

const normalizedSearch = computed(() => searchQuery.value.trim().toLowerCase())

const loadPosts = async () => {
  loading.value = true
  try {
    posts.value = await getCommunityPosts(
      hasArtisanFocus.value ? { artisanId: props.artisanFocus.id } : {},
    )
  } catch (error) {
    console.error('获取社区内容失败', error)
    posts.value = []
  } finally {
    loading.value = false
  }
}

const handleToggleLike = async (post) => {
  try {
    const liked = await togglePostLike(post.id)
    post.liked = liked
    post.likes = liked ? (post.likes || 0) + 1 : Math.max(0, (post.likes || 0) - 1)
  } catch (error) {
    console.error('点赞失败', error)
    emit('showNotification', error.message || '点赞失败')
  }
}

const loadArtisanShowcase = async (artisanId) => {
  if (!artisanId) {
    artisanShowcase.value = null
    return
  }

  artisanShowcaseLoading.value = true
  try {
    const [artisanPosts, artisanProductsPage] = await Promise.all([
      getCommunityPosts({ artisanId }),
      getProducts({ artisanId, size: 6 }),
    ])

    const artisanPostsList = artisanPosts || []
    const artisanProducts = artisanProductsPage?.content || []
    const profileSource = artisanPostsList[0] || selectedPost.value

    artisanShowcase.value = {
      artisanId: String(artisanId),
      artisanName: profileSource?.artisanName || '匠人',
      artisanAvatar: profileSource?.artisanAvatar || '',
      latestPosts: artisanPostsList.slice(0, 4),
      products: artisanProducts,
      totalPosts: artisanPostsList.length,
      totalProducts: artisanProducts.length,
      totalHeat: artisanPostsList.reduce((sum, post) => sum + Number(post.likes || 0) + Number(post.comments || 0), 0),
      tags: [...new Set(artisanPostsList.flatMap((post) => post.tags || []))].slice(0, 8),
    }
  } catch (error) {
    console.error('获取匠人主页数据失败', error)
    artisanShowcase.value = null
  } finally {
    artisanShowcaseLoading.value = false
  }
}

onMounted(() => {
  loadPosts()
  window.addEventListener('keydown', handleEscape)
})

onUnmounted(() => {
  window.removeEventListener('keydown', handleEscape)
})

watch(() => props.artisanFocus?.id, () => {
  loadPosts()
})

const filteredPosts = computed(() => posts.value.filter((post) => {
  if (activeType.value !== 'all' && post.type !== activeType.value) {
    return false
  }

  if (!normalizedSearch.value) {
    return true
  }

  const haystack = [
    post.title,
    post.content,
    post.artisanName,
    ...(post.tags || []),
  ]
    .filter(Boolean)
    .join(' ')
    .toLowerCase()

  return haystack.includes(normalizedSearch.value)
}))

const feedStats = computed(() => ({
  total: posts.value.length,
  dynamic: posts.value.filter((post) => post.type === 'dynamic').length,
  article: posts.value.filter((post) => post.type === 'article').length,
  course: posts.value.filter((post) => post.type === 'course').length,
}))

const featuredPosts = computed(() => [...filteredPosts.value]
  .sort((a, b) => ((b.likes || 0) + (b.comments || 0)) - ((a.likes || 0) + (a.comments || 0)))
  .slice(0, 3))

const relatedPosts = computed(() => {
  if (!selectedPost.value) return []
  return filteredPosts.value
    .filter((post) => post.id !== selectedPost.value.id)
    .slice(0, 3)
})

const relatedProducts = computed(() => artisanShowcase.value?.products?.slice(0, 3) || [])

const openPostDetail = async (post) => {
  selectedPost.value = post
  activeImage.value = post?.images?.[0] || ''
  showArtisanProfile.value = false
  await loadArtisanShowcase(post?.artisanId)
}

const closePostDetail = () => {
  selectedPost.value = null
  activeImage.value = ''
  artisanShowcase.value = null
  showArtisanProfile.value = false
}

const openArtisanProfile = async () => {
  if (!selectedPost.value?.artisanId) return
  showArtisanProfile.value = true
  if (!artisanShowcase.value || artisanShowcase.value.artisanId !== String(selectedPost.value.artisanId)) {
    await loadArtisanShowcase(selectedPost.value.artisanId)
  }
}

const resolveCurrentArtisanProfile = () => {
  const artisanId = artisanShowcase.value?.artisanId || selectedPost.value?.artisanId
  if (!artisanId) return null

  return {
    id: String(artisanId),
    name: artisanShowcase.value?.artisanName || selectedPost.value?.artisanName || '匠人',
    avatar: artisanShowcase.value?.artisanAvatar || selectedPost.value?.artisanAvatar || '',
  }
}

const handleViewArtisanCatalog = () => {
  const artisanProfile = resolveCurrentArtisanProfile()
  if (!artisanProfile) return
  emit('viewArtisanCatalog', artisanProfile)
  closePostDetail()
}

const handleStartCustomRequest = () => {
  const artisanProfile = resolveCurrentArtisanProfile()
  if (!artisanProfile) return
  emit('startCustomRequest', artisanProfile)
  closePostDetail()
}

const handleViewFocusedArtisanCatalog = () => {
  if (!props.artisanFocus?.id) return
  emit('viewArtisanCatalog', {
    id: String(props.artisanFocus.id),
    name: props.artisanFocus.name || '匠人',
    avatar: props.artisanFocus.avatar || '',
  })
}

const handleProductClick = (product) => {
  emit('productClick', product)
  closePostDetail()
}

function handleEscape(event) {
  if (event.key === 'Escape' && (selectedPost.value || showArtisanProfile.value)) {
    closePostDetail()
  }
}
</script>

<template>
  <div class="space-y-10 animate-fade-in pb-20">
    <section class="relative overflow-hidden rounded-[2rem] bg-[radial-gradient(circle_at_top_left,_rgba(251,191,36,0.22),_transparent_28%),linear-gradient(135deg,#111827_0%,#1f2937_35%,#374151_100%)] px-8 py-10 text-white shadow-2xl sm:px-12">
      <div class="absolute inset-y-0 right-0 hidden w-1/3 bg-[linear-gradient(135deg,rgba(255,255,255,0.08),rgba(255,255,255,0))] lg:block"></div>
      <div class="relative grid gap-8 lg:grid-cols-[1.4fr_0.8fr] lg:items-end">
        <div class="max-w-3xl">
          <div class="inline-flex rounded-full border border-white/15 bg-white/10 px-3 py-1 text-xs uppercase tracking-[0.2em] text-orange-100">
            Artisan Community
          </div>
          <h1 class="mt-5 font-serif text-4xl font-bold leading-tight sm:text-5xl">
            看见作品之外的
            <br />
            创作过程与灵感现场
          </h1>
          <p class="mt-5 max-w-2xl text-base leading-7 text-gray-200 sm:text-lg">
            这里展示已经审核通过的匠人动态、工艺文章和教程内容。你可以从作品背后的方法、材料和故事里，找到真正适合自己的创作者。
          </p>
          <div
            v-if="hasArtisanFocus"
            class="mt-6 inline-flex flex-wrap items-center gap-3 rounded-2xl border border-white/10 bg-white/10 px-4 py-3 text-sm text-orange-50 backdrop-blur"
          >
            <span>当前正在查看 {{ focusedArtisanName }} 的公开社区内容</span>
            <button
              @click="handleViewFocusedArtisanCatalog"
              class="rounded-full bg-white px-3 py-1 text-xs font-medium text-gray-800 transition-colors hover:bg-orange-50"
            >
              返回匠人商品页
            </button>
            <button
              @click="emit('clearArtisanFocus')"
              class="rounded-full border border-white/20 px-3 py-1 text-xs font-medium text-white transition-colors hover:bg-white/10"
            >
              返回全部社区
            </button>
          </div>
        </div>

        <div class="grid grid-cols-3 gap-3">
          <div class="rounded-2xl border border-white/10 bg-white/10 p-4 backdrop-blur">
            <div class="text-xs uppercase tracking-[0.18em] text-gray-300">公开内容</div>
            <div class="mt-3 text-3xl font-bold">{{ feedStats.total }}</div>
          </div>
          <div class="rounded-2xl border border-white/10 bg-white/10 p-4 backdrop-blur">
            <div class="text-xs uppercase tracking-[0.18em] text-gray-300">文章</div>
            <div class="mt-3 text-3xl font-bold">{{ feedStats.article }}</div>
          </div>
          <div class="rounded-2xl border border-white/10 bg-white/10 p-4 backdrop-blur">
            <div class="text-xs uppercase tracking-[0.18em] text-gray-300">教程</div>
            <div class="mt-3 text-3xl font-bold">{{ feedStats.course }}</div>
          </div>
        </div>
      </div>
    </section>

    <section class="grid gap-8 xl:grid-cols-[1.2fr_0.8fr]">
      <div class="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
        <div class="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
          <div>
            <h2 class="text-2xl font-bold text-gray-800">社区内容广场</h2>
            <p class="mt-1 text-sm text-gray-500">支持按内容类型和关键词筛选已公开的匠人内容。</p>
          </div>
          <div class="relative">
            <input
              v-model="searchQuery"
              type="text"
              placeholder="搜索标题、内容、标签或匠人"
              class="w-full rounded-full border border-gray-200 bg-gray-50 py-2.5 pl-10 pr-4 text-sm outline-none transition-all focus:border-transparent focus:bg-white focus:ring-2 focus:ring-artisan-500 lg:w-72"
            />
            <svg class="absolute left-3 top-3.5 h-4 w-4 text-gray-400" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"></path></svg>
          </div>
        </div>

        <div class="mt-5 flex flex-wrap gap-2">
          <button
            v-for="option in typeOptions"
            :key="option.value"
            @click="activeType = option.value"
            :class="[
              'rounded-full px-4 py-2 text-sm transition-colors',
              activeType === option.value ? 'bg-gray-900 text-white shadow-lg' : 'bg-gray-100 text-gray-600 hover:bg-gray-200'
            ]"
          >
            {{ option.label }}
          </button>
        </div>
      </div>

      <aside class="rounded-2xl border border-gray-100 bg-white p-5 shadow-sm">
        <div class="mb-4 flex items-center justify-between">
          <h3 class="text-lg font-bold text-gray-800">本周热度内容</h3>
          <span class="text-xs text-gray-400">按互动排序</span>
        </div>
        <div v-if="featuredPosts.length === 0" class="rounded-xl border border-dashed border-gray-200 bg-gray-50 px-4 py-10 text-center text-sm text-gray-400">
          暂无推荐内容
        </div>
        <div v-else class="space-y-3">
          <article
            v-for="post in featuredPosts"
            :key="`featured-${post.id}`"
            @click="openPostDetail(post)"
            class="cursor-pointer rounded-xl border border-gray-100 bg-gray-50/70 p-4 transition-colors hover:bg-gray-50"
          >
            <div class="flex items-center justify-between gap-3">
              <span :class="['rounded-full px-2.5 py-1 text-xs font-medium', typeClassMap[post.type] || 'bg-gray-100 text-gray-600']">
                {{ typeLabelMap[post.type] || post.type }}
              </span>
              <span class="text-xs text-gray-400">{{ post.createdAt ? new Date(post.createdAt).toLocaleDateString() : '' }}</span>
            </div>
            <h4 class="mt-3 line-clamp-2 text-sm font-bold text-gray-800">{{ post.title || post.content }}</h4>
            <div class="mt-3 flex items-center justify-between text-xs text-gray-500">
              <span>{{ post.artisanName }}</span>
              <span>{{ (post.likes || 0) + (post.comments || 0) }} 热度</span>
            </div>
          </article>
        </div>
      </aside>
    </section>

    <section>
      <div v-if="loading" class="grid grid-cols-1 gap-6 md:grid-cols-2 xl:grid-cols-3">
        <div v-for="index in 6" :key="index" class="h-80 animate-pulse rounded-2xl bg-gray-100"></div>
      </div>

      <div v-else-if="filteredPosts.length === 0" class="rounded-2xl border border-dashed border-gray-200 bg-white py-20 text-center shadow-sm">
        <svg class="mx-auto mb-4 h-16 w-16 text-gray-300" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 11H5m14 0a2 2 0 012 2v6a2 2 0 01-2 2H9l-4 4v-4H5a2 2 0 01-2-2v-6a2 2 0 012-2m14 0V9a2 2 0 00-2-2M5 11V9a2 2 0 012-2h10a2 2 0 012 2v2"></path></svg>
        <p class="text-gray-500">当前筛选下没有公开内容</p>
      </div>

      <div v-else class="grid grid-cols-1 gap-6 md:grid-cols-2 xl:grid-cols-3">
        <article
          v-for="post in filteredPosts"
          :key="post.id"
          class="group overflow-hidden rounded-2xl border border-gray-100 bg-white shadow-sm transition-all duration-300 hover:-translate-y-1 hover:shadow-xl"
        >
          <div v-if="post.images?.length" class="relative h-56 overflow-hidden cursor-pointer" @click="openPostDetail(post)">
            <img :src="post.images[0]" @error="onImageError" :alt="post.title || post.id" class="h-full w-full object-cover transition-transform duration-700 group-hover:scale-105" />
            <div class="absolute left-4 top-4 flex items-center gap-2">
              <span :class="['rounded-full px-2.5 py-1 text-xs font-medium shadow-sm backdrop-blur', typeClassMap[post.type] || 'bg-white/90 text-gray-700']">
                {{ typeLabelMap[post.type] || post.type }}
              </span>
              <span v-if="post.price" class="rounded-full bg-gray-900/80 px-2.5 py-1 text-xs font-medium text-white">
                ¥{{ Number(post.price).toFixed(2) }}
              </span>
            </div>
          </div>

          <div class="p-5">
            <div class="flex items-center gap-3">
              <img
                v-if="post.artisanAvatar"
                :src="post.artisanAvatar"
                @error="onAvatarError"
                :alt="post.artisanName"
                class="h-10 w-10 rounded-full border border-gray-100 object-cover"
              />
              <div class="min-w-0">
                <div class="truncate font-semibold text-gray-800">{{ post.artisanName }}</div>
                <div class="text-xs text-gray-400">{{ post.createdAt ? new Date(post.createdAt).toLocaleString() : '' }}</div>
              </div>
            </div>

            <h3 class="mt-4 line-clamp-2 text-xl font-bold text-gray-800">
              {{ post.title || `${typeLabelMap[post.type] || '内容'}分享` }}
            </h3>
            <p class="mt-3 line-clamp-4 text-sm leading-6 text-gray-600">{{ post.content }}</p>

            <div v-if="post.tags?.length" class="mt-4 flex flex-wrap gap-2">
              <span v-for="tag in post.tags.slice(0, 4)" :key="`${post.id}-${tag}`" class="rounded-full bg-gray-100 px-2.5 py-1 text-xs text-gray-600">
                #{{ tag }}
              </span>
            </div>

            <div class="mt-5 flex items-center justify-between border-t border-gray-100 pt-4 text-sm text-gray-500">
              <button 
                @click.stop="handleToggleLike(post)" 
                :class="['flex items-center gap-1 transition-colors', post.liked ? 'text-red-500 hover:text-red-600' : 'text-gray-500 hover:text-red-500']"
              >
                <svg class="h-4 w-4" :fill="post.liked ? 'currentColor' : 'none'" stroke="currentColor" viewBox="0 0 24 24">
                  <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4.318 6.318a4.5 4.5 0 000 6.364L12 20.364l7.682-7.682a4.5 4.5 0 00-6.364-6.364L12 7.636l-1.318-1.318a4.5 4.5 0 00-6.364 0z"></path>
                </svg>
                <span>点赞 {{ post.likes || 0 }}</span>
              </button>
              <span>评论 {{ post.comments || 0 }}</span>
            </div>

            <button
              @click="openPostDetail(post)"
              class="mt-4 w-full rounded-xl border border-gray-200 px-4 py-2.5 text-sm font-medium text-gray-700 transition-colors hover:border-artisan-300 hover:bg-artisan-50 hover:text-artisan-700"
            >
              查看详情
            </button>
          </div>
        </article>
      </div>
    </section>

    <div v-if="selectedPost" class="fixed inset-0 z-50 flex items-center justify-center bg-black/55 p-4" @click.self="closePostDetail">
      <div class="max-h-[92vh] w-full max-w-6xl overflow-hidden rounded-[2rem] bg-white shadow-2xl">
        <div class="grid max-h-[92vh] grid-cols-1 lg:grid-cols-[1.05fr_0.95fr]">
          <div class="border-b border-gray-100 bg-gray-50 lg:border-b-0 lg:border-r">
            <div class="relative flex h-full min-h-[320px] items-center justify-center overflow-hidden bg-gray-100">
              <img
                v-if="activeImage"
                :src="activeImage"
                @error="onImageError"
                :alt="selectedPost.title || selectedPost.id"
                class="h-full w-full object-cover"
              />
              <div v-else class="px-8 text-center text-sm text-gray-400">
                这条内容没有配图，重点内容请查看右侧正文。
              </div>
              <button @click="closePostDetail" class="absolute right-4 top-4 rounded-full bg-white/90 p-2 text-gray-500 shadow-sm transition-colors hover:text-gray-800">
                <svg class="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path></svg>
              </button>
            </div>

            <div v-if="selectedPost.images?.length > 1" class="scrollbar-hide flex gap-3 overflow-x-auto border-t border-gray-100 bg-white p-4">
              <button
                v-for="(image, index) in selectedPost.images"
                :key="`${selectedPost.id}-${index}`"
                @click="activeImage = image"
                :class="['h-20 w-20 flex-shrink-0 overflow-hidden rounded-xl border-2 transition-all', activeImage === image ? 'border-artisan-500 shadow-md' : 'border-transparent opacity-70 hover:opacity-100']"
              >
                <img :src="image" @error="onImageError" :alt="`${selectedPost.title || selectedPost.id}-${index}`" class="h-full w-full object-cover" />
              </button>
            </div>
          </div>

          <div class="max-h-[92vh] overflow-y-auto p-6 sm:p-8">
            <div class="flex flex-wrap items-center gap-2">
              <span :class="['rounded-full px-3 py-1 text-xs font-medium', typeClassMap[selectedPost.type] || 'bg-gray-100 text-gray-600']">
                {{ typeLabelMap[selectedPost.type] || selectedPost.type }}
              </span>
              <span v-if="selectedPost.price" class="rounded-full bg-gray-900 px-3 py-1 text-xs font-medium text-white">
                定价 ¥{{ Number(selectedPost.price).toFixed(2) }}
              </span>
              <span class="text-xs text-gray-400">{{ selectedPost.createdAt ? new Date(selectedPost.createdAt).toLocaleString() : '' }}</span>
            </div>

            <h2 class="mt-5 font-serif text-3xl font-bold leading-tight text-gray-900">
              {{ selectedPost.title || `${typeLabelMap[selectedPost.type] || '内容'}分享` }}
            </h2>

            <div class="mt-5 flex items-center gap-3 rounded-2xl border border-gray-100 bg-gray-50 p-4">
              <img
                v-if="selectedPost.artisanAvatar"
                :src="selectedPost.artisanAvatar"
                @error="onAvatarError"
                :alt="selectedPost.artisanName"
                class="h-12 w-12 rounded-full border border-white object-cover shadow-sm"
              />
              <div class="flex-1">
                <div class="font-semibold text-gray-800">{{ selectedPost.artisanName }}</div>
                <div class="mt-1 text-xs text-gray-400">公开内容已通过平台审核后展示</div>
              </div>
              <button
                @click="openArtisanProfile"
                class="rounded-xl border border-artisan-200 px-4 py-2 text-sm font-medium text-artisan-700 transition-colors hover:bg-artisan-50"
              >
                查看匠人主页
              </button>
            </div>

            <div class="mt-6 grid grid-cols-3 gap-3">
              <button 
                @click="handleToggleLike(selectedPost)" 
                class="rounded-2xl border border-gray-100 bg-gray-50 p-4 text-center transition-all hover:bg-red-50 hover:border-red-200"
                :class="selectedPost.liked ? 'bg-red-50 border-red-200' : ''"
              >
                <div class="text-xs uppercase tracking-[0.16em] text-gray-400">点赞</div>
                <div class="mt-2 flex items-center justify-center gap-1 text-2xl font-bold" :class="selectedPost.liked ? 'text-red-500' : 'text-gray-800'">
                  <svg class="h-5 w-5" :fill="selectedPost.liked ? 'currentColor' : 'none'" stroke="currentColor" viewBox="0 0 24 24">
                    <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4.318 6.318a4.5 4.5 0 000 6.364L12 20.364l7.682-7.682a4.5 4.5 0 00-6.364-6.364L12 7.636l-1.318-1.318a4.5 4.5 0 00-6.364 0z"></path>
                  </svg>
                  {{ selectedPost.likes || 0 }}
                </div>
              </button>
              <div class="rounded-2xl border border-gray-100 bg-gray-50 p-4 text-center">
                <div class="text-xs uppercase tracking-[0.16em] text-gray-400">评论</div>
                <div class="mt-2 text-2xl font-bold text-gray-800">{{ selectedPost.comments || 0 }}</div>
              </div>
              <div class="rounded-2xl border border-gray-100 bg-gray-50 p-4 text-center">
                <div class="text-xs uppercase tracking-[0.16em] text-gray-400">标签</div>
                <div class="mt-2 text-2xl font-bold text-gray-800">{{ selectedPost.tags?.length || 0 }}</div>
              </div>
            </div>

            <div class="mt-8">
              <div class="mb-4 flex items-center justify-between">
                <h3 class="text-lg font-bold text-gray-800">相关商品</h3>
                <span class="text-xs text-gray-400">该匠人的代表作品</span>
              </div>
              <div v-if="artisanShowcaseLoading" class="rounded-2xl border border-dashed border-gray-200 bg-gray-50 px-4 py-10 text-center text-sm text-gray-400">
                正在加载相关商品...
              </div>
              <div v-else-if="relatedProducts.length === 0" class="rounded-2xl border border-dashed border-gray-200 bg-gray-50 px-4 py-10 text-center text-sm text-gray-400">
                暂无相关商品展示
              </div>
              <div v-else class="grid gap-3 sm:grid-cols-3">
                <button
                  v-for="product in relatedProducts"
                  :key="`related-product-${product.id}`"
                  @click="handleProductClick(product)"
                  class="overflow-hidden rounded-2xl border border-gray-100 bg-gray-50/70 text-left transition-all hover:-translate-y-1 hover:shadow-md"
                >
                  <img v-if="product.images?.[0]" :src="product.images[0]" @error="onImageError" :alt="product.name" class="h-28 w-full object-cover" />
                  <div class="p-3">
                    <div class="line-clamp-2 text-sm font-semibold text-gray-800">{{ product.name }}</div>
                    <div class="mt-2 text-xs text-gray-400">{{ product.style || '匠心原创' }}</div>
                    <div class="mt-3 font-bold text-artisan-600">¥{{ Number(product.price || 0).toLocaleString() }}</div>
                  </div>
                </button>
              </div>
            </div>

            <div class="mt-8">
              <h3 class="text-lg font-bold text-gray-800">正文内容</h3>
              <div class="mt-4 whitespace-pre-line text-[15px] leading-8 text-gray-600">
                {{ selectedPost.content }}
              </div>
            </div>

            <div v-if="selectedPost.tags?.length" class="mt-8">
              <h3 class="text-lg font-bold text-gray-800">相关标签</h3>
              <div class="mt-4 flex flex-wrap gap-2">
                <span v-for="tag in selectedPost.tags" :key="`${selectedPost.id}-detail-${tag}`" class="rounded-full bg-artisan-50 px-3 py-1.5 text-sm text-artisan-700">
                  #{{ tag }}
                </span>
              </div>
            </div>

            <div v-if="relatedPosts.length > 0" class="mt-8 border-t border-gray-100 pt-8">
              <div class="mb-4 flex items-center justify-between">
                <h3 class="text-lg font-bold text-gray-800">继续阅读</h3>
                <span class="text-xs text-gray-400">同一广场中的其他公开内容</span>
              </div>
              <div class="space-y-3">
                <button
                  v-for="post in relatedPosts"
                  :key="`related-${post.id}`"
                  @click="openPostDetail(post)"
                  class="flex w-full items-start justify-between gap-4 rounded-2xl border border-gray-100 bg-gray-50/70 px-4 py-4 text-left transition-colors hover:bg-gray-50"
                >
                  <div>
                    <div class="flex items-center gap-2">
                      <span :class="['rounded-full px-2 py-1 text-[11px] font-medium', typeClassMap[post.type] || 'bg-gray-100 text-gray-600']">
                        {{ typeLabelMap[post.type] || post.type }}
                      </span>
                      <span class="text-xs text-gray-400">{{ post.artisanName }}</span>
                    </div>
                    <div class="mt-2 text-sm font-semibold text-gray-800">{{ post.title || `${typeLabelMap[post.type] || '内容'}分享` }}</div>
                    <div class="mt-1 line-clamp-2 text-xs leading-5 text-gray-500">{{ post.content }}</div>
                  </div>
                  <svg class="mt-1 h-5 w-5 flex-shrink-0 text-gray-300" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 5l7 7-7 7"></path></svg>
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div v-if="showArtisanProfile && selectedPost" class="fixed inset-0 z-[60] flex items-center justify-center bg-black/60 p-4" @click.self="showArtisanProfile = false">
      <div class="max-h-[92vh] w-full max-w-5xl overflow-hidden rounded-[2rem] bg-white shadow-2xl">
        <div class="flex items-center justify-between border-b border-gray-100 px-6 py-4">
          <div>
            <h3 class="text-2xl font-bold text-gray-900">匠人主页</h3>
            <p class="mt-1 text-sm text-gray-500">从社区内容直接了解这位创作者的公开作品与创作节奏。</p>
          </div>
          <button @click="showArtisanProfile = false" class="rounded-full bg-gray-100 p-2 text-gray-500 transition-colors hover:text-gray-800">
            <svg class="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path></svg>
          </button>
        </div>

        <div class="max-h-[calc(92vh-72px)] overflow-y-auto p-6 sm:p-8">
          <div v-if="artisanShowcaseLoading" class="rounded-2xl border border-dashed border-gray-200 bg-gray-50 px-4 py-16 text-center text-gray-400">
            正在加载匠人主页...
          </div>

          <div v-else-if="artisanShowcase" class="space-y-8">
            <section class="overflow-hidden rounded-[2rem] bg-[linear-gradient(135deg,#fff7ed_0%,#ffffff_45%,#f8fafc_100%)] ring-1 ring-orange-100">
              <div class="grid gap-6 p-8 lg:grid-cols-[0.9fr_1.1fr] lg:items-center">
                <div class="flex items-center gap-5">
                  <img
                    v-if="artisanShowcase.artisanAvatar"
                    :src="artisanShowcase.artisanAvatar"
                    @error="onAvatarError"
                    :alt="artisanShowcase.artisanName"
                    class="h-24 w-24 rounded-3xl border border-white object-cover shadow-lg"
                  />
                  <div>
                    <div class="text-xs uppercase tracking-[0.18em] text-artisan-500">Artisan Profile</div>
                    <h4 class="mt-2 font-serif text-3xl font-bold text-gray-900">{{ artisanShowcase.artisanName }}</h4>
                    <p class="mt-2 text-sm leading-6 text-gray-600">
                      这位匠人的公开社区内容和代表作品会集中展示在这里，方便从内容浏览直接进入交易决策。
                    </p>
                    <div class="mt-4 flex flex-wrap gap-3">
                      <button
                        @click="handleViewArtisanCatalog"
                        class="inline-flex items-center rounded-full bg-gray-900 px-5 py-2.5 text-sm font-medium text-white transition-colors hover:bg-gray-800"
                      >
                        查看全部商品
                      </button>
                      <button
                        @click="handleStartCustomRequest"
                        class="inline-flex items-center rounded-full border border-artisan-200 bg-white px-5 py-2.5 text-sm font-medium text-artisan-700 transition-colors hover:bg-artisan-50"
                      >
                        进入定制沟通
                      </button>
                    </div>
                  </div>
                </div>

                <div class="grid grid-cols-3 gap-3">
                  <div class="rounded-2xl border border-white bg-white/80 p-4 text-center shadow-sm">
                    <div class="text-xs uppercase tracking-[0.16em] text-gray-400">公开帖子</div>
                    <div class="mt-2 text-2xl font-bold text-gray-800">{{ artisanShowcase.totalPosts }}</div>
                  </div>
                  <div class="rounded-2xl border border-white bg-white/80 p-4 text-center shadow-sm">
                    <div class="text-xs uppercase tracking-[0.16em] text-gray-400">相关商品</div>
                    <div class="mt-2 text-2xl font-bold text-gray-800">{{ artisanShowcase.totalProducts }}</div>
                  </div>
                  <div class="rounded-2xl border border-white bg-white/80 p-4 text-center shadow-sm">
                    <div class="text-xs uppercase tracking-[0.16em] text-gray-400">社区热度</div>
                    <div class="mt-2 text-2xl font-bold text-gray-800">{{ artisanShowcase.totalHeat }}</div>
                  </div>
                </div>
              </div>
            </section>

            <section>
              <div class="mb-4 flex items-center justify-between">
                <h4 class="text-xl font-bold text-gray-800">代表作品</h4>
                <span class="text-xs text-gray-400">点击即可进入商品详情</span>
              </div>
              <div v-if="artisanShowcase.products.length === 0" class="rounded-2xl border border-dashed border-gray-200 bg-gray-50 px-4 py-12 text-center text-sm text-gray-400">
                该匠人暂未公开相关商品。
              </div>
              <div v-else class="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
                <button
                  v-for="product in artisanShowcase.products"
                  :key="`artisan-product-${product.id}`"
                  @click="handleProductClick(product)"
                  class="overflow-hidden rounded-2xl border border-gray-100 bg-white text-left shadow-sm transition-all hover:-translate-y-1 hover:shadow-md"
                >
                  <img v-if="product.images?.[0]" :src="product.images[0]" @error="onImageError" :alt="product.name" class="h-40 w-full object-cover" />
                  <div class="p-4">
                    <div class="line-clamp-1 text-base font-bold text-gray-800">{{ product.name }}</div>
                    <div class="mt-2 line-clamp-2 text-sm text-gray-500">{{ product.description || '暂无商品简介' }}</div>
                    <div class="mt-3 flex items-center justify-between">
                      <span class="font-bold text-artisan-600">¥{{ Number(product.price || 0).toLocaleString() }}</span>
                      <span class="text-xs text-gray-400">{{ (product.rating || 0).toFixed(1) }} 分</span>
                    </div>
                  </div>
                </button>
              </div>
            </section>

            <section>
              <div class="mb-4 flex items-center justify-between">
                <h4 class="text-xl font-bold text-gray-800">最新公开内容</h4>
                <span v-if="artisanShowcase.tags.length > 0" class="text-xs text-gray-400">擅长标签：{{ artisanShowcase.tags.join(' / ') }}</span>
              </div>
              <div class="space-y-4">
                <article v-for="post in artisanShowcase.latestPosts" :key="`artisan-post-${post.id}`" class="rounded-2xl border border-gray-100 bg-gray-50/70 p-5">
                  <div class="flex items-center justify-between gap-3">
                    <div class="flex items-center gap-2">
                      <span :class="['rounded-full px-2.5 py-1 text-xs font-medium', typeClassMap[post.type] || 'bg-gray-100 text-gray-600']">
                        {{ typeLabelMap[post.type] || post.type }}
                      </span>
                      <span class="text-xs text-gray-400">{{ post.createdAt ? new Date(post.createdAt).toLocaleString() : '' }}</span>
                    </div>
                    <button @click="openPostDetail(post)" class="text-sm text-artisan-600 hover:text-artisan-700">阅读内容</button>
                  </div>
                  <h5 class="mt-3 text-lg font-bold text-gray-800">{{ post.title || `${typeLabelMap[post.type] || '内容'}分享` }}</h5>
                  <p class="mt-3 line-clamp-3 text-sm leading-6 text-gray-600">{{ post.content }}</p>
                </article>
              </div>
            </section>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

