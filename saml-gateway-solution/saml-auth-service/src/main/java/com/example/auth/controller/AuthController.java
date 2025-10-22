package com.example.auth.controller;

import com.example.auth.service.JwtTokenService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.saml2.provider.service.authentication.Saml2AuthenticatedPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpSession;
import java.util.HashMap;
import java.util.Map;

/**
 * Authentication Controller for token generation and user info
 */
@Slf4j
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final JwtTokenService jwtTokenService;

    /**
     * Initiate SAML login with optional redirect URL
     */
    @GetMapping("/login")
    public ResponseEntity<String> login(
            @RequestParam(required = false) String redirect,
            HttpSession session) {
        
        if (redirect != null && !redirect.isEmpty()) {
            session.setAttribute("REDIRECT_URL", redirect);
        }
        
        return ResponseEntity.ok("Redirecting to SAML login...");
    }

    /**
     * Get JWT token for authenticated user
     */
    @GetMapping("/token")
    public ResponseEntity<Map<String, String>> getToken(
            @AuthenticationPrincipal Saml2AuthenticatedPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).build();
        }

        String token = jwtTokenService.generateToken(principal);
        
        Map<String, String> response = new HashMap<>();
        response.put("token", token);
        response.put("type", "Bearer");
        
        return ResponseEntity.ok(response);
    }

    /**
     * Get authenticated user information
     */
    @GetMapping("/userinfo")
    public ResponseEntity<Map<String, Object>> getUserInfo(
            @AuthenticationPrincipal Saml2AuthenticatedPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(401).build();
        }

        Map<String, Object> userInfo = new HashMap<>();
        userInfo.put("username", principal.getName());
        userInfo.put("attributes", principal.getAttributes());
        userInfo.put("registrationId", principal.getRelyingPartyRegistrationId());
        
        return ResponseEntity.ok(userInfo);
    }

    /**
     * Health check endpoint
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        Map<String, String> response = new HashMap<>();
        response.put("status", "UP");
        response.put("service", "saml-auth-service");
        return ResponseEntity.ok(response);
    }
}
