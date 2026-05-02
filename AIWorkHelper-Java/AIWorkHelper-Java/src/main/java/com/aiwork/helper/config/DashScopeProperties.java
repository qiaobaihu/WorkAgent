/**
 * @author: 公众号：IT杨秀才
 * @doc:后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 */
package com.aiwork.helper.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * author:  公众号：IT杨秀才
 * 后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 * DashScope配置属性
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "dashscope")
public class DashScopeProperties {

    /**
     * API密钥
     */
    private String apiKey;

    /**
     * 基础URL
     */
    private String baseUrl;

    /**
     * 聊天配置
     */
    private Chat chat ;

    /**
     * 嵌入配置
     */
    private Embedding embedding  ;

    @Data
    public static class Chat {
        /**
         * 模型名称
         */
        private String model;

        /**
         * 温度参数
         */
        private Double temperature;
    }

    @Data
    public static class Embedding {
        /**
         * 嵌入模型名称
         */
        private String model;
    }
}