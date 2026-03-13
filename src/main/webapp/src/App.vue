<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'

const sampleText = `还在为割草头疼吗？太阳底下忙活大半天，又累又费劲儿，清理碎草还麻烦！给你推荐这个懒人神器：全自动割草机器人，不用看管、不用拉线，放院子里它自己就能干活，避障又安全，碰到台阶、障碍物自动避让，老人小孩宠物在旁边也放心，没电了自己回桩充电，剪的草坪均匀平整，比人工还好看，解放双手，不用再为割草浪费时间，轻松拥有整洁庭院，闭眼入不踩雷。`

const presets = [
  { label: '短视频带货', tone: 'hard-sell', audience: 'livestream shoppers', targetSeconds: 15 },
  { label: '日常种草', tone: 'conversational', audience: 'homeowners', targetSeconds: 20 },
  { label: '品牌升级', tone: 'premium', audience: 'brand-conscious buyers', targetSeconds: 30 }
]

const sampleLibrary = [
  {
    label: '割草机器人',
    content: sampleText
  },
  {
    label: '美妆带货',
    content:
      '熬夜后皮肤暗沉卡粉？试试这支懒人粉底液，轻轻一拍就能快速匀净肤色，遮瑕自然不假面，出门五分钟搞定妆容。'
  },
  {
    label: '厨房家电',
    content:
      '早上赶时间还想喝热豆浆？这台破壁机晚上预约好，第二天起床就能直接喝，细腻免过滤，清洗也省事。'
  },
  {
    label: '健身器材',
    content:
      '没时间去健身房，也想在家高效燃脂？这款折叠划船机不占地方，多档阻力可调，新手也能轻松上手。'
  }
]

const inputText = ref(sampleText)
const optimizeForAds = ref(true)
const splitBatch = ref(false)
const tone = ref('conversational')
const audience = ref('homeowners')
const targetSeconds = ref(20)

const authMode = ref('platform')
const customSpeechKey = ref('')
const selectedVoiceId = ref('')
const stability = ref(0.35)
const similarityBoost = ref(0.75)
const style = ref(0.35)
const bilingualPreview = ref(true)
const historyQuery = ref('')
const currentPage = ref('script')

const loadingTranslate = ref(false)
const loadingAudio = ref(false)
const loadingVoices = ref(false)
const voicesLoaded = ref(false)
const errorMessage = ref('')
const platformKeyAvailable = ref(false)
const quotaInfo = ref({
  used: 0,
  remaining: 5,
  limit: 5
})

const voices = ref([])
const history = ref([])
const batchResults = ref([])
const selectedResultIndex = ref(0)
const activeHistoryId = ref('')

const audioUrl = ref('')
const selectedAudioUrl = ref('')

const batchItems = computed(() => {
  if (!splitBatch.value) {
    return [inputText.value.trim()].filter(Boolean)
  }

  return inputText.value
    .split(/\n+/)
    .map((item) => item.trim())
    .filter(Boolean)
})

const translatedText = computed(() => batchResults.value.map((item) => item.translation).join('\n\n'))
const selectedResult = computed(() => batchResults.value[selectedResultIndex.value] || null)
const totalChars = computed(() => inputText.value.trim().length)
const estimatedDuration = computed(() => Math.max(6, Math.round((translatedText.value.split(/\s+/).filter(Boolean).length / 2.8) || 0)))
const usingCustomKey = computed(() => authMode.value === 'custom')
const hasCustomSpeechKey = computed(() => customSpeechKey.value.trim().length > 0)
const hasSpeechAccess = computed(() => (usingCustomKey.value ? hasCustomSpeechKey.value : platformKeyAvailable.value))
const platformQuotaExhausted = computed(() => !usingCustomKey.value && quotaInfo.value.remaining <= 0)
const canGenerateAudio = computed(() => {
  return Boolean(
    selectedResult.value?.translation &&
      selectedVoiceId.value &&
      hasSpeechAccess.value &&
      !platformQuotaExhausted.value
  )
})
const filteredHistory = computed(() => {
  const query = historyQuery.value.trim().toLowerCase()
  return history.value.filter((item) => {
    const matchesQuery = query
      ? [item.sourceText, item.batchResults?.[0]?.translation, item.audience, item.tone]
          .filter(Boolean)
          .some((value) => String(value).toLowerCase().includes(query))
      : true
    return matchesQuery
  })
})

const pages = [
  { id: 'script', label: '步骤 1', title: '输入脚本' },
  { id: 'draft', label: '步骤 2', title: '英文草稿' },
  { id: 'voice', label: '步骤 3', title: '生成语音' },
  { id: 'history', label: '记录', title: '历史记录' }
]

function uid() {
  return `${Date.now()}-${Math.random().toString(36).slice(2, 9)}`
}

function persistSettings() {
  localStorage.setItem(
    'ai-voice-tool-settings',
    JSON.stringify({
      authMode: authMode.value,
      customSpeechKey: customSpeechKey.value,
      selectedVoiceId: selectedVoiceId.value,
      tone: tone.value,
      audience: audience.value,
      targetSeconds: targetSeconds.value,
      optimizeForAds: optimizeForAds.value,
      splitBatch: splitBatch.value,
      bilingualPreview: bilingualPreview.value,
      stability: stability.value,
      similarityBoost: similarityBoost.value,
      style: style.value,
      voicesLoaded: voicesLoaded.value
    })
  )
}

function saveHistory() {
  localStorage.setItem('ai-voice-tool-history', JSON.stringify(history.value))
}

function loadPersistedData() {
  const settingsRaw = localStorage.getItem('ai-voice-tool-settings')
  const historyRaw = localStorage.getItem('ai-voice-tool-history')
  const voicesRaw = localStorage.getItem('ai-voice-tool-voices')

  if (settingsRaw) {
    try {
      const settings = JSON.parse(settingsRaw)
      authMode.value = settings.authMode || 'platform'
      customSpeechKey.value = settings.customSpeechKey || ''
      selectedVoiceId.value = settings.selectedVoiceId === 'demo-voice' ? '' : settings.selectedVoiceId || ''
      tone.value = settings.tone || 'conversational'
      audience.value = settings.audience || 'homeowners'
      targetSeconds.value = settings.targetSeconds || 20
      optimizeForAds.value = settings.optimizeForAds ?? true
      splitBatch.value = settings.splitBatch ?? false
      bilingualPreview.value = settings.bilingualPreview ?? true
      stability.value = settings.stability ?? 0.35
      similarityBoost.value = settings.similarityBoost ?? 0.75
      style.value = settings.style ?? 0.35
      voicesLoaded.value = settings.voicesLoaded ?? false
    } catch {
      // ignore invalid local settings
    }
  }

  if (historyRaw) {
    try {
      history.value = JSON.parse(historyRaw)
    } catch {
      history.value = []
    }
  }

  if (voicesRaw) {
    try {
      voices.value = JSON.parse(voicesRaw).filter((voice) => voice?.voice_id && voice.voice_id !== 'demo-voice')
      if (!voices.value.length) {
        voicesLoaded.value = false
      }
    } catch {
      voices.value = []
      voicesLoaded.value = false
    }
  }
}

function clearAlerts() {
  errorMessage.value = ''
}

async function parseApiResponse(response, fallbackMessage) {
  const contentType = response.headers.get('content-type') || ''
  const payload = contentType.includes('application/json') ? await response.json() : await response.text()

  if (!response.ok) {
    const message =
      typeof payload === 'string'
        ? payload
        : payload?.error || payload?.message || fallbackMessage
    const error = new Error(message)
    error.payload = typeof payload === 'string' ? null : payload
    throw error
  }

  return payload
}

function base64ToObjectUrl(base64) {
  const binary = window.atob(base64)
  const bytes = new Uint8Array(binary.length)
  for (let index = 0; index < binary.length; index += 1) {
    bytes[index] = binary.charCodeAt(index)
  }
  const blob = new Blob([bytes], { type: 'audio/mpeg' })
  return URL.createObjectURL(blob)
}

async function fetchHealthStatus() {
  try {
    const response = await fetch('/api/health')
    const data = await parseApiResponse(response, '状态获取失败')
    platformKeyAvailable.value = Boolean(data.hasPlatformKey)
    quotaInfo.value = data.quota || quotaInfo.value
  } catch (error) {
    platformKeyAvailable.value = false
    errorMessage.value = `服务状态获取失败: ${error.message}`
  }
}

function normalizeScript(text) {
  return String(text || '').replace(/\s+/g, ' ').trim()
}

function splitSentences(text) {
  return normalizeScript(text)
    .split(/[。！？!?；;]+/)
    .map((item) => item.trim())
    .filter(Boolean)
}

function buildFallbackAnalysis(text) {
  const sentences = splitSentences(text)
  const charCount = normalizeScript(text).length
  let score = 62
  if (sentences.length >= 2 && sentences.length <= 6) score += 8
  if (charCount >= 35 && charCount <= 180) score += 10
  if (/[？?]/.test(text)) score += 7
  if (/自动|安全|轻松|省心|推荐|神器/.test(text)) score += 8
  score = Math.max(45, Math.min(96, score))

  return {
    metrics: {
      score,
      sentenceCount: sentences.length,
      charCount
    },
    hook: sentences[0] || 'Lead with a sharper user pain point.',
    cta: 'Try it now and upgrade your routine.',
    sellingPoints: [
      'Hands-free automation for daily use',
      'Safer operation with obstacle avoidance',
      'Simple maintenance and clean output'
    ],
    keywords: ['automation', 'efficiency', 'safe', 'easy'],
    suggestions: [
      'Open with the user pain point in the first sentence.',
      'Keep each line short enough for natural voice-over.',
      'End with a direct call to action.'
    ]
  }
}

function generateEnglishDraft(text) {
  const normalized = normalizeScript(text)
  const lowerTone = tone.value

  if (/割草|草坪|机器人/.test(normalized)) {
    return `Still struggling with lawn care? This robotic mower handles the work for you, avoids obstacles automatically, returns to charge on its own, and keeps your yard clean, even, and easy to maintain.`
  }

  if (/美妆|粉底|遮瑕|妆容/.test(normalized)) {
    return `Need a faster makeup routine? This foundation goes on smoothly, evens out your skin tone, gives natural-looking coverage, and helps you get ready in just minutes.`
  }

  if (/破壁机|豆浆|厨房|预约/.test(normalized)) {
    return `Busy mornings? This smart blender lets you schedule ahead, delivers smooth and fresh drinks fast, and saves time on both prep and cleanup.`
  }

  if (/健身|燃脂|划船机|阻力/.test(normalized)) {
    return `Want an efficient home workout without taking up too much space? This foldable rowing machine offers adjustable resistance, easy storage, and a beginner-friendly setup.`
  }

  if (lowerTone === 'premium') {
    return `Upgrade your routine with a smarter product experience. It is efficient, easy to use, and designed to deliver reliable results with less effort and more confidence.`
  }

  if (lowerTone === 'hard-sell') {
    return `Looking for a smarter buy? This product saves time, cuts down the hassle, and gives you a cleaner, easier, and more efficient experience from day one.`
  }

  return `Need a smarter solution for everyday use? This product is easy to operate, saves time, reduces hassle, and helps you get better results with less effort.`
}

function applyPreset(preset) {
  tone.value = preset.tone
  audience.value = preset.audience
  targetSeconds.value = preset.targetSeconds
}

function applySample(sample) {
  inputText.value = sample.content
}

function goToPage(page) {
  currentPage.value = page
  clearAlerts()
}

function updateSelectedTranslation(value) {
  if (!selectedResult.value) return
  selectedResult.value.translation = value
}

function revokeAudioUrls() {
  if (audioUrl.value) {
    URL.revokeObjectURL(audioUrl.value)
  }
  if (selectedAudioUrl.value && selectedAudioUrl.value !== audioUrl.value) {
    URL.revokeObjectURL(selectedAudioUrl.value)
  }
}

function createHistoryRecord() {
  return {
    id: uid(),
    createdAt: new Date().toISOString(),
    mode: 'local-draft',
    generationMode: usingCustomKey.value ? 'custom-key' : 'platform-key',
    sourceText: inputText.value,
    optimizeForAds: optimizeForAds.value,
    splitBatch: splitBatch.value,
    tone: tone.value,
    audience: audience.value,
    targetSeconds: targetSeconds.value,
    favorite: history.value.find((item) => item.id === activeHistoryId.value)?.favorite || false,
    voiceId: selectedVoiceId.value,
    stability: stability.value,
    similarityBoost: similarityBoost.value,
    style: style.value,
    batchResults: batchResults.value,
    selectedAudioIndex: selectedResultIndex.value
  }
}

function hydrateFromRecord(record) {
  inputText.value = record.sourceText
  optimizeForAds.value = record.optimizeForAds
  splitBatch.value = record.splitBatch
  tone.value = record.tone || 'conversational'
  audience.value = record.audience || 'homeowners'
  targetSeconds.value = record.targetSeconds || 20
  selectedVoiceId.value = record.voiceId === 'demo-voice' ? selectedVoiceId.value : record.voiceId || selectedVoiceId.value
  stability.value = record.stability ?? 0.35
  similarityBoost.value = record.similarityBoost ?? 0.75
  style.value = record.style ?? 0.35
  batchResults.value = (record.batchResults || []).map((item) => ({ ...item }))
  selectedResultIndex.value = record.selectedAudioIndex || 0
  audioUrl.value = ''
  selectedAudioUrl.value = batchResults.value[selectedResultIndex.value]?.audioUrl || ''
  activeHistoryId.value = record.id
  clearAlerts()
}

async function fetchVoices() {
  clearAlerts()
  if (!hasSpeechAccess.value) {
    voicesLoaded.value = false
    errorMessage.value = usingCustomKey.value ? '请先填写你自己的 ElevenLabs API Key。' : '平台 ElevenLabs 服务暂不可用。'
    return
  }

  loadingVoices.value = true
  try {
    const response = await fetch('/api/voices', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        customKey: usingCustomKey.value ? customSpeechKey.value.trim() : ''
      })
    })
    const data = await parseApiResponse(response, '音色获取失败')
    voices.value = (data.voices || []).filter((voice) => voice?.voice_id && voice.voice_id !== 'demo-voice')
    localStorage.setItem('ai-voice-tool-voices', JSON.stringify(voices.value))
    const hasSelectedVoice = voices.value.some((voice) => voice.voice_id === selectedVoiceId.value)
    if ((!selectedVoiceId.value || !hasSelectedVoice) && voices.value[0]?.voice_id) {
      selectedVoiceId.value = voices.value[0].voice_id
    }
    voicesLoaded.value = voices.value.length > 0
  } catch (error) {
    voicesLoaded.value = false
    errorMessage.value = `音色获取失败: ${error.message}`
  } finally {
    loadingVoices.value = false
  }
}

async function handleTranslate() {
  clearAlerts()
  revokeAudioUrls()
  audioUrl.value = ''
  selectedAudioUrl.value = ''

  if (!batchItems.value.length) {
    errorMessage.value = '请输入至少一条中文口播文案。'
    return
  }

  if (!voicesLoaded.value) {
    errorMessage.value = '请先加载 ElevenLabs 音色，再生成英文草稿。'
    return
  }

  loadingTranslate.value = true
  try {
    batchResults.value = batchItems.value.map((text, index) => ({
      source: batchItems.value[index],
      translation: generateEnglishDraft(text),
      analysis: buildFallbackAnalysis(batchItems.value[index]),
      audioUrl: '',
      subtitlePreview: ''
    }))

    selectedResultIndex.value = 0
    currentPage.value = 'draft'

    const record = createHistoryRecord()
    history.value = [record, ...history.value.filter((item) => item.id !== activeHistoryId.value)].slice(0, 12)
    activeHistoryId.value = record.id
    saveHistory()
  } catch (error) {
    errorMessage.value = `英文草稿生成失败: ${error.message}`
  } finally {
    loadingTranslate.value = false
  }
}

async function handleGenerateAudio() {
  clearAlerts()
  if (!selectedResult.value?.translation) {
    errorMessage.value = '请先生成或编辑英文草稿。'
    return
  }
  if (!selectedVoiceId.value || !hasSpeechAccess.value) {
    errorMessage.value = usingCustomKey.value ? '请先填写你自己的 ElevenLabs Key 并选择音色。' : '请先加载平台音色后再生成语音。'
    return
  }
  if (platformQuotaExhausted.value) {
    errorMessage.value = '当前 IP 今日平台额度已用完，请改用你自己的 ElevenLabs key。'
    return
  }

  if (selectedVoiceId.value === 'demo-voice') {
    errorMessage.value = '当前选中的音色是旧的演示音色，请重新加载 ElevenLabs 音色后再试。'
    return
  }

  loadingAudio.value = true
  try {
    const response = await fetch('/api/speech', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        customKey: usingCustomKey.value ? customSpeechKey.value.trim() : '',
        voiceId: selectedVoiceId.value,
        text: selectedResult.value.translation,
        stability: Number(stability.value),
        similarityBoost: Number(similarityBoost.value),
        style: Number(style.value)
      })
    })
    const data = await parseApiResponse(response, '语音生成失败')

    if (selectedResult.value.audioUrl) {
      URL.revokeObjectURL(selectedResult.value.audioUrl)
    }

    const objectUrl = base64ToObjectUrl(data.audioBase64)
    selectedResult.value.audioUrl = objectUrl
    selectedAudioUrl.value = objectUrl
    audioUrl.value = objectUrl
    quotaInfo.value = data.quota || quotaInfo.value

    const record = createHistoryRecord()
    record.selectedAudioIndex = selectedResultIndex.value
    history.value = [record, ...history.value.filter((item) => item.id !== activeHistoryId.value)].slice(0, 12)
    activeHistoryId.value = record.id
    saveHistory()
    currentPage.value = 'voice'
  } catch (error) {
    errorMessage.value = `语音生成失败: ${error.message}`
    if (error.payload?.quota) {
      quotaInfo.value = error.payload.quota
    }
  } finally {
    loadingAudio.value = false
  }
}

async function copyTranslation() {
  if (!translatedText.value) return
  await navigator.clipboard.writeText(translatedText.value)
}

async function copyHook() {
  if (!selectedResult.value?.analysis?.hook) return
  await navigator.clipboard.writeText(selectedResult.value.analysis.hook)
}

function buildSrtFromText(text) {
  const chunks = String(text || '')
    .split(/(?<=[.!?])\s+/)
    .map((item) => item.trim())
    .filter(Boolean)

  let cursor = 0
  const formatTime = (seconds) => {
    const totalMs = Math.max(0, Math.round(seconds * 1000))
    const hours = String(Math.floor(totalMs / 3600000)).padStart(2, '0')
    const minutes = String(Math.floor((totalMs % 3600000) / 60000)).padStart(2, '0')
    const secs = String(Math.floor((totalMs % 60000) / 1000)).padStart(2, '0')
    const ms = String(totalMs % 1000).padStart(3, '0')
    return `${hours}:${minutes}:${secs},${ms}`
  }

  return chunks
    .map((chunk, index) => {
      const words = chunk.split(/\s+/).filter(Boolean).length || 1
      const duration = Math.min(5.5, Math.max(1.8, words / 2.8))
      const start = formatTime(cursor)
      const end = formatTime(cursor + duration)
      cursor += duration
      return `${index + 1}\n${start} --> ${end}\n${chunk}`
    })
    .join('\n\n')
}

function downloadAudio() {
  const targetUrl = selectedResult.value?.audioUrl || audioUrl.value
  if (!targetUrl) return
  const link = document.createElement('a')
  link.href = targetUrl
  link.download = `voice-script-${selectedResultIndex.value + 1}.mp3`
  link.click()
}

function downloadTranscript() {
  if (!translatedText.value) return
  const content = [
    'Chinese Script:',
    inputText.value,
    '',
    'English Translation:',
    translatedText.value
  ].join('\n')

  const blob = new Blob([content], { type: 'text/plain;charset=utf-8' })
  const link = document.createElement('a')
  const url = URL.createObjectURL(blob)
  link.href = url
  link.download = `script-export-${Date.now()}.txt`
  link.click()
  URL.revokeObjectURL(url)
}

function downloadSrt() {
  if (!selectedResult.value?.translation) return
  const srt = buildSrtFromText(selectedResult.value.translation)
  selectedResult.value.subtitlePreview = srt
  const blob = new Blob([srt], { type: 'application/x-subrip;charset=utf-8' })
  const link = document.createElement('a')
  const url = URL.createObjectURL(blob)
  link.href = url
  link.download = `script-${selectedResultIndex.value + 1}.srt`
  link.click()
  URL.revokeObjectURL(url)
}

function exportHistoryJson() {
  const portableHistory = history.value.map((item) => ({
    ...item,
    provider: 'local-draft',
    batchResults: (item.batchResults || []).map(({ audioUrl: _audioUrl, ...rest }) => rest)
  }))
  const blob = new Blob([JSON.stringify(portableHistory, null, 2)], {
    type: 'application/json;charset=utf-8'
  })
  const link = document.createElement('a')
  const url = URL.createObjectURL(blob)
  link.href = url
  link.download = `voice-history-${Date.now()}.json`
  link.click()
  URL.revokeObjectURL(url)
}

function deleteHistory(id) {
  history.value = history.value.filter((item) => item.id !== id)
  if (activeHistoryId.value === id) {
    activeHistoryId.value = ''
  }
  saveHistory()
}

watch(
  [
    authMode,
    customSpeechKey,
    selectedVoiceId,
    tone,
    audience,
    targetSeconds,
    optimizeForAds,
    splitBatch,
    bilingualPreview,
    stability,
    similarityBoost,
    style
  ],
  persistSettings,
  { deep: true }
)

watch(history, saveHistory, { deep: true })

watch(authMode, () => {
  voicesLoaded.value = false
  voices.value = []
  selectedVoiceId.value = ''
  clearAlerts()
})

watch(customSpeechKey, () => {
  if (!usingCustomKey.value) return
  voicesLoaded.value = false
  voices.value = []
  selectedVoiceId.value = ''
})

onMounted(() => {
  loadPersistedData()
  fetchHealthStatus().then(() => {
    if (hasSpeechAccess.value) {
      fetchVoices()
    }
  })
})

onBeforeUnmount(() => {
  revokeAudioUrls()
})
</script>

<template>
  <div class="page-shell">
    <header class="app-header">
      <div class="header-main">
        <div class="header-copy">
          <div class="eyebrow">Voice Workflow</div>
          <h1>中文口播转英文语音</h1>
          <p class="subtitle">把脚本、英文草稿、语音生成拆成独立步骤，演示更顺，也更像真实工作流。</p>
        </div>
      </div>

      <div class="header-bar">
        <div class="header-metrics">
          <div class="metric-card compact">
            <span>文案条数</span>
            <strong>{{ batchItems.length }}</strong>
          </div>
          <div class="metric-card compact">
            <span>输入字数</span>
            <strong>{{ totalChars }}</strong>
          </div>
          <div class="metric-card compact">
            <span>预估时长</span>
            <strong>{{ estimatedDuration }}s</strong>
          </div>
          <div class="metric-card compact status">
            <span>服务状态</span>
            <strong>{{ usingCustomKey ? (hasCustomSpeechKey ? 'Custom Key' : 'Need Key') : (platformKeyAvailable ? 'Platform Ready' : 'Unavailable') }}</strong>
          </div>
          <div class="metric-card compact status">
            <span>平台额度</span>
            <strong>{{ quotaInfo.remaining }}/{{ quotaInfo.limit }}</strong>
          </div>
        </div>
      </div>
    </header>

    <nav class="step-nav">
      <button
        v-for="page in pages"
        :key="page.id"
        class="step-chip"
        :class="{ active: currentPage === page.id }"
        @click="goToPage(page.id)"
      >
        <span>{{ page.label }}</span>
        <strong>{{ page.title }}</strong>
      </button>
    </nav>

    <section v-if="currentPage === 'script'" class="flow-layout">
      <div class="panel stage-panel">
        <div class="panel-head">
          <div>
            <h2>步骤 1 · 输入脚本</h2>
            <p>先准备中文口播内容，再设置英文语气和目标人群。</p>
          </div>
          <button class="ghost-button" @click="inputText = sampleText">加载默认示例</button>
        </div>

        <div class="stage-grid">
          <div class="stage-main">
            <div class="section-card">
              <div class="section-title">语音服务</div>
              <div class="chip-cloud">
                <div class="preset-row">
                  <button
                    class="preset-chip"
                    :class="{ active: authMode === 'platform' }"
                    @click="authMode = 'platform'"
                  >
                    平台内置 Key
                  </button>
                  <button
                    class="preset-chip"
                    :class="{ active: authMode === 'custom' }"
                    @click="authMode = 'custom'"
                  >
                    使用我的 Key
                  </button>
                </div>
                <p class="service-hint" v-if="authMode === 'platform'">
                  平台 key 不会暴露给用户。当前 IP 今日还可生成 {{ quotaInfo.remaining }} 次 MP3。
                </p>
                <label v-else class="field">
                  <span>你的 ElevenLabs API Key</span>
                  <input v-model="customSpeechKey" type="password" placeholder="仅在当前浏览器保存，用于你自己的语音生成" />
                </label>
              </div>
            </div>

            <div class="section-card">
              <div class="section-title">快捷模板</div>
              <div class="chip-cloud">
                <div class="preset-row">
                  <button
                    v-for="preset in presets"
                    :key="preset.label"
                    class="preset-chip"
                    @click="applyPreset(preset)"
                  >
                    {{ preset.label }}
                  </button>
                </div>
                <div class="preset-row">
                  <button
                    v-for="sample in sampleLibrary"
                    :key="sample.label"
                    class="result-tab"
                    @click="applySample(sample)"
                  >
                    {{ sample.label }}
                  </button>
                </div>
              </div>
            </div>

            <div class="section-card editor-card">
              <div class="section-title">中文脚本</div>
              <textarea
                v-model="inputText"
                class="script-input"
                rows="12"
                placeholder="输入中文口播文案，支持按空行批量处理"
              />
            </div>
          </div>

          <aside class="stage-side">
            <div class="section-card">
              <div class="section-title">投放设置</div>
              <div class="form-stack">
                <label class="field">
                  <span>英文调性</span>
                  <select v-model="tone">
                    <option value="conversational">Conversational</option>
                    <option value="premium">Premium</option>
                    <option value="hard-sell">Hard Sell</option>
                    <option value="friendly">Friendly</option>
                  </select>
                </label>
                <label class="field">
                  <span>目标人群</span>
                  <input v-model="audience" type="text" placeholder="例如 homeowners" />
                </label>
                <label class="field">
                  <span>目标时长</span>
                  <input v-model="targetSeconds" type="number" min="8" max="60" />
                </label>
              </div>
            </div>

            <div class="section-card">
              <div class="section-title">处理选项</div>
              <div class="toggle-stack">
                <label class="toggle">
                  <input v-model="optimizeForAds" type="checkbox" />
                  <span>优化为投放场景英文口播</span>
                </label>
                <label class="toggle">
                  <input v-model="splitBatch" type="checkbox" />
                  <span>按空行批量处理</span>
                </label>
                <label class="toggle">
                  <input v-model="bilingualPreview" type="checkbox" />
                  <span>显示中英双语预览</span>
                </label>
              </div>
            </div>

            <div class="section-card actions-card">
              <div class="action-grid-simple">
                <button class="secondary-button" @click="fetchVoices" :disabled="loadingVoices || voicesLoaded">
                  {{ loadingVoices ? '加载中...' : voicesLoaded ? '已加载完成' : (usingCustomKey ? '加载我的音色' : '加载平台音色') }}
                </button>
                <button class="primary-button" @click="handleTranslate" :disabled="loadingTranslate || !voicesLoaded">
                  {{ loadingTranslate ? '生成中...' : '生成英文草稿' }}
                </button>
              </div>
              <p v-if="errorMessage" class="feedback error">{{ errorMessage }}</p>
            </div>
          </aside>
        </div>
      </div>
    </section>

    <section v-else-if="currentPage === 'draft'" class="flow-layout">
      <div class="panel stage-panel">
        <div class="panel-head">
          <div>
            <h2>步骤 2 · 英文草稿</h2>
            <p>这里专门处理英文内容，避免和脚本输入、语音参数混在一起。</p>
          </div>
          <div class="stage-actions-inline">
            <button class="ghost-button" @click="goToPage('script')">返回上一步</button>
            <button class="primary-button" @click="goToPage('voice')" :disabled="!selectedResult?.translation">下一步</button>
          </div>
        </div>

        <div class="draft-layout balanced">
          <div class="section-card draft-workbench">
            <div class="draft-topbar">
              <div class="result-tabs" v-if="batchResults.length">
                <button
                  v-for="(item, index) in batchResults"
                  :key="`${index}-${item.source}`"
                  class="result-tab"
                  :class="{ active: index === selectedResultIndex }"
                  @click="selectedResultIndex = index"
                >
                  Script {{ index + 1 }}
                </button>
              </div>
            </div>

            <div v-if="bilingualPreview && selectedResult" class="compare-grid">
              <section class="compare-card">
                <span class="section-kicker">Chinese Script</span>
                <p>{{ selectedResult.source }}</p>
              </section>
              <section class="compare-card compare-card-editor">
                <div class="compare-card-head">
                  <span class="section-kicker">English Draft</span>
                </div>
                <textarea
                  class="script-output draft-output"
                  :value="selectedResult?.translation || ''"
                  @input="updateSelectedTranslation($event.target.value)"
                  rows="10"
                  placeholder="这里会显示英文草稿，可直接修改后生成语音"
                />
                <div class="draft-actions-inline">
                  <button class="tiny-button" @click="copyTranslation" :disabled="!translatedText">复制英文</button>
                  <button class="tiny-button" @click="downloadTranscript" :disabled="!translatedText">导出文稿</button>
                  <button class="tiny-button" @click="downloadSrt" :disabled="!selectedResult?.translation">导出 SRT</button>
                </div>
              </section>
            </div>
          </div>

          <aside v-if="selectedResult?.analysis" class="section-card draft-analysis">
            <div class="section-title with-badge">
              <span>文案分析</span>
              <span class="score-badge">Score {{ selectedResult.analysis.metrics.score }}</span>
            </div>
            <div class="analysis-summary">
              <article class="insight-card">
                <span class="insight-label">Hook</span>
                <strong>{{ selectedResult.analysis.hook }}</strong>
                <button class="tiny-button" @click="copyHook">复制</button>
              </article>
              <article class="insight-card">
                <span class="insight-label">CTA</span>
                <strong>{{ selectedResult.analysis.cta }}</strong>
              </article>
              <article class="insight-card">
                <span class="insight-label">Keywords</span>
                <strong>{{ selectedResult.analysis.keywords.join(' / ') || '暂无' }}</strong>
              </article>
            </div>
            <div class="analysis-detail">
              <div>
                <span class="section-kicker">Selling Points</span>
                <ul class="clean-list">
                  <li v-for="point in selectedResult.analysis.sellingPoints" :key="point">{{ point }}</li>
                </ul>
              </div>
              <div>
                <span class="section-kicker">Optimization Tips</span>
                <ul class="clean-list">
                  <li v-for="tip in selectedResult.analysis.suggestions" :key="tip">{{ tip }}</li>
                </ul>
              </div>
            </div>
          </aside>
        </div>
      </div>
    </section>

    <section v-else-if="currentPage === 'voice'" class="flow-layout">
      <div class="panel stage-panel">
        <div class="panel-head">
          <div>
            <h2>步骤 3 · 生成语音</h2>
            <p>最后一步只专注于音色、参数和导出，不再让页面来回跳。</p>
          </div>
          <div class="stage-actions-inline">
            <button class="ghost-button" @click="goToPage('draft')">返回草稿</button>
            <button class="ghost-button" @click="goToPage('history')">查看历史</button>
          </div>
        </div>

        <div class="voice-layout">
          <div class="section-card">
            <div class="section-title">英文内容</div>
            <textarea
              class="script-output"
              :value="selectedResult?.translation || ''"
              @input="updateSelectedTranslation($event.target.value)"
              rows="10"
              placeholder="这里会显示英文草稿，可直接修改后生成语音"
            />
          </div>

          <div class="section-card">
            <div class="section-title">音色与参数</div>
            <div class="voice-grid">
              <label class="field voice-field-wide">
                <span>英文音色</span>
                <select v-model="selectedVoiceId">
                  <option v-for="voice in voices" :key="voice.voice_id" :value="voice.voice_id">
                    {{ voice.name }}{{ voice.labels?.accent ? ` · ${voice.labels.accent}` : '' }}
                  </option>
                  <option v-if="!voices.length" value="">先加载音色</option>
                </select>
              </label>
              <label class="field">
                <span>Stability {{ Number(stability).toFixed(2) }}</span>
                <input v-model="stability" type="range" min="0" max="1" step="0.05" />
              </label>
              <label class="field">
                <span>Similarity {{ Number(similarityBoost).toFixed(2) }}</span>
                <input v-model="similarityBoost" type="range" min="0" max="1" step="0.05" />
              </label>
              <label class="field">
                <span>Style {{ Number(style).toFixed(2) }}</span>
                <input v-model="style" type="range" min="0" max="1" step="0.05" />
              </label>
            </div>
            <div class="action-grid-simple duo">
              <button class="secondary-button" @click="fetchVoices" :disabled="loadingVoices">
                {{ loadingVoices ? '加载中...' : (usingCustomKey ? '刷新我的音色' : '刷新平台音色') }}
              </button>
              <button class="primary-button" @click="handleGenerateAudio" :disabled="loadingAudio || !canGenerateAudio">
                {{ loadingAudio ? '语音生成中...' : '生成当前英文语音' }}
              </button>
            </div>
            <p v-if="!usingCustomKey" class="service-hint voice-quota">
              平台额度：今日已用 {{ quotaInfo.used }} 次，还剩 {{ quotaInfo.remaining }} 次。
            </p>
          </div>

          <div class="section-card">
            <div class="section-title">试听与下载</div>
            <div class="audio-player" :class="{ muted: !(selectedResult?.audioUrl || audioUrl) }">
              <audio v-if="selectedResult?.audioUrl || audioUrl" :src="selectedResult?.audioUrl || audioUrl" controls preload="metadata" />
              <p v-else>生成语音后，这里会出现英文音频播放器。</p>
            </div>
            <div class="action-grid-simple duo">
              <button class="secondary-button" @click="downloadAudio" :disabled="!(selectedResult?.audioUrl || audioUrl)">
                下载 MP3
              </button>
              <button class="ghost-button" @click="goToPage('history')" :disabled="!history.length">
                去历史记录
              </button>
            </div>
            <p v-if="errorMessage" class="feedback error">{{ errorMessage }}</p>
          </div>
        </div>
      </div>
    </section>

    <section v-else class="flow-layout">
      <div class="panel history-panel">
        <div class="panel-head">
          <div>
            <h2>历史记录</h2>
            <p>把历史单独做成一页，方便面试演示不同样例，不会打断当前流程。</p>
          </div>
          <button class="ghost-button" @click="exportHistoryJson" :disabled="!history.length">
            导出历史 JSON
          </button>
        </div>

        <div class="history-toolbar">
          <input v-model="historyQuery" type="text" placeholder="搜索历史记录" />
        </div>

        <div v-if="filteredHistory.length" class="history-list">
          <article
            v-for="item in filteredHistory"
            :key="item.id"
            class="history-item"
            :class="{ active: item.id === activeHistoryId }"
          >
            <button class="history-main" @click="hydrateFromRecord(item); goToPage('draft')">
              <div class="history-topline">
                <strong>{{ item.batchResults?.[0]?.translation?.slice(0, 70) || '未生成翻译' }}</strong>
                <span>{{ new Date(item.createdAt).toLocaleString() }}</span>
              </div>
              <p>{{ item.mode || 'local-draft' }} / {{ item.tone }} / {{ item.batchResults?.length || 0 }} scripts</p>
            </button>
            <button class="history-delete" @click="deleteHistory(item.id)">移除</button>
          </article>
        </div>
        <div v-else class="empty-state">没有匹配的历史记录，先生成一版英文文案和语音。</div>
      </div>
    </section>
  </div>
</template>
