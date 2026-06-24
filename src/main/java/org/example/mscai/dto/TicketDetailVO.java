package org.example.mscai.dto;

import lombok.Data;
import org.example.mscai.entity.Ticket;

@Data
public class TicketDetailVO {

    private TicketVO ticket;
    /** AI 自动回复是否启用(来自工单的 aiAutoReply 字段) */
    private Boolean aiAutoReply;

    public static TicketDetailVO of(Ticket t) {
        TicketDetailVO vo = new TicketDetailVO();
        vo.setTicket(TicketVO.from(t));
        vo.setAiAutoReply(t.getAiAutoReply());
        return vo;
    }
}
