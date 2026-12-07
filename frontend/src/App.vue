<script setup>
import {
  AlertCircle,
  BookOpen,
  Bot,
  Check,
  ChevronDown,
  Database,
  FileText,
  ImagePlus,
  LoaderCircle,
  Menu,
  MessageSquareCode,
  Plus,
  RefreshCw,
  SendHorizontal,
  Sparkles,
  SquareTerminal,
  User,
  Wrench,
  X,
} from 'lucide-vue-next'
import {
  examples,
  messages,
  input,
  mode,
  loading,
  error,
  health,
  backendOnline,
  sidebarOpen,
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
} from './app-state'

checkHealth()
</script>

<template>
  <div class="app-shell">
    <button
      v-if="sidebarOpen"
      class="sidebar-backdrop"
      aria-label="关闭导航"
      @click="sidebarOpen = false"
    />

    <aside class="sidebar" :class="{ 'is-open': sidebarOpen }" aria-label="功能导航">
      <div class="brand-row">
        <a class="brand" href="#conversation" aria-label="Linux 编程助手首页">
          <span class="brand-mark"><SquareTerminal :size="22" /></span>
          <span><strong>Linux 编程助手</strong><small>LANGCHAIN4J LAB</small></span>
        </a>
        <button class="icon-button mobile-close" aria-label="关闭导航" @click="sidebarOpen = false">
          <X :size="20" />
        </button>
      </div>

      <button class="new-chat" @click="newConversation">
        <Plus :size="18" /> 新建对话
      </button>

      <section class="side-section" aria-labelledby="mode-title">
        <h2 id="mode-title">回答模式</h2>
        <div class="mode-switch" role="group" aria-label="回答模式">
          <button :class="{ active: mode === 'chat' }" @click="mode = 'chat'">
            <MessageSquareCode :size="16" /> 普通对话
          </button>
          <button :class="{ active: mode === 'rag' }" @click="mode = 'rag'">
            <BookOpen :size="16" /> RAG 增强
          </button>
        </div>
      </section>

      <section class="side-section acceptance-section" aria-labelledby="acceptance-title">
        <div class="section-heading">
          <h2 id="acceptance-title">核心验收</h2>
          <span>3 项</span>
        </div>
        <button
          v-for="example in examples"
          :key="example.id"
          class="example-button"
          @click="selectExample(example)"
        >
          <component :is="example.icon" :size="19" />
          <span><strong>{{ example.label }}</strong><small>{{ example.description }}</small></span>
        </button>
      </section>

      <div class="knowledge-status">
        <div class="knowledge-icon"><Database :size="18" /></div>
        <div>
          <strong>本地课程知识库</strong>
          <span v-if="health">{{ health.ragDocuments }} 份 Markdown · {{ health.chapters.length }} 个章节</span>
          <span v-else>启动后端后自动载入</span>
        </div>
        <Check v-if="health" class="status-check" :size="17" aria-label="知识库已载入" />
      </div>
    </aside>

    <main id="conversation" class="conversation-panel">
      <header class="topbar">
        <div class="topbar-title">
          <button class="icon-button menu-button" aria-label="打开导航" @click="sidebarOpen = true">
            <Menu :size="21" />
          </button>
          <div>
            <strong>{{ activeExample?.label || '普通对话' }}</strong>
            <span>{{ mode === 'rag' ? '向量检索本地课程资料并标注来源' : `基于 ${health?.model || '大模型'} 的流式编程问答` }}</span>
          </div>
        </div>
        <div class="connection-group">
          <span class="connection-status" :class="{ online: backendOnline && health?.apiKeyConfigured }">
            <i />{{ statusText }}
          </span>
          <button class="icon-button" aria-label="重新检查后端连接" title="重新连接" @click="checkHealth">
            <RefreshCw :size="17" />
          </button>
        </div>
      </header>

      <div v-if="error" class="error-banner" role="alert">
        <AlertCircle :size="19" />
        <span>{{ error }}</span>
        <button aria-label="关闭错误提示" @click="error = ''"><X :size="17" /></button>
      </div>

      <div ref="messageList" class="message-scroll" aria-live="polite">
        <section v-if="messages.length === 0" class="welcome">
          <div class="welcome-symbol"><Sparkles :size="27" /></div>
          <p class="welcome-kicker">COURSE ASSISTANT / 2026</p>
          <h1>今天想解决什么<br /><span>编程问题？</span></h1>
          <p class="welcome-copy">流式问答、课程向量检索、工具调用与图片理解，都可以在这里直接验收。</p>
          <div class="welcome-examples">
            <button v-for="example in examples" :key="example.id" @click="selectExample(example)">
              <component :is="example.icon" :size="20" />
              <span><strong>{{ example.label }}</strong><small>{{ example.prompt }}</small></span>
              <SendHorizontal :size="16" />
            </button>
          </div>
        </section>

        <div v-else class="messages">
          <article
            v-for="(message, index) in messages"
            :key="index"
            class="message"
            :class="message.role"
          >
            <div class="avatar" :class="message.role">
              <User v-if="message.role === 'user'" :size="18" />
              <Bot v-else :size="19" />
            </div>
            <div class="message-body">
              <div class="message-author">
                <strong>{{ message.role === 'user' ? '你' : 'Linux 编程助手' }}</strong>
                <span v-if="message.model">{{ message.model }}</span>
              </div>
              <img v-if="message.image" class="message-image" :src="message.image" alt="用户上传的图片" />
              <div v-if="message.toolsUsed?.length" class="tool-receipt">
                <Wrench :size="15" />
                已调用工具：
                <strong>{{ message.toolsUsed.map(formatTool).join('、') }}</strong>
              </div>
              <div v-if="message.streaming && !message.content" class="thinking">
                <LoaderCircle class="spin" :size="17" /> 正在思考并生成回答…
              </div>
              <div
                v-else
                class="message-content markdown-body"
                :class="{ 'user-content': message.role === 'user' }"
                v-html="renderMarkdown(message.content)"
              />
              <details v-if="message.sources?.length" class="sources">
                <summary>
                  <span><Database :size="15" /> 引用了 {{ message.sources.length }} 处课程资料</span>
                  <ChevronDown :size="15" />
                </summary>
                <div class="source-list">
                  <div v-for="source in message.sources" :key="source.fileName + source.snippet" class="source-item">
                    <div class="source-title">
                      <FileText :size="16" />
                      <strong>第 {{ source.chapter }} 课 · {{ source.title }}</strong>
                    </div>
                    <p>{{ source.snippet }}</p>
                    <small>{{ source.fileName }} · 相似度 {{ source.score }}</small>
                  </div>
                </div>
              </details>
              <div v-if="message.elapsedMs !== undefined" class="message-meta">
                {{ message.mode === 'rag' ? 'RAG 增强' : message.mode === 'multimodal' ? '图片理解' : '普通对话' }} · {{ (message.elapsedMs / 1000).toFixed(1) }} 秒
              </div>
            </div>
          </article>
        </div>
      </div>

      <div class="composer-area">
        <form class="composer" @submit.prevent="sendMessage">
          <div class="composer-label">
            <ImagePlus v-if="selectedImage" :size="15" />
            <component :is="mode === 'rag' ? BookOpen : MessageSquareCode" v-else :size="15" />
            {{ selectedImage ? '图片理解 · qwen-vl-plus' : mode === 'rag' ? 'RAG 向量增强模式' : '普通流式对话模式' }}
          </div>
          <div v-if="selectedImage" class="image-preview">
            <img :src="selectedImage.dataUrl" alt="待上传图片预览" />
            <div><strong>{{ selectedImage.name }}</strong><small>发送文本与图片，或仅发送图片</small></div>
            <button type="button" class="icon-button" aria-label="移除图片" @click="removeImage"><X :size="17" /></button>
          </div>
          <textarea
            ref="composer"
            v-model="input"
            rows="3"
            maxlength="8000"
            :placeholder="selectedImage ? '询问这张图片，或留空让模型描述图片…' : '输入编程或 Linux 课程问题…'"
            aria-label="对话内容"
            @keydown="onKeydown"
          />
          <input ref="imageInput" class="visually-hidden" type="file" accept="image/*" @change="onImageChange" />
          <div class="composer-footer">
            <button type="button" class="attach-button" aria-label="选择图片" title="图片理解" @click="imageInput?.click()">
              <ImagePlus :size="19" /><span>图片</span>
            </button>
            <span class="keyboard-hint">Enter 发送 · Shift + Enter 换行</span>
            <span class="character-count">{{ input.length }} / 8000</span>
            <button class="send-button" type="submit" :disabled="(!input.trim() && !selectedImage) || loading" aria-label="发送消息">
              <LoaderCircle v-if="loading" class="spin" :size="19" />
              <SendHorizontal v-else :size="19" />
              <span>发送</span>
            </button>
          </div>
        </form>
        <p class="disclaimer">AI 生成的代码请先验证再使用；RAG 回答可展开来源进行核对。</p>
      </div>
    </main>
  </div>
</template>
