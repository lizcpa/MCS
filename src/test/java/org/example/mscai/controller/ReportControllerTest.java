package org.example.mscai.controller;

import org.example.mscai.service.ReportService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ReportController 单元测试")
class ReportControllerTest {

    @Mock private ReportService reportService;
    @InjectMocks private ReportController reportController;

    private MockMvc mockMvc;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(reportController).build();
    }

    @Nested
    @DisplayName("dashboard - 基础看板")
    class DashboardTests {

        @Test
        @DisplayName("GET /reports/dashboard 返回 200")
        void dashboard_success() throws Exception {
            org.example.mscai.dto.DashboardVO vo = new org.example.mscai.dto.DashboardVO();
            vo.setTotal(100);
            when(reportService.getDashboard()).thenReturn(vo);

            mockMvc.perform(get("/reports/dashboard"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.total").value(100));
        }
    }

    @Nested
    @DisplayName("dashboardDetail - 详细看板")
    class DashboardDetailTests {

        @Test
        @DisplayName("GET /reports/dashboard-v2 返回 200")
        void dashboardDetail_success() throws Exception {
            org.example.mscai.dto.DashboardDetailVO vo = new org.example.mscai.dto.DashboardDetailVO();
            vo.setTotal(100);
            when(reportService.getDashboardDetail()).thenReturn(vo);

            mockMvc.perform(get("/reports/dashboard-v2"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.total").value(100));
        }
    }

    @Nested
    @DisplayName("exportExcel - 导出 Excel")
    class ExportExcelTests {

        @Test
        @DisplayName("GET /reports/export 返回 xlsx 文件")
        void exportExcel_success() throws Exception {
            when(reportService.exportExcel(null, null, null, null, null, null))
                    .thenReturn(new byte[]{0x50, 0x4B}); // PK header

            mockMvc.perform(get("/reports/export"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Disposition", "attachment; filename=tickets.xlsx"));
        }

        @Test
        @DisplayName("带筛选条件导出")
        void exportExcel_withParams() throws Exception {
            when(reportService.exportExcel(null, null, null, null, null, null))
                    .thenReturn(new byte[]{0x50, 0x4B});

            mockMvc.perform(get("/reports/export")
                            .param("status", "NEW")
                            .param("priority", "HIGH"))
                    .andExpect(status().isOk());
        }
    }
}
