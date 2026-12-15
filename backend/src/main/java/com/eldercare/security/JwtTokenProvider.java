package com.eldercare.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * JWT 令牌生成与解析器（支持 jti 提取与 Redis 黑名单协同）
 */
@Component
public class JwtTokenProvider {

    private final SecretKey secretKey;
    private final long expirationSeconds;

    public JwtTokenProvider(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-seconds:86400}") long expirationSeconds) {
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationSeconds = expirationSeconds;
    }

    public String createToken(Long userId, String username, String realName, Long gridId,
                              Set<String> roles, Set<String> permissions) {
        Date now = new Date();
        Date exp = new Date(now.getTime() + expirationSeconds * 1000L);
        String jti = UUID.randomUUID().toString().replace("-", "");

        return Jwts.builder()
                .id(jti)
                .subject(String.valueOf(userId))
                .claim("username", username)
                .claim("realName", realName)
                .claim("gridId", gridId)
                .claim("roles", new ArrayList<>(roles))
                .claim("permissions", new ArrayList<>(permissions))
                .issuedAt(now)
                .expiration(exp)
                .signWith(secretKey)
                .compact();
    }

    public Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public long getExpirationSeconds() {
        return expirationSeconds;
    }

    @SuppressWarnings("unchecked")
    public LoginUser toLoginUser(Claims claims) {
        LoginUser u = new LoginUser();
        u.setUserId(Long.valueOf(claims.getSubject()));
        u.setUsername(claims.get("username", String.class));
        u.setRealName(claims.get("realName", String.class));
        Number gridNum = claims.get("gridId", Number.class);
        u.setGridId(gridNum != null ? gridNum.longValue() : null);
        u.setTokenJti(claims.getId());
        List<String> roles = claims.get("roles", List.class);
        List<String> perms = claims.get("permissions", List.class);
        u.setRoles(roles != null ? new HashSet<>(roles) : new HashSet<>());
        u.setPermissions(perms != null ? new HashSet<>(perms) : new HashSet<>());
        return u;
    }
}
