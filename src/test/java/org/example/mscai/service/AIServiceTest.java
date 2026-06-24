package org.example.mscai.service;

import org.example.mscai.dto.ChatMessage;
import org.example.mscai.entity.Message;
import org.example.mscai.entity.Tag;
import org.example.mscai.entity.Ticket;
import org.example.mscai.repository.TagRepository;
import org.example.mscai.repository.TicketRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.client.RestClient;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("AIService 单元测试")
class AIServiceTest {

    @Mock private ChatService chatService;
    @Mock private SimpMessagingTemplate messagingTemplate;
    @Mock private TicketRepository ticketRepository;
    @Mock private TagRepository tagRepository;
    @Mock private RestClient restClient;
    @Mock private RestClient.RequestBodyUriSpec requestBodyUriSpec;
    @Mock private RestClient.RequestBodySpec requestBodySpec;
    @Mock private RestClient.ResponseSpec responseSpec;

    private AIService aiService;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = mock(RestClient.Builder.class);
        when(builder.build()).thenReturn(restClient);

        aiService = new AIService(builder, chatService, messagingTemplate, ticketRepository, tagRepository);
        setField(aiService, "apiKey", "test-key");
        setField(aiService, "baseUrl", "https://api.test.com/v1");
        setField(aiService, "model", "test-model");

        doReturn(requestBodyUriSpec).when(restClient).post();
        doReturn(requestBodySpec).when(requestBodyUriSpec).uri(anyString());
        doReturn(requestBodySpec).when(requestBodySpec).header(anyString(), anyString());
        doReturn(requestBodySpec).when(requestBodySpec).contentType(any());
        doReturn(requestBodySpec).when(requestBodySpec).body(any(Object.class));
        doReturn(responseSpec).when(requestBodySpec).retrieve();
    }

    private void setField(Object target, String field, Object value) {
        try {
            var f = target.getClass().getDeclaredField(field);
            f.setAccessible(true);
            f.set(target, value);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private AIService.ChatResponse makeResponse(String content) {
        return new AIService.ChatResponse(
                List.of(new AIService.Choice(
                        new AIService.ChatCompletionMsg("assistant", content)
                ))
        );
    }

    @Nested
    @DisplayName("generateReply - 生成建议回复")
    class GenerateReplyTests {

        @Test
        @DisplayName("用户问题为空时返回提示")
        void generateReply_nullQuestion() {
            String result = aiService.generateReply(null);
            assertThat(result).contains("用户问题为空");
        }

        @Test
        @DisplayName("用户问题为空白时返回提示")
        void generateReply_blankQuestion() {
            String result = aiService.generateReply("   ");
            assertThat(result).contains("用户问题为空");
        }

        @Test
        @DisplayName("AI 返回为空时返回提示")
        void generateReply_emptyResponse() {
            doReturn(null).when(responseSpec).body(eq(AIService.ChatResponse.class));
            String result = aiService.generateReply("你好");
            assertThat(result).contains("AI 返回为空");
        }

        @Test
        @DisplayName("AI 正常返回回复内容")
        void generateReply_success() {
            doReturn(makeResponse("您好!")).when(responseSpec).body(eq(AIService.ChatResponse.class));
            String result = aiService.generateReply("你好");
            assertThat(result).isEqualTo("您好!");
        }
    }

    @Nested
    @DisplayName("autoReplyAndSend - AI 自动回复并推送")
    class AutoReplyAndSendTests {

        @Test
        @DisplayName("AI 调用失败时不抛异常(静默处理)")
        void autoReplyAndSend_apiFailure() {
            doThrow(new RuntimeException("API 不可用"))
                    .when(responseSpec).body(eq(AIService.ChatResponse.class));
            assertThatCode(() -> aiService.autoReplyAndSend(1L, "标题", "描述", "alice", List.of()))
                    .doesNotThrowAnyException();
            verifyNoInteractions(chatService);
            verifyNoInteractions(messagingTemplate);
        }

        @Test
        @DisplayName("AI 返回空响应时不持久化不推送")
        void autoReplyAndSend_emptyResponse() {
            doReturn(new AIService.ChatResponse(List.of()))
                    .when(responseSpec).body(eq(AIService.ChatResponse.class));
            aiService.autoReplyAndSend(1L, "标题", "描述", "alice", List.of());
            verifyNoInteractions(chatService);
            verifyNoInteractions(messagingTemplate);
        }

        @Test
        @DisplayName("AI 成功回复时持久化并推送")
        void autoReplyAndSend_success() {
            doReturn(makeResponse("您好,有什么可以帮您?"))
                    .when(responseSpec).body(eq(AIService.ChatResponse.class));
            aiService.autoReplyAndSend(1L, "测试工单", "描述", "alice", List.of());
            verify(chatService).save(1L, "AI-Assistant", "alice", "您好,有什么可以帮您?", true);
            verify(messagingTemplate).convertAndSendToUser(eq("alice"), eq("/queue/messages"), any(ChatMessage.class));
        }

        @Test
        @DisplayName("AI 回复包含聊天历史上下文")
        void autoReplyAndSend_withHistory() {
            Message histMsg = new Message();
            histMsg.setContent("之前的问题");
            histMsg.setIsAi(false);
            histMsg.setCreatedAt(LocalDateTime.now());
            doReturn(makeResponse("回复内容")).when(responseSpec).body(eq(AIService.ChatResponse.class));
            aiService.autoReplyAndSend(1L, "标题", "描述", "alice", List.of(histMsg));
            verify(chatService).save(1L, "AI-Assistant", "alice", "回复内容", true);
        }

        @Test
        @DisplayName("AI 回复消息的 isAi 标识为 true")
        void autoReplyAndSend_isAiFlag() {
            doReturn(makeResponse("AI回复")).when(responseSpec).body(eq(AIService.ChatResponse.class));
            aiService.autoReplyAndSend(1L, "标题", "描述", "alice", List.of());
            ArgumentCaptor<ChatMessage> captor = ArgumentCaptor.forClass(ChatMessage.class);
            verify(messagingTemplate).convertAndSendToUser(eq("alice"), eq("/queue/messages"), captor.capture());
            assertThat(captor.getValue().getIsAi()).isTrue();
            assertThat(captor.getValue().getFrom()).isEqualTo("AI-Assistant");
        }
    }

    @Nested
    @DisplayName("classifyTicket - 工单自动分类")
    class ClassifyTicketTests {

        @Test
        @DisplayName("工单不存在时静默返回")
        void classifyTicket_ticketNotFound() {
            when(ticketRepository.findById(999L)).thenReturn(Optional.empty());
            assertThatCode(() -> aiService.classifyTicket(999L)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("AI 调用失败时静默处理")
        void classifyTicket_apiFailure() {
            Ticket ticket = new Ticket();
            ticket.setId(1L);
            ticket.setTitle("退款问题");
            ticket.setTags(new HashSet<>());
            when(ticketRepository.findById(1L)).thenReturn(Optional.of(ticket));
            doThrow(new RuntimeException("API 不可用"))
                    .when(responseSpec).body(eq(AIService.ChatResponse.class));

            assertThatCode(() -> aiService.classifyTicket(1L)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("AI 成功分类时自动打标签")
        void classifyTicket_success() {
            Ticket ticket = new Ticket();
            ticket.setId(1L);
            ticket.setTitle("我要退款");
            ticket.setDescription("商品有问题想退款");
            ticket.setTags(new HashSet<>());
            when(ticketRepository.findById(1L)).thenReturn(Optional.of(ticket));
            doReturn(makeResponse("退款咨询,投诉")).when(responseSpec).body(eq(AIService.ChatResponse.class));

            Tag existingTag = new Tag();
            existingTag.setId(1L);
            existingTag.setName("退款咨询");
            when(tagRepository.findByName("退款咨询")).thenReturn(Optional.of(existingTag));
            when(tagRepository.findByName("投诉")).thenReturn(Optional.empty());
            Tag newTag = new Tag();
            newTag.setId(2L);
            newTag.setName("投诉");
            when(tagRepository.save(any(Tag.class))).thenReturn(newTag);
            when(ticketRepository.save(any(Ticket.class))).thenReturn(ticket);

            aiService.classifyTicket(1L);

            verify(tagRepository).findByName("退款咨询");
            verify(tagRepository).findByName("投诉");
            verify(ticketRepository).save(any(Ticket.class));
        }

        @Test
        @DisplayName("AI 返回空标签时不打标签")
        void classifyTicket_emptyTags() {
            Ticket ticket = new Ticket();
            ticket.setId(1L);
            ticket.setTitle("测试");
            ticket.setTags(new HashSet<>());
            when(ticketRepository.findById(1L)).thenReturn(Optional.of(ticket));
            doReturn(makeResponse("")).when(responseSpec).body(eq(AIService.ChatResponse.class));

            aiService.classifyTicket(1L);

            verifyNoInteractions(tagRepository);
        }
    }

    @Nested
    @DisplayName("AI_USER 常量")
    class AiUserTests {

        @Test
        @DisplayName("AI_USER 常量值为 AI-Assistant")
        void aiUserConstant() {
            assertThat(AIService.AI_USER).isEqualTo("AI-Assistant");
        }
    }
}
