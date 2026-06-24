package org.example.mscai.controller;

import org.example.mscai.dto.CreateUserRequest;
import org.example.mscai.dto.UpdateUserRequest;
import org.example.mscai.dto.UserVO;
import org.example.mscai.entity.Role;
import org.example.mscai.service.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserController 单元测试")
class UserControllerTest {

    @Mock private UserService userService;
    @InjectMocks private UserController userController;

    private UserVO sampleUserVO() {
        UserVO vo = new UserVO();
        vo.setId(1L);
        vo.setUsername("admin");
        vo.setRole(Role.ADMIN);
        vo.setEnabled(true);
        vo.setCreatedAt(LocalDateTime.now());
        vo.setUpdatedAt(LocalDateTime.now());
        return vo;
    }

    @Nested
    @DisplayName("pageQuery - 分页查询")
    class PageQueryTests {

        @Test
        @DisplayName("分页查询返回 200")
        void pageQuery_success() {
            Page<UserVO> page = new PageImpl<>(List.of(sampleUserVO()));
            when(userService.pageQuery(any(), any(), any(), any())).thenReturn(page);

            ResponseEntity<Page<UserVO>> resp = userController.pageQuery(
                    null, null, null, PageRequest.of(0, 10));

            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(resp.getBody().getContent()).hasSize(1);
        }
    }

    @Nested
    @DisplayName("create - 创建用户")
    class CreateTests {

        @Test
        @DisplayName("正常创建返回 200")
        void create_success() {
            CreateUserRequest req = new CreateUserRequest();
            req.setUsername("test");
            req.setPassword("123456");
            req.setRole(Role.AGENT);

            when(userService.createUser(any(CreateUserRequest.class))).thenReturn(sampleUserVO());

            ResponseEntity<UserVO> resp = userController.create(req);

            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(resp.getBody()).isNotNull();
        }
    }

    @Nested
    @DisplayName("update - 更新用户")
    class UpdateTests {

        @Test
        @DisplayName("正常更新返回 200")
        void update_success() {
            UpdateUserRequest req = new UpdateUserRequest();
            req.setRole(Role.VIEWER);

            when(userService.updateUser(1L, req)).thenReturn(sampleUserVO());

            ResponseEntity<UserVO> resp = userController.update(1L, req);

            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        }
    }

    @Nested
    @DisplayName("assignRole - 分配角色")
    class AssignRoleTests {

        @Test
        @DisplayName("分配角色返回 200")
        void assignRole_success() {
            when(userService.assignRole(1L, Role.AGENT)).thenReturn(sampleUserVO());

            ResponseEntity<UserVO> resp = userController.assignRole(1L, Role.AGENT);

            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        }
    }

    @Nested
    @DisplayName("resetPassword - 重置密码")
    class ResetPasswordTests {

        @Test
        @DisplayName("重置密码返回 200")
        void resetPassword_success() {
            when(userService.resetPassword(1L, "newpass")).thenReturn(sampleUserVO());

            ResponseEntity<UserVO> resp = userController.resetPassword(1L, "newpass");

            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        }
    }

    @Nested
    @DisplayName("toggleStatus - 切换状态")
    class ToggleStatusTests {

        @Test
        @DisplayName("禁用用户返回 200")
        void toggleStatus_disable() {
            when(userService.toggleStatus(1L, false)).thenReturn(sampleUserVO());

            ResponseEntity<UserVO> resp = userController.toggleStatus(1L, false);

            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        }

        @Test
        @DisplayName("启用用户返回 200")
        void toggleStatus_enable() {
            when(userService.toggleStatus(1L, true)).thenReturn(sampleUserVO());

            ResponseEntity<UserVO> resp = userController.toggleStatus(1L, true);

            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        }
    }

    @Nested
    @DisplayName("delete - 删除用户")
    class DeleteTests {

        @Test
        @DisplayName("删除返回 204")
        void delete_success() {
            doNothing().when(userService).deleteUser(1L);

            ResponseEntity<Void> resp = userController.delete(1L);

            assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        }
    }
}
