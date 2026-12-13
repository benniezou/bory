package com.bory.framework.security.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;

import jakarta.servlet.http.HttpServletRequest;

import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.framework.web.service.TokenService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * P4-046：带首次改密标记的登录会话只能访问白名单端点，其余请求由服务端拦截。
 */
class JwtAuthenticationTokenFilterPwdChangeTest
{
    private JwtAuthenticationTokenFilter filter(LoginUser loginUser)
    {
        final LoginUser fixed = loginUser;
        TokenService tokenService = new TokenService()
        {
            @Override
            public LoginUser getLoginUser(HttpServletRequest request)
            {
                return fixed;
            }

            @Override
            public void verifyToken(LoginUser user)
            {
            }
        };
        JwtAuthenticationTokenFilter filter = new JwtAuthenticationTokenFilter();
        ReflectionTestUtils.setField(filter, "tokenService", tokenService);
        return filter;
    }

    private LoginUser loginUser(String pwdChangeRequired)
    {
        SysUser user = new SysUser();
        user.setUserId(5L);
        user.setUserName("newbie");
        user.setPwdChangeRequired(pwdChangeRequired);
        return new LoginUser(5L, 100L, user, Collections.emptySet());
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletResponse doFilter(JwtAuthenticationTokenFilter filter, String uri) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", uri);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        if (chain.getRequest() != null)
        {
            return null;
        }
        return response;
    }

    @Test
    void blocksBusinessEndpointUntilPasswordChanged() throws Exception
    {
        MockHttpServletResponse response = doFilter(filter(loginUser("1")), "/system/user/list");

        assertTrue(response != null, "业务端点必须被拦截");
        assertTrue(response.getContentAsString().contains("首次登录须修改初始密码"));
        assertTrue(response.getContentAsString().contains("403"));
    }

    @Test
    void allowsWhitelistedEndpoints() throws Exception
    {
        JwtAuthenticationTokenFilter filter = filter(loginUser("1"));
        for (String uri : new String[] { "/getInfo", "/getRouters", "/logout", "/system/user/profile/updatePwd" })
        {
            assertNull(doFilter(filter, uri), uri + " 应放行");
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void normalUserIsNotBlocked() throws Exception
    {
        assertNull(doFilter(filter(loginUser("0")), "/system/user/list"));
    }

    @Test
    void unauthenticatedRequestPassesThrough() throws Exception
    {
        assertNull(doFilter(filter(null), "/system/user/list"));
    }
}
