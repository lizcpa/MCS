package org.example.mscai.controller;

import org.example.mscai.dto.AttachmentVO;
import org.example.mscai.dto.ChatMessage;
import org.example.mscai.entity.Message;
import org.example.mscai.entity.Ticket;
import org.example.mscai.entity.User;
import org.example.mscai.repository.TicketRepository;
import org.example.mscai.repository.UserRepository;
import org.example.mscai.service.AIService;
import org.example.mscai.service.AttachmentService;
import org.example.mscai.service.ChatService;
import org.example.mscai.security.SecurityUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Controller
public class ChatController {

    private final SimpMessagingTemplate messagingTemplate;
    private final ChatService chatService;
    private final AIService aiService;
    private final AttachmentService attachmentService;
    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;

    public ChatController(SimpMessagingTemplate messagingTemplate, ChatService chatService,
                          AIService aiService, AttachmentService attachmentService,
                          TicketRepository ticketRepository, UserRepository userRepository) {
        this.messagingTemplate = messagingTemplate;
        this.chatService = chatService;
        this.aiService = aiService;
        this.attachmentService = attachmentService;
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
    }

    /**
     * STOMP 消息发送入口
     * 支持: CHAT(普通消息) / READ_RECEIPT(已读回执) / REVOKE(撤回)
     */
    @MessageMapping("/chat.send")
    public void sendMessage(ChatMessage message, SimpMessageHeaderAccessor headerAccessor) {
        Principal user = headerAccessor.getUser();
        if (user != null) {
            message.setFrom(user.getName());
        }
        message.setTimestamp(LocalDateTime.now());

        switch (message.getType()) {
            case "READ_RECEIPT" -> handleReadReceipt(message);
            case "REVOKE" -> handleRevoke(message);
            default -> handleChat(message, user);
        }
    }

    /** 处理普通聊天消息 */
    private void handleChat(ChatMessage message, Principal user) {
        // 1. 持久化
        Message saved = null;
        if (message.getTicketId() != null && message.getFrom() != null
                && message.getTo() != null && message.getContent() != null) {
            saved = chatService.save(
                    message.getTicketId(),
                    message.getFrom(),
                    message.getTo(),
                    message.getContent(),
                    Boolean.TRUE.equals(message.getIsAi()),
                    message.getAttachmentId(),
                    message.getAttachmentUrl(),
                    message.getAttachmentName()
            );
            message.setMessageId(saved.getId());
        }

        // 2. 推给接收方
        if (message.getTo() != null && !message.getTo().isBlank()) {
            messagingTemplate.convertAndSendToUser(message.getTo(), "/queue/messages", message);
        }
        // 3. 回送发送方(已送达回显)
        if (user != null) {
            messagingTemplate.convertAndSendToUser(user.getName(), "/queue/messages", message);
        }

        // 4. AI 自动回复 / 人工接管
        handleAiAutoReply(message);
    }

    /** 处理已读回执 */
    private void handleReadReceipt(ChatMessage message) {
        if (message.getTicketId() == null || message.getFrom() == null) return;

        // 标记数据库中该用户在该工单的所有未读消息为已读
        chatService.markAsRead(message.getFrom(), message.getTicketId());

        // 通知发送方:消息已被读
        ChatMessage receipt = new ChatMessage();
        receipt.setType("READ_RECEIPT");
        receipt.setTicketId(message.getTicketId());
        receipt.setFrom(message.getFrom());
        receipt.setTimestamp(LocalDateTime.now());

        // 推送给该工单相关的对方用户
        // 找到该工单中发过消息给当前用户的人,通知他们已读
        List<Message> history = chatService.getHistory(message.getTicketId());
        history.stream()
                .filter(m -> m.getToUser().equals(message.getFrom()) && !m.getIsRevoked())
                .map(Message::getFromUser)
                .distinct()
                .forEach(fromUser -> {
                    receipt.setTo(fromUser);
                    messagingTemplate.convertAndSendToUser(fromUser, "/queue/messages", receipt);
                });
    }

    /** 处理消息撤回 */
    private void handleRevoke(ChatMessage message) {
        if (message.getMessageId() == null || message.getFrom() == null) return;

        Message revoked = chatService.revoke(message.getMessageId(), message.getFrom());

        // 通知双方
        ChatMessage revokeMsg = new ChatMessage();
        revokeMsg.setType("REVOKE");
        revokeMsg.setTicketId(revoked.getTicketId());
        revokeMsg.setMessageId(revoked.getId());
        revokeMsg.setFrom(revoked.getFromUser());
        revokeMsg.setTo(revoked.getToUser());
        revokeMsg.setIsRevoked(true);
        revokeMsg.setContent("该消息已撤回");
        revokeMsg.setTimestamp(LocalDateTime.now());

        messagingTemplate.convertAndSendToUser(revoked.getToUser(), "/queue/messages", revokeMsg);
        messagingTemplate.convertAndSendToUser(revoked.getFromUser(), "/queue/messages", revokeMsg);
    }

    /** AI 自动回复 / 人工接管逻辑 */
    private void handleAiAutoReply(ChatMessage message) {
        if (message.getTicketId() == null || message.getFrom() == null) return;
        if (AIService.AI_USER.equals(message.getFrom())) return;

        Ticket ticket = ticketRepository.findById(message.getTicketId()).orElse(null);
        if (ticket == null) return;

        User sender = userRepository.findByUsername(message.getFrom()).orElse(null);
        if (sender == null) return;

        boolean isCustomer = sender.getId().equals(ticket.getCreatorId());

        if (Boolean.TRUE.equals(ticket.getAiAutoReply())) {
            if (isCustomer) {
                List<Message> history = chatService.getHistory(ticket.getId());
                aiService.autoReplyAndSend(ticket.getId(), ticket.getTitle(), ticket.getDescription(),
                        message.getFrom(), history);
            } else {
                ticket.setAiAutoReply(false);
                ticketRepository.save(ticket);
            }
        }
    }

    // ===== REST 端点 =====

    /** 上传聊天附件(图片/文件)并返回 URL */
    @PostMapping("/messages/upload")
    @ResponseBody
    public ResponseEntity<AttachmentVO> uploadChatFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam("ticketId") Long ticketId) {
        AttachmentVO att = attachmentService.upload(ticketId, file);
        return ResponseEntity.ok(att);
    }

    /** 标记某工单消息为已读 */
    @PutMapping("/messages/read")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> markAsRead(
            @RequestParam Long ticketId) {
        String username = SecurityUtils.currentUsername();
        int count = chatService.markAsRead(username, ticketId);
        return ResponseEntity.ok(Map.of("markedCount", count));
    }

    /** 获取当前用户在各工单的未读消息数 */
    @GetMapping("/messages/unread-count")
    @ResponseBody
    public ResponseEntity<Map<Long, Long>> getUnreadCounts() {
        String username = SecurityUtils.currentUsername();
        Map<Long, Long> counts = chatService.getUnreadCountByUser(username);
        return ResponseEntity.ok(counts);
    }
}
