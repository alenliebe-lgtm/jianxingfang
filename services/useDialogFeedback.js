import { ref } from 'vue'

const defaultState = () => ({
  open: false,
  mode: 'alert',
  title: '提示',
  message: '',
  confirmText: '确定',
  cancelText: '取消',
  tone: 'primary',
})

export const useDialogFeedback = () => {
  const dialog = ref(defaultState())
  const confirmAction = ref(null)

  const closeDialog = () => {
    dialog.value = defaultState()
    confirmAction.value = null
  }

  const showAlert = (message, options = {}) => {
    confirmAction.value = null
    dialog.value = {
      ...defaultState(),
      open: true,
      mode: 'alert',
      title: options.title || '提示',
      message,
      confirmText: options.confirmText || '知道了',
      tone: options.tone || 'primary',
    }
  }

  const showConfirm = (message, onConfirm, options = {}) => {
    confirmAction.value = onConfirm
    dialog.value = {
      ...defaultState(),
      open: true,
      mode: 'confirm',
      title: options.title || '请确认',
      message,
      confirmText: options.confirmText || '确认',
      cancelText: options.cancelText || '取消',
      tone: options.tone || 'primary',
    }
  }

  const handleDialogConfirm = async () => {
    const mode = dialog.value.mode
    const action = confirmAction.value
    closeDialog()
    if (mode === 'confirm' && typeof action === 'function') {
      await action()
    }
  }

  return {
    dialog,
    showAlert,
    showConfirm,
    closeDialog,
    handleDialogConfirm,
  }
}
