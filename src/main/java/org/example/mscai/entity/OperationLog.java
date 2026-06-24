package org.example.mscai.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "operation_logs", indexes = {
        @Index(name = "idx_oplog_created_at", columnList = "created_at")
})
public class OperationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 操作人 username */
    @Column(nullable = false, length = 50)
    private String username;

    /** 动作:CREATE / UPDATE / DELETE / LOGIN ... */
    @Column(nullable = false, length = 30)
    private String action;

    /** 操作描述 */
    @Column(length = 500)
    private String description;

    /** 调用的方法(类名.方法名) */
    @Column(name = "method", length = 200)
    private String method;

    /** 客户端 IP */
    @Column(length = 50)
    private String ip;

    /** 状态:0 失败 1 成功 */
    private Integer status = 1;

    /** 错误信息(失败时填) */
    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        this.createdAt = LocalDateTime.now();
    }
}
