package org.example.mscai.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.example.mscai.entity.TicketStatus;

@Data
public class UpdateStatusRequest {

    @NotNull(message = "status 不能为空")
    private TicketStatus status;
}
