/**
 * @author: 公众号：IT杨秀才
 * @doc:后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 */
package com.aiwork.helper.ai.config;

import com.aiwork.helper.ai.memory.MultiSessionChatMemory;
import com.aiwork.helper.ai.memory.SummaryBufferChatMemory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * author:  公众号：IT杨秀才
 * 后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 * ChatMemory配置类
 * 配置会话摘要缓冲记忆机制
 */
@Slf4j
@Configuration
public class ChatMemoryConfig {

    /**
     * 最大Token限制（字符数估算）
     * 默认2000，约等于3000 tokens
     */
    // 从配置项 ai.memory.max-token-limit 读取最大 token 限制，若未配置则默认 2000（约 3000 tokens）
    @Value("${ai.memory.max-token-limit:2000}")
    private int maxTokenLimit;

    /**
     * 创建多会话ChatMemory
     * 每个用户会话有独立的SummaryBufferChatMemory实例
     * 直接使用ChatModel来避免循环依赖
     */
    /**
     * import java.util.function.Supplier;

// ... 其他代码 ...

@Bean
public ChatMemory chatMemory(ChatModel chatModel) {
    
    // 传统写法：使用匿名内部类实现 Supplier 接口
    return new MultiSessionChatMemory(
            new Supplier<ChatMemory>() {
                @Override
                public ChatMemory get() {
                    // 每当 get() 方法被调用时，才真正去 new 一个新的实例
                    return new SummaryBufferChatMemory(chatModel, maxTokenLimit);
                }
            }
    );
}

     */
    @Bean
    public ChatMemory chatMemory(ChatModel chatModel) {
        log.info("创建MultiSessionChatMemory，maxTokenLimit={}", maxTokenLimit);

        // 返回一个支持多会话的 ChatMemory 实例
        return new MultiSessionChatMemory(
                // 使用 Lambda 表达式提供 SummaryBufferChatMemory 的工厂方法
                () ->
                        // 为每个会话创建一个新的 SummaryBufferChatMemory 实例
                        // 传入 ChatModel 用于生成摘要，以及最大 token 限制
                        new SummaryBufferChatMemory(chatModel, maxTokenLimit)
        );
    }

    /**
     * 创建MessageChatMemoryAdvisor
     * 用于将历史对话注入到ChatClient请求中
     */
    @Bean
    public MessageChatMemoryAdvisor messageChatMemoryAdvisor(ChatMemory chatMemory) {
        log.info("创建MessageChatMemoryAdvisor");
        return MessageChatMemoryAdvisor.builder(chatMemory)
                .build();
    }
}
