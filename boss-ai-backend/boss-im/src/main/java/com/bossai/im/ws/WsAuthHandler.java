package com.bossai.im.ws;

import com.bossai.common.security.JwtService;
import com.bossai.im.mapper.LookupMapper;
import com.bossai.im.mapper.row.UserRow;
import com.bossai.im.service.Frames;
import com.bossai.im.service.ImMessageService;
import com.bossai.im.service.ImSupport;
import io.jsonwebtoken.Claims;
import io.netty.buffer.Unpooled;
import io.netty.channel.*;
import io.netty.handler.codec.http.*;
import io.netty.handler.codec.http.websocketx.CloseWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketServerHandshaker;
import io.netty.handler.codec.http.websocketx.WebSocketServerHandshakerFactory;
import io.netty.handler.timeout.IdleStateHandler;
import io.netty.util.CharsetUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * WS 握手 + JWT 鉴权。
 * 失败关闭码：4001 鉴权失败 / 4003 封禁或注销。
 */
@Slf4j
@Component
@ChannelHandler.Sharable
@RequiredArgsConstructor
public class WsAuthHandler extends SimpleChannelInboundHandler<FullHttpRequest> {

    private final JwtService jwtService;
    private final LookupMapper lookupMapper;
    private final WsSessionRegistry registry;
    private final ImMessageService messageService;

    @Value("${boss.im.ws-path:/ws}")
    private String wsPath;
    @Value("${boss.im.heartbeat-sec:30}")
    private int heartbeatSec;
    @Value("${boss.im.heartbeat-timeout:90}")
    private int heartbeatTimeout;

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, FullHttpRequest req) {
        if (!req.decoderResult().isSuccess()) {
            ctx.close();
            return;
        }
        String upgrade = req.headers().get(HttpHeaderNames.UPGRADE);
        if (!"GET".equalsIgnoreCase(req.method().name()) || upgrade == null || !"websocket".equalsIgnoreCase(upgrade)) {
            writeHttp(ctx, HttpResponseStatus.UPGRADE_REQUIRED, "{\"code\":10001,\"message\":\"WebSocket endpoint\",\"data\":null}");
            return;
        }
        QueryStringDecoder qsd = new QueryStringDecoder(req.uri());
        if (!wsPath.equals(qsd.path())) {
            writeHttp(ctx, HttpResponseStatus.NOT_FOUND, "{\"code\":10404,\"message\":\"not found\",\"data\":null}");
            return;
        }
        String token = param(qsd, "token");
        if (token == null || token.isEmpty()) {
            String auth = req.headers().get(HttpHeaderNames.AUTHORIZATION);
            if (auth != null && auth.regionMatches(true, 0, "Bearer ", 0, 7)) {
                token = auth.substring(7).trim();
            }
        }
        String client = param(qsd, "client");
        String deviceId = param(qsd, "deviceId");
        final String fToken = token;
        final String fClient = client == null || client.isEmpty() ? "web" : client;
        final String fDeviceId = deviceId == null ? "" : deviceId;
        String host = req.headers().get(HttpHeaderNames.HOST);
        String location = "ws://" + (host == null ? "127.0.0.1" : host) + wsPath;

        WebSocketServerHandshakerFactory factory = new WebSocketServerHandshakerFactory(location, null, true, 5 * 1024 * 1024);
        final WebSocketServerHandshaker handshaker = factory.newHandshaker(req);
        if (handshaker == null) {
            WebSocketServerHandshakerFactory.sendUnsupportedVersionResponse(ctx.channel());
            return;
        }
        handshaker.handshake(ctx.channel(), req).addListener((ChannelFutureListener) future -> {
            if (!future.isSuccess()) {
                log.warn("[IM-WS] handshake failed: {}", future.cause() == null ? "unknown" : future.cause().getMessage());
                ctx.close();
                return;
            }
            Channel ch = ctx.channel();
            Long userId = null;
            int closeCode = 0;
            String closeReason = null;
            try {
                if (fToken == null || fToken.isEmpty()) {
                    closeCode = 4001;
                    closeReason = "missing token";
                } else {
                    Claims claims = jwtService.parse(fToken);
                    Object type = claims.get("type");
                    if (type == null || !JwtService.TYPE_ACCESS.equals(String.valueOf(type))) {
                        closeCode = 4001;
                        closeReason = "invalid token type";
                    } else {
                        userId = JwtService.longClaim(claims, "uid");
                        if (userId == null) {
                            closeCode = 4001;
                            closeReason = "invalid token";
                        } else {
                            UserRow user = lookupMapper.selectUser(userId);
                            if (user == null) {
                                userId = null;
                                closeCode = 4001;
                                closeReason = "user not found";
                            } else if (isDisabled(user)) {
                                userId = null;
                                closeCode = 4003;
                                closeReason = "banned";
                            }
                        }
                    }
                }
            } catch (Exception e) {
                userId = null;
                closeCode = 4001;
                closeReason = "auth failed";
            }
            if (userId == null) {
                ch.writeAndFlush(new CloseWebSocketFrame(closeCode == 0 ? 4001 : closeCode, closeReason))
                        .addListener(ChannelFutureListener.CLOSE);
                return;
            }
            String sessionId = registry.register(userId, ch);
            ch.attr(WsSessionRegistry.ATTR_CLIENT).set(fClient);
            ch.attr(WsSessionRegistry.ATTR_DEVICE_ID).set(fDeviceId);
            ChannelPipeline p = ch.pipeline();
            p.addLast("imHeartbeat", new IdleStateHandler(0, 0, heartbeatTimeout));
            p.addLast("imFrame", new WsFrameHandler(userId, sessionId, fClient, messageService, registry, heartbeatSec));

            Map<String, Object> connected = new LinkedHashMap<>();
            connected.put("userId", String.valueOf(userId));
            connected.put("serverTime", ImSupport.fmt(OffsetDateTime.now()));
            connected.put("heartbeatSec", heartbeatSec);
            connected.put("sessionId", sessionId);
            connected.put("client", fClient);
            connected.put("deviceId", fDeviceId);
            registry.pushToChannel(ch, Frames.of("CONNECTED", connected));
            log.info("[IM-WS] connected userId={}, sessionId={}, client={}, deviceId={}", userId, sessionId, fClient, fDeviceId);
        });
    }

    private static boolean isDisabled(UserRow u) {
        Integer status = u.getStatus();
        if (status != null && (status == 2 || status == 3 || status == 4)) {
            return true;
        }
        return u.getBanUntil() != null && u.getBanUntil().isAfter(OffsetDateTime.now());
    }

    private static String param(QueryStringDecoder qsd, String name) {
        Map<String, List<String>> params = qsd.parameters();
        List<String> v = params.get(name);
        return v == null || v.isEmpty() ? null : v.get(0);
    }

    private static void writeHttp(ChannelHandlerContext ctx, HttpResponseStatus status, String body) {
        FullHttpResponse resp = new DefaultFullHttpResponse(HttpVersion.HTTP_1_1, status,
                Unpooled.copiedBuffer(body, CharsetUtil.UTF_8));
        resp.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/json; charset=UTF-8");
        resp.headers().setInt(HttpHeaderNames.CONTENT_LENGTH, resp.content().readableBytes());
        ctx.writeAndFlush(resp).addListener(ChannelFutureListener.CLOSE);
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.debug("[IM-WS] auth handler exception: {}", cause.getMessage());
        ctx.close();
    }
}
