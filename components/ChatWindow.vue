<script setup>
import { ref, watch, onMounted, onUnmounted, nextTick, reactive } from 'vue'
import {
  getConversationMessages,
  sendConversationMessage,
  markConversationRead,
  submitProposal,
  getProposals,
  acceptProposal,
  rejectProposal,
  uploadImage,
} from '../services/apiService.js'

const props = defineProps({
  conversationId: { type: String, required: true },
  requirementId: { type: String, default: undefined },
  currentUser: { type: Object, required: true },
  targetUser: { type: Object, required: true },
})

const emit = defineEmits(['close', 'messages-read'])

const messages = ref([])
const inputText = ref('')
const selectedImage = ref(null)
const isLoading = ref(false)
const messagesEndRef = ref(null)
const fileInputRef = ref(null)
const proposals = ref([])

const chatPartner = reactive({
  name: props.targetUser.name,
  avatar: props.targetUser.avatar,
})

const showProposalForm = ref(false)
const proposalData = reactive({
  title: '',
  description: '',
  price: '',
  estimatedDays: ''
})

let pollingInterval = null
let messageLoadSeq = 0
let proposalLoadSeq = 0
let lastMessageId = null

const isCurrentConversation = (conversationId) => {
  return String(props.conversationId || '') === String(conversationId || '')
}

const resetConversationState = () => {
  messages.value = []
  proposals.value = []
  lastMessageId = null
}

const startPolling = () => {
  stopPolling()
  pollingInterval = setInterval(() => {
    if (props.conversationId) {
      loadMessages(false)
      loadProposals(false)
    }
  }, 3000)
}

const stopPolling = () => {
  if (pollingInterval) {
    clearInterval(pollingInterval)
    pollingInterval = null
  }
}

// 加载聊天记录（首屏全量 / 轮询增量）
const loadMessages = async (scrollToBottom = true) => {
  const conversationId = props.conversationId
  if (!conversationId) return

  const seq = ++messageLoadSeq
  try {
    // 轮询时用 afterId 增量；首屏全量
    const afterId = (!scrollToBottom && lastMessageId) ? lastMessageId : null
    const data = await getConversationMessages(conversationId, afterId)
    if (seq !== messageLoadSeq || !isCurrentConversation(conversationId)) return

    if (afterId && data.length > 0) {
      // 增量 append：按 id 去重，避免并发拉取导致同一条消息重复插入
      const existingIds = new Set(messages.value.map(m => String(m.id)))
      const fresh = data.filter(m => !existingIds.has(String(m.id)))
      if (fresh.length > 0) {
        messages.value = [...messages.value, ...fresh]
      }
    } else if (!afterId) {
      messages.value = data
    }

    // 标记对方发送的消息为已读：基于已加载的全部消息判断，
    // 否则增量轮询时 data 为空会导致首屏遗留的未读永远不再重试标记
    const hasUnread = messages.value.some(m => !isMe(m) && !m.isRead)
    if (hasUnread) {
      await markConversationRead(conversationId).catch(e => console.error(e))
      if (seq !== messageLoadSeq || !isCurrentConversation(conversationId)) return
      messages.value.forEach(m => { if (!isMe(m)) m.isRead = true })
      emit('messages-read')
    }

    const otherMsg = messages.value.find(m => !isMe(m))
    if (otherMsg && otherMsg.senderName) {
      chatPartner.name = otherMsg.senderName
      chatPartner.avatar = otherMsg.senderAvatar || `https://ui-avatars.com/api/?name=${encodeURIComponent(otherMsg.senderName)}&background=random`
    }

    if (messages.value.length > 0) {
      const currentLastMessage = messages.value[messages.value.length - 1]
      if (scrollToBottom || currentLastMessage.id !== lastMessageId) {
        lastMessageId = currentLastMessage.id
        await nextTick()
        messagesEndRef.value?.scrollIntoView({ behavior: 'smooth' })
      }
    }
  } catch (error) {
    console.error('获取聊天记录失败', error)
  }
}

const loadProposals = async (showError = true) => {
  const requestId = props.requirementId
  if (!requestId) {
    proposals.value = []
    return
  }
  const seq = ++proposalLoadSeq
  try {
    const data = await getProposals(requestId)
    if (seq !== proposalLoadSeq) return
    proposals.value = data
  } catch (error) {
    if (showError) console.error('获取方案列表失败', error)
  }
}

onMounted(() => {
  if (props.conversationId) {
    resetConversationState()
    loadMessages()
    loadProposals()
    startPolling()
  }
})

onUnmounted(() => {
  stopPolling()
})

watch(() => [props.conversationId, props.requirementId], ([newConvId]) => {
  if (newConvId) {
    resetConversationState()
    loadMessages()
    loadProposals()
    startPolling()
  } else {
    resetConversationState()
    stopPolling()
  }
})

const handleImageSelect = (e) => {
  if (e.target.files && e.target.files[0]) {
    selectedImage.value = e.target.files[0]
  }
  if (fileInputRef.value) {
    fileInputRef.value.value = ''
  }
}

const handleSendMessage = async () => {
  if ((!inputText.value.trim() && !selectedImage.value) || !props.conversationId) return
  isLoading.value = true
  try {
    // 图片和文字都可能存在，先依次发完再统一拉一次，
    // 避免两次并发 loadMessages 用同一个 lastMessageId 导致消息重复
    if (selectedImage.value) {
      const file = selectedImage.value
      selectedImage.value = null
      const data = await uploadImage(file)
      await sendConversationMessage(props.conversationId, { type: 'image', imageUrl: data.url })
    }
    if (inputText.value.trim()) {
      const text = inputText.value
      inputText.value = ''
      await sendConversationMessage(props.conversationId, { type: 'text', content: text })
    }
    await loadMessages(false)
  } catch (error) {
    console.error('发送消息失败', error)
    alert(error.message || '发送消息失败')
  } finally {
    isLoading.value = false
  }
}

const handleKeyDown = (e) => {
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault()
    handleSendMessage()
  }
}

const handleSendProposal = async () => {
  if (!props.requirementId || !proposalData.title || !proposalData.price) {
    if (!props.requirementId) alert('当前会话未关联定制需求，无法发送方案');
    return;
  }
  isLoading.value = true
  try {
    await submitProposal(props.requirementId, {
      title: proposalData.title,
      description: proposalData.description,
      price: Number(proposalData.price),
      estimatedDays: Number(proposalData.estimatedDays) || undefined,
    })
    showProposalForm.value = false
    Object.assign(proposalData, { title: '', description: '', price: '', estimatedDays: '' })
    // 先拉方案列表再拉消息：方案卡片要靠 findProposal 命中 proposals 才能渲染，
    // 否则新方案消息会先以“发送了设计方案”的降级样式闪一下
    await loadProposals()
    await loadMessages(false)
  } catch (error) {
    alert(error.message || '提交方案失败')
  } finally {
    isLoading.value = false
  }
}

const handleProposalAction = async (proposalId, action) => {
  try {
    if (action === 'accept') {
      await acceptProposal(proposalId)
    } else {
      await rejectProposal(proposalId)
    }
    await loadProposals()
    await loadMessages(false)
  } catch (error) {
    alert(error.message || '操作失败')
  }
}

const findProposal = (proposalId) => proposals.value.find(p => String(p.id) === String(proposalId))

const isMe = (msg) => String(msg.senderId) === String(props.currentUser.id)

const getImagePreview = () => selectedImage.value ? URL.createObjectURL(selectedImage.value) : ''
</script>

<template>
  <div class="flex flex-col h-full bg-white rounded-2xl shadow-xl overflow-hidden border border-gray-100 relative">

    <!-- 头部 -->
    <div class="px-6 py-4 border-b border-gray-100 bg-white flex justify-between items-center z-10 relative">
      <div class="flex items-center space-x-3">
        <div class="relative">
          <img :src="chatPartner.avatar" alt="Target" class="w-10 h-10 rounded-full border border-gray-200" />
          <span class="absolute bottom-0 right-0 w-3 h-3 bg-green-500 border-2 border-white rounded-full"></span>
        </div>
        <div>
          <h3 class="font-bold text-gray-800">{{ chatPartner.name }}</h3>
          <p class="text-xs text-green-600 font-medium">在线 | {{ targetUser.role === 'consumer' ? '客户' : '手工艺人' }}</p>
        </div>
      </div>
      <div class="flex space-x-2">
        <button v-if="currentUser.role === 'artisan'" @click="showProposalForm = !showProposalForm" :class="['text-xs px-3 py-1.5 rounded font-medium transition-colors flex items-center', showProposalForm ? 'bg-gray-100 text-gray-600' : 'bg-artisan-500 text-white hover:bg-artisan-600']">
          <svg class="w-4 h-4 mr-1" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 12h6m-6 4h6m2 5H7a2 2 0 01-2-2V5a2 2 0 012-2h5.586a1 1 0 01.707.293l5.414 5.414a1 1 0 01.293.707V19a2 2 0 01-2 2z"></path></svg>
          发起方案
        </button>
        <button @click="emit('close')" class="text-gray-400 hover:text-gray-600">
          <svg class="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path></svg>
        </button>
      </div>
    </div>

    <!-- 方案表单浮层 -->
    <div v-if="showProposalForm" class="absolute top-16 right-4 left-4 sm:left-auto sm:w-80 bg-white rounded-xl shadow-2xl border border-gray-200 z-20 p-4 animate-fade-in-down">
      <h4 class="font-bold text-gray-800 mb-3 text-sm">创建定制方案</h4>
      <div class="space-y-3">
        <input class="w-full text-sm border border-gray-200 rounded p-2 focus:ring-1 focus:ring-artisan-500 outline-none" placeholder="方案标题" v-model="proposalData.title" />
        <textarea class="w-full text-sm border border-gray-200 rounded p-2 focus:ring-1 focus:ring-artisan-500 outline-none resize-none" :rows="3" placeholder="方案描述（工艺、材质等）" v-model="proposalData.description"></textarea>
        <div class="flex gap-2">
          <input type="number" class="w-1/2 text-sm border border-gray-200 rounded p-2 focus:ring-1 focus:ring-artisan-500 outline-none" placeholder="价格 (元)" v-model="proposalData.price" />
          <input type="number" class="w-1/2 text-sm border border-gray-200 rounded p-2 focus:ring-1 focus:ring-artisan-500 outline-none" placeholder="工期 (天)" v-model="proposalData.estimatedDays" />
        </div>
        <div class="flex justify-end gap-2 pt-2 relative z-50">
          <button type="button" @click.prevent="showProposalForm = false" class="text-xs text-gray-500 hover:text-gray-800 px-2 py-1" :disabled="isLoading">取消</button>
          <button type="button" @click.prevent="handleSendProposal" :disabled="isLoading || !proposalData.title || !proposalData.price" :class="['text-xs px-3 py-1.5 rounded', isLoading || !proposalData.title || !proposalData.price ? 'bg-gray-300 text-gray-500 cursor-not-allowed' : 'bg-artisan-500 text-white hover:bg-artisan-600']">
            {{ isLoading ? '发送中...' : '发送方案' }}
          </button>
        </div>
      </div>
    </div>

    <!-- 消息列表 -->
    <div class="flex-1 overflow-y-auto p-6 space-y-6 bg-slate-50">
      <div v-if="requirementId" class="text-center text-xs text-gray-400 mb-4">
        定制需求 #{{ requirementId }} 的沟通记录
      </div>
      <div v-if="messages.length === 0" class="flex flex-col items-center justify-center h-40 text-gray-400">
        <svg class="w-12 h-12 mb-2 text-gray-200" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 10h.01M12 10h.01M16 10h.01M9 16H5a2 2 0 01-2-2V6a2 2 0 012-2h14a2 2 0 012 2v8a2 2 0 01-2 2h-5l-5 5v-5z"></path></svg>
        <p class="text-sm">开始沟通定制需求...</p>
      </div>

      <div v-for="msg in messages" :key="msg.id" :class="['flex', isMe(msg) ? 'justify-end' : 'justify-start']">
        <div :class="['flex max-w-[85%] sm:max-w-[70%]', isMe(msg) ? 'flex-row-reverse space-x-reverse' : 'flex-row', 'space-x-3']">
          <img :src="isMe(msg) ? currentUser.avatar : (msg.senderAvatar || chatPartner.avatar)" class="w-8 h-8 rounded-full flex-shrink-0 mt-1" alt="avatar" />
          <div :class="['flex flex-col', isMe(msg) ? 'items-end' : 'items-start']">
            <!-- 方案卡片 -->
            <template v-if="msg.type === 'proposal' && msg.proposalId">
              <template v-if="findProposal(msg.proposalId)">
                <div class="bg-white rounded-xl shadow-md border border-gray-100 w-64 overflow-hidden mt-1">
                  <div class="flex items-center space-x-2 px-4 pt-4 pb-2">
                    <span class="text-orange-500 bg-orange-50 p-1.5 rounded-lg">
                      <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 12h6m-6 4h6m2 5H7a2 2 0 01-2-2V5a2 2 0 012-2h5.586a1 1 0 01.707.293l5.414 5.414a1 1 0 01.293.707V19a2 2 0 01-2 2z"></path></svg>
                    </span>
                    <span class="font-bold text-gray-800 text-base">设计方案</span>
                  </div>
                  <div class="px-4 pb-4">
                    <h4 class="text-xl font-bold text-gray-900 mb-1">{{ findProposal(msg.proposalId).title }}</h4>
                    <p class="text-gray-500 text-sm mb-4 line-clamp-2 leading-relaxed">{{ findProposal(msg.proposalId).description }}</p>
                    <div class="flex justify-between items-center border-t border-gray-50 pt-3">
                      <div>
                        <span class="text-gray-400 text-xs block mb-1">预估价格</span>
                        <span class="font-bold text-gray-900 text-lg">¥{{ Number(findProposal(msg.proposalId).price).toLocaleString() }}</span>
                      </div>
                      <div class="text-right">
                        <span class="text-gray-400 text-xs block mb-1">交付周期</span>
                        <span class="font-bold text-gray-900 text-lg">{{ findProposal(msg.proposalId).estimatedDays }} 天</span>
                      </div>
                    </div>
                  </div>
                  <div class="bg-gray-50 p-3 flex justify-center items-center border-t border-gray-100">
                    <div v-if="findProposal(msg.proposalId).status === 'pending' && currentUser.role === 'user'" class="flex space-x-3 w-full">
                      <button @click="handleProposalAction(findProposal(msg.proposalId).id, 'reject')" class="flex-1 py-2 border border-gray-300 text-gray-600 bg-white rounded-lg text-sm font-medium hover:bg-gray-50 transition-colors">拒绝</button>
                      <button @click="handleProposalAction(findProposal(msg.proposalId).id, 'accept')" class="flex-1 py-2 bg-artisan-500 text-white rounded-lg text-sm font-medium hover:bg-artisan-600 shadow-sm transition-colors">接受</button>
                    </div>
                    <span v-else :class="['text-xs font-medium py-1', findProposal(msg.proposalId).status === 'accepted' ? 'text-green-600' : findProposal(msg.proposalId).status === 'rejected' ? 'text-red-500' : 'text-gray-400']">
                      {{ findProposal(msg.proposalId).status === 'accepted' ? '✅ 方案已确认' : findProposal(msg.proposalId).status === 'rejected' ? '❌ 方案已拒绝' : '⏳ 等待确认...' }}
                    </span>
                  </div>
                </div>
              </template>
              <div v-else class="py-2 px-4 rounded-2xl text-sm bg-orange-50 text-orange-800 border border-orange-100">
                📋 {{ msg.text || '发送了设计方案' }}
              </div>
            </template>
            <!-- 图片消息 -->
            <div v-else-if="msg.type === 'image' && msg.imageUrl" :class="['overflow-hidden rounded-lg shadow-sm border border-gray-100 max-w-[200px] sm:max-w-xs', isMe(msg) ? 'rounded-br-none' : 'rounded-bl-none']">
              <img :src="msg.imageUrl" alt="发送的图片" class="w-full h-auto block" />
            </div>
            <!-- 文本消息 -->
            <div v-else :class="['py-2 px-4 rounded-2xl text-sm leading-relaxed shadow-sm', isMe(msg) ? 'bg-artisan-500 text-white rounded-br-none' : 'bg-white text-gray-700 border border-gray-100 rounded-bl-none']">
              {{ msg.text }}
            </div>
            <div :class="['flex items-center space-x-1 mt-1 mx-1', isMe(msg) ? 'justify-end' : 'justify-start']">
              <span class="text-[10px] text-gray-400">
                {{ new Date(msg.timestamp).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) }}
              </span>
              <span v-if="isMe(msg) && msg.isRead" class="text-[10px] text-green-500 font-medium ml-1">已读</span>
              <span v-if="isMe(msg) && !msg.isRead" class="text-[10px] text-gray-400 ml-1">未读</span>
            </div>
          </div>
        </div>
      </div>
      <div ref="messagesEndRef"></div>
    </div>

    <!-- 图片预览 -->
    <div v-if="selectedImage" class="px-4 py-2 bg-gray-50 border-t border-gray-100 flex items-center animate-fade-in-up">
      <div class="relative inline-block group">
        <img :src="getImagePreview()" alt="Preview" class="h-20 w-20 object-cover rounded-lg border border-gray-200 shadow-sm" />
        <button @click="selectedImage = null" class="absolute -top-2 -right-2 bg-red-500 text-white rounded-full p-1 shadow-sm hover:bg-red-600 transition-colors transform hover:scale-110">
          <svg class="w-3 h-3" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path></svg>
        </button>
      </div>
      <div class="ml-4 text-sm text-gray-500">准备发送一张图片...</div>
    </div>

    <!-- 输入区域 -->
    <div :class="['p-4 bg-white', !selectedImage ? 'border-t border-gray-100' : '']">
      <div class="flex items-end space-x-3">
        <button @click="fileInputRef?.click()" :class="['p-2 rounded-full transition-colors', selectedImage ? 'text-artisan-500 bg-artisan-50' : 'text-gray-400 hover:text-gray-600 hover:bg-gray-100']" title="发送图片">
          <svg class="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4 16l4.586-4.586a2 2 0 012.828 0L16 16m-2-2l1.586-1.586a2 2 0 012.828 0L20 14m-6-6h.01M6 20h12a2 2 0 002-2V6a2 2 0 00-2-2H6a2 2 0 00-2 2v12a2 2 0 002 2z"></path></svg>
        </button>
        <input type="file" ref="fileInputRef" class="hidden" accept="image/*" @change="handleImageSelect" />
        <div class="flex-1 bg-gray-50 rounded-2xl border border-gray-200 focus-within:ring-2 focus-within:ring-artisan-500/20 focus-within:border-artisan-500 transition-all flex items-center px-4 py-2">
          <input type="text" v-model="inputText" @keydown="handleKeyDown" placeholder="输入消息..." class="flex-1 bg-transparent border-none focus:ring-0 text-gray-700 placeholder-gray-400 text-sm outline-none" :disabled="isLoading" />
        </div>
        <button @click="handleSendMessage" :disabled="(!inputText.trim() && !selectedImage) || isLoading" :class="['p-3 rounded-full shadow-lg transform transition-all active:scale-95', (!inputText.trim() && !selectedImage) ? 'bg-gray-200 text-gray-400 cursor-not-allowed' : 'bg-artisan-500 text-white hover:bg-artisan-600']">
          <svg class="w-5 h-5 translate-x-0.5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 19l9 2-9-18-9 18 9-2zm0 0v-8"></path></svg>
        </button>
      </div>
    </div>
  </div>
</template>
