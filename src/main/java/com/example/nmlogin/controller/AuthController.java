package com.example.nmlogin.controller;

import com.example.nmlogin.dto.ApiResponse;
import com.example.nmlogin.dto.LoginRequest;
import com.example.nmlogin.dto.LoginResponse;
import com.example.nmlogin.model.Session;
import com.example.nmlogin.model.User;
import com.example.nmlogin.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {

        String ipAddress = getClientIp(httpRequest);
        String userAgent = httpRequest.getHeader("User-Agent");

        Session session = authService.login(
                request.getUsername(),
                request.getPassword(),
                ipAddress,
                userAgent
        );

        LoginResponse response = new LoginResponse(
                session.getToken(),
                LoginResponse.UserDto.fromUser(session.getUser())
        );

        return ApiResponse.success(response);
    }

    @PostMapping("/logout")
    public ApiResponse<String> logout(
            @RequestHeader("Authorization") String authHeader,
            HttpServletRequest httpRequest) {

        String token = extractToken(authHeader);
        String ipAddress = getClientIp(httpRequest);

        authService.logout(token, ipAddress);

        return ApiResponse.success("Logged out successfully");
    }

    @GetMapping("/me")
    public ApiResponse<LoginResponse.UserDto> getCurrentUser(
            @RequestHeader("Authorization") String authHeader) {

        String token = extractToken(authHeader);
        User user = authService.validateSession(token);

        return ApiResponse.success(LoginResponse.UserDto.fromUser(user));
    }

    @PostMapping("/change-password")
    public ApiResponse<String> changePassword(
            @RequestHeader("Authorization") String authHeader,
            @RequestBody Map<String, String> request,
            HttpServletRequest httpRequest) {

        String token = extractToken(authHeader);
        User user = authService.validateSession(token);
        String ipAddress = getClientIp(httpRequest);

        String currentPassword = request.get("current_password");
        String newPassword = request.get("new_password");

        authService.changePassword(user.getId(), currentPassword, newPassword, ipAddress);

        return ApiResponse.success("Password changed successfully. Please login again.");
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
