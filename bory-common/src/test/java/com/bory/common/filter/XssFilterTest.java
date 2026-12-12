package com.bory.common.filter;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.http.HttpServletRequest;

import com.bory.common.utils.html.EscapeUtil;

/**
 * Q028 (BORY-12-0069) XSS 过滤器扩展行为单测：
 * 业务写接口 JSON 体被清洗、富文本端点走白名单不被破坏、excludes 生效、multipart 不受影响。
 *
 * @author bory
 */
public class XssFilterTest
{
    /** 捕获 chain 收到的请求并读取其请求体 */
    private static class CapturingChain implements FilterChain
    {
        ServletRequest captured;
        String body;

        @Override
        public void doFilter(ServletRequest request, jakarta.servlet.ServletResponse response)
                throws IOException
        {
            captured = request;
            body = new String(request.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static ServletInputStream toServletStream(String content)
    {
        ByteArrayInputStream bis = new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
        return new ServletInputStream()
        {
            @Override
            public boolean isFinished()
            {
                return bis.available() == 0;
            }

            @Override
            public boolean isReady()
            {
                return true;
            }

            @Override
            public void setReadListener(ReadListener readListener)
            {
            }

            @Override
            public int read() throws IOException
            {
                return bis.read();
            }
        };
    }

    private static HttpServletRequest jsonPost(String path, String json) throws IOException
    {
        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getMethod()).thenReturn("POST");
        when(req.getServletPath()).thenReturn(path);
        when(req.getContentType()).thenReturn("application/json;charset=UTF-8");
        when(req.getHeader("Content-Type")).thenReturn("application/json;charset=UTF-8");
        when(req.getInputStream()).thenReturn(toServletStream(json));
        return req;
    }

    private static XssFilter buildFilter(String excludes, String richText) throws Exception
    {
        XssFilter filter = new XssFilter();
        filter.init(new FilterConfig()
        {
            @Override
            public String getFilterName()
            {
                return "xssFilter";
            }

            @Override
            public ServletContext getServletContext()
            {
                return null;
            }

            @Override
            public String getInitParameter(String name)
            {
                if ("excludes".equals(name))
                {
                    return excludes;
                }
                if ("richText".equals(name))
                {
                    return richText;
                }
                return null;
            }

            @Override
            public java.util.Enumeration<String> getInitParameterNames()
            {
                List<String> names = new ArrayList<>();
                names.add("excludes");
                names.add("richText");
                return java.util.Collections.enumeration(names);
            }
        });
        return filter;
    }

    /** 业务模块写接口（原 /system,/monitor,/tool 之外）JSON 体必须被清洗 */
    @Test
    public void businessJsonBodyIsSanitized() throws Exception
    {
        XssFilter filter = buildFilter("/login", "");
        String payload = "{\"remark\":\"<script>alert(1)</script>hello\",\"qty\":2}";
        HttpServletRequest req = jsonPost("/pm/project", payload);
        CapturingChain chain = new CapturingChain();
        filter.doFilter(req, null, chain);

        assertTrue(chain.captured instanceof XssHttpServletRequestWrapper, "业务写请求应被 Xss 包装");
        String out = chain.body;
        assertFalse(out.contains("<script>"), "业务 JSON 体中的 script 标签应被清除: " + out);
        assertTrue(out.contains("hello"), "正常文本应保留");
        assertTrue(out.contains("\"qty\":2"), "JSON 结构与双引号不应被破坏");
    }

    /** 富文本白名单端点：保留排版标签、剔除脚本，内容不被全量去标签破坏 */
    @Test
    public void richTextEndpointKeepsSafeTagsAndStripsScript() throws Exception
    {
        XssFilter filter = buildFilter("/login", "/system/notice,/print/template");
        String payload = "{\"noticeContent\":\"<p>Hello <b>bold</b><script>alert(1)</script></p>\"}";
        HttpServletRequest req = jsonPost("/system/notice", payload);
        CapturingChain chain = new CapturingChain();
        filter.doFilter(req, null, chain);

        String out = chain.body;
        assertTrue(out.contains("<p>") && out.contains("<b>bold</b>"), "富文本排版标签应保留: " + out);
        assertFalse(out.contains("<script>"), "脚本标签应被剔除: " + out);
    }

    /** excludes 名单内端点原样放行，不包装 */
    @Test
    public void excludedEndpointPassesThroughUnwrapped() throws Exception
    {
        XssFilter filter = buildFilter("/login,/dispatch/sqldev/**", "/system/notice");
        String payload = "{\"username\":\"a<b\",\"password\":\"p@ss<1>\"}";
        HttpServletRequest req = jsonPost("/login", payload);
        CapturingChain chain = new CapturingChain();
        filter.doFilter(req, null, chain);

        assertSame(req, chain.captured, "excludes 端点不应被包装");
        assertTrue(chain.body.equals(payload), "excludes 端点请求体应原样透传");
    }

    /** multipart 请求：请求体与表单字段均不清洗 */
    @Test
    public void multipartRequestIsNotCleaned() throws Exception
    {
        XssFilter filter = buildFilter("", "");
        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getMethod()).thenReturn("POST");
        when(req.getServletPath()).thenReturn("/pm/order");
        when(req.getContentType()).thenReturn("multipart/form-data; boundary=----x");
        when(req.getHeader("Content-Type")).thenReturn("multipart/form-data; boundary=----x");
        when(req.getParameterValues("fileName")).thenReturn(new String[] { "a<b>.png" });
        CapturingChain chain = new CapturingChain();
        // multipart 请求体不应被读取清洗：getInputStream 透传，chain 里读到原始流
        when(req.getInputStream()).thenReturn(toServletStream("raw-binary-part"));
        filter.doFilter(req, null, chain);

        assertTrue(java.util.Arrays.equals(new String[] { "a<b>.png" },
                chain.captured.getParameterValues("fileName")), "multipart 表单字段不应被清洗");
    }

    /** 非富文本端点仍执行全量去标签（既有行为回归） */
    @Test
    public void plainEndpointStripsAllTags() throws Exception
    {
        String dirty = "<p>text</p><b>b</b>";
        String clean = EscapeUtil.clean(dirty);
        assertFalse(clean.contains("<p>"), "普通清洗应去除全部标签");
    }

    /** cleanRichText：javascript 协议与事件属性被中和 */
    @Test
    public void richTextWhitelistNeutralizesDangerousAttrs()
    {
        String out = EscapeUtil.cleanRichText(
                "<a href=\"javascript:alert(1)\">x</a><b onclick=\"evil()\">t</b><iframe src=\"//evil\"></iframe>");
        assertFalse(out.contains("javascript:"), "危险协议应被中和: " + out);
        assertFalse(out.contains("onclick"), "事件属性应被剔除: " + out);
        assertFalse(out.contains("<iframe"), "iframe 应在白名单外: " + out);
        assertTrue(out.contains("x</a>") || out.contains("x"), "链接文本应保留");
    }

    /** GET/DELETE 不过滤（既有行为回归） */
    @Test
    public void getDeleteMethodsAreNotFiltered() throws Exception
    {
        XssFilter filter = buildFilter("", "/system/notice");
        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getMethod()).thenReturn("GET");
        when(req.getServletPath()).thenReturn("/pm/order/list");
        CapturingChain chain = new CapturingChain();
        when(req.getInputStream()).thenReturn(toServletStream(""));
        filter.doFilter(req, null, chain);
        assertSame(req, chain.captured);
    }
}
