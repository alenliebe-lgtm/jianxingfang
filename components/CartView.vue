<script setup>
import { ref, computed, onMounted } from 'vue'
import { getCart, updateCartItem, removeFromCart, createOrder } from '../services/apiService.js'
import { onImageError } from '../services/imageFallback.js'

const emit = defineEmits(['checkoutSuccess', 'continueShopping'])

const items = ref([])
const isLoading = ref(true)
const isCheckingOut = ref(false)

const loadCart = async () => {
  isLoading.value = true
  try {
    const data = await getCart()
    items.value = data
  } catch (error) {
    console.error('获取购物车失败', error)
  } finally {
    isLoading.value = false
  }
}

onMounted(() => { loadCart() })

const updateQuantity = async (id, delta) => {
  try {
    await updateCartItem(id, delta)
    loadCart()
  } catch (error) {
    console.error('更新数量失败', error)
  }
}

const removeItem = async (id) => {
  if (window.confirm('确定要删除这个商品吗？')) {
    try {
      await removeFromCart(id)
      loadCart()
    } catch (error) {
      console.error('删除商品失败', error)
    }
  }
}

const handleCheckout = async () => {
  if (items.value.length === 0) return
  isCheckingOut.value = true
  try {
    const orders = await createOrder()
    emit('checkoutSuccess', Array.isArray(orders) ? orders.length : 0)
  } catch (e) {
    alert('结算失败，请重试')
  } finally {
    isCheckingOut.value = false
  }
}

const totalAmount = computed(() => items.value.reduce((sum, item) => sum + item.product.price * item.quantity, 0))
</script>

<template>
  <!-- 加载中 -->
  <div v-if="isLoading" class="p-12 text-center text-gray-500">加载购物车...</div>

  <!-- 空购物车 -->
  <div v-else-if="items.length === 0" class="flex flex-col items-center justify-center py-20 bg-white rounded-xl shadow-sm border border-gray-100">
    <svg class="w-20 h-20 text-gray-200 mb-4" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M3 3h2l.4 2M7 13h10l4-8H5.4M7 13L5.4 5M7 13l-2.293 2.293c-.63.63-.184 1.707.707 1.707H17m0 0a2 2 0 100 4 2 2 0 000-4zm-8 2a2 2 0 11-4 0 2 2 0 014 0z"></path></svg>
    <p class="text-gray-500 mb-6">购物车空空如也</p>
    <button @click="emit('continueShopping')" class="bg-artisan-500 text-white px-6 py-2 rounded-lg hover:bg-artisan-600 transition-colors">
      去逛逛
    </button>
  </div>

  <!-- 购物车列表 -->
  <div v-else class="bg-white rounded-xl shadow-sm border border-gray-100 overflow-hidden animate-fade-in">
    <div class="p-6 border-b border-gray-100">
      <h2 class="text-2xl font-serif font-bold text-gray-800">购物车 ({{ items.length }})</h2>
    </div>

    <div class="divide-y divide-gray-100">
      <div v-for="item in items" :key="item.id" class="p-6 flex flex-col sm:flex-row items-center">
        <img :src="item.product.images[0]" @error="onImageError" :alt="item.product.name" class="w-24 h-24 object-cover rounded-lg mb-4 sm:mb-0 sm:mr-6" />

        <div class="flex-1 text-center sm:text-left">
          <h3 class="text-lg font-bold text-gray-800">{{ item.product.name }}</h3>
          <p class="text-sm text-gray-500">{{ item.product.artisanName }} | {{ item.product.category }}</p>
          <div class="mt-2 text-artisan-600 font-bold">¥{{ item.product.price }}</div>
        </div>

        <div class="flex items-center mt-4 sm:mt-0 space-x-4">
          <div class="flex items-center border border-gray-200 rounded-lg">
            <button @click="updateQuantity(item.id, -1)" :disabled="item.quantity <= 1" class="px-3 py-1 text-gray-500 hover:bg-gray-100 disabled:opacity-50">-</button>
            <span class="px-3 py-1 text-gray-800 font-medium w-8 text-center">{{ item.quantity }}</span>
            <button @click="updateQuantity(item.id, 1)" class="px-3 py-1 text-gray-500 hover:bg-gray-100">+</button>
          </div>
          <button @click="removeItem(item.id)" class="text-red-400 hover:text-red-600 p-2">
            <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 7l-.867 12.142A2 2 0 0116.138 21H7.862a2 2 0 01-1.995-1.858L5 7m5 4v6m4-6v6m1-10V4a1 1 0 00-1-1h-4a1 1 0 00-1 1v3M4 7h16"></path></svg>
          </button>
        </div>
      </div>
    </div>

    <div class="p-6 bg-gray-50 border-t border-gray-100 flex flex-col sm:flex-row justify-between items-center">
      <div class="mb-4 sm:mb-0">
        <span class="text-gray-500 mr-2">总计:</span>
        <span class="text-2xl font-bold text-artisan-600">¥{{ totalAmount.toLocaleString() }}</span>
      </div>
      <div class="flex space-x-4">
        <button @click="emit('continueShopping')" class="px-6 py-3 text-gray-600 hover:text-gray-800 font-medium">
          继续购物
        </button>
        <button
          @click="handleCheckout"
          :disabled="isCheckingOut"
          class="px-8 py-3 bg-gray-900 text-white rounded-lg hover:bg-gray-800 shadow-lg disabled:opacity-50 disabled:cursor-not-allowed flex items-center"
        >
          <template v-if="isCheckingOut">
            <svg class="animate-spin -ml-1 mr-3 h-5 w-5 text-white" xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24">
              <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"></circle>
              <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"></path>
            </svg>
            生成订单...
          </template>
          <span v-else>去结算</span>
        </button>
      </div>
    </div>
  </div>
</template>
