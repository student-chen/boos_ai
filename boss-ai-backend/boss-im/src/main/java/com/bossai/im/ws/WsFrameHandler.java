package com.bossai.im.ws;

import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.im.dto.ReadRequest;
import com.bossai.im.dto.SendMessageRequest;
import com.bossai.im.service.Frames;
import com.bossai.im.service.ImMessageService;
import com.bossai.im.service.ImSupport;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.websocketx.*;
import io.netty.handler.timeout.IdleStateEvent;
import lombok.extern.slf4j.Slf4j;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
public class WsFrameHandler extends SimpleChannelInboundHandler<WebSocketFrame> {

    private final Long userId;
    private final String sessionId;
    private final String client;
    private final ImMessageService messageService;
    private final WsSessionRegistry registry;
    private final int heartbeatSec;

    public WsFrameHandler(Long userId, String sessionId, String client, ImMessageService messageService,
                          WsSessionRegistry registry, int heartbeatSec) {
        this.userId = userId;
        this.sessionId = sessionId;
        this.client = client;
        this.messageService = messageService;
        this.registry = registry;
        this.heartbeatSec = heartbeatSec;
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, WebSocketFrame frame) {
        if (frame instanceof PingWebSocketFrame) {
            ctx.writeAndFlush(new PongWebSocketFrame(frame.content().retain()));
            return;
        }
        if (frame instanceof PongWebSocketFrame) {
            return;
        }
        if (frame instanceof CloseWebSocketFrame) {
            ctx.writeAndFlush(frame.retain()).addListener(io.netty.channel.ChannelFutureListener.CLOSE);
            return;
        }
        if (!(frame instanceof TextWebSocketFrame)) {
            send(ctx, Frames.of("ERROR", errorData(ErrorCode.BAD_REQUEST.getCode(), "仅支持文本帧", null, null, null)));
            return;
        }
        String text = ((TextWebSocketFrame) frame).text();
        String requestId = null;
        String clientMsgId = null;
        String convIdStr = null;
        try {
            JsonNode root;
            try {
                root = Frames.WS_MAPPER.readTree(text);
            } catch (Exception e) {
                throw new BizException(ErrorCode.BAD_REQUEST, "帧格式错误（非 JSON）");
            }
            if (root == null || !root.isObject()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "帧格式错误");
            }
            String cmd = root.path("cmd").asText("");
            if (root.hasNonNull("requestId")) {
                requestId = root.get("requestId").asText();
            }
            JsonNode data = root.path("data");
            if (data.hasNonNull("convId")) {
                convIdStr = data.get("convId").asText();
            }
            if (data.hasNonNull("clientMsgId")) {
                clientMsgId = data.get("clientMsgId").asText();
            }
            switch (cmd) {
                case "PING": {
                    Map<String, Object> d = new LinkedHashMap<>();
                    d.put("ts", data.hasNonNull("ts") ? data.get("ts").asLong() : System.currentTimeMillis());
                    d.put("serverTime", ImSupport.fmt(OffsetDateTime.now()));
                    send(ctx, Frames.of("PONG", d, requestId));
                    break;
                }
                case "MSG_SEND": {
                    Long convId = parseLong(data, "convId");
                    if (convId == null) {
                        throw new BizException(ErrorCode.BAD_REQUEST, "convId 不能为空");
                    }
                    SendMessageRequest req = new SendMessageRequest();
                    req.setClientMsgId(clientMsgId);
                    req.setMsgType(data.hasNonNull("msgType") ? data.get("msgType").asInt() : null);
                    if (data.has("content") && !data.get("content").isNull()) {
                        Map<String, Object> content = Frames.WS_MAPPER.convertValue(data.get("content"),
                                new TypeReference<Map<String, Object>>() {
                                });
                        req.setContent(content);
                    }
                    Map<String, Object> res = messageService.sendMessage(userId, convId, req, sessionId);
                    Map<String, Object> ack = new LinkedHashMap<>();
                    ack.put("clientMsgId", res.get("clientMsgId"));
                    ack.put("msgId", res.get("msgId"));
                    ack.put("convId", res.get("convId"));
                    ack.put("seq", res.get("seq"));
                    ack.put("status", res.get("status"));
                    ack.put("createdAt", res.get("createdAt"));
                    send(ctx, Frames.of("MSG_ACK", ack, requestId));
                    break;
                }
                case "MSG_READ": {
                    Long convId = parseLong(data, "convId");
                    if (convId == null) {
                        throw new BizException(ErrorCode.BAD_REQUEST, "convId 不能为空");
                    }
                    ReadRequest rr = new ReadRequest();
                    rr.setSeq(parseLong(data, "seq"));
                    messageService.markRead(userId, convId, rr.getSeq());
                    break;
                }
                case "MSG_RECALL": {
                    Long convId = parseLong(data, "convId");
                    Long msgId = parseLong(data, "msgId");
                    if (convId == null || msgId == null) {
                        throw new BizException(ErrorCode.BAD_REQUEST, "convId 与 msgId 不能为空");
                    }
                    messageService.recall(userId, convId, msgId);
                    break;
                }
                case "ACK_OFFLINE":
                    // 离线补齐完成通知，当前单节点无离线队列，忽略
                    break;
                default:
                    throw new BizException(ErrorCode.BAD_REQUEST, "不支持的指令: " + cmd);
            }
        } catch (BizException e) {
            send(ctx, Frames.of("ERROR", errorData(e.getCode(), e.getMessage(), requestId, clientMsgId, convIdStr), requestId));
        } catch (Exception e) {
            log.warn("[IM-WS] handle frame failed userId={}, err={}", userId, e.getMessage(), e);
            send(ctx, Frames.of("ERROR", errorData(ErrorCode.INTERNAL_ERROR.getCode(), "服务内部错误", requestId, clientMsgId, convIdStr), requestId));
        }
    }

    private static Map<String, Object> errorData(int code, String message, String requestId, String clientMsgId, String convId) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("code", code);
        d.put("message", message);
        if (requestId != null) {
            d.put("requestId", requestId);
        }
        if (clientMsgId != null) {
            d.put("clientMsgId", clientMsgId);
        }
        if (convId != null) {
            d.put("convId", convId);
        }
        return d;
    }

    private static Long parseLong(JsonNode node, String field) {
        if (node == null || !node.hasNonNull(field)) {
            return null;
        }
        JsonNode v = node.get(field);
        if (v.isNumber()) {
            return v.asLong();
        }
        try {
            return Long.valueOf(v.asText().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void send(ChannelHandlerContext ctx, Map<String, Object> frame) {
        if (ctx.channel().isActive()) {
            ctx.writeAndFlush(new TextWebSocketFrame(Frames.json(frame)));
        }
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt instanceof IdleStateEvent) {
            log.info("[IM-WS] heartbeat timeout, close userId={}, sessionId={}", userId, sessionId);
            ctx.writeAndFlush(new CloseWebSocketFrame(1000, "heartbeat timeout"))
                    .addListener(io.netty.channel.ChannelFutureListener.CLOSE);
            return;
        }
        super.userEventTriggered(ctx, evt);
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        registry.unregister(ctx.channel());
        log.debug("[IM-WS] disconnected userId={}, sessionId={}, client={}", userId, sessionId, client);
        super.channelInactive(ctx);
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.warn("[IM-WS] exception userId={}: {}", userId, cause.getMessage());
        ctx.close();
    }
}
