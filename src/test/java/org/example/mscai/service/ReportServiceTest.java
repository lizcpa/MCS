package org.example.mscai.service;

import org.example.mscai.dto.DashboardDetailVO;
import org.example.mscai.dto.DashboardVO;
import org.example.mscai.entity.TicketPriority;
import org.example.mscai.entity.TicketStatus;
import org.example.mscai.entity.User;
import org.example.mscai.repository.FeedbackRepository;
import org.example.mscai.repository.TicketRepository;
import org.example.mscai.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ReportService 单元测试")
class ReportServiceTest {

    @Mock private TicketRepository ticketRepository;
    @Mock private FeedbackRepository feedbackRepository;
    @Mock private UserRepository userRepository;
    @InjectMocks private ReportService reportService;

    @Nested
    @DisplayName("getDashboard - 基础看板")
    class GetDashboardTests {

        @Test
        @DisplayName("正常获取基础看板数据")
        void getDashboard_success() {
            when(ticketRepository.count()).thenReturn(100L);

            List<Object[]> statusRows = new java.util.ArrayList<>();
            statusRows.add(new Object[]{TicketStatus.NEW, 30L});
            statusRows.add(new Object[]{TicketStatus.PROCESSING, 20L});
            statusRows.add(new Object[]{TicketStatus.CLOSED, 50L});
            when(ticketRepository.countGroupByStatus()).thenReturn(statusRows);

            List<Object[]> priorityRows = new java.util.ArrayList<>();
            priorityRows.add(new Object[]{TicketPriority.HIGH, 10L});
            priorityRows.add(new Object[]{TicketPriority.MEDIUM, 60L});
            priorityRows.add(new Object[]{TicketPriority.LOW, 30L});
            when(ticketRepository.countGroupByPriority()).thenReturn(priorityRows);

            when(ticketRepository.countByStatus(TicketStatus.CLOSED)).thenReturn(50L);
            when(ticketRepository.countCreatedSince(any(LocalDateTime.class))).thenReturn(5L);

            DashboardVO vo = reportService.getDashboard();

            assertThat(vo.getTotal()).isEqualTo(100);
            assertThat(vo.getClosedCount()).isEqualTo(50);
            assertThat(vo.getTodayNewCount()).isEqualTo(5);
            assertThat(vo.getStatusCounts().get(TicketStatus.NEW)).isEqualTo(30);
            assertThat(vo.getPriorityCounts().get(TicketPriority.HIGH)).isEqualTo(10);
        }
    }

    @Nested
    @DisplayName("getDashboardDetail - 详细看板")
    class GetDashboardDetailTests {

        @Test
        @DisplayName("正常获取详细看板数据")
        void getDashboardDetail_success() {
            when(ticketRepository.count()).thenReturn(100L);

            List<Object[]> statusRows = new java.util.ArrayList<>();
            statusRows.add(new Object[]{TicketStatus.NEW, 30L});
            statusRows.add(new Object[]{TicketStatus.PROCESSING, 20L});
            statusRows.add(new Object[]{TicketStatus.CLOSED, 50L});
            when(ticketRepository.countGroupByStatus()).thenReturn(statusRows);

            List<Object[]> priorityRows = new java.util.ArrayList<>();
            priorityRows.add(new Object[]{TicketPriority.HIGH, 10L});
            when(ticketRepository.countGroupByPriority()).thenReturn(priorityRows);

            when(ticketRepository.countByStatus(TicketStatus.CLOSED)).thenReturn(50L);
            when(ticketRepository.countCreatedSince(any(LocalDateTime.class))).thenReturn(5L);

            // 客服排行
            List<Object[]> assigneeRows = new java.util.ArrayList<>();
            assigneeRows.add(new Object[]{1L, 15L});
            assigneeRows.add(new Object[]{2L, 10L});
            when(ticketRepository.countGroupByAssignee()).thenReturn(assigneeRows);

            User admin = new User();
            admin.setId(1L);
            admin.setUsername("admin");
            when(userRepository.findById(1L)).thenReturn(Optional.of(admin));
            User agent = new User();
            agent.setId(2L);
            agent.setUsername("agent");
            when(userRepository.findById(2L)).thenReturn(Optional.of(agent));

            // 响应时效
            List<Object[]> responseRows = new java.util.ArrayList<>();
            responseRows.add(new Object[]{"2024-01-01", 12.5});
            when(ticketRepository.dailyAvgResponseTime()).thenReturn(responseRows);

            // 满意度
            List<Object[]> ratingRows = new java.util.ArrayList<>();
            ratingRows.add(new Object[]{5, 10L});
            ratingRows.add(new Object[]{4, 5L});
            when(feedbackRepository.countGroupByRating()).thenReturn(ratingRows);

            DashboardDetailVO vo = reportService.getDashboardDetail();

            assertThat(vo.getTotal()).isEqualTo(100);
            assertThat(vo.getAgentRanking()).hasSize(2);
            assertThat(vo.getAgentRanking().get(0).getAgentName()).isEqualTo("admin");
            assertThat(vo.getAgentRanking().get(0).getCount()).isEqualTo(15);
            assertThat(vo.getDailyAvgResponse()).hasSize(1);
            assertThat(vo.getRatingDistribution()).hasSize(2);
        }

        @Test
        @DisplayName("无客服排行数据时返回空列表")
        void getDashboardDetail_noAgentData() {
            when(ticketRepository.count()).thenReturn(0L);
            when(ticketRepository.countGroupByStatus()).thenReturn(new java.util.ArrayList<>());
            when(ticketRepository.countGroupByPriority()).thenReturn(new java.util.ArrayList<>());
            when(ticketRepository.countByStatus(TicketStatus.CLOSED)).thenReturn(0L);
            when(ticketRepository.countCreatedSince(any(LocalDateTime.class))).thenReturn(0L);
            when(ticketRepository.countGroupByAssignee()).thenReturn(new java.util.ArrayList<>());
            when(ticketRepository.dailyAvgResponseTime()).thenReturn(new java.util.ArrayList<>());
            when(feedbackRepository.countGroupByRating()).thenReturn(new java.util.ArrayList<>());

            DashboardDetailVO vo = reportService.getDashboardDetail();

            assertThat(vo.getAgentRanking()).isEmpty();
            assertThat(vo.getDailyAvgResponse()).isEmpty();
            assertThat(vo.getRatingDistribution()).isEmpty();
        }
    }

    @Nested
    @DisplayName("exportExcel - 导出 Excel")
    class ExportExcelTests {

        @Test
        @DisplayName("导出空数据也能生成 Excel")
        void exportExcel_emptyData() {
            when(ticketRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class)))
                    .thenReturn(List.of());

            byte[] data = reportService.exportExcel(null, null, null, null, null, null);

            assertThat(data).isNotEmpty();
            // Excel 文件最小也有几个 KB(表头)
            assertThat(data.length).isGreaterThan(0);
        }

        @Test
        @DisplayName("导出有数据的 Excel")
        void exportExcel_withData() {
            org.example.mscai.entity.Ticket t = new org.example.mscai.entity.Ticket();
            t.setId(1L);
            t.setTitle("测试工单");
            t.setStatus(TicketStatus.NEW);
            t.setPriority(TicketPriority.HIGH);
            t.setCreatedAt(LocalDateTime.now());
            t.setUpdatedAt(LocalDateTime.now());

            when(ticketRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class)))
                    .thenReturn(List.of(t));

            byte[] data = reportService.exportExcel(null, null, null, null, null, null);

            assertThat(data).isNotEmpty();
            assertThat(data.length).isGreaterThan(0);
        }

        @Test
        @DisplayName("带筛选条件导出")
        void exportExcel_withFilters() {
            when(ticketRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class)))
                    .thenReturn(List.of());

            byte[] data = reportService.exportExcel(TicketStatus.NEW, TicketPriority.HIGH,
                    1L, "测试", null, null);

            assertThat(data).isNotEmpty();
        }
    }
}
