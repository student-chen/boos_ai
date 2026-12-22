package com.bossai.im.controller;

import com.bossai.common.result.Result;
import com.bossai.common.web.UserContext;
import com.bossai.im.dto.ConversationCreateRequest;
import com.bossai.im.dto.ExchangeRequest;
import com.bossai.im.dto.ExchangeRespondRequest;
import com.bossai.im.dto.ReadRequest;
import com.bossai.im.dto.SendMessageRequest;
import com.bossai.im.service.ImConversationService;
import com.bossai.im.service.ImMessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/im/v1")
@RequiredArgsConstructor
public class ImController {

    private final ImConversationService conversationService;
    private final ImMessageService messageService;

    @PostMapping("/conversations")
    public Result<Map<String, Object>> createConversation(@RequestBody(required = false) ConversationCreateRequest req) {
        return Result.ok(conversationService.createConversation(UserContext.requireUserId(), req));
    }

    @GetMapping("/conversations")
    public Result<Map<String, Object>> listConversations(@RequestParam(required = false, defaultValue = "user") String role,
                                                         @RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                         @RequestParam(required = false, defaultValue = "20") Integer pageSize) {
        return Result.ok(conversationService.listConversations(UserContext.requireUserId(), role, pageNum, pageSize));
    }

    @GetMapping("/conversations/{convId}")
    public Result<Map<String, Object>> conversationDetail(@PathVariable Long convId) {
        return Result.ok(conversationService.conversationDetail(UserContext.requireUserId(), convId));
    }

    @GetMapping("/conversations/{convId}/messages")
    public Result<Map<String, Object>> listMessages(@PathVariable Long convId,
                                                    @RequestParam(required = false) Long beforeSeq,
                                                    @RequestParam(required = false) Long afterSeq,
                                                    @RequestParam(required = false) Integer limit) {
        return Result.ok(messageService.listMessages(UserContext.requireUserId(), convId, beforeSeq, afterSeq, limit));
    }

    @PostMapping("/conversations/{convId}/messages")
    public Result<Map<String, Object>> sendMessage(@PathVariable Long convId,
                                                   @RequestBody(required = false) SendMessageRequest req) {
        return Result.ok(messageService.sendMessage(UserContext.requireUserId(), convId, req, null));
    }

    @PostMapping("/conversations/{convId}/read")
    public Result<Map<String, Object>> markRead(@PathVariable Long convId, @RequestBody(required = false) ReadRequest req) {
        return Result.ok(messageService.markRead(UserContext.requireUserId(), convId, req == null ? null : req.getSeq()));
    }

    @PostMapping("/conversations/{convId}/messages/{msgId}/recall")
    public Result<Map<String, Object>> recall(@PathVariable Long convId, @PathVariable Long msgId) {
        return Result.ok(messageService.recall(UserContext.requireUserId(), convId, msgId));
    }

    @PostMapping("/conversations/{convId}/contact-exchange")
    public Result<Map<String, Object>> initiateExchange(@PathVariable Long convId,
                                                        @RequestBody(required = false) ExchangeRequest req) {
        return Result.ok(conversationService.initiateExchange(UserContext.requireUserId(), convId, req));
    }

    @PostMapping("/contact-exchanges/{exchangeId}/respond")
    public Result<Map<String, Object>> respondExchange(@PathVariable Long exchangeId,
                                                       @RequestBody(required = false) ExchangeRespondRequest req) {
        return Result.ok(conversationService.respondExchange(UserContext.requireUserId(), exchangeId, req));
    }

    @GetMapping("/me/im/unread-summary")
    public Result<Map<String, Object>> unreadSummary() {
        return Result.ok(conversationService.unreadSummary(UserContext.requireUserId()));
    }

    @PostMapping("/users/{targetUserId}/block")
    public Result<Map<String, Object>> block(@PathVariable Long targetUserId) {
        return Result.ok(conversationService.block(UserContext.requireUserId(), targetUserId));
    }

    @DeleteMapping("/users/{targetUserId}/block")
    public Result<Map<String, Object>> unblock(@PathVariable Long targetUserId) {
        return Result.ok(conversationService.unblock(UserContext.requireUserId(), targetUserId));
    }

    @GetMapping("/me/blocks")
    public Result<Map<String, Object>> listBlocks(@RequestParam(required = false, defaultValue = "1") Integer pageNum,
                                                  @RequestParam(required = false, defaultValue = "20") Integer pageSize) {
        return Result.ok(conversationService.listBlocks(UserContext.requireUserId(), pageNum, pageSize));
    }
}
