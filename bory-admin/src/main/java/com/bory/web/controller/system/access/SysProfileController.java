package com.bory.web.controller.system.access;

import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import com.bory.common.annotation.Log;
import com.bory.common.config.BoryConfig;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.enums.BusinessType;
import com.bory.common.utils.DateUtils;
import com.bory.common.utils.PasswordPolicy;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.file.FileUploadUtils;
import com.bory.common.utils.file.FileUtils;
import com.bory.common.utils.file.MimeTypeUtils;
import com.bory.framework.web.service.TokenService;
import com.bory.system.service.ISysConfigService;
import com.bory.system.service.ISysUserService;

/**
 * 个人信息 业务处理
 * 
 * @author bory
 */
@RestController
@RequestMapping("/system/user/profile")
public class SysProfileController extends BaseController
{
    /** 与 SysUser.@Email 语义对齐：部分更新路径不触发 bean 校验，格式在此兜底 */
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    /** 手机号码仅允许数字 */
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\d+$");

    @Autowired
    private ISysUserService userService;

    @Autowired
    private ISysConfigService configService;

    @Autowired
    private TokenService tokenService;

    /**
     * 个人信息
     */
    @GetMapping
    public AjaxResult profile()
    {
        LoginUser loginUser = getLoginUser();
        SysUser user = loginUser.getUser();
        AjaxResult ajax = AjaxResult.success(user);
        ajax.put("roleGroup", userService.selectUserRoleGroup(loginUser.getUsername()));
        ajax.put("postGroup", userService.selectUserPostGroup(loginUser.getUsername()));
        return ajax;
    }

    /**
     * 修改用户
     */
    @Log(title = "个人信息", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult updateProfile(@RequestBody SysUser user)
    {
        String formatError = validateProfileFormat(user);
        if (formatError != null)
        {
            return error(formatError);
        }
        LoginUser loginUser = getLoginUser();
        SysUser currentUser = loginUser.getUser();
        currentUser.setCnName(user.getCnName());
        currentUser.setEmail(user.getEmail());
        currentUser.setPhoneNumber(user.getPhoneNumber());
        currentUser.setSex(user.getSex());
        if (StringUtils.isNotEmpty(user.getPhoneNumber()) && !userService.checkPhoneUnique(currentUser))
        {
            return error("修改用户'" + loginUser.getUsername() + "'失败，手机号码已存在");
        }
        if (StringUtils.isNotEmpty(user.getEmail()) && !userService.checkEmailUnique(currentUser))
        {
            return error("修改用户'" + loginUser.getUsername() + "'失败，邮箱账号已存在");
        }
        if (userService.updateUserProfile(currentUser) > 0)
        {
            // 更新缓存用户信息
            tokenService.setLoginUser(loginUser);
            return success();
        }
        return error("修改个人信息异常，请联系管理员");
    }

    /** 部分更新语义下 @Valid 不适用（P4-027），非空字段的格式与长度在此校验；null/空串保持原语义 */
    private String validateProfileFormat(SysUser user)
    {
        String cnName = user.getCnName();
        if (StringUtils.isNotEmpty(cnName) && cnName.length() > 30)
        {
            return "中文名称长度不能超过30个字符";
        }
        String email = user.getEmail();
        if (StringUtils.isNotEmpty(email))
        {
            if (email.length() > 50)
            {
                return "邮箱长度不能超过50个字符";
            }
            if (!EMAIL_PATTERN.matcher(email).matches())
            {
                return "邮箱格式不正确";
            }
        }
        String phoneNumber = user.getPhoneNumber();
        if (StringUtils.isNotEmpty(phoneNumber))
        {
            if (phoneNumber.length() > 11)
            {
                return "手机号码长度不能超过11个字符";
            }
            if (!PHONE_PATTERN.matcher(phoneNumber).matches())
            {
                return "手机号码只能包含数字";
            }
        }
        return null;
    }

    /**
     * 重置密码
     */
    @Log(title = "个人信息", businessType = BusinessType.UPDATE)
    @PutMapping("/updatePwd")
    public AjaxResult updatePwd(@RequestBody Map<String, String> params)
    {
        String oldPassword = params.get("oldPassword");
        String newPassword = params.get("newPassword");
        LoginUser loginUser = getLoginUser();
        Long userId = loginUser.getUserId();
        SysUser user = userService.selectUserById(userId);
        String password = user.getPassword();
        if (!SecurityUtils.matchesPassword(oldPassword, password))
        {
            return error("修改密码失败，旧密码错误");
        }
        if (SecurityUtils.matchesPassword(newPassword, password))
        {
            return error("新密码不能与旧密码相同");
        }
        String policyError = PasswordPolicy.check(newPassword, configService.selectPasswordComplexityEnabled());
        if (policyError != null)
        {
            return error(policyError);
        }
        // 历史 N 次重复校验须在吊销会话之前（BORY-12-0070）
        String historyError = userService.checkPasswordHistory(userId, newPassword);
        if (historyError != null)
        {
            return error(historyError);
        }
        newPassword = SecurityUtils.encryptPassword(newPassword);
        tokenService.delLoginUserByUserId(userId, loginUser.getToken());
        if (userService.resetUserPwd(userId, newPassword) > 0)
        {
            // 记录历史密码散列，供后续改密比对（历史校验关闭时空操作）
            userService.recordPasswordHistory(userId, newPassword);
            // 更新缓存用户的密码最后更新时间，并清除首次改密标记（P4-046）
            loginUser.getUser().setPwdUpdateDate(DateUtils.getNowDate());
            loginUser.getUser().setPwdChangeRequired("0");
            tokenService.setLoginUser(loginUser);
            return success();
        }
        return error("修改密码异常，请联系管理员");
    }

    /**
     * 头像上传
     */
    @Log(title = "用户头像", businessType = BusinessType.UPDATE)
    @PostMapping("/avatar")
    public AjaxResult avatar(@RequestParam("avatarfile") MultipartFile file) throws Exception
    {
        if (!file.isEmpty())
        {
            LoginUser loginUser = getLoginUser();
            String avatar = FileUploadUtils.upload(BoryConfig.getAvatarPath(), file, MimeTypeUtils.IMAGE_EXTENSION, true);
            if (userService.updateUserAvatar(loginUser.getUserId(), avatar))
            {
                String oldAvatar = loginUser.getUser().getAvatar();
                if (StringUtils.isNotEmpty(oldAvatar) && FileUtils.checkAllowDownload(oldAvatar))
                {
                    FileUtils.deleteFile(BoryConfig.getProfile() + FileUtils.stripPrefix(oldAvatar));
                }
                AjaxResult ajax = AjaxResult.success();
                ajax.put("imgUrl", avatar);
                // 更新缓存用户头像
                loginUser.getUser().setAvatar(avatar);
                tokenService.setLoginUser(loginUser);
                return ajax;
            }
        }
        return error("上传图片异常，请联系管理员");
    }
}
