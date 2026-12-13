package com.bory.framework.web.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.bory.common.constant.CacheConstants;
import com.bory.common.constant.Constants;
import com.bory.common.constant.UserConstants;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.RegisterBody;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.exception.ServiceException;
import com.bory.common.exception.user.CaptchaException;
import com.bory.common.exception.user.CaptchaExpireException;
import com.bory.common.utils.DateUtils;
import com.bory.common.utils.MessageUtils;
import com.bory.common.utils.PasswordPolicy;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.framework.manager.AsyncManager;
import com.bory.framework.manager.factory.AsyncFactory;
import com.bory.system.service.ISysConfigService;
import com.bory.system.service.ISysUserService;

/**
 * 注册校验方法
 * 
 * @author bory
 */
@Component
public class SysRegisterService
{
    @Autowired
    private ISysUserService userService;

    @Autowired
    private ISysConfigService configService;

    @Autowired
    private RedisCache redisCache;

    /**
     * 注册
     */
    public String register(RegisterBody registerBody)
    {
        String msg = "", username = registerBody.getUsername(), password = registerBody.getPassword();
        String passwordError = PasswordPolicy.check(password, configService.selectPasswordComplexityEnabled());
        SysUser sysUser = new SysUser();
        sysUser.setUserName(username);

        // 验证码开关
        boolean captchaEnabled = configService.selectCaptchaEnabled();
        if (captchaEnabled)
        {
            validateCaptcha(username, registerBody.getCode(), registerBody.getUuid());
        }

        if (StringUtils.isEmpty(username))
        {
            msg = "用户名不能为空";
        }
        else if (StringUtils.isEmpty(password))
        {
            msg = "用户密码不能为空";
        }
        else if (passwordError != null)
        {
            msg = passwordError;
        }
        else if (username.length() < UserConstants.USERNAME_MIN_LENGTH
                || username.length() > UserConstants.USERNAME_MAX_LENGTH)
        {
            msg = "账户长度必须在2到20个字符之间";
        }
        else if (!userService.checkUserNameUnique(sysUser))
        {
            throw new ServiceException("注册账号已存在，请更换后重试", 409);
        }
        else
        {
            sysUser.setCnName(username);
            sysUser.setPwdUpdateDate(DateUtils.getNowDate());
            sysUser.setPassword(SecurityUtils.encryptPassword(password));
            boolean regFlag = userService.registerUser(sysUser);
            if (!regFlag)
            {
                msg = "注册失败,请联系系统管理人员";
            }
            else
            {
                // 记录初始密码散列，供后续改密的历史比对使用（BORY-12-0070；历史校验关闭时空操作）
                userService.recordPasswordHistory(sysUser.getUserId(), sysUser.getPassword());
                AsyncManager.me().execute(AsyncFactory.recordLogininfor(username, Constants.REGISTER, MessageUtils.message("user.register.success")));
            }
        }
        return msg;
    }

    /**
     * 校验验证码
     * 
     * @param username 用户名
     * @param code 验证码
     * @param uuid 唯一标识
     * @return 结果
     */
    public void validateCaptcha(String username, String code, String uuid)
    {
        String verifyKey = CacheConstants.CAPTCHA_CODE_KEY + StringUtils.nvl(uuid, "");
        String captcha = redisCache.getCacheObject(verifyKey);
        redisCache.deleteObject(verifyKey);
        if (captcha == null)
        {
            throw new CaptchaExpireException();
        }
        if (!code.equalsIgnoreCase(captcha))
        {
            throw new CaptchaException();
        }
    }
}
