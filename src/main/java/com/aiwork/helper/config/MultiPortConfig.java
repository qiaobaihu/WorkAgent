/**
 * @author: 公众号：IT杨秀才
 * @doc:后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 */
package com.aiwork.helper.config;

import lombok.extern.slf4j.Slf4j;
import org.apache.catalina.connector.Connector;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.embedded.tomcat.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * author:  公众号：IT杨秀才
 * 后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 * 多端口配置
 * 让Spring Boot应用同时监听8888（API）和9000（WebSocket）端口
 * 对应Go版本：API服务在8888端口，WebSocket服务在9000端口
 */
@Slf4j
@Configuration
public class MultiPortConfig {

    // 从配置文件读取WebSocket服务端口，若未配置则默认9000
    @Value("${websocket.server.port:9000}")
    private int websocketPort;

    // 声明一个Spring Bean，用于自定义内嵌Tomcat的WebServer工厂
    /*
    @Bean
public WebServerFactoryCustomizer<TomcatServletWebServerFactory> webServerFactoryCustomizer() {
    
    // 传统写法：使用匿名内部类实现 WebServerFactoryCustomizer 接口
    return new WebServerFactoryCustomizer<TomcatServletWebServerFactory>() {
        
        @Override
        public void customize(TomcatServletWebServerFactory factory) {
            // 这里是真正干活的地方
            factory.addAdditionalTomcatConnectors(createAdditionalHttpConnector());
            log.info("额外的HTTP连接器配置在端口: {}", websocketPort);
        }
        当 Spring Boot 启动时，它会扫描到 MultiPortConfig.java 上的 @Configuration 注解，接着执行里面的 @Bean 方法。

- 这里你 并没有直接创建 Tomcat 服务器 ，而是向 Spring 容器里注册了一个 定制器（Customizer） 。
- 这个定制器的类型是 WebServerFactoryCustomizer 。你可以把它理解为一张**“Tomcat 改装说明书” 。Lambda 表达式 factory -> { ... } 里的代码，就是说明书的具体内容（告诉系统将来拿到 Tomcat 工厂后该怎么改造它）。此时，这段大括号里的逻辑 还没有被真正执行**，只是被 Spring 存起来了。
### 2. Spring Boot 准备制造 Tomcat
在 Spring Boot 的核心启动流程中，当它准备启动内嵌的 Web 服务器（Tomcat）时，它首先会自己实例化一个**“服务器工厂”**（ TomcatServletWebServerFactory ）。这个工厂的作用就是用来生产最终的 Tomcat 实例的（默认配置下，工厂只知道要监听 application.yml 里配的主端口，比如 8888）。

### 3. 触发回调执行（核心流程）
在工厂真正去“生产” Tomcat 之前，Spring Boot 会去 Spring 容器里大喊一声：“ 有没有人要对 Tomcat 工厂进行额外配置的？ ”（也就是去寻找所有 WebServerFactoryCustomizer 类型的 Bean）。

这时候，它找到了你在第一步写好的 Bean。接着，Spring Boot 会把自己的工厂对象（ factory ）当作参数，传给你的 Lambda 表达式，并真正执行里面的代码：
    };
} */
    @Bean
    public WebServerFactoryCustomizer<TomcatServletWebServerFactory> servletContainer() {
        // 使用lambda表达式对Tomcat工厂进行额外配置
        return factory -> {
            // 向工厂添加一个额外的Connector，用于监听额外的HTTP端口（WebSocket也将复用该端口）
            factory.addAdditionalTomcatConnectors(createAdditionalHttpConnector());
            // 记录日志，提示额外的HTTP连接器已配置在指定端口
            log.info("额外的HTTP连接器配置在端口: {}", websocketPort);
        };
    }

    // 私有工具方法：创建一个监听额外HTTP端口的Tomcat连接器
    private Connector createAdditionalHttpConnector() {
        // 新建HTTP/1.1 NIO协议的连接器实例
        Connector connector = new Connector("org.apache.coyote.http11.Http11NioProtocol");
        // 设置连接器协议为http
        connector.setScheme("http");
        // 设置连接器监听端口为websocketPort变量值
        connector.setPort(websocketPort);
        // 返回配置完成的连接器
        return connector;
    }
}