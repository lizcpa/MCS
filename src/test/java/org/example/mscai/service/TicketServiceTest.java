package org.example.mscai.service;

import org.example.mscai.dto.CreateTicketRequest;
import org.example.mscai.dto.TicketDetailVO;
import org.example.mscai.dto.TicketVO;
import org.example.mscai.entity.Ticket;
import org.example.mscai.entity.TicketPriority;
import org.example.mscai.entity.TicketStatus;
import org.example.mscai.entity.User;
import org.example.mscai.exception.BusinessException;
import org.example.mscai.repository.TicketAssignmentRepository;
import org.example.mscai.repository.TicketRepository;
import org.example.mscai.repository.UserRepository;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("TicketService 单元测试")
class TicketServiceTest {

    @Mock private TicketRepository ticketRepository;
    @Mock private TicketAssignmentRepository assignmentRepository;
    @Mock private UserRepository userRepository;
    @Mock private AIService aiService;
    @InjectMocks private TicketService ticketService;

    private Ticket sampleTicket;
    private User sampleUser;

    @BeforeEach
    void setUp() {
        sampleUser = new User();
        sampleUser.setId(1L);
        sampleUser.setUsername("admin");

        sampleTicket = new Ticket();
        sampleTicket.setId(1L);
        sampleTicket.setTitle("测试工单");
        sampleTicket.setDescription("描述内容");
        sampleTicket.setStatus(TicketStatus.NEW);
        sampleTicket.setPriority(TicketPriority.MEDIUM);
        sampleTicket.setCreatorId(1L);
        sampleTicket.setAiAutoReply(false);
        sampleTicket.setCreatedAt(LocalDateTime.now());
        sampleTicket.setUpdatedAt(LocalDateTime.now());
    }

    // ========== create ==========
    @Nested
    @DisplayName("create - 新建工单")
    class CreateTests {

        @Test
        @DisplayName("正常创建工单")
        void create_success() {
            CreateTicketRequest req = new CreateTicketRequest();
            req.setTitle("新工单");
            req.setDescription("描述");
            req.setPriority(TicketPriority.HIGH);

            try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
                mocked.when(SecurityUtils::currentUsername).thenReturn("admin");
                when(userRepository.findByUsername("admin")).thenReturn(Optional.of(sampleUser));
                when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> {
                    Ticket t = inv.getArgument(0);
                    t.setId(1L);
                    return t;
                });

                TicketVO vo = ticketService.create(req);

                assertThat(vo.getTitle()).isEqualTo("新工单");
                assertThat(vo.getPriority()).isEqualTo(TicketPriority.HIGH);
                assertThat(vo.getStatus()).isEqualTo(TicketStatus.NEW);
                assertThat(vo.getCreatorId()).isEqualTo(1L);
            }
        }

        @Test
        @DisplayName("创建工单 - 优先级默认 MEDIUM")
        void create_defaultPriority() {
            CreateTicketRequest req = new CreateTicketRequest();
            req.setTitle("工单");

            try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
                mocked.when(SecurityUtils::currentUsername).thenReturn("admin");
                when(userRepository.findByUsername("admin")).thenReturn(Optional.of(sampleUser));
                when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> {
                    Ticket t = inv.getArgument(0);
                    t.setId(1L);
                    return t;
                });

                TicketVO vo = ticketService.create(req);
                assertThat(vo.getPriority()).isEqualTo(TicketPriority.MEDIUM);
            }
        }

        @Test
        @DisplayName("创建工单 - 用户不存在时抛异常")
        void create_userNotFound() {
            CreateTicketRequest req = new CreateTicketRequest();
            req.setTitle("工单");

            try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
                mocked.when(SecurityUtils::currentUsername).thenReturn("unknown");
                when(userRepository.findByUsername("unknown")).thenReturn(Optional.empty());

                assertThatThrownBy(() -> ticketService.create(req))
                        .isInstanceOf(BusinessException.class)
                        .hasMessageContaining("当前用户不存在");
            }
        }
    }

    // ========== updateStatus ==========
    @Nested
    @DisplayName("updateStatus - 更新工单状态")
    class UpdateStatusTests {

        @Test
        @DisplayName("NEW → PROCESSING 正常流转")
        void updateStatus_newToProcessing() {
            when(ticketRepository.findById(1L)).thenReturn(Optional.of(sampleTicket));
            when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> inv.getArgument(0));

            TicketVO vo = ticketService.updateStatus(1L, TicketStatus.PROCESSING);

            assertThat(vo.getStatus()).isEqualTo(TicketStatus.PROCESSING);
        }

        @Test
        @DisplayName("CLOSED 工单不可再修改状态")
        void updateStatus_closedCannotChange() {
            sampleTicket.setStatus(TicketStatus.CLOSED);
            when(ticketRepository.findById(1L)).thenReturn(Optional.of(sampleTicket));

            assertThatThrownBy(() -> ticketService.updateStatus(1L, TicketStatus.NEW))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("工单已关闭");
        }

        @Test
        @DisplayName("工单不存在时抛异常")
        void updateStatus_notFound() {
            when(ticketRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> ticketService.updateStatus(999L, TicketStatus.PROCESSING))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("工单不存在");
        }
    }

    // ========== getDetail ==========
    @Nested
    @DisplayName("getDetail - 工单详情")
    class GetDetailTests {

        @Test
        @DisplayName("正常获取详情(不再调用 AI)")
        void getDetail_success() {
            when(ticketRepository.findById(1L)).thenReturn(Optional.of(sampleTicket));

            TicketDetailVO vo = ticketService.getDetail(1L);

            assertThat(vo.getTicket()).isNotNull();
            assertThat(vo.getTicket().getId()).isEqualTo(1L);
            assertThat(vo.getAiAutoReply()).isFalse();
            // 不再调用 AI
            verifyNoInteractions(aiService);
        }

        @Test
        @DisplayName("工单不存在时抛异常")
        void getDetail_notFound() {
            when(ticketRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> ticketService.getDetail(999L))
                    .isInstanceOf(BusinessException.class);
        }
    }

    // ========== toggleAiAutoReply ==========
    @Nested
    @DisplayName("toggleAiAutoReply - 切换 AI 自动回复")
    class ToggleAiAutoReplyTests {

        @Test
        @DisplayName("开启 AI 自动回复")
        void toggleAiAutoReply_enable() {
            sampleTicket.setAiAutoReply(false);
            when(ticketRepository.findById(1L)).thenReturn(Optional.of(sampleTicket));
            when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> inv.getArgument(0));

            TicketVO vo = ticketService.toggleAiAutoReply(1L, true);

            assertThat(vo.getAiAutoReply()).isTrue();
        }

        @Test
        @DisplayName("关闭 AI 自动回复")
        void toggleAiAutoReply_disable() {
            sampleTicket.setAiAutoReply(true);
            when(ticketRepository.findById(1L)).thenReturn(Optional.of(sampleTicket));
            when(ticketRepository.save(any(Ticket.class))).thenAnswer(inv -> inv.getArgument(0));

            TicketVO vo = ticketService.toggleAiAutoReply(1L, false);

            assertThat(vo.getAiAutoReply()).isFalse();
        }

        @Test
        @DisplayName("工单不存在时抛异常")
        void toggleAiAutoReply_notFound() {
            when(ticketRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> ticketService.toggleAiAutoReply(999L, true))
                    .isInstanceOf(BusinessException.class);
        }
    }

    // ========== delete ==========
    @Nested
    @DisplayName("delete - 删除工单")
    class DeleteTests {

        @Test
        @DisplayName("正常删除")
        void delete_success() {
            when(ticketRepository.existsById(1L)).thenReturn(true);
            doNothing().when(ticketRepository).deleteById(1L);

            ticketService.delete(1L);

            verify(ticketRepository).deleteById(1L);
        }

        @Test
        @DisplayName("工单不存在时抛异常")
        void delete_notFound() {
            when(ticketRepository.existsById(999L)).thenReturn(false);

            assertThatThrownBy(() -> ticketService.delete(999L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("工单不存在");
        }
    }

    // ========== pageQuery ==========
    @Nested
    @DisplayName("pageQuery - 分页查询")
    class PageQueryTests {

        @Test
        @DisplayName("无筛选条件查询")
        void pageQuery_noFilter() {
            Page<Ticket> page = new PageImpl<>(List.of(sampleTicket));
            when(ticketRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

            Page<TicketVO> result = ticketService.pageQuery(
                    null, null, null, null, null, null, PageRequest.of(0, 10));

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getTitle()).isEqualTo("测试工单");
        }

        @Test
        @DisplayName("带状态筛选查询")
        void pageQuery_withStatus() {
            Page<Ticket> page = new PageImpl<>(List.of(sampleTicket));
            when(ticketRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

            Page<TicketVO> result = ticketService.pageQuery(
                    TicketStatus.NEW, null, null, null, null, null, PageRequest.of(0, 10));

            assertThat(result.getContent()).hasSize(1);
        }
    }
}
