package com.bory.framework.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.logout.LogoutFilter;
import org.springframework.web.filter.CorsFilter;
import com.bory.framework.config.properties.PermitAllUrlProperties;
import com.bory.framework.security.filter.JwtAuthenticationTokenFilter;
import com.bory.framework.security.handle.AuthenticationEntryPointImpl;
import com.bory.framework.security.handle.LogoutSuccessHandlerImpl;

/**
 * spring security配置
 * 
 * @author bory
 */
@EnableMethodSecurity(prePostEnabled = true, securedEnabled = true)
@Configuration
public class SecurityConfig
{
    /**
     * 匿名可 GET 的静态资源路径（BORY-12-0065 收敛点，勿在此之外扩大放行面）
     * <p>
     * 上传目录（ResourcesConfig 映射到 BoryConfig.getProfile()）内仅放行头像子目录
     * {@code /profile/avatar/**}——前端 Navbar/锁屏以 &lt;img&gt; 直接引用且无法携带 token；
     * 业务附件（/profile/upload、/profile/pm-file、/profile/drawing、/profile/import、
     * /profile/download 等）不再匿名可读，须经鉴权后由各自下载接口受控访问。
     * </p>
     */
    static final String[] ANONYMOUS_STATIC_PATTERNS = { "/", "/*.html", "/**.html", "/**.css", "/**.js", "/profile/avatar/**" };

    /**
     * 接口文档与 Druid 监控台匿名路径（START-04-05）：仅在显式开启
     * bory.security.public-docs-enabled 的开发档放行，默认与生产档一律关闭。
     */
    static final String[] PUBLIC_DOCS_PATTERNS = {
            "/swagger-ui.html", "/v3/api-docs/**", "/swagger-ui/**", "/druid/**" };

    @Value("${bory.security.public-docs-enabled:false}")
    private boolean publicDocsEnabled;

    /**
     * 认证失败处理类
     */
    @Autowired
    private AuthenticationEntryPointImpl unauthorizedHandler;

    /**
     * 退出处理类
     */
    @Autowired
    private LogoutSuccessHandlerImpl logoutSuccessHandler;

    /**
     * token认证过滤器
     */
    @Autowired
    private JwtAuthenticationTokenFilter authenticationTokenFilter;
    
    /**
     * 跨域过滤器
     */
    @Autowired
    private CorsFilter corsFilter;

    /**
     * 允许匿名访问的地址
     */
    @Autowired
    private PermitAllUrlProperties permitAllUrl;

	/**
	 * 身份验证实现
	 */
	@Bean
	public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration) throws Exception 
	{
		return authenticationConfiguration.getAuthenticationManager();
	}

    /**
     * anyRequest          |   匹配所有请求路径
     * access              |   SpringEl表达式结果为true时可以访问
     * anonymous           |   匿名可以访问
     * denyAll             |   用户不能访问
     * fullyAuthenticated  |   用户完全认证可以访问（非remember-me下自动登录）
     * hasAnyAuthority     |   如果有参数，参数表示权限，则其中任何一个权限可以访问
     * hasAnyRole          |   如果有参数，参数表示角色，则其中任何一个角色可以访问
     * hasAuthority        |   如果有参数，参数表示权限，则其权限可以访问
     * hasIpAddress        |   如果有参数，参数表示IP地址，如果用户IP和参数匹配，则可以访问
     * hasRole             |   如果有参数，参数表示角色，则其角色可以访问
     * permitAll           |   用户可以任意访问
     * rememberMe          |   允许通过remember-me登录的用户访问
     * authenticated       |   用户登录后可访问
     */
    @Bean
    protected SecurityFilterChain filterChain(HttpSecurity httpSecurity) throws Exception
    {
        return httpSecurity
            // CSRF禁用，因为不使用session
            .csrf(csrf -> csrf.disable())
            // 禁用HTTP响应标头
            .headers((headersCustomizer) -> {
                headersCustomizer.cacheControl(cache -> cache.disable()).frameOptions(options -> options.sameOrigin());
            })
            // 认证失败处理类
            .exceptionHandling(exception -> exception.authenticationEntryPoint(unauthorizedHandler))
            // 基于token，所以不需要session
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // 注解标记允许匿名访问的url
            .authorizeHttpRequests((requests) -> {
                permitAllUrl.getUrls().forEach(url -> requests.requestMatchers(url).permitAll());
                // 对于登录login 注册register 验证码captchaImage 允许匿名访问
                requests.requestMatchers("/login", "/register", "/captchaImage").permitAll()
                    // 静态资源，可匿名访问（上传目录内资源的匿名范围以 ANONYMOUS_STATIC_PATTERNS 为准）
                    .requestMatchers(HttpMethod.GET, ANONYMOUS_STATIC_PATTERNS).permitAll();
                String[] publicDocsPatterns = publicDocsPatterns();
                if (publicDocsPatterns.length > 0)
                {
                    requests.requestMatchers(publicDocsPatterns).permitAll();
                }
                // 除上面外的所有请求全部需要鉴权认证
                requests.anyRequest().authenticated();
            })
            // 添加Logout filter
            .logout(logout -> logout.logoutUrl("/logout").logoutSuccessHandler(logoutSuccessHandler))
            // 添加JWT filter
            .addFilterBefore(authenticationTokenFilter, UsernamePasswordAuthenticationFilter.class)
            // 添加CORS filter（BORY-12-0068：同一实例只注册一次并前置于 LogoutFilter，
            // 保证 OPTIONS 预检先于认证/授权处理；原 JWT 位置的重复注册已移除）
            .addFilterBefore(corsFilter, LogoutFilter.class)
            .build();
    }

    /**
     * 当前配置下允许匿名访问的接口文档/Druid 路径。
     */
    String[] publicDocsPatterns()
    {
        return publicDocsEnabled ? PUBLIC_DOCS_PATTERNS : new String[0];
    }

    /**
     * 强散列哈希加密实现
     */
    @Bean
    public BCryptPasswordEncoder bCryptPasswordEncoder()
    {
        return new BCryptPasswordEncoder();
    }
}
