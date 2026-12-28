package com.bory.framework.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import com.bory.common.config.BoryConfig;
import com.bory.common.constant.Constants;
import com.bory.common.utils.StringUtils;
import com.bory.framework.interceptor.IdempotencyInterceptor;
import com.bory.framework.interceptor.RepeatSubmitInterceptor;

/**
 * 通用配置
 * 
 * @author bory
 */
@Configuration
public class ResourcesConfig implements WebMvcConfigurer
{
    @Autowired
    private IdempotencyInterceptor idempotencyInterceptor;

    @Autowired
    private RepeatSubmitInterceptor repeatSubmitInterceptor;

    /**
     * 跨域允许来源（BORY-12-0068）
     * <p>
     * 逗号分隔，支持 Spring 的 origin pattern 通配（如 http://localhost:[*]）。
     * 属性缺省（数组为空）时不返回任何 CORS 头，仅同源访问；application.yml 给出
     * 本机开发默认值，跨域部署用 BORY_CORS_ALLOWED_ORIGIN_PATTERNS 显式覆盖，
     * 不能以任意 Origin 反射放行。
     * </p>
     */
    @Value("${bory.cors.allowed-origin-patterns:}")
    private String[] allowedOriginPatterns;

    /**
     * 静态资源映射
     * swagger-ui 的静态资源由 springdoc-openapi-starter-webmvc-ui 自动注册，此处不再重复注册
     * （原指向 classpath:/META-INF/resources/webjars/springfox-swagger-ui/ 的映射是死配置，见缺陷 DEF-021）
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry)
    {
        /** 本地文件上传路径 */
        registry.addResourceHandler(Constants.RESOURCE_PREFIX + "/**")
                .addResourceLocations("file:" + BoryConfig.getProfile() + "/");
    }

    /**
     * 自定义拦截规则
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry)
    {
        registry.addInterceptor(idempotencyInterceptor).addPathPatterns("/**");
        registry.addInterceptor(repeatSubmitInterceptor).addPathPatterns("/**");
    }

    /**
     * 跨域配置
     */
    @Bean
    public CorsFilter corsFilter()
    {
        CorsConfiguration config = new CorsConfiguration();
        // 设置访问源地址：仅放行显式配置的来源，未配置则不返回 CORS 头
        if (allowedOriginPatterns != null)
        {
            for (String pattern : allowedOriginPatterns)
            {
                if (StringUtils.isNotEmpty(pattern))
                {
                    config.addAllowedOriginPattern(pattern.trim());
                }
            }
        }
        // 设置访问源请求头
        config.addAllowedHeader("*");
        // 设置访问源请求方法
        config.addAllowedMethod("*");
        // 有效期 1800秒
        config.setMaxAge(1800L);
        // 添加映射路径，拦截一切请求
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        // 返回新的CorsFilter
        return new CorsFilter(source);
    }

    /**
     * 禁用容器层对 corsFilter 的自动注册（BORY-12-0068）
     * <p>
     * CORS 由 SecurityFilterChain 内的注册点统一处理（预检需先于认证/授权）；
     * 若不显式登记，Spring Boot 会把 Filter Bean 再注册一次到 Servlet 容器，
     * 同一实例在链尾重复执行。此处登记并禁用仅为去重，不改变过滤行为。
     * </p>
     */
    @Bean
    public FilterRegistrationBean<CorsFilter> corsFilterRegistration(CorsFilter corsFilter)
    {
        FilterRegistrationBean<CorsFilter> registration = new FilterRegistrationBean<>(corsFilter);
        registration.setEnabled(false);
        return registration;
    }
}