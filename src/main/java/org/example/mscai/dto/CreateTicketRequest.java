package org.example.mscai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.example.mscai.entity.TicketPriority;

@Data
public class CreateTicketRequest {

    @NotBlank(message = "标题不能为空")
    @Size(max = 200, message = "标题长度不能超过 200")
    private String title;

    @Size(max = 5000, message = "描述过长")
    private String description;

    /** 选填,不传默认 MEDIUM */
    private TicketPriority priority;

    /** 选填,不传表示未指派 */
    private Long assigneeId;
}
