package org.example.mscai.service;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.example.mscai.dto.DashboardDetailVO;
import org.example.mscai.dto.DashboardVO;
import org.example.mscai.entity.Ticket;
import org.example.mscai.entity.TicketPriority;
import org.example.mscai.entity.TicketStatus;
import org.example.mscai.repository.FeedbackRepository;
import org.example.mscai.repository.TicketRepository;
import org.example.mscai.repository.UserRepository;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class ReportService {

    private final TicketRepository ticketRepository;
    private final FeedbackRepository feedbackRepository;
    private final UserRepository userRepository;

    public ReportService(TicketRepository ticketRepository,
                         FeedbackRepository feedbackRepository,
                         UserRepository userRepository) {
        this.ticketRepository = ticketRepository;
        this.feedbackRepository = feedbackRepository;
        this.userRepository = userRepository;
    }

    /** 管理看板:总量 / 各状态 / 各优先级 / 今日新增 / 已关闭数 */
    public DashboardVO getDashboard() {
        DashboardVO vo = new DashboardVO();
        vo.setTotal(ticketRepository.count());
        vo.setStatusCounts(groupStatus());
        vo.setPriorityCounts(groupPriority());
        vo.setClosedCount(ticketRepository.countByStatus(TicketStatus.CLOSED));
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        vo.setTodayNewCount(ticketRepository.countCreatedSince(startOfDay));
        return vo;
    }

    /** 详细看板(V2): 基础统计 + 客服排行 + 响应时效 + 满意度分布 */
    public DashboardDetailVO getDashboardDetail() {
        DashboardDetailVO vo = new DashboardDetailVO();

        // 基础统计
        vo.setTotal(ticketRepository.count());
        vo.setStatusCounts(convertStatusMap(groupStatus()));
        vo.setPriorityCounts(convertPriorityMap(groupPriority()));
        vo.setClosedCount(ticketRepository.countByStatus(TicketStatus.CLOSED));
        vo.setTodayNewCount(ticketRepository.countCreatedSince(LocalDate.now().atStartOfDay()));

        // 客服工单处理量排行
        List<Object[]> assigneeRows = ticketRepository.countGroupByAssignee();
        List<DashboardDetailVO.AgentRanking> rankings = new ArrayList<>();
        for (Object[] row : assigneeRows) {
            Long agentId = (Long) row[0];
            Long count = (Long) row[1];
            String name = userRepository.findById(agentId)
                    .map(u -> u.getUsername())
                    .orElse("user#" + agentId);
            rankings.add(new DashboardDetailVO.AgentRanking(agentId, name, count));
        }
        rankings.sort((a, b) -> Long.compare(b.getCount(), a.getCount()));
        vo.setAgentRanking(rankings);

        // 平均首次响应时间(按天)
        List<Object[]> responseRows = ticketRepository.dailyAvgResponseTime();
        List<DashboardDetailVO.DailyAvgResponse> dailyResponses = new ArrayList<>();
        for (Object[] row : responseRows) {
            String date = row[0] != null ? row[0].toString() : "";
            Double avgMin = row[1] != null ? ((Number) row[1]).doubleValue() : 0.0;
            dailyResponses.add(new DashboardDetailVO.DailyAvgResponse(date, avgMin));
        }
        Collections.reverse(dailyResponses); // 按时间升序(图表从左到右)
        vo.setDailyAvgResponse(dailyResponses);

        // 满意度评分分布
        List<Object[]> ratingRows = feedbackRepository.countGroupByRating();
        List<DashboardDetailVO.RatingDistribution> ratings = new ArrayList<>();
        for (Object[] row : ratingRows) {
            Integer rating = (Integer) row[0];
            Long count = (Long) row[1];
            ratings.add(new DashboardDetailVO.RatingDistribution(rating, count));
        }
        vo.setRatingDistribution(ratings);

        return vo;
    }

    /** 导出工单列表为 Excel */
    public byte[] exportExcel(TicketStatus status, TicketPriority priority,
                              Long assigneeId, String keyword,
                              LocalDateTime createdAfter, LocalDateTime createdBefore) {
        Specification<Ticket> spec = buildSpecification(status, priority, assigneeId, keyword, createdAfter, createdBefore);
        List<Ticket> tickets = ticketRepository.findAll(spec);

        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            Sheet sheet = workbook.createSheet("工单列表");

            // 表头样式
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.LIGHT_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            // 表头
            String[] headers = {"工单ID", "标题", "状态", "优先级", "处理人", "创建时间", "更新时间"};
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            // 数据行
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
            int rowIdx = 1;
            for (Ticket t : tickets) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(t.getId());
                row.createCell(1).setCellValue(t.getTitle() != null ? t.getTitle() : "");
                row.createCell(2).setCellValue(t.getStatus() != null ? t.getStatus().toString() : "");
                row.createCell(3).setCellValue(t.getPriority() != null ? t.getPriority().toString() : "");
                row.createCell(4).setCellValue(t.getAssigneeId() != null ? "user#" + t.getAssigneeId() : "未指派");
                row.createCell(5).setCellValue(t.getCreatedAt() != null ? t.getCreatedAt().format(fmt) : "");
                row.createCell(6).setCellValue(t.getUpdatedAt() != null ? t.getUpdatedAt().format(fmt) : "");
            }

            // 自动列宽
            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
            return out.toByteArray();

        } catch (IOException e) {
            throw new RuntimeException("Excel 导出失败: " + e.getMessage(), e);
        }
    }

    // ===== 内部方法 =====

    public Map<TicketStatus, Long> groupStatus() {
        Map<TicketStatus, Long> map = new HashMap<>();
        for (TicketStatus s : TicketStatus.values()) { map.put(s, 0L); }
        List<Object[]> rows = ticketRepository.countGroupByStatus();
        for (Object[] row : rows) {
            map.put((TicketStatus) row[0], (Long) row[1]);
        }
        return map;
    }

    public Map<TicketPriority, Long> groupPriority() {
        Map<TicketPriority, Long> map = new HashMap<>();
        for (TicketPriority p : TicketPriority.values()) { map.put(p, 0L); }
        List<Object[]> rows = ticketRepository.countGroupByPriority();
        for (Object[] row : rows) {
            map.put((TicketPriority) row[0], (Long) row[1]);
        }
        return map;
    }

    private Map<String, Long> convertStatusMap(Map<TicketStatus, Long> map) {
        Map<String, Long> result = new LinkedHashMap<>();
        result.put("NEW", map.getOrDefault(TicketStatus.NEW, 0L));
        result.put("PROCESSING", map.getOrDefault(TicketStatus.PROCESSING, 0L));
        result.put("CLOSED", map.getOrDefault(TicketStatus.CLOSED, 0L));
        return result;
    }

    private Map<String, Long> convertPriorityMap(Map<TicketPriority, Long> map) {
        Map<String, Long> result = new LinkedHashMap<>();
        result.put("LOW", map.getOrDefault(TicketPriority.LOW, 0L));
        result.put("MEDIUM", map.getOrDefault(TicketPriority.MEDIUM, 0L));
        result.put("HIGH", map.getOrDefault(TicketPriority.HIGH, 0L));
        return result;
    }

    private Specification<Ticket> buildSpecification(TicketStatus status, TicketPriority priority,
                                                      Long assigneeId, String keyword,
                                                      LocalDateTime createdAfter, LocalDateTime createdBefore) {
        return (root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (priority != null) predicates.add(cb.equal(root.get("priority"), priority));
            if (assigneeId != null) predicates.add(cb.equal(root.get("assigneeId"), assigneeId));
            if (keyword != null && !keyword.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("title")), "%" + keyword.toLowerCase() + "%"));
            }
            if (createdAfter != null) predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), createdAfter));
            if (createdBefore != null) predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), createdBefore));
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
    }
}
