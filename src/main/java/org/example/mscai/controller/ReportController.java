package org.example.mscai.controller;

import org.example.mscai.dto.DashboardDetailVO;
import org.example.mscai.dto.DashboardVO;
import org.example.mscai.entity.TicketPriority;
import org.example.mscai.entity.TicketStatus;
import org.example.mscai.service.ReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    /** 看板首页数据(基础版) */
    @GetMapping("/dashboard")
    public ResponseEntity<DashboardVO> dashboard() {
        return ResponseEntity.ok(reportService.getDashboard());
    }

    /** 详细看板数据(V2): 含客服排行/响应时效/满意度 */
    @GetMapping("/dashboard-v2")
    public ResponseEntity<DashboardDetailVO> dashboardDetail() {
        return ResponseEntity.ok(reportService.getDashboardDetail());
    }

    /** 导出工单列表为 Excel */
    @GetMapping("/export")
    public ResponseEntity<byte[]> exportExcel(
            @RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) TicketPriority priority,
            @RequestParam(required = false) Long assigneeId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime createdAfter,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime createdBefore) {

        byte[] data = reportService.exportExcel(status, priority, assigneeId, keyword, createdAfter, createdBefore);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=tickets.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(data);
    }
}
