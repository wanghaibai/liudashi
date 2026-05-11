package com.liudashi.liudashi_agent.api.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 前端对话框发送一条用户消息；sessionId 用于多轮一问一答上下文（同一会话固定同一 id）。
 * userId 可选：有值时长期记忆跨多个 sessionId；省略时长期记忆退化为按 sessionId 存储。
 * 用户可用「记住」「记忆」开头写入事实（冒号可省略），例如「记住：我属鼠」「记住 我属鼠」。
 */
public record ChatMessageRequest(
        @NotBlank String sessionId,
        @NotBlank String message,
        String userId,
        /** 浏览器定位纬度（WGS-84），与 longitude 成对使用 */
        Double latitude,
        /** 浏览器定位经度 */
        Double longitude,
        /** 显式城市名，优先于从文案解析；例：北京 */
        String weatherCity
) {
}
