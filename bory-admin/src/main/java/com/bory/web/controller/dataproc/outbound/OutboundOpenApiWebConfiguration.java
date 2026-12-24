package com.bory.web.controller.dataproc.outbound;

import java.net.URI;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.dataproc.outbound.openapi.OutboundOpenApiGuard;

/**
 * 对外机器接入层的 web 装配（过滤器注册）。
 *
 * <p>刻意不用 {@code @Component} 扫过滤器：那样它会挂到 {@code /*} 上，把 {@code X-Api-Key}
 * 的校验语义带到后台接口与静态资源上，排障时没人想得清「为什么登录用户也被要求带 key」。
 * 显式 {@link FilterRegistrationBean} 只挂 {@code /api/v1/outbound/*}，路径就是它的职责边界。
 *
 * <p>顺序在 {@code traceIdFilter}（{@code HIGHEST_PRECEDENCE}）之后：problem+json 里要带 traceId，
 * 而 traceId 是那个过滤器写进 MDC 的；排在它前面就只能输出空 traceId。
 *
 * <p>不随 {@code bory.outbound.openapi.enabled} 条件装配：通道关闭时也要由它给出明确的
 * 503 GATEWAY_DISABLED，而不是让请求穿透到控制器去撞一个「找不到租户」的误导性 401。
 *
 * @author bory
 */
@Configuration
public class OutboundOpenApiWebConfiguration
{
    /** 机器接入层的统一前缀，与 {@code openapi.yaml} 的 paths 一致 */
    public static final String OPEN_API_PREFIX = "/api/v1/outbound";

    @Bean
    public FilterRegistrationBean<OutboundOpenApiAuthFilter> outboundOpenApiAuthFilterRegistration(
            OutboundOpenApiGuard guard, CanonicalJson outboundCanonicalJson)
    {
        FilterRegistrationBean<OutboundOpenApiAuthFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new OutboundOpenApiAuthFilter(guard, outboundCanonicalJson));
        registration.addUrlPatterns(OPEN_API_PREFIX + "/*");
        registration.setName("outboundOpenApiAuthFilter");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 100);
        return registration;
    }

    /** 任务查询地址（202 的 Location 头），executionId 即雪花 taskId 的十进制串 */
    static String taskLocation(String executionId)
    {
        return URI.create(OPEN_API_PREFIX + "/tasks/" + executionId).toString();
    }
}
