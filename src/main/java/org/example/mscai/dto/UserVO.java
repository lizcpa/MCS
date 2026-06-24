package org.example.mscai.dto;

import lombok.Data;
import org.example.mscai.entity.Role;
import org.example.mscai.entity.User;

import java.time.LocalDateTime;

@Data
public class UserVO {

    private Long id;
    private String username;
    private Role role;
    private Boolean enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static UserVO from(User u) {
        UserVO vo = new UserVO();
        vo.setId(u.getId());
        vo.setUsername(u.getUsername());
        vo.setRole(u.getRole());
        vo.setEnabled(u.getEnabled());
        vo.setCreatedAt(u.getCreatedAt());
        vo.setUpdatedAt(u.getUpdatedAt());
        return vo;
    }
}
