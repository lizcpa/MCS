package org.example.mscai.repository;

import org.example.mscai.entity.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MessageRepository extends JpaRepository<Message, Long> {

    /** 按工单 ID 升序拉取历史消息 */
    List<Message> findByTicketIdOrderByCreatedAtAsc(Long ticketId);

    /** 统计某用户在某工单的未读消息数 */
    @Query("SELECT COUNT(m) FROM Message m WHERE m.toUser = :username AND m.ticketId = :ticketId AND m.readAt IS NULL AND m.isRevoked = false")
    long countUnreadByTicketId(@Param("username") String username, @Param("ticketId") Long ticketId);

    /** 统计某用户在所有工单的未读消息数,按工单分组 */
    @Query("SELECT m.ticketId, COUNT(m) FROM Message m WHERE m.toUser = :username AND m.readAt IS NULL AND m.isRevoked = false GROUP BY m.ticketId")
    List<Object[]> countUnreadGroupByTicket(@Param("username") String username);

    /** 标记某用户在某工单的所有未读消息为已读 */
    @Modifying
    @Query("UPDATE Message m SET m.readAt = CURRENT_TIMESTAMP WHERE m.toUser = :username AND m.ticketId = :ticketId AND m.readAt IS NULL")
    int markAsReadByTicketId(@Param("username") String username, @Param("ticketId") Long ticketId);
}
