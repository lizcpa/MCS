package org.example.mscai.controller;

import org.example.mscai.entity.Message;
import org.example.mscai.repository.TicketRepository;
import org.example.mscai.service.AIService;
import org.example.mscai.service.ChatService;
import org.example.mscai.security.SecurityUtils;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * AI 相关 REST 端点
 */
@RestController
@RequestMapping("/ai")
public class AiController {

    private final AIService aiService;
    private final ChatService chatService;
    private final TicketRepository ticketRepository;
    private final ExecutorService executor = Executors.newCachedThreadPool();

    public AiController(AIService aiService, ChatService chatService,
                        TicketRepository ticketRepository) {
        this.aiService = aiService;
        this.chatService = chatService;
        this.ticketRepository = ticketRepository;
    }

    /**
     * SSE 流式 AI 回复端点。
     * 前端通过 EventSource 或 fetch + ReadableStream 接收,
     * 每个 event 是一个 JSON chunk: { "content": "..." }
     */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamReply(
            @RequestParam Long ticketId,
            @RequestParam String toUser) {
        SseEmitter emitter = new SseEmitter(60_000L); // 60s 超时

        executor.execute(() -> {
            try {
                var ticket = ticketRepository.findById(ticketId).orElse(null);
                if (ticket == null) {
                    emitter.send(SseEmitter.event().name("error").data("工单不存在"));
                    emitter.complete();
                    return;
                }

                List<Message> history = chatService.getHistory(ticketId);

                // 使用流式 API
                String fullContent = aiService.streamReplyAndSend(
                        ticketId, ticket.getTitle(), ticket.getDescription(),
                        toUser, history);

                // 发送完成事件
                emitter.send(SseEmitter.event().name("done").data(Map.of("content", fullContent)));
                emitter.complete();

            } catch (Exception e) {
                try {
                    emitter.send(SseEmitter.event().name("error").data(e.getMessage()));
                } catch (Exception ignored) {}
                emitter.completeWithError(e);
            }
        });

        emitter.onTimeout(emitter::complete);
        emitter.onError(e -> emitter.complete());

        return emitter;
    }

    /**
     * 手动触发工单分类
     */
    @PostMapping("/classify")
    public ResponseEntity<Map<String, String>> classifyTicket(@RequestParam Long ticketId) {
        aiService.classifyTicket(ticketId);
        return ResponseEntity.ok(Map.of("message", "分类任务已提交"));
    }
}
