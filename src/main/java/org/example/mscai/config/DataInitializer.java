package org.example.mscai.config;

import org.example.mscai.entity.Role;
import org.example.mscai.entity.User;
import org.example.mscai.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        ensureUser("admin", "admin123", Role.ADMIN);
        ensureUser("agent", "agent123", Role.AGENT);
        ensureUser("viewer", "viewer123", Role.VIEWER);
    }

    private void ensureUser(String username, String password, Role role) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null) {
            user = new User();
            user.setUsername(username);
            user.setPassword(passwordEncoder.encode(password));
            user.setRole(role);
            user.setEnabled(true);
            userRepository.save(user);
            System.out.println("[DataInitializer] 已创建账号: " + username);
        } else if (!Boolean.TRUE.equals(user.getEnabled())) {
            user.setEnabled(true);
            userRepository.save(user);
            System.out.println("[DataInitializer] 已启用账号: " + username);
        }
    }
}
