package org.example.mscai.service;

import org.example.mscai.dto.CreateUserRequest;
import org.example.mscai.dto.UpdateUserRequest;
import org.example.mscai.dto.UserVO;
import org.example.mscai.entity.Role;
import org.example.mscai.entity.User;
import org.example.mscai.exception.BusinessException;
import org.example.mscai.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserService 单元测试")
class UserServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @InjectMocks private UserService userService;

    private User sampleUser;

    @BeforeEach
    void setUp() {
        sampleUser = new User();
        sampleUser.setId(1L);
        sampleUser.setUsername("admin");
        sampleUser.setPassword("encoded");
        sampleUser.setRole(Role.ADMIN);
        sampleUser.setEnabled(true);
        sampleUser.setCreatedAt(LocalDateTime.now());
        sampleUser.setUpdatedAt(LocalDateTime.now());
    }

    // ========== pageQuery ==========
    @Nested
    @DisplayName("pageQuery - 分页查询")
    class PageQueryTests {

        @Test
        @DisplayName("无筛选条件查询")
        void pageQuery_noFilter() {
            Page<User> page = new PageImpl<>(List.of(sampleUser));
            when(userRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

            Page<UserVO> result = userService.pageQuery(null, null, null, PageRequest.of(0, 10));

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).getUsername()).isEqualTo("admin");
        }

        @Test
        @DisplayName("按角色筛选")
        void pageQuery_byRole() {
            Page<User> page = new PageImpl<>(List.of(sampleUser));
            when(userRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

            Page<UserVO> result = userService.pageQuery(Role.ADMIN, null, null, PageRequest.of(0, 10));

            assertThat(result.getContent()).hasSize(1);
        }

        @Test
        @DisplayName("按启用状态筛选")
        void pageQuery_byEnabled() {
            Page<User> page = new PageImpl<>(List.of(sampleUser));
            when(userRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

            Page<UserVO> result = userService.pageQuery(null, null, true, PageRequest.of(0, 10));

            assertThat(result.getContent()).hasSize(1);
        }
    }

    // ========== createUser ==========
    @Nested
    @DisplayName("createUser - 创建用户")
    class CreateUserTests {

        @Test
        @DisplayName("正常创建用户")
        void createUser_success() {
            CreateUserRequest req = new CreateUserRequest();
            req.setUsername("newuser");
            req.setPassword("123456");
            req.setRole(Role.AGENT);

            when(userRepository.existsByUsername("newuser")).thenReturn(false);
            when(passwordEncoder.encode("123456")).thenReturn("encoded");
            when(userRepository.save(any(User.class))).thenAnswer(inv -> {
                User u = inv.getArgument(0);
                u.setId(2L);
                return u;
            });

            UserVO vo = userService.createUser(req);

            assertThat(vo.getUsername()).isEqualTo("newuser");
            assertThat(vo.getRole()).isEqualTo(Role.AGENT);
            assertThat(vo.getEnabled()).isTrue();
        }

        @Test
        @DisplayName("用户名已存在时抛异常")
        void createUser_duplicateUsername() {
            CreateUserRequest req = new CreateUserRequest();
            req.setUsername("admin");
            req.setPassword("123456");
            req.setRole(Role.AGENT);

            when(userRepository.existsByUsername("admin")).thenReturn(true);

            assertThatThrownBy(() -> userService.createUser(req))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("用户名已存在");
        }
    }

    // ========== updateUser ==========
    @Nested
    @DisplayName("updateUser - 更新用户")
    class UpdateUserTests {

        @Test
        @DisplayName("更新角色")
        void updateUser_role() {
            UpdateUserRequest req = new UpdateUserRequest();
            req.setRole(Role.VIEWER);

            when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));
            when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

            UserVO vo = userService.updateUser(1L, req);

            assertThat(vo.getRole()).isEqualTo(Role.VIEWER);
        }

        @Test
        @DisplayName("用户不存在时抛异常")
        void updateUser_notFound() {
            when(userRepository.findById(999L)).thenReturn(Optional.empty());

            UpdateUserRequest req = new UpdateUserRequest();
            req.setRole(Role.AGENT);

            assertThatThrownBy(() -> userService.updateUser(999L, req))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("用户不存在");
        }
    }

    // ========== assignRole ==========
    @Nested
    @DisplayName("assignRole - 分配角色")
    class AssignRoleTests {

        @Test
        @DisplayName("分配角色成功")
        void assignRole_success() {
            when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));
            when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

            UserVO vo = userService.assignRole(1L, Role.VIEWER);

            assertThat(vo.getRole()).isEqualTo(Role.VIEWER);
        }

        @Test
        @DisplayName("用户不存在时抛异常")
        void assignRole_notFound() {
            when(userRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> userService.assignRole(999L, Role.AGENT))
                    .isInstanceOf(BusinessException.class);
        }
    }

    // ========== resetPassword ==========
    @Nested
    @DisplayName("resetPassword - 重置密码")
    class ResetPasswordTests {

        @Test
        @DisplayName("重置密码成功")
        void resetPassword_success() {
            when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));
            when(passwordEncoder.encode("newpass")).thenReturn("newencoded");
            when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

            UserVO vo = userService.resetPassword(1L, "newpass");

            assertThat(vo).isNotNull();
            verify(passwordEncoder).encode("newpass");
        }

        @Test
        @DisplayName("用户不存在时抛异常")
        void resetPassword_notFound() {
            when(userRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> userService.resetPassword(999L, "newpass"))
                    .isInstanceOf(BusinessException.class);
        }
    }

    // ========== toggleStatus ==========
    @Nested
    @DisplayName("toggleStatus - 启用/禁用用户")
    class ToggleStatusTests {

        @Test
        @DisplayName("禁用用户")
        void toggleStatus_disable() {
            sampleUser.setEnabled(true);
            when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));
            when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

            UserVO vo = userService.toggleStatus(1L, false);

            assertThat(vo.getEnabled()).isFalse();
        }

        @Test
        @DisplayName("启用用户")
        void toggleStatus_enable() {
            sampleUser.setEnabled(false);
            when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));
            when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

            UserVO vo = userService.toggleStatus(1L, true);

            assertThat(vo.getEnabled()).isTrue();
        }

        @Test
        @DisplayName("用户不存在时抛异常")
        void toggleStatus_notFound() {
            when(userRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> userService.toggleStatus(999L, false))
                    .isInstanceOf(BusinessException.class);
        }
    }

    // ========== deleteUser ==========
    @Nested
    @DisplayName("deleteUser - 删除用户")
    class DeleteUserTests {

        @Test
        @DisplayName("正常删除")
        void deleteUser_success() {
            when(userRepository.existsById(1L)).thenReturn(true);
            doNothing().when(userRepository).deleteById(1L);

            userService.deleteUser(1L);

            verify(userRepository).deleteById(1L);
        }

        @Test
        @DisplayName("用户不存在时抛异常")
        void deleteUser_notFound() {
            when(userRepository.existsById(999L)).thenReturn(false);

            assertThatThrownBy(() -> userService.deleteUser(999L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("用户不存在");
        }
    }

    // ========== getById ==========
    @Nested
    @DisplayName("getById - 根据ID查询")
    class GetByIdTests {

        @Test
        @DisplayName("正常查询")
        void getById_success() {
            when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));

            UserVO vo = userService.getById(1L);

            assertThat(vo.getUsername()).isEqualTo("admin");
            assertThat(vo.getRole()).isEqualTo(Role.ADMIN);
        }

        @Test
        @DisplayName("用户不存在时抛异常")
        void getById_notFound() {
            when(userRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> userService.getById(999L))
                    .isInstanceOf(BusinessException.class);
        }
    }
}
