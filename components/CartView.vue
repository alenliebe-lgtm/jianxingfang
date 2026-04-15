<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import {
  createAddress,
  createOrder,
  deleteAddress,
  getAddresses,
  getCart,
  removeFromCart,
  setDefaultAddress,
  updateAddress,
  updateCartItem,
} from '../services/apiService.js'
import { onImageError } from '../services/imageFallback.js'
import FeedbackDialog from './FeedbackDialog.vue'
import { useDialogFeedback } from '../services/useDialogFeedback.js'

const emit = defineEmits(['checkoutSuccess', 'continueShopping'])

const items = ref([])
const addresses = ref([])
const selectedAddressId = ref('')
const isLoading = ref(true)
const isAddressLoading = ref(true)
const isCheckingOut = ref(false)
const savingAddress = ref(false)
const showAddressForm = ref(false)
const editingAddressId = ref(null)
const { dialog, showAlert, showConfirm, closeDialog, handleDialogConfirm } = useDialogFeedback()

const addressForm = reactive({
  receiverName: '',
  mobile: '',
  region: '',
  detailAddress: '',
  postalCode: '',
  label: '',
  isDefault: false,
})

const loadCart = async () => {
  isLoading.value = true
  try {
    items.value = await getCart()
  } catch (error) {
    console.error('获取购物车失败', error)
    items.value = []
  } finally {
    isLoading.value = false
  }
}

const loadAddresses = async () => {
  isAddressLoading.value = true
  try {
    const data = await getAddresses()
    addresses.value = data || []
    const currentExists = addresses.value.some((address) => String(address.id) === String(selectedAddressId.value))
    const defaultAddress = addresses.value.find((address) => address.isDefault)
    if (!currentExists) {
      selectedAddressId.value = defaultAddress?.id || addresses.value[0]?.id || ''
    }
  } catch (error) {
    console.error('获取地址失败', error)
    addresses.value = []
    selectedAddressId.value = ''
  } finally {
    isAddressLoading.value = false
  }
}

onMounted(async () => {
  await Promise.all([loadCart(), loadAddresses()])
})

const updateQuantity = async (id, delta) => {
  try {
    await updateCartItem(id, delta)
    await loadCart()
  } catch (error) {
    console.error('更新数量失败', error)
  }
}

const removeItem = async (id) => {
  showConfirm(
    '确定要删除这个商品吗？',
    async () => {
      try {
        await removeFromCart(id)
        await loadCart()
      } catch (error) {
        console.error('删除商品失败', error)
      }
    },
    { title: '删除商品', confirmText: '删除', tone: 'danger' },
  )
}

const resetAddressForm = () => {
  Object.assign(addressForm, {
    receiverName: '',
    mobile: '',
    region: '',
    detailAddress: '',
    postalCode: '',
    label: '',
    isDefault: false,
  })
  editingAddressId.value = null
}

const openCreateAddress = () => {
  resetAddressForm()
  addressForm.isDefault = addresses.value.length === 0
  showAddressForm.value = true
}

const openEditAddress = (address) => {
  editingAddressId.value = address.id
  Object.assign(addressForm, {
    receiverName: address.receiverName || '',
    mobile: address.mobile || '',
    region: address.region || '',
    detailAddress: address.detailAddress || '',
    postalCode: address.postalCode || '',
    label: address.label || '',
    isDefault: !!address.isDefault,
  })
  showAddressForm.value = true
}

const closeAddressForm = () => {
  showAddressForm.value = false
  resetAddressForm()
}

const saveAddress = async () => {
  if (!addressForm.receiverName.trim()) return showAlert('请输入收货人')
  if (!addressForm.mobile.trim()) return showAlert('请输入联系电话')
  if (!addressForm.detailAddress.trim()) return showAlert('请输入详细地址')

  savingAddress.value = true
  try {
    const payload = {
      receiverName: addressForm.receiverName.trim(),
      mobile: addressForm.mobile.trim(),
      region: addressForm.region.trim(),
      detailAddress: addressForm.detailAddress.trim(),
      postalCode: addressForm.postalCode.trim(),
      label: addressForm.label.trim(),
      isDefault: addressForm.isDefault,
    }

    if (editingAddressId.value) {
      await updateAddress(editingAddressId.value, payload)
    } else {
      await createAddress(payload)
    }

    await loadAddresses()
    closeAddressForm()
  } catch (error) {
    console.error('保存地址失败', error)
    showAlert(error.message || '保存地址失败，请重试')
  } finally {
    savingAddress.value = false
  }
}

const handleDeleteAddress = async (addressId) => {
  showConfirm(
    '确定删除这个地址吗？',
    async () => {
      try {
        await deleteAddress(addressId)
        await loadAddresses()
      } catch (error) {
        console.error('删除地址失败', error)
        showAlert(error.message || '删除地址失败')
      }
    },
    { title: '删除地址', confirmText: '删除', tone: 'danger' },
  )
}

const handleSetDefaultAddress = async (addressId) => {
  try {
    await setDefaultAddress(addressId)
    selectedAddressId.value = addressId
    await loadAddresses()
  } catch (error) {
    console.error('设置默认地址失败', error)
    showAlert(error.message || '设置默认地址失败')
  }
}

const handleCheckout = async () => {
  if (items.value.length === 0) return
  if (!selectedAddressId.value) {
    showAlert('请先选择收货地址')
    return
  }

  isCheckingOut.value = true
  try {
    const orders = await createOrder(selectedAddressId.value)
    emit('checkoutSuccess', Array.isArray(orders) ? orders.length : 0)
    await Promise.all([loadCart(), loadAddresses()])
  } catch (error) {
    showAlert(error.message || '结算失败，请重试')
  } finally {
    isCheckingOut.value = false
  }
}

const totalAmount = computed(() => items.value.reduce((sum, item) => sum + Number(item.product.price || 0) * Number(item.quantity || 0), 0))
const selectedAddress = computed(() => addresses.value.find((address) => String(address.id) === String(selectedAddressId.value)) || null)
</script>

<template>
  <div v-if="isLoading" class="p-12 text-center text-gray-500">加载购物车中...</div>

  <div
    v-else-if="items.length === 0"
    class="flex flex-col items-center justify-center rounded-xl border border-gray-100 bg-white py-20 shadow-sm"
  >
    <svg class="mb-4 h-20 w-20 text-gray-200" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M3 3h2l.4 2M7 13h10l4-8H5.4M7 13L5.4 5M7 13l-2.293 2.293c-.63.63-.184 1.707.707 1.707H17m0 0a2 2 0 100 4 2 2 0 000-4zm-8 2a2 2 0 11-4 0 2 2 0 014 0z"></path></svg>
    <p class="mb-6 text-gray-500">购物车空空如也</p>
    <button @click="emit('continueShopping')" class="rounded-lg bg-artisan-500 px-6 py-2 text-white transition-colors hover:bg-artisan-600">
      去逛逛
    </button>
  </div>

  <div v-else class="space-y-6 animate-fade-in">
    <section class="overflow-hidden rounded-xl border border-gray-100 bg-white shadow-sm">
      <div class="flex items-center justify-between border-b border-gray-100 p-6">
        <div>
          <h2 class="font-serif text-2xl font-bold text-gray-800">收货地址</h2>
          <p class="mt-1 text-sm text-gray-500">下单时会把当前地址保存到订单中</p>
        </div>
        <button @click="openCreateAddress" class="rounded-lg bg-artisan-500 px-4 py-2 text-sm text-white hover:bg-artisan-600">
          新增地址
        </button>
      </div>

      <div v-if="isAddressLoading" class="p-6 text-sm text-gray-400">加载地址中...</div>

      <div v-else-if="addresses.length === 0" class="p-6 text-center">
        <p class="mb-4 text-gray-500">你还没有收货地址，先新增一个吧</p>
        <button @click="openCreateAddress" class="rounded-lg border border-artisan-300 px-4 py-2 text-sm text-artisan-600 hover:bg-artisan-50">
          添加第一条地址
        </button>
      </div>

      <div v-else class="grid grid-cols-1 gap-4 p-6 lg:grid-cols-2">
        <label
          v-for="address in addresses"
          :key="address.id"
          :class="[
            'relative cursor-pointer rounded-xl border p-4 transition-all',
            String(selectedAddressId) === String(address.id)
              ? 'border-artisan-500 bg-artisan-50/40 ring-2 ring-artisan-100'
              : 'border-gray-200 hover:border-gray-300'
          ]"
        >
          <input v-model="selectedAddressId" type="radio" :value="address.id" class="sr-only" />
          <div class="flex items-start justify-between gap-3">
            <div>
              <div class="flex flex-wrap items-center gap-2">
                <span class="font-semibold text-gray-800">{{ address.receiverName }}</span>
                <span class="text-sm text-gray-500">{{ address.mobile }}</span>
                <span v-if="address.label" class="rounded-full bg-gray-100 px-2 py-0.5 text-xs text-gray-600">{{ address.label }}</span>
                <span v-if="address.isDefault" class="rounded-full bg-artisan-100 px-2 py-0.5 text-xs text-artisan-700">默认</span>
              </div>
              <div class="mt-2 text-sm leading-6 text-gray-600">{{ address.fullAddress }}</div>
            </div>
            <div class="flex flex-col items-end gap-2 text-xs">
              <button type="button" @click.stop="openEditAddress(address)" class="text-gray-500 hover:text-artisan-600">编辑</button>
              <button type="button" @click.stop="handleDeleteAddress(address.id)" class="text-red-500 hover:text-red-600">删除</button>
              <button v-if="!address.isDefault" type="button" @click.stop="handleSetDefaultAddress(address.id)" class="text-artisan-600 hover:text-artisan-700">设为默认</button>
            </div>
          </div>
        </label>
      </div>
    </section>

    <section class="grid grid-cols-1 gap-6 xl:grid-cols-[1fr_360px]">
      <div class="space-y-4">
        <div v-for="item in items" :key="item.id" class="flex gap-4 rounded-xl border border-gray-100 bg-white p-4 shadow-sm">
          <img :src="item.product.images?.[0] || item.product.image" @error="(event) => onImageError(event)" class="h-24 w-24 rounded-lg border border-gray-100 object-cover" :alt="item.product.name" />
          <div class="flex min-w-0 flex-1 flex-col justify-between">
            <div>
              <h3 class="truncate text-base font-bold text-gray-800">{{ item.product.name }}</h3>
              <p class="mt-1 text-sm text-gray-500 line-clamp-2">{{ item.product.description }}</p>
            </div>
            <div class="mt-3 flex items-center justify-between gap-3">
              <div>
                <div class="text-xs text-gray-400">单价</div>
                <div class="text-lg font-bold text-artisan-600">¥{{ Number(item.product.price || 0).toFixed(2) }}</div>
              </div>
              <div class="flex items-center gap-3">
                <div class="inline-flex items-center overflow-hidden rounded-lg border border-gray-200">
                  <button @click="updateQuantity(item.id, -1)" class="px-3 py-2 text-gray-600 hover:bg-gray-50">-</button>
                  <span class="min-w-[2.5rem] border-x border-gray-200 px-3 py-2 text-center text-sm">{{ item.quantity }}</span>
                  <button @click="updateQuantity(item.id, 1)" class="px-3 py-2 text-gray-600 hover:bg-gray-50">+</button>
                </div>
                <button @click="removeItem(item.id)" class="text-sm text-red-500 hover:text-red-600">删除</button>
              </div>
            </div>
          </div>
        </div>
      </div>

      <aside class="h-fit rounded-xl border border-gray-100 bg-white p-6 shadow-sm">
        <h3 class="text-lg font-bold text-gray-800">结算信息</h3>
        <div class="mt-4 space-y-3 text-sm text-gray-600">
          <div class="flex items-center justify-between">
            <span>商品数量</span>
            <span>{{ items.length }} 件</span>
          </div>
          <div class="flex items-center justify-between">
            <span>收货人</span>
            <span>{{ selectedAddress?.receiverName || '未选择' }}</span>
          </div>
          <div class="flex items-start justify-between gap-4">
            <span>收货地址</span>
            <span class="text-right">{{ selectedAddress?.fullAddress || '请选择地址' }}</span>
          </div>
        </div>
        <div class="mt-6 rounded-xl bg-gray-50 p-4">
          <div class="text-sm text-gray-500">应付总额</div>
          <div class="mt-1 text-3xl font-bold text-artisan-600">¥{{ totalAmount.toFixed(2) }}</div>
        </div>
        <button
          @click="handleCheckout"
          :disabled="isCheckingOut || !selectedAddressId"
          class="mt-6 w-full rounded-xl bg-artisan-500 px-4 py-3 text-sm font-medium text-white hover:bg-artisan-600 disabled:cursor-not-allowed disabled:opacity-50"
        >
          {{ isCheckingOut ? '生成订单...' : (selectedAddressId ? '去结算' : '请选择地址') }}
        </button>
      </aside>
    </section>

    <div v-if="showAddressForm" class="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4">
      <div class="w-full max-w-xl rounded-2xl bg-white shadow-2xl animate-fade-in-up">
        <div class="flex items-center justify-between border-b border-gray-100 px-6 py-4">
          <h3 class="text-xl font-bold text-gray-800">{{ editingAddressId ? '编辑地址' : '新增地址' }}</h3>
          <button @click="closeAddressForm" class="text-gray-400 hover:text-gray-600">
            <svg class="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path></svg>
          </button>
        </div>
        <div class="grid grid-cols-1 gap-4 p-6 md:grid-cols-2">
          <input v-model="addressForm.receiverName" class="rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" placeholder="收货人" />
          <input v-model="addressForm.mobile" class="rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" placeholder="联系电话" />
          <input v-model="addressForm.region" class="rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500 md:col-span-2" placeholder="省市区" />
          <input v-model="addressForm.detailAddress" class="rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500 md:col-span-2" placeholder="详细地址" />
          <input v-model="addressForm.postalCode" class="rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" placeholder="邮编" />
          <input v-model="addressForm.label" class="rounded-lg border border-gray-200 px-4 py-2.5 text-sm outline-none focus:ring-2 focus:ring-artisan-500" placeholder="标签，如：家 / 公司" />
          <label class="inline-flex items-center gap-2 text-sm text-gray-600 md:col-span-2">
            <input v-model="addressForm.isDefault" type="checkbox" class="h-4 w-4 rounded border-gray-300 text-artisan-500 focus:ring-artisan-500" />
            设为默认地址
          </label>
        </div>
        <div class="flex justify-end gap-3 border-t border-gray-100 px-6 py-4">
          <button @click="closeAddressForm" class="px-4 py-2 text-sm text-gray-500 hover:text-gray-700">取消</button>
          <button @click="saveAddress" :disabled="savingAddress" class="rounded-lg bg-artisan-500 px-5 py-2 text-sm text-white hover:bg-artisan-600 disabled:cursor-not-allowed disabled:opacity-50">
            {{ savingAddress ? '保存中...' : '保存地址' }}
          </button>
        </div>
      </div>
    </div>

    <FeedbackDialog
      :open="dialog.open"
      :mode="dialog.mode"
      :title="dialog.title"
      :message="dialog.message"
      :confirmText="dialog.confirmText"
      :cancelText="dialog.cancelText"
      :tone="dialog.tone"
      @confirm="handleDialogConfirm"
      @close="closeDialog"
    />
  </div>
</template>
