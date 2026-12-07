import { computed, nextTick, ref } from 'vue'
import { BookOpen, ListTree, MessageSquareCode } from 'lucide-vue-next'
import { marked } from 'marked'
import DOMPurify from 'dompurify'

const examples = [
  {
    id: 'chat',
    label: '普通对话',
    description: '流式验证大模型基础问答',
    prompt: '请用 Java 写一个判断素数的方法，并简要说明时间复杂度。',
    icon: MessageSquareCode,
  },
  {
    id: 'rag',
    label: 'RAG 资料问答',
    description: '向量检索本地课程 Markdown',
    prompt: '根据课程资料，如何查看和修改 Linux 文件权限？',
    icon: BookOpen,
  },
  {
    id: 'tool',
    label: '工具调用',
    description: '罗列 Linux 课程章节标题',
    prompt: '请罗列 Linux 课程章节标题',
    icon: ListTree,
  },
]

const messages = ref([])
const input = ref('')
const mode = ref('chat')
const loading = ref(false)
const error = ref('')
const health = ref(null)
const backendOnline = ref(false)
const sidebarOpen = ref(false)
const conversationId = ref(crypto.randomUUID())
const messageList = ref(null)
const composer = ref(null)
const imageInput = ref(null)
const selectedImage = ref(null)
let activeSource = null

const activeExample = computed(() => examples.find((item) => item.id === mode.value))
const statusText = computed(() => {
  if (!backendOnline.value) return '后端未连接'
  return health.value?.apiKeyConfigured ? `${health.value.model} 已配置` : '等待配置 API Key'
})

function renderMarkdown(content) {
  return DOMPurify.sanitize(marked.parse(content || '', { async: false }))
}

async function checkHealth() {
  error.value = ''
  try {
    const response = await fetch('/api/health')
    if (!response.ok) throw new Error('健康检查失败')
    health.value = await response.json()
    backendOnline.value = true
  } catch {
    backendOnline.value = false
    health.value = null
  }
}

function selectExample(example) {
  mode.value = example.id === 'tool' ? 'chat' : example.id
  input.value = example.prompt
  sidebarOpen.value = false
  error.value = ''
  nextTick(() => composer.value?.focus())
}

function onImageChange(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  error.value = ''
  if (!file.type.startsWith('image/')) {
    error.value = '请选择图片文件。'
    return
  }
  if (file.size > 10 * 1024 * 1024) {
    error.value = '图片不能超过 10 MB。'
    return
  }
  const reader = new FileReader()
  reader.onload = () => {
    const dataUrl = String(reader.result)
    selectedImage.value = {
      name: file.name,
      mimeType: file.type,
      dataUrl,
      base64: dataUrl.slice(dataUrl.indexOf(',') + 1),
    }
    nextTick(() => composer.value?.focus())
  }
  reader.onerror = () => {
    error.value = '图片读取失败，请重新选择。'
  }
  reader.readAsDataURL(file)
}

function removeImage() {
  selectedImage.value = null
}

async function sendMessage() {
  const text = input.value.trim()
  if ((!text && !selectedImage.value) || loading.value) return
  if (selectedImage.value) {
    await sendMultimodal(text)
  } else {
    sendStreamingMessage(text)
  }
}

function sendStreamingMessage(text) {
  closeActiveStream()
  error.value = ''
  messages.value.push({ role: 'user', content: text })
  const assistantMessage = {
    role: 'assistant',
    content: '',
    sources: [],
    toolsUsed: [],
    mode: mode.value,
    streaming: true,
  }
  messages.value.push(assistantMessage)
  input.value = ''
  loading.value = true
  scrollToBottom()

  const query = new URLSearchParams({
    message: text,
    conversationId: conversationId.value,
    mode: mode.value,
  })
  const source = new EventSource(`/api/chat/stream?${query}`)
  activeSource = source
  let settled = false

  const finish = () => {
    settled = true
    source.close()
    if (activeSource === source) activeSource = null
    assistantMessage.streaming = false
    loading.value = false
    scrollToBottom()
  }

  source.addEventListener('token', (event) => {
    assistantMessage.content += event.data
    backendOnline.value = true
    scrollToBottom()
  })

  source.addEventListener('meta', (event) => {
    const metadata = JSON.parse(event.data)
    conversationId.value = metadata.conversationId
    Object.assign(assistantMessage, {
      sources: metadata.sources || [],
      toolsUsed: metadata.toolsUsed || [],
      elapsedMs: metadata.elapsedMs,
      model: metadata.model,
      mode: metadata.mode,
    })
    scrollToBottom()
  })

  source.addEventListener('done', (event) => {
    const data = JSON.parse(event.data)
    conversationId.value = data.conversationId || conversationId.value
    finish()
  })

  source.addEventListener('error', (event) => {
    if (settled || !(event instanceof MessageEvent)) return
    let message = '模型调用失败，请检查后端日志。'
    try {
      message = JSON.parse(event.data).message || message
    } catch {
      message = '后端返回了无法识别的错误信息。'
    }
    error.value = message
    if (!assistantMessage.content) {
      messages.value = messages.value.filter((messageItem) => messageItem !== assistantMessage)
    }
    finish()
  })

  source.onerror = () => {
    if (settled) return
    error.value = '流式连接中断，请确认 Java 服务已启动后重试。'
    if (!assistantMessage.content) {
      messages.value = messages.value.filter((messageItem) => messageItem !== assistantMessage)
    }
    finish()
  }
}

async function sendMultimodal(text) {
  closeActiveStream()
  const image = selectedImage.value
  const prompt = text || '请描述这张图片'
  error.value = ''
  messages.value.push({ role: 'user', content: prompt, image: image.dataUrl })
  const assistantMessage = {
    role: 'assistant', content: '', sources: [], toolsUsed: [], streaming: true,
  }
  messages.value.push(assistantMessage)
  input.value = ''
  selectedImage.value = null
  loading.value = true
  scrollToBottom()

  try {
    const response = await fetch('/api/multimodal', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        message: prompt,
        imageBase64: image.base64,
        mimeType: image.mimeType,
      }),
    })
    const body = await response.text()
    let data = {}
    try {
      data = body ? JSON.parse(body) : {}
    } catch {
      if (response.ok) throw new Error('后端返回了无法识别的响应。')
      data = { message: body }
    }
    if (!response.ok) throw new Error(data.message || '图片理解失败，请检查后端日志。')
    Object.assign(assistantMessage, {
      content: data.answer,
      elapsedMs: data.elapsedMs,
      model: data.model,
      mode: 'multimodal',
    })
    backendOnline.value = true
  } catch (requestError) {
    error.value = requestError.message || '无法连接后端，请确认 Java 服务已启动。'
    messages.value = messages.value.filter((messageItem) => messageItem !== assistantMessage)
  } finally {
    assistantMessage.streaming = false
    loading.value = false
    scrollToBottom()
  }
}

function closeActiveStream() {
  if (activeSource) {
    activeSource.close()
    activeSource = null
  }
}

async function newConversation() {
  const previousId = conversationId.value
  closeActiveStream()
  loading.value = false
  messages.value = []
  input.value = ''
  selectedImage.value = null
  error.value = ''
  conversationId.value = crypto.randomUUID()
  sidebarOpen.value = false
  fetch(`/api/chat/${encodeURIComponent(previousId)}`, { method: 'DELETE' }).catch(() => {})
  await nextTick()
  composer.value?.focus()
}

function onKeydown(event) {
  if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
    event.preventDefault()
    sendMessage()
  }
}

function scrollToBottom() {
  nextTick(() => {
    messageList.value?.scrollTo({ top: messageList.value.scrollHeight, behavior: 'smooth' })
  })
}

function formatTool(tool) {
  return tool === 'listLinuxCourseChapters' ? '课程章节查询' : tool
}

window.addEventListener('beforeunload', closeActiveStream)

export {
  examples,
  messages,
  input,
  mode,
  loading,
  error,
  health,
  backendOnline,
  sidebarOpen,
  conversationId,
  messageList,
  composer,
  imageInput,
  selectedImage,
  activeExample,
  statusText,
  renderMarkdown,
  checkHealth,
  selectExample,
  onImageChange,
  removeImage,
  sendMessage,
  newConversation,
  onKeydown,
  formatTool,
}
