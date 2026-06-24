package org.example.mscai.dto;

import lombok.Data;
import org.example.mscai.entity.Role;

@Data
public class UpdateUserRequest {

    private Role role;
}
