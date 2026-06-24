package org.example.mscai.controller;

import org.example.mscai.dto.AttachmentVO;
import org.example.mscai.dto.ChatMessage;
import org.example.mscai.entity.Message;
import org.example.mscai.entity.Ticket;
import org.example.mscai.entity.TicketPriority;
import org.example.mscai.entity.TicketStatus;
import org.example.mscai.entity.User;
import org.example.mscai.repository.TicketRepository;
import org.example.mscai.repository.UserRepository;
import org.example.mscai.service.AIService;
import org.example.mscai.service.AttachmentService;
import org.example.mscai.service.ChatService;
import org.example.mscai.security.SecurityUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.mock.web.MockMultipartFile;

import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ChatController 单元测试")
class ChatControllerTest {

    @Mock private SimpMessagingTemplate messagingTemplate;
    @Mock private ChatService chatService;
    @Mock private AIService aiService;
    @Mock private AttachmentService attachmentService;
    @Mock private TicketRepository ticketRepository;
    @Mock private UserRepository userRepository;
    @Mock private SimpMessageHeaderAccessor headerAccessor;
    @InjectMocks private ChatController chatController;

    private Ticket sampleTicket;
    private User customerUser;
    private User agentUser;

    @BeforeEach
    void setUp() {
        customerUser = new User();
        customerUser.setId(1L);
        customerUser.setUsername("alice");

        agentUser = new User();
        agentUser.setId(2L);
        agentUser.setUsername("admin");

        sampleTicket = new Ticket();
        sampleTicket.setId(1L);
        sampleTicket.setTitle("测试工单");
        sampleTicket.setDescription("描述");
        sampleTicket.setStatus(TicketStatus.NEW);
        sampleTicket.setPriority(TicketPriority.MEDIUM);
        sampleTicket.setCreatorId(1L);
        sampleTicket.setAiAutoReply(false);
    }

    @Nested
    @DisplayName("sendMessage - 基础消息发送")
    class SendMessageBasicTests {

        @Test
        @DisplayName("正常发送消息 - 持久化+推送")
        void sendMessage_success() {
            Principal principal = () -> "alice";
            when(headerAccessor.getUser()).thenReturn(principal);

            Message saved = new Message();
            saved.setId(1L);
            when(chatService.save(anyLong(), anyString(), anyString(), anyString(), anyBoolean(),
                    any(), any(), any())).thenReturn(saved);

            ChatMessage msg = new ChatMessage();
            msg.setTicketId(1L);
            msg.setTo("bob");
            msg.setContent("你好");

            chatController.sendMessage(msg, headerAccessor);

            verify(chatService).save(1L, "alice", "bob", "你好", false, null, null, null);
            verify(messagingTemplate).convertAndSendToUser(eq("bob"), eq("/queue/messages"), any());
            verify(messagingTemplate).convertAndSendToUser(eq("alice"), eq("/queue/messages"), any());
        }
    }

    @Nested
    @DisplayName("sendMessage - AI 自动回复逻辑")
    class SendMessageAiTests {

        @Test
        @DisplayName("AI 自动回复开启 + 客户发消息 → 触发 AI")
        void sendMessage_aiAutoReply_customerTriggersAi() {
            sampleTicket.setAiAutoReply(true);
            Principal principal = () -> "alice";

            when(headerAccessor.getUser()).thenReturn(principal);
            when(ticketRepository.findById(1L)).thenReturn(Optional.of(sampleTicket));
            when(userRepository.findByUsername("alice")).thenReturn(Optional.of(customerUser));
            when(chatService.getHistory(1L)).thenReturn(List.of());

            Message saved = new Message();
            saved.setId(1L);
            when(chatService.save(anyLong(), anyString(), anyString(), anyString(), anyBoolean(),
                    any(), any(), any())).thenReturn(saved);

            ChatMessage msg = new ChatMessage();
            msg.setTicketId(1L);
            msg.setTo("admin");
            msg.setContent("我需要帮助");

            chatController.sendMessage(msg, headerAccessor);

            verify(aiService).autoReplyAndSend(1L, "测试工单", "描述", "alice", List.of());
        }

        @Test
        @DisplayName("AI 自动回复开启 + 客服发消息 → 关闭 AI")
        void sendMessage_aiAutoReply_agentDisablesAi() {
            sampleTicket.setAiAutoReply(true);
            Principal principal = () -> "admin";

            when(headerAccessor.getUser()).thenReturn(principal);
            when(ticketRepository.findById(1L)).thenReturn(Optional.of(sampleTicket));
            when(userRepository.findByUsername("admin")).thenReturn(Optional.of(agentUser));

            Message saved = new Message();
            saved.setId(1L);
            when(chatService.save(anyLong(), anyString(), anyString(), anyString(), anyBoolean(),
                    any(), any(), any())).thenReturn(saved);

            ChatMessage msg = new ChatMessage();
            msg.setTicketId(1L);
            msg.setTo("alice");
            msg.setContent("我来处理");

            chatController.sendMessage(msg, headerAccessor);

            verify(ticketRepository).save(any(Ticket.class));
            verify(aiService, never()).autoReplyAndSend(any(), any(), any(), any(), any());
        }
    }

    @Nested
    @DisplayName("REST 端点测试")
    class RestEndpointTests {

        @Test
        @DisplayName("上传聊天附件")
        void uploadChatFile_success() {
            MockMultipartFile file = new MockMultipartFile("file", "test.png", "image/png", "data".getBytes());
            AttachmentVO att = new AttachmentVO();
            att.setId(1L);
            att.setFileName("test.png");
            att.setUrl("/uploads/test.png");

            when(attachmentService.upload(1L, file)).thenReturn(att);

            var response = chatController.uploadChatFile(file, 1L);

            assertThat(response.getStatusCode().value()).isEqualTo(200);
            assertThat(response.getBody().getFileName()).isEqualTo("test.png");
        }

        @Test
        @DisplayName("标记已读")
        void markAsRead_success() {
            try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
                mocked.when(SecurityUtils::currentUsername).thenReturn("bob");
                when(chatService.markAsRead("bob", 1L)).thenReturn(3);

                var response = chatController.markAsRead(1L);

                assertThat(response.getStatusCode().value()).isEqualTo(200);
                assertThat(response.getBody().get("markedCount")).isEqualTo(3);
            }
        }

        @Test
        @DisplayName("获取未读数")
        void getUnreadCounts_success() {
            try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
                mocked.when(SecurityUtils::currentUsername).thenReturn("bob");
                when(chatService.getUnreadCountByUser("bob")).thenReturn(Map.of(1L, 3L, 2L, 1L));

                var response = chatController.getUnreadCounts();

                assertThat(response.getStatusCode().value()).isEqualTo(200);
                assertThat(response.getBody()).hasSize(2);
            }
        }
    }
}
