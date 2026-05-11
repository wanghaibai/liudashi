package com.liudashi.liudashi_agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "liudashi.conversation")
public record ConversationProperties(
        /** 兼容旧配置：未设 short-term-pairs 时当作「短期原文」窗口 */
        Integer maxPairs,
        Integer shortTermPairs,
        Integer mediumDigestMaxChars,
        Integer longTermMaxFacts
) {

    public int effectiveShortTermPairs() {
        if (shortTermPairs != null && shortTermPairs >= 1) {
            return shortTermPairs;
        }
        if (maxPairs != null && maxPairs >= 1) {
            return maxPairs;
        }
        return 8;
    }

    public int effectiveMediumDigestMaxChars() {
        if (mediumDigestMaxChars == null || mediumDigestMaxChars < 200) {
            return 2400;
        }
        return mediumDigestMaxChars;
    }

    public int effectiveLongTermMaxFacts() {
        if (longTermMaxFacts == null || longTermMaxFacts < 1) {
            return 32;
        }
        return longTermMaxFacts;
    }
}
