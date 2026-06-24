package org.example.mscai.repository;

import org.example.mscai.entity.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TicketRepository extends JpaRepository<Ticket, Long>, JpaSpecificationExecutor<Ticket> {

    /**
     * 按状态分组统计
     * 返回:["NEW", 12]
     */
    @Query("SELECT t.status, COUNT(t) FROM Ticket t GROUP BY t.status")
    List<Object[]> countGroupByStatus();

    /**
     * 按优先级分组统计
     */
    @Query("SELECT t.priority, COUNT(t) FROM Ticket t GROUP BY t.priority")
    List<Object[]> countGroupByPriority();

    /**
     * 按处理人分组统计(只统计已指派的)
     */
    @Query("SELECT t.assigneeId, COUNT(t) FROM Ticket t WHERE t.assigneeId IS NOT NULL GROUP BY t.assigneeId")
    List<Object[]> countGroupByAssignee();

    /**
     * 单状态数量
     */
    @Query("SELECT COUNT(t) FROM Ticket t WHERE t.status = :status")
    long countByStatus(@Param("status") org.example.mscai.entity.TicketStatus status);

    /** 今日新增工单数(从今天 00:00 起) */
    @Query("SELECT COUNT(t) FROM Ticket t WHERE t.createdAt >= :startOfDay")
    long countCreatedSince(@Param("startOfDay") LocalDateTime startOfDay);

    /** 按天统计平均首次响应时间(创建 → 首次状态变为 PROCESSING 的时间差,单位分钟) */
    @Query(value = "SELECT DATE(t.created_at) AS d, " +
            "AVG(TIMESTAMPDIFF(MINUTE, t.created_at, " +
            "(SELECT MIN(a.assigned_at) FROM ticket_assignment a WHERE a.ticket_id = t.id))) AS avg_min " +
            "FROM tickets t WHERE t.status <> 'NEW' " +
            "GROUP BY DATE(t.created_at) ORDER BY DATE(t.created_at) DESC LIMIT 30",
            nativeQuery = true)
    List<Object[]> dailyAvgResponseTime();
}
