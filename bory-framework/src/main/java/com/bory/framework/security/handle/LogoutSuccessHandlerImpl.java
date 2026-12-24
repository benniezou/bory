package com.bory.framework.security.handle;

import java.io.IOException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import com.bory.common.constant.Constants;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.json.BoryJson;
import com.bory.common.json.BoryJsonCodec;
import com.bory.common.utils.MessageUtils;
import com.bory.common.utils.ServletUtils;
import com.bory.common.utils.StringUtils;
import com.bory.framework.manager.AsyncManager;
import com.bory.framework.manager.factory.AsyncFactory;
import com.bory.framework.web.service.TokenService;

/**
 * 自定义退出处理类 返回成功
 * 
 * @author bory
 */
@Configuration
public class LogoutSuccessHandlerImpl implements LogoutSuccessHandler
{
    @Autowired
    private TokenService tokenService;

    /** 容器内由 Spring 替换为托管 codec；默认实例保证直接 new 的单测路径可用（fastjson2迁移 B1） */
    @Autowired
    private BoryJsonCodec jsonCodec = BoryJson.codec();

    /**
     * 退出处理
     * 
     * @return
     */
    @Override
    public void onLogoutSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException, ServletException
    {
        LoginUser loginUser = tokenService.getLoginUser(request);
        if (StringUtils.isNotNull(loginUser))
        {
            String userName = loginUser.getUsername();
            // 删除用户缓存记录
            tokenService.delLoginUser(loginUser.getToken());
            // 记录用户退出日志
            AsyncManager.me().execute(AsyncFactory.recordLogininfor(userName, Constants.LOGOUT, MessageUtils.message("user.logout.success")));
        }
        ServletUtils.renderString(response, jsonCodec.toJson(AjaxResult.success(MessageUtils.message("user.logout.success"))));
    }
}
