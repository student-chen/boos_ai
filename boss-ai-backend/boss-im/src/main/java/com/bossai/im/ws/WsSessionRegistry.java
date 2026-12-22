package com.bossai.im.ws;

import com.bossai.im.service.Frames;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFutureListener;
import io.netty.handler.codec.http.websocketx.CloseWebSocketFrame;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import io.netty.util.AttributeKey;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 本节点 WS 会话表：userId -> (sessionId -> Channel)。
 * 生产多节点时需结合 boss:im:route + Redis Pub/Sub / MQ 转发，当前为单节点内存实现。
 */
@Slf4j
@Component
public class WsSessionRegistry {

    public static final AttributeKey<Long> ATTR_USER_ID = AttributeKey.valueOf("im.userId");
    public static final AttributeKey<String> ATTR_SESSION_ID = AttributeKey.valueOf("im.sessionId");
    public static final AttributeKey<String> ATTR_CLIENT = AttributeKey.valueOf("im.client");
    public static final AttributeKey<String> ATTR_DEVICE_ID = AttributeKey.valueOf("im.deviceId");

    private final Map<Long, Map<String, Channel>> sessions = new ConcurrentHashMap<>();

    public String register(Long userId, Channel ch) {
        String sessionId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        ch.attr(ATTR_USER_ID).set(userId);
        ch.attr(ATTR_SESSION_ID).set(sessionId);
        sessions.compute(userId, (k, v) -> {
            Map<String, Channel> map = v == null ? new ConcurrentHashMap<>() : v;
            map.put(sessionId, ch);
            return map;
        });
        return sessionId;
    }

    public void unregister(Channel ch) {
        Long userId = ch.attr(ATTR_USER_ID).get();
        String sessionId = ch.attr(ATTR_SESSION_ID).get();
        if (userId == null || sessionId == null) {
            return;
        }
        sessions.computeIfPresent(userId, (k, v) -> {
            v.remove(sessionId);
            return v.isEmpty() ? null : v;
        });
    }

    public boolean isOnline(Long userId) {
        if (userId == null) {
            return false;
        }
        Map<String, Channel> map = sessions.get(userId);
        if (map == null || map.isEmpty()) {
            return false;
        }
        for (Channel ch : map.values()) {
            if (ch.isActive()) {
                return true;
            }
        }
        return false;
    }

    public int onlineCount(Long userId) {
        Map<String, Channel> map = userId == null ? null : sessions.get(userId);
        if (map == null) {
            return 0;
        }
        int n = 0;
        for (Channel ch : map.values()) {
            if (ch.isActive()) {
                n++;
            }
        }
        return n;
    }

    public boolean pushToUser(Long userId, Map<String, Object> frame) {
        return pushToUserExcept(userId, null, frame);
    }

    public boolean pushToUserExcept(Long userId, String exceptSessionId, Map<String, Object> frame) {
        if (userId == null || frame == null) {
            return false;
        }
        Map<String, Channel> map = sessions.get(userId);
        if (map == null || map.isEmpty()) {
            return false;
        }
        String json = Frames.json(frame);
        boolean delivered = false;
        for (Map.Entry<String, Channel> e : map.entrySet()) {
            if (exceptSessionId != null && exceptSessionId.equals(e.getKey())) {
                continue;
            }
            Channel ch = e.getValue();
            if (ch != null && ch.isActive()) {
                ch.writeAndFlush(new TextWebSocketFrame(json));
                delivered = true;
            }
        }
        return delivered;
    }

    public void pushToChannel(Channel ch, Map<String, Object> frame) {
        if (ch != null && ch.isActive() && frame != null) {
            ch.writeAndFlush(new TextWebSocketFrame(Frames.json(frame)));
        }
    }

    /** 强制下线该用户全部连接，返回踢下线的连接数 */
    public int kick(Long userId, String reason) {
        if (userId == null) {
            return 0;
        }
        Map<String, Channel> map = sessions.remove(userId);
        if (map == null || map.isEmpty()) {
            return 0;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("reason", reason == null || reason.isEmpty() ? "login_other_device" : reason);
        String json = Frames.json(Frames.of("KICK", data));
        int count = 0;
        for (Channel ch : map.values()) {
            if (ch != null && ch.isActive()) {
                ch.writeAndFlush(new TextWebSocketFrame(json))
                        .addListener(ChannelFutureListener.CLOSE);
                count++;
            }
        }
        log.info("[IM] kick userId={}, reason={}, sessions={}", userId, reason, count);
        return count;
    }
}
