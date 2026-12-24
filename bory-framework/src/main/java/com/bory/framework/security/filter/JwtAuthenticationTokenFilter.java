package com.bory.framework.security.filter;

import java.io.IOException;
import java.util.Set;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import com.bory.common.constant.HttpStatus;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.json.BoryJson;
import com.bory.common.json.BoryJsonCodec;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.ServletUtils;
import com.bory.common.utils.StringUtils;
import com.bory.framework.web.service.TokenService;

/**
 * token过滤器 验证token有效性
 * 
 * @author bory
 */
@Component
public class JwtAuthenticationTokenFilter extends OncePerRequestFilter
{
    /** P4-046：首次登录须改密时仍放行的端点（读取会话、路由、退出、自助改密） */
    private static final Set<String> PWD_CHANGE_ALLOWED_PATHS = Set.of(
            "/getInfo", "/getRouters", "/logout", "/system/user/profile/updatePwd");

    @Autowired
    private TokenService tokenService;

    /** 容器内由 Spring 替换为托管 codec；默认实例保证直接 new 的单测路径可用（fastjson2迁移 B1） */
    @Autowired
    private BoryJsonCodec jsonCodec = BoryJson.codec();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException
    {
        LoginUser loginUser = tokenService.getLoginUser(request);
        if (StringUtils.isNotNull(loginUser) && StringUtils.isNull(SecurityUtils.getAuthentication()))
        {
            tokenService.verifyToken(loginUser);
            if (isPasswordChangeRequired(loginUser) && !isAllowedBeforePasswordChange(request))
            {
                ServletUtils.renderString(response, jsonCodec.toJson(
                        AjaxResult.error(HttpStatus.FORBIDDEN, "首次登录须修改初始密码后方可继续操作")));
                return;
            }
            UsernamePasswordAuthenticationToken authenticationToken = new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities());
            authenticationToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authenticationToken);
        }
        chain.doFilter(request, response);
    }

    private boolean isPasswordChangeRequired(LoginUser loginUser)
    {
        return StringUtils.isNotNull(loginUser.getUser())
                && "1".equals(loginUser.getUser().getPwdChangeRequired());
    }

    private boolean isAllowedBeforePasswordChange(HttpServletRequest request)
    {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (StringUtils.isNotEmpty(contextPath) && uri.startsWith(contextPath))
        {
            uri = uri.substring(contextPath.length());
        }
        return PWD_CHANGE_ALLOWED_PATHS.contains(uri);
    }
}
