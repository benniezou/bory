package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.springframework.util.AntPathMatcher;

/**
 * BORY-12-0065：/profile 静态资源匿名可读收敛。
 * <p>
 * 匿名 GET 仅允许头像子目录 /profile/avatar/**；上传目录内的业务附件
 * （/profile/upload、/profile/pm-file、/profile/drawing、/profile/import、
 * /profile/download 等）不得再被匿名放行，须走鉴权（anyRequest().authenticated()）。
 * 断言对象是 SecurityConfig.filterChain 实际引用的 ANONYMOUS_STATIC_PATTERNS，
 * 而非复制的字面量，避免测试与配置漂移。
 * </p>
 */
class SecurityConfigProfilePermitTest
{
    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    /** 头像：保持匿名可读（前端 <img> 标签无法携带 token） */
    @Test
    void avatarSubdirStaysAnonymous()
    {
        assertTrue(anonymousGet("/profile/avatar/1/2026/01/01/u.png"));
    }

    /** 泛放行 /profile/** 必须移除，否则整个上传目录可匿名枚举读取 */
    @Test
    void wildcardProfilePermitRemoved()
    {
        assertFalse(Arrays.asList(SecurityConfig.ANONYMOUS_STATIC_PATTERNS).contains("/profile/**"),
                "BORY-12-0065：不得再对 /profile/** 整体 permitAll");
    }

    /** 业务附件目录一律不再匿名可达 */
    @Test
    void businessAttachmentDirsRequireAuthentication()
    {
        assertFalse(anonymousGet("/profile/upload/2026/01/01/contract.pdf"));
        assertFalse(anonymousGet("/profile/pm-file/12/2026/01/01/spec.docx"));
        assertFalse(anonymousGet("/profile/drawing/88/2026/01/01/part.dwg"));
        assertFalse(anonymousGet("/profile/import/tmp.xlsx"));
        assertFalse(anonymousGet("/profile/download/report.zip"));
        // 目录穿越式尝试（../ 规整前后都不应命中）
        assertFalse(anonymousGet("/profile/avatar/../../upload/secret.pdf"));
        // 非头像的 profile 根文件
        assertFalse(anonymousGet("/profile/readme.txt"));
    }

    /** 其它静态资源放行面不因本次收敛被意外改动 */
    @Test
    void otherStaticPermitsUnchanged()
    {
        assertTrue(anonymousGet("/"));
        assertTrue(anonymousGet("/index.html"));
        assertTrue(anonymousGet("/app.js"));
        assertTrue(anonymousGet("/style.css"));
        assertEquals(6, SecurityConfig.ANONYMOUS_STATIC_PATTERNS.length,
                "匿名 GET 静态路径只允许既有 5 项 + 头像子目录，新增需走评审");
    }

    /** 模拟 filterChain 中 HttpMethod.GET + ANONYMOUS_STATIC_PATTERNS 的 permitAll 命中判定。
     *  先按 Servlet 容器语义做路径规整（cleanPath），再匹配，与运行时授权判定一致。 */
    private boolean anonymousGet(String path)
    {
        String normalized = org.springframework.util.StringUtils.cleanPath(path);
        return Arrays.stream(SecurityConfig.ANONYMOUS_STATIC_PATTERNS).anyMatch(p -> MATCHER.match(p, normalized));
    }
}
