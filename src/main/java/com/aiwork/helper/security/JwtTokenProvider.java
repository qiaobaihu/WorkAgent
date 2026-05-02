/**
 * @author: 公众号：IT杨秀才
 * @doc:后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 */
package com.aiwork.helper.security;

import com.aiwork.helper.config.JwtProperties;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * author:  公众号：IT杨秀才
 * 后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 * JWT Token提供者
 * 负责Token的生成和验证
 * 对应Go版本: pkg/token/ctxtoken.go + pkg/token/token.go
 */
@Slf4j
@Component
// 为所有 final 字段生成一个包含对应参数的构造函数（Lombok 注解）
@RequiredArgsConstructor
public class JwtTokenProvider {

    // 因为类上使用了 Lombok 的 @RequiredArgsConstructor，
    // 它会为所有 final 字段自动生成包含参数的构造函数，
    // Spring 在创建 Bean 时会自动调用该构造函数并把容器中已有的 JwtProperties 注入，
    // 所以无需 @Autowired 或其他显式装配注解。
    // @Autowired
    private final JwtProperties jwtProperties;

    /**
     * 用户标识键名
     * 对应Go: token.Identify = "aiworkhelper"
     */
    public static final String IDENTIFY = "aiworkhelper";

    /**
     * Authorization头名称
     * 对应Go: token.Authorization
     */
    public static final String AUTHORIZATION = "Authorization";

    /**
     * Bearer前缀
     */
    public static final String BEARER_PREFIX = "Bearer ";

    private SecretKey secretKey;

    @PostConstruct
    public void init() {
        // 使用配置的密钥生成SecretKey
        // 使用 Keys.hmacShaKeyFor 方法，将配置的密钥字符串转换为符合 HMAC-SHA 算法要求的 SecretKey 对象
        // 这里需要将字符串先按 UTF-8 编码成字节数组，以满足密钥长度要求
        this.secretKey = Keys.hmacShaKeyFor(
            jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8)
        );
    }

    /**
     * 生成JWT Token
     * 对应Go: GetJwtToken(secretKey, iat, seconds, uid)
     *
     * @param userId 用户ID
     * @return JWT Token字符串
     */
    public String generateToken(String userId) {
        // 获取当前时间，作为签发时间（iat）
        Date now = new Date();
        // 根据配置的过期秒数，计算过期时间点（exp）
        // jwtProperties.getExpire() 单位为秒，乘以1000转为毫秒
        Date expiryDate = new Date(now.getTime() + jwtProperties.getExpire() * 1000);

        // 创建自定义声明（claims）映射，用于存放业务数据
        Map<String, Object> claims = new HashMap<>();
        // 将用户ID放入声明中，键为预定义的 IDENTIFY 常量
        claims.put(IDENTIFY, userId);

        // 使用 JJWT 提供的构建器生成 JWT
        return Jwts.builder()
                .claims(claims)              // 设置自定义声明
                .issuedAt(now)               // iat - 签发时间
                .expiration(expiryDate)      // exp - 过期时间
                .signWith(secretKey, Jwts.SIG.HS256)  // 使用HS256算法签名
                .compact();                    // 压缩成字符串形式的 JWT
    }
    /**
     * 从Token中获取用户ID
     * 对应Go: GetUId(ctx)
     *
     * @param token JWT Token
     * @return 用户ID
     */
    public String getUserIdFromToken(String token) {
        Claims claims = parseToken(token);
        if (claims == null) {
            return null;
        }
        return claims.get(IDENTIFY, String.class);
    }

    /**
     * 验证Token是否有效
     * 对应Go: ParseToken
     *
     * @param token JWT Token
     * @return 是否有效
     */
    public boolean validateToken(String token) {
        try {
            parseToken(token);
            return true;
        } catch (SecurityException e) {
            log.error("Invalid JWT signature: {}", e.getMessage());
        } catch (MalformedJwtException e) {
            log.error("Invalid JWT token: {}", e.getMessage());
        } catch (ExpiredJwtException e) {
            log.error("JWT token is expired: {}", e.getMessage());
        } catch (UnsupportedJwtException e) {
            log.error("JWT token is unsupported: {}", e.getMessage());
        } catch (IllegalArgumentException e) {
            log.error("JWT claims string is empty: {}", e.getMessage());
        }
        return false;
    }

    /**
     * 解析Token获取Claims
     * 对应Go: ParseToken内部实现
     *
     * @param token JWT Token
     * @return Claims
     */
    private Claims parseToken(String token) {
        // 1. 使用 Jwts.parser() 创建 JWT 解析器构建器
        return Jwts.parser()
                // 2. 指定用于验证签名的密钥（secretKey）
                .verifyWith(secretKey)
                // 3. 构建解析器实例
                .build()
                // 4. 解析传入的 token，获取已签名的 Claims（即 JWT 负载）
                .parseSignedClaims(token)
                // 5. 提取并返回 Claims 对象（包含用户自定义数据、过期时间等）
                .getPayload();
    }

    /**
     * 从HTTP Authorization头中提取Token
     * 对应Go: extractTokenFromHeader
     *
     * @param bearerToken Authorization头的值 (例如: "Bearer eyJhbGc...")
     * @return 纯Token字符串
     */
    /**
     * 从HTTP Authorization头中提取Token
     * 对应Go: extractTokenFromHeader
     *
     * @param bearerToken Authorization头的值 (例如: "Bearer eyJhbGc...")
     * @return 纯Token字符串
    /**
     * 从HTTP Authorization头中提取Token
     * 对应Go: extractTokenFromHeader
     *
     * @param bearerToken Authorization头的值 (例如: "Bearer eyJhbGc...")
     * @return 纯Token字符串
     */
    public String resolveToken(String bearerToken) {
        // 如果传入的字符串非空且以 "Bearer " 开头，则去掉前缀并返回真正的 JWT；否则原样返回
        if (bearerToken != null && bearerToken.startsWith(BEARER_PREFIX)) {
            return bearerToken.substring(BEARER_PREFIX.length());
        }
        return bearerToken;
    }

    /**
     * 获取Token过期时间戳
     *
     * @return 过期时间戳（秒）
     */
    public Long getExpirationTime() {
        return System.currentTimeMillis() / 1000 + jwtProperties.getExpire();
    }
}
