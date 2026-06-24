package org.example.mscai.controller;

import jakarta.validation.Valid;
import org.example.mscai.annotation.Log;
import org.example.mscai.dto.CreateUserRequest;
import org.example.mscai.dto.UpdateUserRequest;
import org.example.mscai.dto.UserVO;
import org.example.mscai.entity.Role;
import org.example.mscai.service.UserService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /** 分页查询用户 */
    @GetMapping
    public ResponseEntity<Page<UserVO>> pageQuery(
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean enabled,
            @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(userService.pageQuery(role, keyword, enabled, pageable));
    }

    /** 创建用户 */
    @Log(action = "CREATE", description = "创建用户")
    @PostMapping
    public ResponseEntity<UserVO> create(@Valid @RequestBody CreateUserRequest req) {
        return ResponseEntity.ok(userService.createUser(req));
    }

    /** 更新用户 */
    @Log(action = "UPDATE", description = "更新用户")
    @PutMapping("/{id}")
    public ResponseEntity<UserVO> update(@PathVariable Long id,
                                         @Valid @RequestBody UpdateUserRequest req) {
        return ResponseEntity.ok(userService.updateUser(id, req));
    }

    /** 分配角色 */
    @Log(action = "UPDATE", description = "分配角色")
    @PutMapping("/{id}/role")
    public ResponseEntity<UserVO> assignRole(@PathVariable Long id,
                                              @RequestParam Role role) {
        return ResponseEntity.ok(userService.assignRole(id, role));
    }

    /** 重置密码 */
    @Log(action = "UPDATE", description = "重置密码")
    @PutMapping("/{id}/password")
    public ResponseEntity<UserVO> resetPassword(@PathVariable Long id,
                                                 @RequestParam String newPassword) {
        return ResponseEntity.ok(userService.resetPassword(id, newPassword));
    }

    /** 启用/禁用用户 */
    @Log(action = "UPDATE", description = "切换用户状态")
    @PutMapping("/{id}/status")
    public ResponseEntity<UserVO> toggleStatus(@PathVariable Long id,
                                                @RequestParam boolean enabled) {
        return ResponseEntity.ok(userService.toggleStatus(id, enabled));
    }

    /** 删除用户 */
    @Log(action = "DELETE", description = "删除用户")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }
}
