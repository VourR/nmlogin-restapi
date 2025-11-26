package com.example.nmlogin.controller;

import com.example.nmlogin.dto.ApiResponse;
import com.example.nmlogin.dto.CreateUserRequest;
import com.example.nmlogin.model.User;
import com.example.nmlogin.service.AuthService;
import com.example.nmlogin.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final AuthService authService;

    @GetMapping
    public ApiResponse<List<User>> getAllUsers(@RequestHeader("Authorization") String authHeader) {
        String token = extractToken(authHeader);
        User currentUser = authService.validateSession(token);

        if (currentUser.getRole() != User.Role.ADMIN) {
            throw new IllegalArgumentException("Admin access required");
        }

        List<User> users = userService.getAllUsers();
        users.forEach(u -> u.setPassword(null)); // Hide passwords

        return ApiResponse.success(users);
    }

    @GetMapping("/{id}")
    public ApiResponse<User> getUser(
            @PathVariable Long id,
            @RequestHeader("Authorization") String authHeader) {

        validateAdmin(authHeader);

        User user = userService.getUserById(id);
        user.setPassword(null);

        return ApiResponse.success(user);
    }

    @PostMapping
    public ApiResponse<User> createUser(
            @Valid @RequestBody CreateUserRequest request,
            @RequestHeader("Authorization") String authHeader,
            HttpServletRequest httpRequest) {

        User currentUser = validateAdmin(authHeader);
        String ipAddress = getClientIp(httpRequest);

        User user = userService.createUser(
                request.getUsername(),
                request.getPassword(),
                request.getFullName(),
                request.getEmail(),
                request.getRole(),
                currentUser.getId(),
                ipAddress
        );

        user.setPassword(null);
        return ApiResponse.success(user);
    }

    @PutMapping("/{id}")
    public ApiResponse<User> updateUser(
            @PathVariable Long id,
            @RequestBody Map<String, String> updates,
            @RequestHeader("Authorization") String authHeader,
            HttpServletRequest httpRequest) {

        User currentUser = validateAdmin(authHeader);
        String ipAddress = getClientIp(httpRequest);

        User user = userService.updateUser(
                id,
                updates.get("full_name"),
                updates.get("email"),
                updates.get("role"),
                currentUser.getId(),
                ipAddress
        );

        user.setPassword(null);
        return ApiResponse.success(user);
    }

    @DeleteMapping("/{id}")
    public ApiResponse<String> deleteUser(
            @PathVariable Long id,
            @RequestHeader("Authorization") String authHeader,
            HttpServletRequest httpRequest) {

        User currentUser = validateAdmin(authHeader);

        if (currentUser.getId().equals(id)) {
            throw new IllegalArgumentException("Cannot delete your own account");
        }

        String ipAddress = getClientIp(httpRequest);
        userService.deleteUser(id, currentUser.getId(), ipAddress);

        return ApiResponse.success("User deleted successfully");
    }

    @PostMapping("/{id}/toggle-status")
    public ApiResponse<User> toggleUserStatus(
            @PathVariable Long id,
            @RequestHeader("Authorization") String authHeader,
            HttpServletRequest httpRequest) {

        User currentUser = validateAdmin(authHeader);

        if (currentUser.getId().equals(id)) {
            throw new IllegalArgumentException("Cannot deactivate your own account");
        }

        String ipAddress = getClientIp(httpRequest);
        User user = userService.toggleUserStatus(id, currentUser.getId(), ipAddress);

        user.setPassword(null);
        return ApiResponse.success(user);
    }

    @PostMapping("/{id}/reset-password")
    public ApiResponse<String> resetPassword(
            @PathVariable Long id,
            @RequestBody Map<String, String> request,
            @RequestHeader("Authorization") String authHeader,
            HttpServletRequest httpRequest) {

        User currentUser = validateAdmin(authHeader);
        String ipAddress = getClientIp(httpRequest);

        String newPassword = request.get("new_password");
        userService.resetPassword(id, newPassword, currentUser.getId(), ipAddress);

        return ApiResponse.success("Password reset successfully");
    }

    private User validateAdmin(String authHeader) {
        String token = extractToken(authHeader);
        User user = authService.validateSession(token);

        if (user.getRole() != User.Role.ADMIN) {
            throw new IllegalArgumentException("Admin access required");
        }

        return user;
    }

    private String extractToken(String authHeader) {
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        throw new IllegalArgumentException("Invalid authorization header");
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty()) {
            ip = request.getRemoteAddr();
        }
        return ip;
    }
}
