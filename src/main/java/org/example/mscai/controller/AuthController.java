package org.example.mscai.controller;

import jakarta.validation.Valid;
import org.example.mscai.dto.LoginRequest;
import org.example.mscai.dto.RegisterRequest;
import org.example.mscai.entity.Role;
import org.example.mscai.entity.User;
import org.example.mscai.repository.UserRepository;
import org.example.mscai.security.JwtUtil;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public AuthController(AuthenticationManager authenticationManager,
                          UserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          JwtUtil jwtUtil) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
            );
            UserDetails userDetails = (UserDetails) authentication.getPrincipal();
            String token = jwtUtil.generateToken(userDetails);

            Map<String, Object> body = new HashMap<>();
            body.put("token", token);
            body.put("username", userDetails.getUsername());
            body.put("roles", userDetails.getAuthorities().stream().map(Object::toString).toList());
            // 额外返回 role 字段(单角色,方便前端直接用)
            User dbUser = userRepository.findByUsername(userDetails.getUsername()).orElse(null);
            body.put("role", dbUser != null ? dbUser.getRole().name() : null);
            return ResponseEntity.ok(body);
        } catch (BadCredentialsException e) {
            Map<String, Object> err = new HashMap<>();
            err.put("error", "用户名或密码错误");
            return ResponseEntity.status(401).body(err);
        }
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            Map<String, Object> err = new HashMap<>();
            err.put("error", "用户名已存在");
            return ResponseEntity.badRequest().body(err);
        }
        User user = new User();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(Role.AGENT);
        userRepository.save(user);

        Map<String, Object> body = new HashMap<>();
        body.put("message", "注册成功");
        body.put("username", user.getUsername());
        return ResponseEntity.ok(body);
    }
}
