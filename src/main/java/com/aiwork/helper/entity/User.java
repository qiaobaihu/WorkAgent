/**
 * @author: 公众号：IT杨秀才
 * @doc:后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 */
package com.aiwork.helper.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

/**
 * author:  公众号：IT杨秀才
 * 后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 * 用户实体类
 */
// 第18行：加上 @Data，告诉 Lombok 帮我自动生成这个类的 getName()、setName() 等方法。
@Data
// 第19行：告诉 Spring Boot，这个 Java 类对应的是 MongoDB 数据库中名为 "user" 的集合（类似于 MySQL 里的表名为 user）。
@Document(collection = "user")
public class User {

    @Id
    private String id;

    /**
     * 用户名 (唯一索引)
     */
    // 第25-30行：定义用户名。
    // @Indexed(unique = true) 表示在数据库里给这个字段建立“唯一索引”，即数据库层面强制保证不能有两个名字完全相同的用户。
    // @Field("name") 是可选的，意思是告诉数据库“我这个属性存在你那里时，列名叫 'name'”。（其实不写默认也是属性名）。
    @Indexed(unique = true)
    @Field("name")
    private String name;

    /**
     * 密码 (BCrypt加密)
     */
    @Field("Password")
    private String password;

    /**
     * 状态 (0-正常，1-禁用)
     */
    @Field("status")
    private Integer status;

    /**
     * 是否为管理员
     */
    @Field("isAdmin")
    private Boolean isAdmin;

    /**
     * 更新时间 (Unix时间戳)
     */
    @Field("updateAt")
    private Long updateAt;

    /**
     * 创建时间 (Unix时间戳)
     */
    @Field("createAt")
    private Long createAt;
}