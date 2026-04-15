<script setup>
import { ref, watch, onMounted, onUnmounted, nextTick, reactive, computed } from 'vue'
import {
  getChatMessages,
  sendChatMessage,
  submitProposal,
  getProposals,
  acceptProposal,
  rejectProposal,
  markChatAsRead,
} from '../services/apiService.js'

const props = defineProps({
  requestId: { type: String, default: undefined },
  artisanId: { type: String, default: undefined },
  currentUser: { type: Object, required: true },
  targetUser: { type: Object, required: true },
})

const emit = defineEmits(['close', 'conversation-updated', 'show-notification'])

const messages = ref([])
const proposals = ref([])
const inputText = ref('')
const selectedImage = ref(null)
const isLoading = ref(false)
const messagesEndRef = ref(null)
const fileInputRef = ref(null)
const showProposalForm = ref(false)

const proposalData = reactive({
  title: '',
  description: '',
  price: '',
  estimatedDays: '',
})

const chatPartner = reactive({
  name: props.targetUser.name,
  avatar: props.targetUser.avatar,
  role: props.targetUser.role,
})

let pollingInterval = null
let messageLoadSeq = 0
let proposalLoadSeq = 0
let lastMessageId = null

const canCreateProposal = computed(() => props.currentUser.role === 'artisan')
const canRespondToProposal = computed(() => props.currentUser.role === 'consumer')

const notify = (message) => {
  emit('show-notification', message)
}

const syncChatPartner = () => {
  chatPartner.name = props.targetUser?.name || '聊天对象'
  chatPartner.avatar = props.targetUser?.avatar || 'https://ui-avatars.com/api/?name=Chat&background=ccc'
  chatPartner.role = props.targetUser?.role || 'consumer'
}

const isCurrentConversation = (requestId, artisanId) => {
  const reqMatched = String(props.requestId || '') === String(requestId || '')
  const artisanMatched = String(props.artisanId || '') === String(artisanId || '')
  return reqMatched && artisanMatched
}

const resetConversationState = () => {
  messages.value = []
  proposals.value = []
  inputText.value = ''
  selectedImage.value = null
  showProposalForm.value = false
  lastMessageId = null
}

const stopPolling = () => {
  if (pollingInterval) {
    clearInterval(pollingInterval)
    pollingInterval = null
  }
}

const startPolling = () => {
  stopPolling()
  if (!props.requestId) return
  pollingInterval = setInterval(() => {
    loadMessages(false)
    loadProposals(false)
  }, 3000)
}

const scrollToBottom = async () => {
  await nextTick()
  messagesEndRef.value?.scrollIntoView({ behavior: 'smooth' })
}

const isMe = (msg) => String(msg.senderId) === String(props.currentUser.id)

const findProposal = (proposalId) => proposals.value.find((proposal) => String(proposal.id) === String(proposalId))

const readFileAsDataUrl = (file) => new Promise((resolve, reject) => {
  const reader = new FileReader()
  reader.onload = (event) => resolve(event.target?.result)
  reader.onerror = () => reject(new Error('图片读取失败'))
  reader.readAsDataURL(file)
})

const loadMessages = async (shouldScroll = true) => {
  const requestId = props.requestId
  const artisanId = props.artisanId
  if (!requestId) return

  const seq = ++messageLoadSeq
  try {
    const data = await getChatMessages(requestId, artisanId)
    if (seq !== messageLoadSeq || !isCurrentConversation(requestId, artisanId)) return

    const hasUnread = data.some((message) => !isMe(message) && !message.isRead)
    if (hasUnread) {
      await markChatAsRead(requestId, artisanId).catch((error) => console.error(error))
      if (seq !== messageLoadSeq || !isCurrentConversation(requestId, artisanId)) return
      data.forEach((message) => {
        if (!isMe(message)) message.isRead = true
      })
      emit('conversation-updated')
    }

    messages.value = data

    const otherMessage = data.find((message) => !isMe(message))
    if (otherMessage?.senderName) {
      chatPartner.name = otherMessage.senderName
      chatPartner.avatar = otherMessage.senderAvatar || `https://ui-avatars.com/api/?name=${encodeURIComponent(otherMessage.senderName)}&background=random`
    } else {
      syncChatPartner()
    }

    if (data.length > 0) {
      const currentLastMessage = data[data.length - 1]
      if (shouldScroll || currentLastMessage.id !== lastMessageId) {
        lastMessageId = currentLastMessage.id
        await scrollToBottom()
      }
    }
  } catch (error) {
    console.error('获取聊天记录失败', error)
  }
}

const loadProposals = async (showError = true) => {
  const requestId = props.requestId
  const artisanId = props.artisanId
  if (!requestId) return

  const seq = ++proposalLoadSeq
  try {
    const data = await getProposals(requestId, artisanId)
    if (seq !== proposalLoadSeq || !isCurrentConversation(requestId, artisanId)) return
    proposals.value = data || []
  } catch (error) {
    if (showError) {
      console.error('获取方案列表失败', error)
    }
  }
}

const refreshConversation = async (shouldScroll = true) => {
  await Promise.all([loadMessages(shouldScroll), loadProposals(false)])
  emit('conversation-updated')
}

const handleImageSelect = (event) => {
  if (event.target.files && event.target.files[0]) {
    selectedImage.value = event.target.files[0]
  }
  if (fileInputRef.value) {
    fileInputRef.value.value = ''
  }
}

const handleSendMessage = async () => {
  if ((!inputText.value.trim() && !selectedImage.value) || !props.requestId) return

  isLoading.value = true
  try {
    if (selectedImage.value) {
      const imageUrl = await readFileAsDataUrl(selectedImage.value)
      await sendChatMessage(props.requestId, {
        type: 'image',
        imageUrl,
        artisanId: props.artisanId,
      })
      selectedImage.value = null
    }

    if (inputText.value.trim()) {
      const text = inputText.value.trim()
      inputText.value = ''
      await sendChatMessage(props.requestId, {
        type: 'text',
        content: text,
        artisanId: props.artisanId,
      })
    }

    await refreshConversation()
  } catch (error) {
    console.error('发送消息失败', error)
    notify(error.message || '发送消息失败')
  } finally {
    isLoading.value = false
  }
}

const handleKeyDown = (event) => {
  if (event.key === 'Enter' && !event.shiftKey) {
    event.preventDefault()
    handleSendMessage()
  }
}

const handleSendProposal = async () => {
  if (!props.requestId) {
    notify('当前需求不存在，无法发送方案')
    return
  }
  if (!proposalData.title || !proposalData.price) {
    notify('请先填写方案标题和报价')
    return
  }

  isLoading.value = true
  try {
    await submitProposal(props.requestId, {
      title: proposalData.title,
      description: proposalData.description,
      price: Number(proposalData.price),
      estimatedDays: Number(proposalData.estimatedDays) || undefined,
    })
    Object.assign(proposalData, { title: '', description: '', price: '', estimatedDays: '' })
    showProposalForm.value = false
    await refreshConversation()
    notify('方案已发送')
  } catch (error) {
    notify(error.message || '提交方案失败')
  } finally {
    isLoading.value = false
  }
}

const handleProposalAction = async (proposalId, action) => {
  try {
    if (action === 'accept') {
      await acceptProposal(proposalId)
      notify('已接受方案')
    } else {
      await rejectProposal(proposalId)
      notify('已拒绝方案')
    }
    await refreshConversation(false)
  } catch (error) {
    notify(error.message || '操作失败')
  }
}

const getImagePreview = () => (selectedImage.value ? URL.createObjectURL(selectedImage.value) : '')

onMounted(() => {
  syncChatPartner()
  if (props.requestId) {
    resetConversationState()
    loadMessages()
    loadProposals()
    startPolling()
  }
})

onUnmounted(() => {
  stopPolling()
})

watch(() => [props.requestId, props.artisanId], ([requestId]) => {
  syncChatPartner()
  if (requestId) {
    resetConversationState()
    loadMessages()
    loadProposals()
    startPolling()
  } else {
    resetConversationState()
    stopPolling()
  }
})

watch(() => [props.targetUser?.id, props.targetUser?.name, props.targetUser?.avatar, props.targetUser?.role], () => {
  syncChatPartner()
})
</script>

<template>
  <div class="relative flex h-full flex-col overflow-hidden rounded-2xl border border-gray-100 bg-white shadow-xl">
    <div class="relative z-10 flex items-center justify-between border-b border-gray-100 bg-white px-6 py-4">
      <div class="flex items-center space-x-3">
        <div class="relative">
          <img :src="chatPartner.avatar" alt="Target" class="h-10 w-10 rounded-full border border-gray-200" />
          <span class="absolute bottom-0 right-0 h-3 w-3 rounded-full border-2 border-white bg-green-500"></span>
        </div>
        <div>
          <h3 class="font-bold text-gray-800">{{ chatPartner.name }}</h3>
          <p class="text-xs font-medium text-green-600">在线 | {{ chatPartner.role === 'consumer' ? '客户' : '手工艺人' }}</p>
        </div>
      </div>
      <div class="flex space-x-2">
        <button
          v-if="canCreateProposal"
          @click="showProposalForm = !showProposalForm"
          :class="['flex items-center rounded px-3 py-1.5 text-xs font-medium transition-colors', showProposalForm ? 'bg-gray-100 text-gray-600' : 'bg-artisan-500 text-white hover:bg-artisan-600']"
        >
          <svg class="mr-1 h-4 w-4" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 12h6m-6 4h6m2 5H7a2 2 0 01-2-2V5a2 2 0 012-2h5.586a1 1 0 01.707.293l5.414 5.414a1 1 0 01.293.707V19a2 2 0 01-2 2z"></path></svg>
          发起方案
        </button>
        <button @click="emit('close')" class="text-gray-400 hover:text-gray-600">
          <svg class="h-6 w-6" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path></svg>
        </button>
      </div>
    </div>

    <div v-if="showProposalForm" class="absolute left-4 right-4 top-16 z-20 rounded-xl border border-gray-200 bg-white p-4 shadow-2xl sm:left-auto sm:w-80">
      <h4 class="mb-3 text-sm font-bold text-gray-800">创建定制方案</h4>
      <div class="space-y-3">
        <input v-model="proposalData.title" class="w-full rounded border border-gray-200 p-2 text-sm outline-none focus:ring-1 focus:ring-artisan-500" placeholder="方案标题" />
        <textarea v-model="proposalData.description" :rows="3" class="w-full resize-none rounded border border-gray-200 p-2 text-sm outline-none focus:ring-1 focus:ring-artisan-500" placeholder="方案描述（工艺、材质等）"></textarea>
        <div class="flex gap-2">
          <input v-model="proposalData.price" type="number" class="w-1/2 rounded border border-gray-200 p-2 text-sm outline-none focus:ring-1 focus:ring-artisan-500" placeholder="价格 (元)" />
          <input v-model="proposalData.estimatedDays" type="number" class="w-1/2 rounded border border-gray-200 p-2 text-sm outline-none focus:ring-1 focus:ring-artisan-500" placeholder="工期 (天)" />
        </div>
        <div class="flex justify-end gap-2 pt-2">
          <button type="button" @click="showProposalForm = false" class="px-2 py-1 text-xs text-gray-500 hover:text-gray-800" :disabled="isLoading">取消</button>
          <button
            type="button"
            @click="handleSendProposal"
            :disabled="isLoading || !proposalData.title || !proposalData.price"
            :class="['rounded px-3 py-1.5 text-xs', isLoading || !proposalData.title || !proposalData.price ? 'cursor-not-allowed bg-gray-300 text-gray-500' : 'bg-artisan-500 text-white hover:bg-artisan-600']"
          >
            {{ isLoading ? '发送中...' : '发送方案' }}
          </button>
        </div>
      </div>
    </div>

    <div class="flex-1 space-y-6 overflow-y-auto bg-slate-50 p-6">
      <div v-if="requestId" class="mb-4 text-center text-xs text-gray-400">
        定制需求 #{{ requestId }} 的沟通记录
      </div>
      <div v-if="messages.length === 0" class="flex h-40 flex-col items-center justify-center text-gray-400">
        <svg class="mb-2 h-12 w-12 text-gray-200" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 10h.01M12 10h.01M16 10h.01M9 16H5a2 2 0 01-2-2V6a2 2 0 012-2h14a2 2 0 012 2v8a2 2 0 01-2 2h-5l-5 5v-5z"></path></svg>
        <p class="text-sm">开始沟通定制需求吧</p>
      </div>

      <div v-for="msg in messages" :key="msg.id" :class="['flex', isMe(msg) ? 'justify-end' : 'justify-start']">
        <div :class="['flex max-w-[85%] space-x-3 sm:max-w-[70%]', isMe(msg) ? 'flex-row-reverse space-x-reverse' : 'flex-row']">
          <img :src="isMe(msg) ? currentUser.avatar : (msg.senderAvatar || chatPartner.avatar)" class="mt-1 h-8 w-8 flex-shrink-0 rounded-full" alt="avatar" />
          <div :class="['flex flex-col', isMe(msg) ? 'items-end' : 'items-start']">
            <template v-if="msg.type === 'proposal' && msg.proposalId && findProposal(msg.proposalId)">
              <div class="mt-1 w-64 overflow-hidden rounded-xl border border-gray-100 bg-white shadow-md">
                <div class="flex items-center space-x-2 px-4 pb-2 pt-4">
                  <span class="rounded-lg bg-orange-50 p-1.5 text-orange-500">
                    <svg class="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 12h6m-6 4h6m2 5H7a2 2 0 01-2-2V5a2 2 0 012-2h5.586a1 1 0 01.707.293l5.414 5.414a1 1 0 01.293.707V19a2 2 0 01-2 2z"></path></svg>
                  </span>
                  <span class="text-base font-bold text-gray-800">设计方案</span>
                </div>
                <div class="px-4 pb-4">
                  <h4 class="mb-1 text-xl font-bold text-gray-900">{{ findProposal(msg.proposalId).title }}</h4>
                  <p class="mb-4 line-clamp-2 text-sm leading-relaxed text-gray-500">{{ findProposal(msg.proposalId).description }}</p>
                  <div class="flex items-center justify-between border-t border-gray-50 pt-3">
                    <div>
                      <span class="mb-1 block text-xs text-gray-400">预估价格</span>
                      <span class="text-lg font-bold text-gray-900">¥{{ Number(findProposal(msg.proposalId).price).toLocaleString() }}</span>
                    </div>
                    <div class="text-right">
                      <span class="mb-1 block text-xs text-gray-400">交付周期</span>
                      <span class="text-lg font-bold text-gray-900">{{ findProposal(msg.proposalId).estimatedDays }} 天</span>
                    </div>
                  </div>
                </div>
                <div class="flex items-center justify-center border-t border-gray-100 bg-gray-50 p-3">
                  <div v-if="findProposal(msg.proposalId).status === 'pending' && canRespondToProposal" class="flex w-full space-x-3">
                    <button @click="handleProposalAction(findProposal(msg.proposalId).id, 'reject')" class="flex-1 rounded-lg border border-gray-300 bg-white py-2 text-sm font-medium text-gray-600 transition-colors hover:bg-gray-50">拒绝</button>
                    <button @click="handleProposalAction(findProposal(msg.proposalId).id, 'accept')" class="flex-1 rounded-lg bg-artisan-500 py-2 text-sm font-medium text-white shadow-sm transition-colors hover:bg-artisan-600">接受</button>
                  </div>
                  <span :class="['py-1 text-xs font-medium', findProposal(msg.proposalId).status === 'accepted' ? 'text-green-600' : findProposal(msg.proposalId).status === 'rejected' ? 'text-red-500' : 'text-gray-400']">
                    {{ findProposal(msg.proposalId).status === 'accepted' ? '方案已确认' : findProposal(msg.proposalId).status === 'rejected' ? '方案已拒绝' : '等待确认...' }}
                  </span>
                </div>
              </div>
            </template>
            <div v-else-if="msg.type === 'image' && msg.imageUrl" :class="['max-w-[200px] overflow-hidden rounded-lg border border-gray-100 shadow-sm sm:max-w-xs', isMe(msg) ? 'rounded-br-none' : 'rounded-bl-none']">
              <img :src="msg.imageUrl" alt="发送的图片" class="block h-auto w-full" />
            </div>
            <div v-else :class="['rounded-2xl px-4 py-2 text-sm leading-relaxed shadow-sm', isMe(msg) ? 'rounded-br-none bg-artisan-500 text-white' : 'rounded-bl-none border border-gray-100 bg-white text-gray-700']">
              {{ msg.text }}
            </div>
            <div :class="['mx-1 mt-1 flex items-center space-x-1', isMe(msg) ? 'justify-end' : 'justify-start']">
              <span class="text-[10px] text-gray-400">
                {{ new Date(msg.timestamp).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) }}
              </span>
              <span v-if="isMe(msg) && msg.isRead" class="ml-1 text-[10px] font-medium text-green-500">已读</span>
              <span v-if="isMe(msg) && !msg.isRead" class="ml-1 text-[10px] text-gray-400">未读</span>
            </div>
          </div>
        </div>
      </div>
      <div ref="messagesEndRef"></div>
    </div>

    <div v-if="selectedImage" class="flex items-center border-t border-gray-100 bg-gray-50 px-4 py-2">
      <div class="group relative inline-block">
        <img :src="getImagePreview()" alt="Preview" class="h-20 w-20 rounded-lg border border-gray-200 object-cover shadow-sm" />
        <button @click="selectedImage = null" class="absolute -right-2 -top-2 rounded-full bg-red-500 p-1 text-white shadow-sm transition-colors hover:bg-red-600">
          <svg class="h-3 w-3" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path></svg>
        </button>
      </div>
      <div class="ml-4 text-sm text-gray-500">准备发送一张图片...</div>
    </div>

    <div :class="['bg-white p-4', !selectedImage ? 'border-t border-gray-100' : '']">
      <div class="flex items-end space-x-3">
        <button @click="fileInputRef?.click()" :class="['rounded-full p-2 transition-colors', selectedImage ? 'bg-artisan-50 text-artisan-500' : 'text-gray-400 hover:bg-gray-100 hover:text-gray-600']" title="发送图片">
          <svg class="h-6 w-6" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4 16l4.586-4.586a2 2 0 012.828 0L16 16m-2-2l1.586-1.586a2 2 0 012.828 0L20 14m-6-6h.01M6 20h12a2 2 0 002-2V6a2 2 0 00-2-2H6a2 2 0 00-2 2v12a2 2 0 002 2z"></path></svg>
        </button>
        <input ref="fileInputRef" type="file" class="hidden" accept="image/*" @change="handleImageSelect" />
        <div class="flex flex-1 items-center rounded-2xl border border-gray-200 bg-gray-50 px-4 py-2 transition-all focus-within:border-artisan-500 focus-within:ring-2 focus-within:ring-artisan-500/20">
          <input v-model="inputText" type="text" @keydown="handleKeyDown" placeholder="输入消息..." class="flex-1 border-none bg-transparent text-sm text-gray-700 outline-none placeholder:text-gray-400" :disabled="isLoading" />
        </div>
        <button @click="handleSendMessage" :disabled="(!inputText.trim() && !selectedImage) || isLoading" :class="['rounded-full p-3 shadow-lg transition-all active:scale-95', (!inputText.trim() && !selectedImage) || isLoading ? 'cursor-not-allowed bg-gray-200 text-gray-400' : 'bg-artisan-500 text-white hover:bg-artisan-600']">
          <svg class="h-5 w-5 translate-x-0.5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 19l9 2-9-18-9 18 9-2zm0 0v-8"></path></svg>
        </button>
      </div>
    </div>
  </div>
</template>
