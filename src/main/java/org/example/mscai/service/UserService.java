package org.example.mscai.service;

import jakarta.persistence.criteria.Predicate;
import org.example.mscai.dto.CreateUserRequest;
import org.example.mscai.dto.UpdateUserRequest;
import org.example.mscai.dto.UserVO;
import org.example.mscai.entity.Role;
import org.example.mscai.entity.User;
import org.example.mscai.exception.BusinessException;
import org.example.mscai.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /** 分页查询用户(支持角色/关键词/状态筛选) */
    public Page<UserVO> pageQuery(Role role, String keyword, Boolean enabled, Pageable pageable) {
        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }
            if (keyword != null && !keyword.isBlank()) {
                predicates.add(cb.like(root.get("username"), "%" + keyword.trim() + "%"));
            }
            if (enabled != null) {
                predicates.add(cb.equal(root.get("enabled"), enabled));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return userRepository.findAll(spec, pageable).map(UserVO::from);
    }

    /** 创建用户 */
    @Transactional
    public UserVO createUser(CreateUserRequest req) {
        if (userRepository.existsByUsername(req.getUsername())) {
            throw new BusinessException("用户名已存在: " + req.getUsername());
        }
        User user = new User();
        user.setUsername(req.getUsername());
        user.setPassword(passwordEncoder.encode(req.getPassword()));
        user.setRole(req.getRole());
        user.setEnabled(true);
        return UserVO.from(userRepository.save(user));
    }

    /** 更新用户(角色) */
    @Transactional
    public UserVO updateUser(Long id, UpdateUserRequest req) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new BusinessException("用户不存在: " + id));
        if (req.getRole() != null) {
            user.setRole(req.getRole());
        }
        return UserVO.from(userRepository.save(user));
    }

    /** 分配角色 */
    @Transactional
    public UserVO assignRole(Long id, Role role) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new BusinessException("用户不存在: " + id));
        user.setRole(role);
        return UserVO.from(userRepository.save(user));
    }

    /** 重置密码 */
    @Transactional
    public UserVO resetPassword(Long id, String newPassword) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new BusinessException("用户不存在: " + id));
        user.setPassword(passwordEncoder.encode(newPassword));
        return UserVO.from(userRepository.save(user));
    }

    /** 启用/禁用用户 */
    @Transactional
    public UserVO toggleStatus(Long id, boolean enabled) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new BusinessException("用户不存在: " + id));
        user.setEnabled(enabled);
        return UserVO.from(userRepository.save(user));
    }

    /** 根据 ID 查询 */
    public UserVO getById(Long id) {
        return userRepository.findById(id)
                .map(UserVO::from)
                .orElseThrow(() -> new BusinessException("用户不存在: " + id));
    }

    /** 删除用户 */
    @Transactional
    public void deleteUser(Long id) {
        if (!userRepository.existsById(id)) {
            throw new BusinessException("用户不存在: " + id);
        }
        userRepository.deleteById(id);
    }
}
