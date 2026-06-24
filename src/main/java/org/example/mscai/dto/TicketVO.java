package org.example.mscai.dto;

import lombok.Data;
import org.example.mscai.entity.Ticket;
import org.example.mscai.entity.TicketPriority;
import org.example.mscai.entity.TicketStatus;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class TicketVO {

    private Long id;
    private String title;
    private String description;
    private TicketStatus status;
    private TicketPriority priority;
    private Long assigneeId;
    private Long creatorId;
    private Boolean aiAutoReply;
    private List<TagVO> tags;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static TicketVO from(Ticket t) {
        TicketVO vo = new TicketVO();
        vo.setId(t.getId());
        vo.setTitle(t.getTitle());
        vo.setDescription(t.getDescription());
        vo.setStatus(t.getStatus());
        vo.setPriority(t.getPriority());
        vo.setAssigneeId(t.getAssigneeId());
        vo.setCreatorId(t.getCreatorId());
        vo.setAiAutoReply(t.getAiAutoReply());
        vo.setTags(t.getTags() != null
                ? t.getTags().stream().map(TagVO::from).toList()
                : List.of());
        vo.setCreatedAt(t.getCreatedAt());
        vo.setUpdatedAt(t.getUpdatedAt());
        return vo;
    }
}
