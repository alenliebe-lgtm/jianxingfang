<script setup>
import { ref, reactive } from 'vue'
import { login, adminLogin, register, registerArtisan, setToken } from '../services/apiService.js'

const emit = defineEmits(['login'])

const mode = ref('login') // 'login' | 'role-selection' | 'register'
const selectedRole = ref('consumer')
const loading = ref(false)

// 错误提示状态
const errorMessage = ref('')
const showError = ref(false)

// 成功提示状态
const successMessage = ref('')
const showSuccess = ref(false)

// 显示错误提示
const displayError = (message) => {
  errorMessage.value = message
  showError.value = true
  setTimeout(() => {
    showError.value = false
  }, 4000)
}

// 显示成功提示
const displaySuccess = (message) => {
  successMessage.value = message
  showSuccess.value = true
  setTimeout(() => {
    showSuccess.value = false
  }, 3000)
}

// 注册表单状态
const registerData = reactive({
  username: '',
  mobile: '',
  password: '',
  skills: '',
  portfolio: '',
  bio: ''
})
const errors = ref({})

// 登录表单错误状态
const loginErrors = ref({
  username: '',
  password: ''
})

// 登录处理
const handleLogin = async (e) => {
  e.preventDefault()
  loading.value = true

  const form = e.target
  const username = form.elements[0].value
  const password = form.elements[1].value

  loginErrors.value = { username: '', password: '' }

  let hasError = false
  if (!username.trim()) {
    loginErrors.value.username = '请输入正确的用户名/账号'
    hasError = true
  }
  if (!password.trim()) {
    loginErrors.value.password = '请输入密码'
    hasError = true
  }

  if (hasError) {
    loading.value = false
    return
  }

  try {
    let response
    let role = 'consumer'

    if (username === 'admin' || username.includes('admin')) {
      response = await adminLogin(username, password)
      role = 'admin'
    } else {
      response = await login(username, password)
      const userRole = response.user.role
      if (userRole === 'artisan') role = 'artisan'
      else if (userRole === 'admin') role = 'admin'
      else role = 'consumer'
    }

    emit('login', role, response.user.name, {
      id: response.user.id,
      name: response.user.name,
      avatar: response.user.avatar || `https://ui-avatars.com/api/?name=${encodeURIComponent(response.user.name)}&background=random`,
    })
  } catch (error) {
    console.error('登录失败', error)
    const errorMsg = error.message || '登录失败，请检查用户名和密码'
    // 根据错误信息判断具体问题
    if (errorMsg.includes('用户名或密码错误')) {
      displayError('账号不存在或密码错误，请重新输入')
    } else if (errorMsg.includes('网络') || errorMsg.includes('fetch')) {
      displayError('网络连接失败，请检查网络后重试')
    } else {
      displayError(errorMsg)
    }
  } finally {
    loading.value = false
  }
}

// 输入变化处理
const handleInputChange = (e) => {
  const { name, value } = e.target
  registerData[name] = value
  if (errors.value[name]) {
    const newErrors = { ...errors.value }
    delete newErrors[name]
    errors.value = newErrors
  }
}

// 注册处理
const handleRegister = async (e) => {
  if (e) e.preventDefault()

  const newErrors = {}
  if (!registerData.username.trim()) newErrors.username = '请输入用户名'
  if (!registerData.mobile.trim()) newErrors.mobile = '请输入手机号'
  if (!registerData.password.trim()) newErrors.password = '请输入密码'

  if (selectedRole.value === 'artisan') {
    if (!registerData.skills.trim()) newErrors.skills = '请填写擅长领域'
    if (!registerData.portfolio.trim()) newErrors.portfolio = '请提供作品集链接'
    if (!registerData.bio.trim()) newErrors.bio = '请填写个人简介'
  }

  if (Object.keys(newErrors).length > 0) {
    errors.value = newErrors
    return
  }

  loading.value = true
  try {
    if (selectedRole.value === 'artisan') {
      await registerArtisan({
        username: registerData.username,
        password: registerData.password,
        mobile: registerData.mobile,
        skills: registerData.skills,
        portfolio: registerData.portfolio,
        bio: registerData.bio
      })
      displaySuccess('注册申请已提交，请等待审核')
    } else {
      await register({
        username: registerData.username,
        password: registerData.password,
        mobile: registerData.mobile,
        nickname: registerData.username
      })
      displaySuccess('注册成功！请登录')
    }
    setTimeout(() => {
      mode.value = 'login'
    }, 1500)
  } catch (error) {
    console.error('注册失败', error)
    const errorMsg = error.message || '注册失败，请重试'
    displayError(errorMsg)
  } finally {
    loading.value = false
  }
}

// 角色选择处理
const handleRoleSelect = (role) => {
  if (role === 'visitor') {
    emit('login', 'visitor', '游客')
    return
  }
  if (role === 'admin') {
    mode.value = 'login'
    return
  }
  selectedRole.value = role
  mode.value = 'register'
  errors.value = {}
}

// 输入框样式
const getInputClass = (fieldName) =>
  `w-full bg-black/20 border ${errors.value[fieldName] ? 'border-red-500 focus:ring-red-500' : 'border-white/10 focus:ring-artisan-500'} rounded-lg px-4 py-2 text-white placeholder-gray-400 focus:outline-none focus:ring-2 focus:bg-black/30 transition-all text-sm`
</script>

<template>
  <div class="min-h-screen flex items-center justify-center relative overflow-hidden">
    <!-- 背景图 -->
    <div class="absolute inset-0 z-0">
      <img
        src="https://images.unsplash.com/photo-1459411552884-841db9b3cc2a?ixlib=rb-1.2.1&auto=format&fit=crop&w=1950&q=80"
        alt="Background"
        class="w-full h-full object-cover"
      />
      <div class="absolute inset-0 bg-gray-900/60 backdrop-blur-sm"></div>
    </div>

    <!-- 右上角切换按钮 -->
    <div class="absolute top-6 right-6 z-20">
      <button
        v-if="mode !== 'login'"
        @click="mode = 'login'"
        class="group flex items-center space-x-2 text-white bg-white/10 hover:bg-white/20 backdrop-blur-md px-5 py-2.5 rounded-full border border-white/10 transition-all shadow-lg hover:shadow-xl"
      >
        <span class="text-sm font-medium tracking-wide">登录 / Login</span>
        <svg class="w-4 h-4 text-gray-300 group-hover:text-white transition-colors" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M11 16l-4-4m0 0l4-4m-4 4h14m-5 4v1a3 3 0 01-3 3H6a3 3 0 01-3-3V7a3 3 0 013-3h7a3 3 0 013 3v1"></path></svg>
      </button>
      <button
        v-else
        @click="mode = 'role-selection'"
        class="group flex items-center space-x-2 text-white bg-white/10 hover:bg-white/20 backdrop-blur-md px-5 py-2.5 rounded-full border border-white/10 transition-all shadow-lg hover:shadow-xl"
      >
        <span class="text-sm font-medium tracking-wide">注册 / Register</span>
        <svg class="w-4 h-4 text-gray-300 group-hover:text-white transition-colors" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M18 9v3m0 0v3m0-3h3m-3 0h-3m-2-5a4 4 0 11-8 0 4 4 0 018 0zM3 20a6 6 0 0112 0v1H3v-1z"></path></svg>
      </button>
    </div>

    <!-- 主卡片 -->
    <div class="relative z-10 bg-white/10 backdrop-blur-md border border-white/20 p-8 rounded-2xl shadow-2xl max-w-md w-full mx-4 text-center animate-fade-in-up transition-all duration-500 my-8">

      <!-- 错误提示 Toast -->
      <transition name="slide-down">
        <div 
          v-if="showError" 
          class="absolute -top-4 left-1/2 -translate-x-1/2 -translate-y-full bg-rose-500/95 backdrop-blur-sm text-white px-6 py-3 rounded-xl shadow-lg flex items-center space-x-3 z-50 min-w-[280px] max-w-[90vw]"
        >
          <svg class="w-5 h-5 flex-shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 8v4m0 4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z" />
          </svg>
          <span class="text-sm font-medium">{{ errorMessage }}</span>
        </div>
      </transition>

      <!-- 成功提示 Toast -->
      <transition name="slide-down">
        <div 
          v-if="showSuccess" 
          class="absolute -top-4 left-1/2 -translate-x-1/2 -translate-y-full bg-emerald-500/95 backdrop-blur-sm text-white px-6 py-3 rounded-xl shadow-lg flex items-center space-x-3 z-50 min-w-[280px] max-w-[90vw]"
        >
          <svg class="w-5 h-5 flex-shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M5 13l4 4L19 7" />
          </svg>
          <span class="text-sm font-medium">{{ successMessage }}</span>
        </div>
      </transition>

      <!-- Logo -->
      <div class="mb-8">
        <div class="w-16 h-16 bg-artisan-500 rounded-xl flex items-center justify-center text-white font-serif font-bold text-3xl mx-auto mb-4 shadow-lg shadow-orange-500/30 transform hover:rotate-6 transition-transform duration-300">
          匠
        </div>
        <h1 class="text-3xl font-serif font-bold text-white mb-2 tracking-wide text-shadow">匠心坊</h1>
        <p class="text-gray-200 text-sm tracking-widest uppercase opacity-80">Handcraft Workshop</p>
      </div>

      <!-- 登录视图 -->
      <div v-if="mode === 'login'" class="animate-fade-in">
        <div class="mb-6">
          <p class="text-gray-300 text-xs font-light">连接每一份匠心与热爱</p>
        </div>
        <form @submit="handleLogin" class="space-y-5">
          <div class="space-y-2 text-left">
            <div class="flex justify-between items-center ml-1">
              <label class="text-xs font-medium text-gray-300 tracking-wider">账号 / Account</label>
              <span v-if="loginErrors.username" class="text-red-400 text-[10px] animate-fade-in pr-1">{{ loginErrors.username }}</span>
            </div>
            <div class="relative group">
              <input
                type="text"
                :class="['w-full bg-black/20 border rounded-lg px-4 py-3 text-white placeholder-gray-400 focus:outline-none focus:ring-2 transition-all', loginErrors.username ? 'border-red-500 focus:ring-red-500 bg-red-900/10' : 'border-white/10 focus:ring-artisan-500 focus:bg-black/30']"
                placeholder="输入用户名 (含'师傅'进入匠人端)"
                @input="loginErrors.username = ''"
              />
              <svg :class="['w-5 h-5 absolute right-3 top-3.5 transition-colors', loginErrors.username ? 'text-red-400' : 'text-gray-400 group-focus-within:text-artisan-500']" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z"></path></svg>
            </div>
          </div>

          <div class="space-y-2 text-left">
            <div class="flex justify-between items-center ml-1">
              <label class="text-xs font-medium text-gray-300 tracking-wider">密码 / Password</label>
              <span v-if="loginErrors.password" class="text-red-400 text-[10px] animate-fade-in pr-1">{{ loginErrors.password }}</span>
            </div>
            <div class="relative group">
              <input
                type="password"
                :class="['w-full bg-black/20 border rounded-lg px-4 py-3 text-white placeholder-gray-400 focus:outline-none focus:ring-2 transition-all', loginErrors.password ? 'border-red-500 focus:ring-red-500 bg-red-900/10' : 'border-white/10 focus:ring-artisan-500 focus:bg-black/30']"
                placeholder="请输入密码"
                @input="loginErrors.password = ''"
              />
              <svg :class="['w-5 h-5 absolute right-3 top-3.5 transition-colors', loginErrors.password ? 'text-red-400' : 'text-gray-400 group-focus-within:text-artisan-500']" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 15v2m-6 4h12a2 2 0 002-2v-6a2 2 0 00-2-2H6a2 2 0 00-2 2v6a2 2 0 002 2zm10-10V7a4 4 0 00-8 0v4h8z"></path></svg>
            </div>
          </div>

          <button
            type="submit"
            :disabled="loading"
            class="w-full bg-gradient-to-r from-artisan-500 to-artisan-600 hover:from-artisan-600 hover:to-artisan-700 text-white font-bold py-3.5 rounded-lg shadow-lg shadow-orange-500/20 transition-all transform hover:scale-[1.02] active:scale-[0.98] mt-6 flex items-center justify-center"
          >
            <svg v-if="loading" class="animate-spin h-5 w-5 text-white" xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24">
              <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"></circle>
              <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"></path>
            </svg>
            <span v-else>登录 / Login</span>
          </button>
        </form>

        <div class="mt-8 flex justify-between text-xs text-gray-400 border-t border-white/10 pt-4">
          <button @click="mode = 'role-selection'" class="hover:text-white transition-colors flex items-center group">
            注册新账号
            <svg class="w-4 h-4 ml-1 opacity-0 group-hover:opacity-100 transition-all transform group-hover:translate-x-1" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M13 7l5 5m0 0l-5 5m5-5H6"></path></svg>
          </button>
          <button class="hover:text-white transition-colors">
            忘记密码?
          </button>
        </div>
      </div>

      <!-- 角色选择视图 -->
      <div v-if="mode === 'role-selection'" class="animate-fade-in">
        <h2 class="text-xl font-bold text-white mb-6">选择您的身份</h2>
        <div class="space-y-3">
          <button @click="handleRoleSelect('consumer')" class="w-full bg-white/5 hover:bg-white/10 border border-white/10 rounded-xl p-4 flex items-center transition-all hover:scale-[1.02] text-left group">
            <div class="w-10 h-10 bg-orange-100 rounded-lg flex items-center justify-center text-orange-600 mr-4 group-hover:bg-orange-500 group-hover:text-white transition-colors">
              <svg class="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M16 11V7a4 4 0 00-8 0v4M5 9h14l1 12H4L5 9z"></path></svg>
            </div>
            <div>
              <h3 class="text-white font-bold">消费者</h3>
              <p class="text-gray-400 text-xs">寻找独一无二的定制手工艺品</p>
            </div>
          </button>

          <button @click="handleRoleSelect('artisan')" class="w-full bg-white/5 hover:bg-white/10 border border-white/10 rounded-xl p-4 flex items-center transition-all hover:scale-[1.02] text-left group">
            <div class="w-10 h-10 bg-blue-100 rounded-lg flex items-center justify-center text-blue-600 mr-4 group-hover:bg-blue-500 group-hover:text-white transition-colors">
              <svg class="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19.428 15.428a2 2 0 00-1.022-.547l-2.384-.477a6 6 0 00-3.86.517l-.318.158a6 6 0 01-3.86.517L6.05 15.21a2 2 0 00-1.806.547M8 4h8l-1 1v5.172a2 2 0 00.586 1.414l5 5c1.26 1.26.367 3.414-1.415 3.414H4.828c-1.782 0-2.674-2.154-1.414-3.414l5-5A2 2 0 009 10.172V5L8 4z"></path></svg>
            </div>
            <div>
              <h3 class="text-white font-bold">手工艺人</h3>
              <p class="text-gray-400 text-xs">入驻平台，展示您的匠心之作</p>
            </div>
          </button>

          <button @click="handleRoleSelect('visitor')" class="w-full bg-white/5 hover:bg-white/10 border border-white/10 rounded-xl p-4 flex items-center transition-all hover:scale-[1.02] text-left group">
            <div class="w-10 h-10 bg-gray-100 rounded-lg flex items-center justify-center text-gray-600 mr-4 group-hover:bg-gray-500 group-hover:text-white transition-colors">
              <svg class="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z"></path><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"></path></svg>
            </div>
            <div>
              <h3 class="text-white font-bold">游客体验</h3>
              <p class="text-gray-400 text-xs">浏览作品，或直接提交定制需求</p>
            </div>
          </button>

          <button @click="handleRoleSelect('admin')" class="w-full bg-black/30 hover:bg-black/40 border border-white/5 rounded-xl p-3 flex items-center justify-center transition-all text-gray-500 hover:text-gray-300 text-sm">
            管理员登录入口
          </button>
        </div>

        <button @click="mode = 'login'" class="mt-6 text-gray-400 text-sm hover:text-white flex items-center justify-center mx-auto">
          <svg class="w-4 h-4 mr-1" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M10 19l-7-7m0 0l7-7m-7 7h18"></path></svg>
          返回登录
        </button>
      </div>

      <!-- 注册表单 -->
      <div v-if="mode === 'register'" class="animate-fade-in text-left">
        <div class="text-center mb-6">
          <h2 class="text-xl font-bold text-white mb-2">
            注册{{ selectedRole === 'consumer' ? '消费者' : '手工艺人' }}账号
          </h2>
          <p class="text-gray-300 text-xs font-light">完善以下信息完成注册</p>
        </div>

        <form @submit="handleRegister" class="space-y-4 max-h-[50vh] overflow-y-auto pr-2 scrollbar-hide">
          <div class="space-y-1">
            <label class="text-xs font-medium text-gray-300 ml-1">
              用户名 <span v-if="errors.username" class="text-red-400 ml-2 text-[10px]">{{ errors.username }}</span>
            </label>
            <input type="text" name="username" :value="registerData.username" @input="handleInputChange" :class="getInputClass('username')" placeholder="设置您的用户名" />
          </div>

          <div class="space-y-1">
            <label class="text-xs font-medium text-gray-300 ml-1">
              手机号 <span v-if="errors.mobile" class="text-red-400 ml-2 text-[10px]">{{ errors.mobile }}</span>
            </label>
            <input type="tel" name="mobile" :value="registerData.mobile" @input="handleInputChange" :class="getInputClass('mobile')" placeholder="请输入手机号码" />
          </div>

          <div class="space-y-1">
            <label class="text-xs font-medium text-gray-300 ml-1">
              密码 <span v-if="errors.password" class="text-red-400 ml-2 text-[10px]">{{ errors.password }}</span>
            </label>
            <input type="password" name="password" :value="registerData.password" @input="handleInputChange" :class="getInputClass('password')" placeholder="设置登录密码" />
          </div>

          <template v-if="selectedRole === 'artisan'">
            <div class="space-y-1 animate-fade-in-up">
              <label class="text-xs font-medium text-gray-300 ml-1">
                擅长领域 <span v-if="errors.skills" class="text-red-400 ml-2 text-[10px]">{{ errors.skills }}</span>
              </label>
              <input type="text" name="skills" :value="registerData.skills" @input="handleInputChange" :class="getInputClass('skills')" placeholder="例如：陶瓷、皮具、木工" />
            </div>
            <div class="space-y-1 animate-fade-in-up" style="animation-delay: 100ms">
              <label class="text-xs font-medium text-gray-300 ml-1">
                作品集链接 <span v-if="errors.portfolio" class="text-red-400 ml-2 text-[10px]">{{ errors.portfolio }}</span>
              </label>
              <input type="url" name="portfolio" :value="registerData.portfolio" @input="handleInputChange" :class="getInputClass('portfolio')" placeholder="https://..." />
            </div>
            <div class="space-y-1 animate-fade-in-up" style="animation-delay: 200ms">
              <label class="text-xs font-medium text-gray-300 ml-1">
                个人简介 <span v-if="errors.bio" class="text-red-400 ml-2 text-[10px]">{{ errors.bio }}</span>
              </label>
              <textarea :rows="3" name="bio" :value="registerData.bio" @input="handleInputChange" :class="getInputClass('bio') + ' resize-none'" placeholder="简短介绍您的手工艺经历和理念"></textarea>
            </div>
          </template>
        </form>

        <div class="mt-4">
          <button
            @click="handleRegister"
            :disabled="loading"
            class="w-full bg-gradient-to-r from-artisan-500 to-artisan-600 hover:from-artisan-600 hover:to-artisan-700 text-white font-bold py-3 rounded-lg shadow-lg shadow-orange-500/20 transition-all transform hover:scale-[1.02] active:scale-[0.98] flex items-center justify-center"
          >
            <svg v-if="loading" class="animate-spin h-5 w-5 text-white" xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24">
              <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"></circle>
              <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"></path>
            </svg>
            <span v-else>立即注册</span>
          </button>
        </div>

        <button @click="mode = 'role-selection'" class="mt-4 text-gray-400 text-sm hover:text-white flex items-center justify-center mx-auto">
          <svg class="w-4 h-4 mr-1" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M10 19l-7-7m0 0l7-7m-7 7h18"></path></svg>
          返回上一步
        </button>
      </div>

    </div>

    <div class="absolute bottom-6 text-gray-500 text-xs text-center w-full font-light tracking-wide">
      © 2023 匠心坊 Craft Workshop. All rights reserved.
    </div>
  </div>
</template>

<style scoped>
.slide-down-enter-active,
.slide-down-leave-active {
  transition: all 0.3s ease;
}

.slide-down-enter-from,
.slide-down-leave-to {
  opacity: 0;
  transform: translate(-50%, -20px);
}
</style>
