/** 与 liudashi_agent 对齐：开发环境走 Vite 代理，生产可设 VITE_API_BASE */
function prefix(): string {
  return (import.meta.env.VITE_API_BASE || '').replace(/\/$/, '');
}

export type ChatMessageRequest = {
  sessionId: string;
  message: string;
  /** 可选：跨会话长期记忆；发「记住：」「记忆：」可写入事实 */
  userId?: string;
  /** 浏览器定位（需用户授权），与 longitude 成对 */
  latitude?: number;
  longitude?: number;
  /** 显式城市，优先于从「北京天气」类文案解析 */
  weatherCity?: string;
};

export type ChatMessageResponse = {
  reply: string;
};

export type HealthResponse = {
  status: string;
  /** mock=本地回显；live=外呼 DashScope 等 */
  llmMode?: string;
  /** EXPLICIT_MOCK_LLM | MISSING_API_KEY */
  mockReason?: string;
  /** memory | redis */
  longTerm?: string;
  /** local-memory | off — 与 liudashi.rag.enabled 对齐 */
  rag?: string;
};

export async function fetchHealth(): Promise<HealthResponse> {
  const res = await fetch(`${prefix()}/api/health`);
  if (!res.ok) {
    throw new Error(`health ${res.status}`);
  }
  return res.json() as Promise<HealthResponse>;
}

export type LongTermFactsResponse = {
  memoryKey: string;
  storage: string;
  facts: string[];
};

/** 需后端 liudashi.long-term.expose-read-endpoint=true */
export async function fetchLongTermFacts(memoryKey: string): Promise<LongTermFactsResponse> {
  const q = encodeURIComponent(memoryKey.trim());
  const res = await fetch(`${prefix()}/api/long-term/facts?memoryKey=${q}`);
  const text = await res.text();
  if (res.status === 404) {
    throw new Error(
      '未找到只读接口：请在 application-dev.yaml 设置 liudashi.long-term.expose-read-endpoint: true 并重启后端',
    );
  }
  if (!res.ok) {
    throw new Error(text.slice(0, 200) || `long-term facts ${res.status}`);
  }
  return JSON.parse(text) as LongTermFactsResponse;
}

export async function sendChat(body: ChatMessageRequest): Promise<ChatMessageResponse> {
  const res = await fetch(`${prefix()}/api/chat`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
  const text = await res.text();
  if (!res.ok) {
    let detail = text;
    try {
      const j = JSON.parse(text) as { message?: string; error?: string };
      if (j.message) detail = j.message;
      else if (j.error) detail = j.error;
    } catch {
      /* 非 JSON 时用原文 */
    }
    throw new Error(detail || `chat ${res.status}`);
  }
  return JSON.parse(text) as ChatMessageResponse;
}
