package com.bossai.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "boss.security.jwt")
public class JwtService {

    /** HS256 密钥，长度必须 >= 32 字节；生产通过 JWT_SECRET 环境变量/K8s Secret 注入 */
    private String secret = "bossai-dev-jwt-secret-please-change-32bytes-min";
    private long accessTtlSeconds = 7200L;
    private long refreshTtlSeconds = 1209600L;

    public static final String TYPE_ACCESS = "access";
    public static final String TYPE_REFRESH = "refresh";

    private SecretKey key() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String createAccessToken(Long userId, String userNo, List<String> roles, Long recruiterId,
                                    Long companyId, String client, List<String> perms) {
        Date now = new Date();
        return Jwts.builder()
                .setSubject(String.valueOf(userId))
                .setId(UUID.randomUUID().toString().replace("-", ""))
                .claim("uid", userId)
                .claim("uname", userNo)
                .claim("roles", roles == null ? new ArrayList<String>() : roles)
                .claim("perms", perms == null ? new ArrayList<String>() : perms)
                .claim("rid", recruiterId)
                .claim("cid", companyId)
                .claim("client", client)
                .claim("type", TYPE_ACCESS)
                .setIssuedAt(now)
                .setExpiration(new Date(now.getTime() + accessTtlSeconds * 1000L))
                .signWith(key(), SignatureAlgorithm.HS256)
                .compact();
    }

    public String createRefreshToken(Long userId, String client) {
        Date now = new Date();
        return Jwts.builder()
                .setSubject(String.valueOf(userId))
                .setId(UUID.randomUUID().toString().replace("-", ""))
                .claim("uid", userId)
                .claim("client", client)
                .claim("type", TYPE_REFRESH)
                .setIssuedAt(now)
                .setExpiration(new Date(now.getTime() + refreshTtlSeconds * 1000L))
                .signWith(key(), SignatureAlgorithm.HS256)
                .compact();
    }

    public Claims parse(String token) throws JwtException {
        return Jwts.parserBuilder().setSigningKey(key()).build().parseClaimsJws(token).getBody();
    }

    @SuppressWarnings("unchecked")
    public static List<String> stringListClaim(Claims claims, String name) {
        Object v = claims.get(name);
        List<String> list = new ArrayList<>();
        if (v instanceof List) {
            for (Object o : (List<Object>) v) {
                if (o != null) {
                    list.add(String.valueOf(o));
                }
            }
        }
        return list;
    }

    public static Long longClaim(Claims claims, String name) {
        Object v = claims.get(name);
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        if (v instanceof String && !((String) v).isEmpty()) {
            try {
                return Long.valueOf((String) v);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
