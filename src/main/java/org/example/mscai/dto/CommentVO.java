package org.example.mscai.dto;

import lombok.Data;
import org.example.mscai.entity.Comment;
import org.example.mscai.entity.CommentType;

import java.time.LocalDateTime;

@Data
public class CommentVO {

    private Long id;
    private Long ticketId;
    private Long authorId;
    private String authorName;
    private String content;
    private CommentType type;
    private LocalDateTime createdAt;

    public static CommentVO from(Comment c) {
        CommentVO vo = new CommentVO();
        vo.setId(c.getId());
        vo.setTicketId(c.getTicketId());
        vo.setAuthorId(c.getAuthorId());
        vo.setAuthorName(c.getAuthorName());
        vo.setContent(c.getContent());
        vo.setType(c.getType());
        vo.setCreatedAt(c.getCreatedAt());
        return vo;
    }
}
