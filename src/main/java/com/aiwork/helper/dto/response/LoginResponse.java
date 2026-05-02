/**
 * @author: 公众号：IT杨秀才
 * @doc:后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 */
package com.aiwork.helper.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * author:  公众号：IT杨秀才
 * 后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 * 登录响应
 * 对应Go版本: internal/domain/domain.go LoginResp
 */
@Data
/**
 * @Builder 是 Lombok 提供的注解，用于自动生成“建造者模式”相关代码。
 * 它会为当前类生成一个内部静态 Builder 类，以及字段对应的 setter 风格方法，
 * 使得可以通过链式调用的方式构造对象，例如：
 * LoginResponse resp = LoginResponse.builder()
 *                                   .id("123")
 *                                   .name("Tom")
 *                                   .token("abc")
 *                                   .accessExpire(123456L)
 *                                   .refreshAfter(654321L)
 *                                   .build();
 */
@Builder
// @NoArgsConstructor 生成无参构造器，方便框架反射创建对象
// @AllArgsConstructor 生成全参构造器，方便一次性给所有字段赋值
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponse {

    /**
     * 用户ID
     */
    private String id;

    /**
     * 用户名
     */
    private String name;

    /**
     * JWT Token
     */
    private String token;

    /**
     * Token过期时间戳（秒）
     */
    private Long accessExpire;

    /**
     * Token刷新时间戳（秒）
     */
    private Long refreshAfter;
}