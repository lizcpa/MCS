package org.example.mscai.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 聊天消息(持久化)
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "chat_messages", indexes = {
        @Index(name = "idx_msg_ticket_created", columnList = "ticket_id, created_at"),
        @Index(name = "idx_msg_to_user_read", columnList = "to_user, read_at")
})
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 所属工单 ID */
    @Column(name = "ticket_id", nullable = false)
    private Long ticketId;

    /** 发送者用户名 */
    @Column(name = "from_user", nullable = false, length = 50)
    private String fromUser;

    /** 接收者用户名 */
    @Column(name = "to_user", nullable = false, length = 50)
    private String toUser;

    /** 消息内容 */
    @Column(nullable = false, length = 2000)
    private String content;

    /** 是否为 AI 自动回复 */
    @Column(name = "is_ai", nullable = false)
    private Boolean isAi = false;

    /** 关联附件 ID(图片/文件消息) */
    @Column(name = "attachment_id")
    private Long attachmentId;

    /** 附件 URL(冗余,方便前端直接展示) */
    @Column(name = "attachment_url", length = 500)
    private String attachmentUrl;

    /** 附件文件名 */
    @Column(name = "attachment_name", length = 255)
    private String attachmentName;

    /** 是否已撤回 */
    @Column(name = "is_revoked", nullable = false)
    private Boolean isRevoked = false;

    /** 已读时间(null 表示未读) */
    @Column(name = "read_at")
    private LocalDateTime readAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (isRevoked == null) {
            isRevoked = false;
        }
    }
}
