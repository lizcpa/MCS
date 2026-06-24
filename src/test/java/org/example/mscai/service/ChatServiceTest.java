package org.example.mscai.service;

import org.example.mscai.entity.Message;
import org.example.mscai.repository.MessageRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ChatService 单元测试")
class ChatServiceTest {

    @Mock private MessageRepository messageRepository;
    @InjectMocks private ChatService chatService;

    @Nested
    @DisplayName("getHistory - 获取历史消息")
    class GetHistoryTests {

        @Test
        @DisplayName("正常获取工单历史消息")
        void getHistory_success() {
            Message m1 = new Message();
            m1.setId(1L); m1.setTicketId(1L); m1.setFromUser("alice"); m1.setToUser("bob");
            m1.setContent("你好"); m1.setIsAi(false); m1.setCreatedAt(LocalDateTime.now());

            when(messageRepository.findByTicketIdOrderByCreatedAtAsc(1L)).thenReturn(List.of(m1));

            List<Message> history = chatService.getHistory(1L);
            assertThat(history).hasSize(1);
        }

        @Test
        @DisplayName("无历史消息返回空列表")
        void getHistory_empty() {
            when(messageRepository.findByTicketIdOrderByCreatedAtAsc(999L)).thenReturn(List.of());
            List<Message> history = chatService.getHistory(999L);
            assertThat(history).isEmpty();
        }
    }

    @Nested
    @DisplayName("save - 持久化消息")
    class SaveTests {

        @Test
        @DisplayName("保存普通消息(isAi=false)")
        void save_normalMessage() {
            when(messageRepository.save(any(Message.class))).thenAnswer(inv -> {
                Message m = inv.getArgument(0); m.setId(1L); return m;
            });
            Message saved = chatService.save(1L, "alice", "bob", "你好");
            assertThat(saved.getIsAi()).isFalse();
            assertThat(saved.getAttachmentId()).isNull();
        }

        @Test
        @DisplayName("保存 AI 回复消息(isAi=true)")
        void save_aiMessage() {
            when(messageRepository.save(any(Message.class))).thenAnswer(inv -> {
                Message m = inv.getArgument(0); m.setId(2L); return m;
            });
            Message saved = chatService.save(1L, "AI-Assistant", "alice", "您好!", true);
            assertThat(saved.getIsAi()).isTrue();
        }

        @Test
        @DisplayName("保存带附件的消息")
        void save_withAttachment() {
            when(messageRepository.save(any(Message.class))).thenAnswer(inv -> {
                Message m = inv.getArgument(0); m.setId(3L); return m;
            });
            Message saved = chatService.save(1L, "alice", "bob", "[图片]", false,
                    10L, "/uploads/test.png", "test.png");
            assertThat(saved.getAttachmentId()).isEqualTo(10L);
            assertThat(saved.getAttachmentUrl()).isEqualTo("/uploads/test.png");
            assertThat(saved.getAttachmentName()).isEqualTo("test.png");
        }
    }

    @Nested
    @DisplayName("markAsRead - 标记已读")
    class MarkAsReadTests {

        @Test
        @DisplayName("标记已读返回受影响行数")
        void markAsRead_success() {
            when(messageRepository.markAsReadByTicketId("bob", 1L)).thenReturn(3);

            int count = chatService.markAsRead("bob", 1L);

            assertThat(count).isEqualTo(3);
            verify(messageRepository).markAsReadByTicketId("bob", 1L);
        }
    }

    @Nested
    @DisplayName("getUnreadCountByUser - 获取未读数")
    class GetUnreadCountTests {

        @Test
        @DisplayName("按工单分组获取未读数")
        void getUnreadCountByUser_success() {
            when(messageRepository.countUnreadGroupByTicket("bob"))
                    .thenReturn(List.of(new Object[]{1L, 3L}, new Object[]{2L, 1L}));

            Map<Long, Long> counts = chatService.getUnreadCountByUser("bob");

            assertThat(counts).hasSize(2);
            assertThat(counts.get(1L)).isEqualTo(3);
            assertThat(counts.get(2L)).isEqualTo(1);
        }

        @Test
        @DisplayName("获取某工单未读数")
        void getUnreadCount_success() {
            when(messageRepository.countUnreadByTicketId("bob", 1L)).thenReturn(5L);

            long count = chatService.getUnreadCount("bob", 1L);
            assertThat(count).isEqualTo(5);
        }
    }

    @Nested
    @DisplayName("revoke - 撤回消息")
    class RevokeTests {

        @Test
        @DisplayName("正常撤回自己的消息")
        void revoke_success() {
            Message msg = new Message();
            msg.setId(1L); msg.setFromUser("alice"); msg.setToUser("bob");
            msg.setContent("你好"); msg.setIsRevoked(false);

            when(messageRepository.findById(1L)).thenReturn(Optional.of(msg));
            when(messageRepository.save(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));

            Message revoked = chatService.revoke(1L, "alice");

            assertThat(revoked.getIsRevoked()).isTrue();
            assertThat(revoked.getContent()).isEqualTo("该消息已撤回");
        }

        @Test
        @DisplayName("撤回别人的消息抛异常")
        void revoke_notOwnMessage() {
            Message msg = new Message();
            msg.setId(1L); msg.setFromUser("alice"); msg.setToUser("bob");

            when(messageRepository.findById(1L)).thenReturn(Optional.of(msg));

            assertThatThrownBy(() -> chatService.revoke(1L, "bob"))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("只能撤回自己发送的消息");
        }

        @Test
        @DisplayName("消息不存在时抛异常")
        void revoke_notFound() {
            when(messageRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> chatService.revoke(999L, "alice"))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("消息不存在");
        }
    }
}
