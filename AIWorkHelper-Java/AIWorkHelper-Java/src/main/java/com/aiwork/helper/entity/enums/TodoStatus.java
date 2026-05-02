/**
 * @author: 公众号：IT杨秀才
 * @doc:后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 */
package com.aiwork.helper.entity.enums;

import lombok.Getter;

/**
 * author:  公众号：IT杨秀才
 * 后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 * 待办事项状态枚举
 */
// 使用 Lombok 的 @Getter 注解，自动生成所有字段的 getter 方法
@Getter
// 定义一个名为 TodoStatus 的枚举，表示待办事项的状态
public enum TodoStatus {
    // 枚举实例：PENDING，对应整数值 1，中文描述“待处理”
    PENDING(1, "待处理"),
    // 枚举实例：IN_PROGRESS，对应整数值 2，中文描述“进行中”
    IN_PROGRESS(2, "进行中"),
    // 枚举实例：FINISHED，对应整数值 3，中文描述“已完成”
    FINISHED(3, "已完成"),
    // 枚举实例：CANCELLED，对应整数值 4，中文描述“已取消”
    CANCELLED(4, "已取消"),
    // 枚举实例：TIMEOUT，对应整数值 5，中文描述“已超时”
    TIMEOUT(5, "已超时");

    // 私有 final 字段：value，存储该枚举实例对应的整数值
    private final int value;
    // 私有 final 字段：description，存储该枚举实例的中文描述
    private final String description;

    // 私有构造方法，用于创建枚举实例时初始化 value 和 description
    TodoStatus(int value, String description) {
        this.value = value;
        this.description = description;
    }

    // 静态方法：根据传入的整数值，返回对应的 TodoStatus 枚举实例
    public static TodoStatus fromValue(int value) {
        // 遍历所有枚举实例
        for (TodoStatus status : values()) {
            // 如果当前枚举实例的 value 与传入值相等，则返回该实例
            if (status.value == value) {
                return status;
            }
        }
        // 若未找到匹配值，默认返回 PENDING 状态
        return PENDING;
    }
}