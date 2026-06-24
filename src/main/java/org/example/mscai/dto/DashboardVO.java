package org.example.mscai.dto;

import lombok.Data;
import org.example.mscai.entity.TicketPriority;
import org.example.mscai.entity.TicketStatus;

import java.util.HashMap;
import java.util.Map;

@Data
public class DashboardVO {

    /** 工单总量 */
    private long total;

    /** 各状态数量:{NEW:12, PROCESSING:5, CLOSED:30} */
    private Map<TicketStatus, Long> statusCounts = new HashMap<>();

    /** 各优先级数量 */
    private Map<TicketPriority, Long> priorityCounts = new HashMap<>();

    /** 已关闭工单数(快速看完成量) */
    private long closedCount;

    /** 今日新增工单数 */
    private long todayNewCount;
}
