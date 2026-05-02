/**
 * @author: 公众号：IT杨秀才
 * @doc:后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 */
package com.aiwork.helper.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * author:  公众号：IT杨秀才
 * 后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 * JWT配置属性
 * 对应Go版本: internal/config/Config.Jwt
 */
@Data
@Component
/**
 * 将配置文件中以“jwt”为前缀的属性值自动绑定到当前类的字段上
 * 例如：application.yml 中的 jwt.secret 会注入到 secret 字段
 */
@ConfigurationProperties(prefix = "jwt")
public class JwtProperties {

    /**
     * JWT签名密钥
     * 对应Go: Config.Jwt.Secret
     */
    // 默认值仅在没有配置项时生效；若 application.yml 中配置了 jwt.secret，则会被覆盖
    private String secret = "kuangbiao.camps";
    /**
     * Token过期时间（秒）
     * 对应Go: Config.Jwt.Expire
     */
    private Long expire = 8640000L; // 100天
}
