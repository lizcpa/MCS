package org.example.mscai.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 工单内部评论/备注
 */
@Data
@Entity
@Table(name = "comment")
public class Comment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ticket_id", nullable = false)
    private Long ticketId;

    /** 发送人 ID */
    @Column(name = "author_id", nullable = false)
    private Long authorId;

    /** 发送人用户名(冗余,方便展示) */
    @Column(name = "author_name", length = 50)
    private String authorName;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String content;

    /** 评论类型: INTERNAL(内部备注,客户不可见) / PUBLIC(公开评论) */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CommentType type = CommentType.INTERNAL;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
