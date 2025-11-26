package com.example.nmlogin.service;

import com.example.nmlogin.exception.ResourceNotFoundException;
import com.example.nmlogin.model.User;
import com.example.nmlogin.repository.SessionRepository;
import com.example.nmlogin.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final SessionRepository sessionRepository;
    private final AuditService auditService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Transactional(readOnly = true)
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    @Transactional(readOnly = true)
    public User getUserById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    @Transactional
    public User createUser(String username, String password, String fullName,
                           String email, String role, Long createdBy, String ipAddress) {
        if (userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException("Username already exists");
        }

        if (password.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters");
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setFullName(fullName);
        user.setEmail(email);
        user.setRole(role.equalsIgnoreCase("admin") ? User.Role.ADMIN : User.Role.USER);
        user.setCreatedBy(createdBy);
        user.setIsActive(true);

        User savedUser = userRepository.save(user);

        auditService.log(createdBy, "USER_CREATED", "user",
                "Created user: " + username, ipAddress);

        return savedUser;
    }

    @Transactional
    public User updateUser(Long id, String fullName, String email, String role,
                           Long updatedBy, String ipAddress) {
        User user = getUserById(id);

        if (fullName != null) user.setFullName(fullName);
        if (email != null) user.setEmail(email);
        if (role != null) {
            // Prevent changing default admin role
            if ("admin".equals(user.getUsername()) && !"admin".equalsIgnoreCase(role)) {
                throw new IllegalArgumentException("Cannot change default admin role");
            }
            user.setRole(role.equalsIgnoreCase("admin") ? User.Role.ADMIN : User.Role.USER);
        }

        User updated = userRepository.save(user);

        auditService.log(updatedBy, "USER_UPDATED", "user",
                "Updated user: " + user.getUsername(), ipAddress);

        return updated;
    }

    @Transactional
    public void deleteUser(Long id, Long deletedBy, String ipAddress) {
        User user = getUserById(id);

        if ("admin".equals(user.getUsername())) {
            throw new IllegalArgumentException("Cannot delete default admin user");
        }

        sessionRepository.deleteByUserId(id);
        userRepository.delete(user);

        auditService.log(deletedBy, "USER_DELETED", "user",
                "Deleted user: " + user.getUsername(), ipAddress);
    }

    @Transactional
    public User toggleUserStatus(Long id, Long updatedBy, String ipAddress) {
        User user = getUserById(id);

        if ("admin".equals(user.getUsername())) {
            throw new IllegalArgumentException("Cannot deactivate default admin user");
        }

        user.setIsActive(!user.getIsActive());
        User updated = userRepository.save(user);

        sessionRepository.deleteByUserId(id);

        auditService.log(updatedBy, user.getIsActive() ? "USER_ACTIVATED" : "USER_DEACTIVATED",
                "user", "User: " + user.getUsername(), ipAddress);

        return updated;
    }

    @Transactional
    public void resetPassword(Long id, String newPassword, Long resetBy, String ipAddress) {
        User user = getUserById(id);

        if (newPassword.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        sessionRepository.deleteByUserId(id);

        auditService.log(resetBy, "PASSWORD_RESET", "user",
                "Reset password for: " + user.getUsername(), ipAddress);
    }
}