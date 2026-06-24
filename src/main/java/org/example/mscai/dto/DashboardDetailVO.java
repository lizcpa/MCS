package org.example.mscai.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 详细看板数据(V2)
 */
@Data
public class DashboardDetailVO {

    /** 基础统计(复用原有) */
    private long total;
    private Map<String, Long> statusCounts;
    private Map<String, Long> priorityCounts;
    private long closedCount;
    private long todayNewCount;

    /** 客服工单处理量排行: [{name: "admin", count: 15}, ...] */
    private List<AgentRanking> agentRanking;

    /** 平均首次响应时间(按天): [{date: "2024-01-01", avgMinutes: 12.5}, ...] */
    private List<DailyAvgResponse> dailyAvgResponse;

    /** 满意度评分分布: [{rating: 5, count: 10}, ...] */
    private List<RatingDistribution> ratingDistribution;

    @Data
    public static class AgentRanking {
        private Long agentId;
        private String agentName;
        private Long count;

        public AgentRanking() {}

        public AgentRanking(Long agentId, String agentName, Long count) {
            this.agentId = agentId;
            this.agentName = agentName;
            this.count = count;
        }
    }

    @Data
    public static class DailyAvgResponse {
        private String date;
        private Double avgMinutes;

        public DailyAvgResponse() {}

        public DailyAvgResponse(String date, Double avgMinutes) {
            this.date = date;
            this.avgMinutes = avgMinutes;
        }
    }

    @Data
    public static class RatingDistribution {
        private Integer rating;
        private Long count;

        public RatingDistribution() {}

        public RatingDistribution(Integer rating, Long count) {
            this.rating = rating;
            this.count = count;
        }
    }
}
