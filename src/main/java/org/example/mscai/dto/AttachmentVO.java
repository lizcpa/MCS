package org.example.mscai.dto;

import lombok.Data;
import org.example.mscai.entity.Attachment;

import java.time.LocalDateTime;

@Data
public class AttachmentVO {

    private Long id;
    private Long ticketId;
    private Long uploaderId;
    private String fileName;
    private String url;
    private Long fileSize;
    private String contentType;
    private LocalDateTime uploadedAt;

    public static AttachmentVO from(Attachment a) {
        AttachmentVO vo = new AttachmentVO();
        vo.setId(a.getId());
        vo.setTicketId(a.getTicketId());
        vo.setUploaderId(a.getUploaderId());
        vo.setFileName(a.getFileName());
        vo.setUrl(a.getUrl());
        vo.setFileSize(a.getFileSize());
        vo.setContentType(a.getContentType());
        vo.setUploadedAt(a.getUploadedAt());
        return vo;
    }
}
