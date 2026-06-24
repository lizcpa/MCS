package org.example.mscai.controller;

import org.example.mscai.dto.CreateTicketRequest;
import org.example.mscai.dto.TicketDetailVO;
import org.example.mscai.dto.TicketVO;
import org.example.mscai.dto.UpdateStatusRequest;
import org.example.mscai.entity.Message;
import org.example.mscai.entity.TicketPriority;
import org.example.mscai.entity.TicketStatus;
import org.example.mscai.service.ChatService;
import org.example.mscai.service.CommentService;
import org.example.mscai.service.TagService;
import org.example.mscai.service.AttachmentService;
import org.example.mscai.service.TicketService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("TicketController 单元测试")
class TicketControllerTest {

    @Mock private TicketService ticketService;
    @Mock private ChatService chatService;
    @Mock private CommentService commentService;
    @Mock private TagService tagService;
    @Mock private AttachmentService attachmentService;
    @InjectMocks private TicketController ticketController;

    private TicketVO sampleTicketVO() {
        TicketVO vo = new TicketVO();
        vo.setId(1L);
        vo.setTitle("测试工单");
        vo.setDescription("描述");
        vo.setStatus(TicketStatus.NEW);
        vo.setPriority(TicketPriority.MEDIUM);
        vo.setCreatorId(1L);
        vo.setAiAutoReply(false);
        vo.setCreatedAt(LocalDateTime.now());
        vo.setUpdatedAt(LocalDateTime.now());
        return vo;
    }

    @Nested
    @DisplayName("create - 新建工单")
    class CreateTests {

        @Test
        @DisplayName("正常创建工单返回 200")
        void create_success() {
            CreateTicketRequest req = new CreateTicketRequest();
            req.setTitle("新工单");
            req.setDescription("描述");

            when(ticketService.create(any(CreateTicketRequest.class))).thenReturn(sampleTicketVO());

            ResponseEntity<TicketVO> resp = ticketController.create(req);

            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(resp.getBody()).isNotNull();
            assertThat(resp.getBody().getTitle()).isEqualTo("测试工单");
        }
    }

    @Nested
    @DisplayName("pageQuery - 分页查询")
    class PageQueryTests {

        @Test
        @DisplayName("分页查询返回 200")
        void pageQuery_success() {
            Page<TicketVO> page = new PageImpl<>(List.of(sampleTicketVO()));
            when(ticketService.pageQuery(any(), any(), any(), any(), any(), any(), any()))
                    .thenReturn(page);

            ResponseEntity<Page<TicketVO>> resp = ticketController.pageQuery(
                    null, null, null, null, null, null, PageRequest.of(0, 10));

            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(resp.getBody().getContent()).hasSize(1);
        }
    }

    @Nested
    @DisplayName("updateStatus - 修改工单状态")
    class UpdateStatusTests {

        @Test
        @DisplayName("正常修改状态返回 200")
        void updateStatus_success() {
            TicketVO updated = sampleTicketVO();
            updated.setStatus(TicketStatus.PROCESSING);

            when(ticketService.updateStatus(1L, TicketStatus.PROCESSING)).thenReturn(updated);

            UpdateStatusRequest req = new UpdateStatusRequest();
            req.setStatus(TicketStatus.PROCESSING);

            ResponseEntity<TicketVO> resp = ticketController.updateStatus(1L, req);

            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(resp.getBody().getStatus()).isEqualTo(TicketStatus.PROCESSING);
        }
    }

    @Nested
    @DisplayName("getDetail - 工单详情")
    class GetDetailTests {

        @Test
        @DisplayName("正常获取详情返回 200")
        void getDetail_success() {
            TicketDetailVO detailVO = new TicketDetailVO();
            detailVO.setTicket(sampleTicketVO());
            detailVO.setAiAutoReply(false);

            when(ticketService.getDetail(1L)).thenReturn(detailVO);

            ResponseEntity<TicketDetailVO> resp = ticketController.getDetail(1L);

            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(resp.getBody().getAiAutoReply()).isFalse();
        }
    }

    @Nested
    @DisplayName("toggleAiAutoReply - 切换 AI 自动回复")
    class ToggleAiAutoReplyTests {

        @Test
        @DisplayName("开启 AI 自动回复返回 200")
        void toggleAiAutoReply_enable() {
            TicketVO updated = sampleTicketVO();
            updated.setAiAutoReply(true);

            when(ticketService.toggleAiAutoReply(1L, true)).thenReturn(updated);

            ResponseEntity<TicketVO> resp = ticketController.toggleAiAutoReply(1L, true);

            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(resp.getBody().getAiAutoReply()).isTrue();
        }

        @Test
        @DisplayName("关闭 AI 自动回复返回 200")
        void toggleAiAutoReply_disable() {
            TicketVO updated = sampleTicketVO();
            updated.setAiAutoReply(false);

            when(ticketService.toggleAiAutoReply(1L, false)).thenReturn(updated);

            ResponseEntity<TicketVO> resp = ticketController.toggleAiAutoReply(1L, false);

            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(resp.getBody().getAiAutoReply()).isFalse();
        }
    }

    @Nested
    @DisplayName("delete - 删除工单")
    class DeleteTests {

        @Test
        @DisplayName("正常删除返回 204")
        void delete_success() {
            doNothing().when(ticketService).delete(1L);

            ResponseEntity<Void> resp = ticketController.delete(1L);

            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        }
    }

    @Nested
    @DisplayName("getMessages - 获取聊天历史")
    class GetMessagesTests {

        @Test
        @DisplayName("正常获取历史消息返回 200")
        void getMessages_success() {
            Message m = new Message();
            m.setId(1L);
            m.setTicketId(1L);
            m.setFromUser("alice");
            m.setToUser("bob");
            m.setContent("你好");
            m.setIsAi(false);
            m.setCreatedAt(LocalDateTime.now());

            when(chatService.getHistory(1L)).thenReturn(List.of(m));

            ResponseEntity<List<Message>> resp = ticketController.getMessages(1L);

            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(resp.getBody()).hasSize(1);
        }
    }
}
