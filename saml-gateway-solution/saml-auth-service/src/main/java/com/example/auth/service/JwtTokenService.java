package com.example.auth.service;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.saml2.provider.service.authentication.Saml2AuthenticatedPrincipal;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
public class JwtTokenService {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.expiration:3600}")
    private long jwtExpiration;

    public String generateToken(Saml2AuthenticatedPrincipal principal) {
        Map<String, Object> claims = new HashMap<>();
        
        String email = getAttributeValue(principal, "email");
        String name = getAttributeValue(principal, "name");
        String firstName = getAttributeValue(principal, "firstName");
        String lastName = getAttributeValue(principal, "lastName");
        
        claims.put("email", email != null ? email : "");
        claims.put("name", name != null ? name : firstName + " " + lastName);
        claims.put("firstName", firstName != null ? firstName : "");
        claims.put("lastName", lastName != null ? lastName : "");

        SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        
        Instant now = Instant.now();
        Instant expiry = now.plus(jwtExpiration, ChronoUnit.SECONDS);

        String token = Jwts.builder()
            .subject(principal.getName())
            .claims(claims)
            .issuedAt(Date.from(now))
            .expiration(Date.from(expiry))
            .signWith(key)
            .compact();

        log.info("Generated JWT for user: {}", principal.getName());
        return token;
    }

    private String getAttributeValue(Saml2AuthenticatedPrincipal principal, String attributeName) {
        if (principal.getAttribute(attributeName) != null && 
            !principal.getAttribute(attributeName).isEmpty()) {
            Object value = principal.getAttribute(attributeName).get(0);
            return value != null ? value.toString() : null;
        }
        return null;
    }
}
