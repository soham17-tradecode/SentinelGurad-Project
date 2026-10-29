package com.sentinelguard.api_gateway.rate_limit;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service

public class ipBlockService {
    private final StringRedisTemplate redisTemplate;

    public ipBlockService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public boolean isIpBlocked(String clientIp) {

        return Boolean.TRUE.equals(redisTemplate.hasKey("blocked_ip:auto:" + clientIp))
        || Boolean.TRUE.equals(redisTemplate.hasKey("blocked_ip:manual:" + clientIp));


    }

    public void blockIp(String clientIp) {
       redisTemplate.opsForValue().set("blocked_ip:manual:"+clientIp,"blocked");
    }

    public java.util.List<String> getManuallyBlockedIps() {
        java.util.List<String> ips = redisTemplate.execute((org.springframework.data.redis.core.RedisCallback<java.util.List<String>>) connection -> {
            java.util.List<String> result = new java.util.ArrayList<>();
            try (org.springframework.data.redis.core.Cursor<byte[]> cursor = connection.scan(
                    org.springframework.data.redis.core.ScanOptions.scanOptions()
                            .match("blocked_ip:manual:*").count(500).build())) {
                while (cursor.hasNext()) {
                    String key = new String(cursor.next(), java.nio.charset.StandardCharsets.UTF_8);
                    result.add(key.substring("blocked_ip:manual:".length()));
                }
            }
            return result;
        });
        if (ips == null) return java.util.List.of();
        return ips.stream().sorted().toList();
    }

    public void unBlockIp(String clientIp) {
        redisTemplate.delete("blocked_ip:manual:"+clientIp);

    }

    public void blockIpAutomatically(String clientIp)
    {
        redisTemplate.opsForValue().set("blocked_ip:auto:"+clientIp,"blocked");
    }

    public void unBlockIpAutomatically(String clientIp)
    {
        redisTemplate.delete("blocked_ip:auto:"+clientIp);
    }
}
