package com.example.nmlogin.service;

import com.example.nmlogin.exception.AuthenticationException;
import com.example.nmlogin.model.Session;
import com.example.nmlogin.model.User;
import com.example.nmlogin.repository.SessionRepository;
import com.example.nmlogin.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final SessionRepository sessionRepository;
    private final AuditService auditService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Value("${app.session.expiration-hours:24}")
    private int sessionExpirationHours;

    @Transactional
    public Session login(String username, String password, String ipAddress, String userAgent) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new AuthenticationException("Invalid username or password"));

        if (!user.getIsActive()) {
            throw new AuthenticationException("User account is inactive");
        }

        if (!passwordEncoder.matches(password, user.getPassword())) {
            auditService.log(null, "LOGIN_FAILED", "auth",
                    "Username: " + username, ipAddress);
            throw new AuthenticationException("Invalid username or password");
        }

        // Create session
        String token = UUID.randomUUID().toString();
        LocalDateTime expiresAt = LocalDateTime.now().plusHours(sessionExpirationHours);

        Session session = new Session();
        session.setUser(user);
        session.setToken(token);
        session.setExpiresAt(expiresAt);
        session.setIpAddress(ipAddress);
        session.setUserAgent(userAgent);

        sessionRepository.save(session);

        auditService.log(user.getId(), "LOGIN_SUCCESS", "auth", null, ipAddress);

        return session;
    }

    @Transactional
    public void logout(String token, String ipAddress) {
        Optional<Session> sessionOpt = sessionRepository.findByToken(token);
        if (sessionOpt.isPresent()) {
            Session session = sessionOpt.get();
            auditService.log(session.getUser().getId(), "LOGOUT", "auth", null, ipAddress);
            sessionRepository.deleteByToken(token);
        }
    }

    @Transactional(readOnly = true)
    public User validateSession(String token) {
        Session session = sessionRepository.findByToken(token)
                .orElseThrow(() -> new AuthenticationException("Invalid or expired token"));

        if (session.isExpired()) {
            throw new AuthenticationException("Session has expired");
        }

        if (!session.getUser().getIsActive()) {
            throw new AuthenticationException("User account is inactive");
        }

        return session.getUser();
    }

    @Transactional
    public void cleanExpiredSessions() {
        sessionRepository.deleteByExpiresAtBefore(LocalDateTime.now());
    }

    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword, String ipAddress) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AuthenticationException("User not found"));

        // Verify current password
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new AuthenticationException("Current password is incorrect");
        }

        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("New password must be at least 6 characters");
        }

        // Update password
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        // Invalidate all sessions for this user (force re-login)
        sessionRepository.deleteByUserId(userId);

        auditService.log(userId, "PASSWORD_CHANGED", "user",
                "User changed their own password", ipAddress);
    }
}
