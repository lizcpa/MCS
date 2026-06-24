package org.example.mscai.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ChatMessage {

    /** 所属工单 ID */
    private Long ticketId;

    /** 客户端生成的临时 ID */
    private String tempId;

    /** 发送方用户名 */
    private String from;

    /** 接收方用户名 */
    private String to;

    /** 消息内容 */
    private String content;

    /** 消息类型: CHAT / READ_RECEIPT / REVOKE */
    private String type = "CHAT";

    /** 是否为 AI 自动回复 */
    private Boolean isAi = false;

    /** 附件 ID */
    private Long attachmentId;

    /** 附件 URL */
    private String attachmentUrl;

    /** 附件文件名 */
    private String attachmentName;

    /** 是否已撤回 */
    private Boolean isRevoked = false;

    /** 是否已读 */
    private Boolean isRead = false;

    /** 消息数据库 ID(服务端回填) */
    private Long messageId;

    private LocalDateTime timestamp;
}
