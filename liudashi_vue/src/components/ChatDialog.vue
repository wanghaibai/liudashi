<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue';
import {
  fetchHealth,
  fetchLongTermFacts,
  sendChat,
  type ChatMessageRequest,
  type HealthResponse,
  type LongTermFactsResponse,
} from '../api/agent';

type Role = 'user' | 'assistant';

type Line = { role: Role; text: string };

const SESSION_KEY = 'liudashi_session_id';
const USER_KEY = 'liudashi_user_id';

const sessionId = ref('');
const userId = ref('');
const input = ref('');
const lines = ref<Line[]>([]);
const loading = ref(false);
const health = ref<string>('');
/** 最近一次健康检查完整结果，用于区分「未配密钥」与「显式 mock」 */
const healthDetail = ref<HealthResponse | null>(null);
const error = ref<string>('');
const isViteDev = import.meta.env.DEV;
const longTermProbe = ref<LongTermFactsResponse | null>(null);
const longTermProbeErr = ref<string>('');
/** 浏览器定位，随请求传给后端用于「今天天气」类问题（Open-Meteo） */
const geoLat = ref<number | null>(null);
const geoLon = ref<number | null>(null);
const geoStatus = ref<string>('');

const mockHint = computed(() => {
  const r = healthDetail.value;
  if (!r || r.llmMode !== 'mock' || !r.mockReason) return '';
  if (r.mockReason === 'MISSING_API_KEY') {
    return '当前仍是 Mock：Java 进程里没有读到 LLM_API_KEY（或 liudashi.llm.api-key 为空）。请在运行后端的终端 / IDEA Run Configuration 里配置环境变量 LLM_API_KEY=你的通义 sk-…，然后重启 liudashi_agent。仅写在 liudashi_vue 的 .env 里不会让 Spring 读到。';
  }
  if (r.mockReason === 'EXPLICIT_MOCK_LLM') {
    return '当前为显式 Mock（liudashi.mock-llm=true），不会请求外网。若要真模型，请改为 mock-llm=false 并配置密钥。';
  }
  return '';
});

const canSend = computed(
  () => !loading.value && sessionId.value.trim() !== '' && input.value.trim() !== '',
);

function pushAssistant(text: string) {
  lines.value = [...lines.value, { role: 'assistant', text }];
}

function pushUser(text: string) {
  lines.value = [...lines.value, { role: 'user', text }];
}

async function pingHealth() {
  error.value = '';
  try {
    const r = await fetchHealth();
    healthDetail.value = r;
    const mode =
      r.llmMode === 'live' ? '真实模型' : r.llmMode === 'mock' ? 'Mock（未外呼）' : r.llmMode || '';
    const reason =
      r.mockReason === 'MISSING_API_KEY'
        ? ' · 原因:未配密钥'
        : r.mockReason === 'EXPLICIT_MOCK_LLM'
          ? ' · 原因:显式mock'
          : '';
    const lt = r.longTerm === 'redis' ? '长期:Redis' : r.longTerm === 'memory' ? '长期:内存' : '';
    const ltSuffix = lt ? ` · ${lt}` : '';
    const rag =
      r.rag === 'local-memory' ? 'RAG:内存' : r.rag === 'off' || r.rag === undefined ? '' : `RAG:${r.rag}`;
    const ragSuffix = rag ? ` · ${rag}` : '';
    const modeSuffix = mode ? ` · ${mode}` : '';
    health.value =
      r.status === 'ok'
        ? `后端正常${modeSuffix}${reason}${ltSuffix}${ragSuffix}`
        : `status: ${r.status}${modeSuffix}${ltSuffix}${ragSuffix}`;
  } catch (e) {
    health.value = '';
    healthDetail.value = null;
    error.value = e instanceof Error ? e.message : String(e);
  }
}

/** 联调：直接发一条（不走输入框），用于快捷测试 */
async function submitMessage(msg: string) {
  const sid = sessionId.value.trim();
  const uid = userId.value.trim();
  if (!sid || !msg.trim()) return;
  const trimmed = msg.trim();
  pushUser(trimmed);
  loading.value = true;
  error.value = '';
  longTermProbeErr.value = '';
  try {
    const body: ChatMessageRequest = {
      sessionId: sid,
      message: trimmed,
      userId: uid,
    };
    if (geoLat.value != null && geoLon.value != null) {
      body.latitude = geoLat.value;
      body.longitude = geoLon.value;
    }
    const { reply } = await sendChat(body);
    pushAssistant(reply);
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e);
    pushAssistant('（请求失败，请查看下方错误信息）');
  } finally {
    loading.value = false;
  }
}

async function onSend() {
  if (!canSend.value) return;
  const msg = input.value.trim();
  input.value = '';
  await submitMessage(msg);
}

function fillInput(text: string) {
  input.value = text;
}

async function probeLongTerm() {
  longTermProbe.value = null;
  longTermProbeErr.value = '';
  const k = userId.value.trim();
  if (!k) {
    longTermProbeErr.value = '请先填写 userId';
    return;
  }
  try {
    longTermProbe.value = await fetchLongTermFacts(k);
  } catch (e) {
    longTermProbeErr.value = e instanceof Error ? e.message : String(e);
  }
}

async function devOneClickRemember() {
  await submitMessage('记住 本机Windows前端联调写入');
  await probeLongTerm();
}

function captureGeo() {
  geoStatus.value = '';
  if (!navigator.geolocation) {
    geoStatus.value = '当前浏览器不支持定位';
    return;
  }
  geoStatus.value = '定位中…';
  navigator.geolocation.getCurrentPosition(
    (pos) => {
      geoLat.value = pos.coords.latitude;
      geoLon.value = pos.coords.longitude;
      geoStatus.value = `已获取 ${geoLat.value.toFixed(4)}, ${geoLon.value.toFixed(4)}（发含「天气」的句子时会附带）`;
    },
    (err) => {
      geoLat.value = null;
      geoLon.value = null;
      geoStatus.value = err.message || '定位被拒绝或失败';
    },
    { enableHighAccuracy: false, timeout: 12000, maximumAge: 300_000 },
  );
}

function clearGeo() {
  geoLat.value = null;
  geoLon.value = null;
  geoStatus.value = '已清除定位';
}

function newSession() {
  sessionId.value = `web-${crypto.randomUUID().slice(0, 8)}`;
  lines.value = [];
  error.value = '';
}

onMounted(() => {
  const saved = localStorage.getItem(SESSION_KEY);
  sessionId.value = saved && saved.trim() !== '' ? saved : `web-${crypto.randomUUID().slice(0, 8)}`;
  let u = localStorage.getItem(USER_KEY);
  if (!u || u.trim() === '') {
    u = `user-${crypto.randomUUID().slice(0, 12)}`;
    localStorage.setItem(USER_KEY, u);
  }
  userId.value = u.trim();
  void pingHealth();
});

watch(
  () => sessionId.value,
  (v) => {
    if (v.trim()) localStorage.setItem(SESSION_KEY, v.trim());
  },
);

watch(
  () => userId.value,
  (v) => {
    if (v.trim()) localStorage.setItem(USER_KEY, v.trim());
    else localStorage.removeItem(USER_KEY);
  },
);
</script>

<template>
  <div class="page">
    <div class="shell" role="dialog" aria-labelledby="dlg-title">
      <header class="head">
        <div>
          <h1 id="dlg-title" class="title">刘大师 · 对话联调</h1>
          <p class="sub">POST /api/chat · sessionId + message · 可选 userId（长期记忆）</p>
        </div>
        <div class="head-actions">
          <span class="pill" :class="{ ok: health, bad: !health && error }">{{ health || '未检测' }}</span>
          <button type="button" class="btn ghost" @click="pingHealth">检测健康</button>
          <button type="button" class="btn ghost" @click="newSession">新会话</button>
        </div>
      </header>

      <p v-if="mockHint" class="hint">{{ mockHint }}</p>

      <div class="meta">
        <label class="field">
          <span class="label">sessionId（短期+中期，本会话）</span>
          <input v-model="sessionId" class="inp" autocomplete="off" placeholder="同一会话多轮上下文一致" />
        </label>
        <label class="field field-gap">
          <span class="label">userId（长期记忆主键，已自动生成；可改以实现多账号）</span>
          <input v-model="userId" class="inp" autocomplete="username" placeholder="user-xxx" />
        </label>
      </div>

      <div v-if="isViteDev" class="dev-panel">
        <p class="dev-title">本机联调（仅 npm run dev 显示）</p>
        <p class="dev-tip">
          Redis key 形如：<code class="code">liudashi:ltm:{{ userId || '…' }}</code>
          · 后端 <code class="code">storage: redis</code> 且 Redis 已启动后写入会进库。
        </p>
        <div class="dev-row">
          <button type="button" class="btn tiny" @click="captureGeo">获取定位（问「今天天气」用）</button>
          <button type="button" class="btn tiny" @click="clearGeo">清除定位</button>
          <button type="button" class="btn tiny" @click="fillInput('今天天气怎么样')">填入「今天天气」</button>
          <button type="button" class="btn tiny" @click="fillInput('今天北京天气怎么样')">填入「北京天气」</button>
        </div>
        <p v-if="geoStatus" class="dev-geo">{{ geoStatus }}</p>
        <div class="dev-row">
          <button type="button" class="btn tiny" @click="fillInput('记住 本机联调测试')">填入「记住…」</button>
          <button type="button" class="btn tiny" @click="fillInput('记忆 我喜欢龙井')">填入「记忆…」</button>
          <button type="button" class="btn tiny primary" :disabled="loading" @click="devOneClickRemember">
            一键写入长期记忆并拉取列表
          </button>
          <button type="button" class="btn tiny" @click="probeLongTerm">仅查询长期记忆</button>
        </div>
        <p v-if="longTermProbeErr" class="dev-err">{{ longTermProbeErr }}</p>
        <pre v-else-if="longTermProbe" class="dev-json">{{ JSON.stringify(longTermProbe, null, 2) }}</pre>
      </div>

      <div class="thread" aria-live="polite">
        <p v-if="lines.length === 0" class="empty">
          发送一条消息开始联调。记忆分层：短期=最近原文；中期=更早轮折叠摘要；长期=「记住…」「记忆…」写入的事实（默认按上方 userId 跨会话保留；选 Redis 则落库到 Redis）。Mock 模式下模型仍会看到注入的长期要点。
        </p>
        <div
          v-for="(row, i) in lines"
          :key="i"
          class="bubble"
          :class="row.role"
        >
          {{ row.text }}
        </div>
      </div>

      <p v-if="error" class="err">{{ error }}</p>

      <footer class="foot">
        <textarea
          v-model="input"
          class="area"
          rows="2"
          placeholder="输入用户消息…"
          @keydown.enter.exact.prevent="onSend"
        />
        <button type="button" class="btn primary" :disabled="!canSend" @click="onSend">
          {{ loading ? '发送中…' : '发送' }}
        </button>
      </footer>
    </div>
  </div>
</template>

<style scoped>
.page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px 16px 40px;
}

.shell {
  width: min(440px, 100%);
  max-height: min(720px, 92vh);
  display: flex;
  flex-direction: column;
  background: #ffffff;
  border-radius: 20px;
  box-shadow:
    0 1px 2px rgb(15 23 42 / 6%),
    0 24px 48px rgb(99 102 241 / 12%);
  border: 1px solid rgb(226 232 240 / 0.9);
  overflow: hidden;
}

.head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 20px 20px 12px;
  background: linear-gradient(180deg, #f8fafc 0%, #fff 100%);
  border-bottom: 1px solid #e2e8f0;
}

.title {
  margin: 0;
  font-size: 1.125rem;
  font-weight: 650;
  letter-spacing: 0.02em;
  color: #0f172a;
}

.sub {
  margin: 4px 0 0;
  font-size: 0.75rem;
  color: #64748b;
}

.head-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  justify-content: flex-end;
}

.pill {
  align-self: center;
  font-size: 0.7rem;
  padding: 4px 10px;
  border-radius: 999px;
  background: #f1f5f9;
  color: #64748b;
}

.pill.ok {
  background: #ecfdf5;
  color: #047857;
}

.pill.bad {
  background: #fef2f2;
  color: #b91c1c;
}

.hint {
  margin: 0 16px 0;
  padding: 10px 12px;
  font-size: 0.8125rem;
  line-height: 1.5;
  color: #92400e;
  background: #fffbeb;
  border: 1px solid #fde68a;
  border-radius: 12px;
}

.meta {
  padding: 12px 20px 8px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.field-gap {
  margin-top: 10px;
}

.label {
  font-size: 0.7rem;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.06em;
  color: #94a3b8;
}

.inp {
  width: 100%;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  padding: 10px 12px;
  font-size: 0.875rem;
  outline: none;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.inp:focus {
  border-color: #818cf8;
  box-shadow: 0 0 0 3px rgb(129 140 248 / 22%);
}

.dev-panel {
  margin: 0 16px 10px;
  padding: 10px 12px;
  background: #f0fdf4;
  border: 1px solid #bbf7d0;
  border-radius: 12px;
  font-size: 0.75rem;
  color: #14532d;
}

.dev-title {
  margin: 0 0 6px;
  font-weight: 700;
  font-size: 0.78rem;
}

.dev-tip {
  margin: 0 0 8px;
  line-height: 1.45;
  color: #166534;
}

.code {
  font-family: ui-monospace, monospace;
  font-size: 0.7rem;
  background: #dcfce7;
  padding: 1px 4px;
  border-radius: 4px;
}

.dev-row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  align-items: center;
}

.btn.tiny {
  padding: 6px 10px;
  font-size: 0.7rem;
  border-radius: 8px;
}

.btn.tiny.primary {
  padding-inline: 12px;
}

.dev-err {
  margin: 8px 0 0;
  color: #b91c1c;
  font-size: 0.72rem;
  line-height: 1.4;
}

.dev-geo {
  margin: 6px 0 0;
  font-size: 0.68rem;
  color: #166534;
  line-height: 1.35;
}

.dev-json {
  margin: 8px 0 0;
  padding: 8px;
  background: #fff;
  border: 1px solid #bbf7d0;
  border-radius: 8px;
  font-size: 0.65rem;
  line-height: 1.35;
  overflow-x: auto;
  color: #14532d;
}

.thread {
  flex: 1;
  min-height: 200px;
  overflow-y: auto;
  padding: 12px 20px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  background: #fafafa;
}

.empty {
  margin: 0;
  padding: 24px 8px;
  text-align: center;
  font-size: 0.8125rem;
  color: #94a3b8;
  line-height: 1.5;
}

.bubble {
  max-width: 92%;
  padding: 10px 14px;
  border-radius: 16px;
  font-size: 0.875rem;
  line-height: 1.55;
  white-space: pre-wrap;
  word-break: break-word;
}

.bubble.user {
  align-self: flex-end;
  background: linear-gradient(135deg, #6366f1 0%, #7c3aed 100%);
  color: #fff;
  border-bottom-right-radius: 4px;
}

.bubble.assistant {
  align-self: flex-start;
  background: #fff;
  color: #1e293b;
  border: 1px solid #e2e8f0;
  border-bottom-left-radius: 4px;
}

.err {
  margin: 0;
  padding: 0 20px 8px;
  font-size: 0.75rem;
  color: #b91c1c;
  line-height: 1.4;
}

.foot {
  display: flex;
  gap: 10px;
  align-items: flex-end;
  padding: 12px 16px 16px;
  border-top: 1px solid #e2e8f0;
  background: #fff;
}

.area {
  flex: 1;
  resize: none;
  border: 1px solid #e2e8f0;
  border-radius: 14px;
  padding: 10px 12px;
  font-size: 0.875rem;
  font-family: inherit;
  line-height: 1.45;
  outline: none;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.area:focus {
  border-color: #818cf8;
  box-shadow: 0 0 0 3px rgb(129 140 248 / 22%);
}

.btn {
  border: none;
  cursor: pointer;
  font-size: 0.8125rem;
  font-weight: 600;
  border-radius: 12px;
  padding: 10px 16px;
  font-family: inherit;
  transition: opacity 0.15s ease, transform 0.08s ease;
}

.btn:active:not(:disabled) {
  transform: scale(0.98);
}

.btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.btn.ghost {
  background: #f1f5f9;
  color: #334155;
}

.btn.ghost:hover:not(:disabled) {
  background: #e2e8f0;
}

.btn.primary {
  background: linear-gradient(135deg, #4f46e5 0%, #7c3aed 100%);
  color: #fff;
  flex-shrink: 0;
  padding-inline: 20px;
}

.btn.primary:hover:not(:disabled) {
  filter: brightness(1.05);
}
</style>
