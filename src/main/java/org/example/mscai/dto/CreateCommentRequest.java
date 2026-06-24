package org.example.mscai.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.example.mscai.entity.CommentType;

@Data
public class CreateCommentRequest {

    @NotBlank(message = "评论内容不能为空")
    private String content;

    /** 默认 INTERNAL(内部备注) */
    private CommentType type = CommentType.INTERNAL;
}
