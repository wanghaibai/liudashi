package com.liudashi.liudashi_pspring.tool;

import com.liudashi.liudashi_pspring.agent.RedisLongTermFactStore;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.ArrayList;
import java.util.List;

public final class RedisMemoryUserListTool implements LiudashiTool {

    private final StringRedisTemplate redis;

    public RedisMemoryUserListTool(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public String id() {
        return "list_redis_memory_users";
    }

    @Override
    public String description() {
        return "列出 Redis 中长期记忆键 liudashi:ltm:* 对应的 memoryKey（已有事实数据的用户/会话标识）。";
    }

    @Override
    public String execute(String userInput) {
        String prefix = RedisLongTermFactStore.MEMORY_LIST_KEY_PREFIX;
        ScanOptions options = ScanOptions.scanOptions().match(prefix + "*").count(500).build();

        List<String> memoryKeys = new ArrayList<>();
        try (Cursor<String> cursor = redis.scan(options)) {
            while (cursor.hasNext()) {
                String key = cursor.next();
                if (key != null && key.startsWith(prefix) && key.length() > prefix.length()) {
                    memoryKeys.add(key.substring(prefix.length()));
                }
            }
        }

        memoryKeys.sort(String::compareTo);

        if (memoryKeys.isEmpty()) {
            return "（Redis 长期记忆）当前未发现 " + prefix + "* 键。";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("（Redis 长期记忆）共 ").append(memoryKeys.size()).append(" 个 memoryKey（键名后缀；原标识中的 ':' 会存成 '_'）：\n");
        for (String mk : memoryKeys) {
            sb.append("- ").append(mk).append('\n');
        }
        return sb.toString().strip();
    }
}
