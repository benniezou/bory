package com.bory.system.helper;

import com.bory.common.core.domain.BaseEntity;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.entity.UserInfo;
import com.bory.system.service.IUserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.*;

/**
 * 列表出参辅助：批量把 BaseEntity 的 createBy / updateBy（登录账号）解析为 UserInfo 填充到实体的
 * createUser / updateUser 字段。无 createUser/updateUser setter 的实体静默跳过。
 *
 * @author bory
 */
@Component
public class UserInfoHelper
{
    private static final Logger log = LoggerFactory.getLogger(UserInfoHelper.class);

    @Autowired
    private IUserService userService;

    /**
     * 批量解析列表中的 createBy/updateBy → UserInfo，写入每条实体的 createUser/updateUser。
     */
    public <T extends BaseEntity> void resolve(List<T> list)
    {
        if (list == null || list.isEmpty())
        {
            return;
        }

        // 1. 收集所有非空的 createBy/updateBy 账号
        Set<String> codes = new HashSet<>();
        for (T entity : list)
        {
            if (entity.getCreateBy() != null && !entity.getCreateBy().isEmpty())
            {
                codes.add(entity.getCreateBy());
            }
            if (entity.getUpdateBy() != null && !entity.getUpdateBy().isEmpty())
            {
                codes.add(entity.getUpdateBy());
            }
        }
        if (codes.isEmpty())
        {
            return;
        }

        // 2. 按账号批量查用户（缓存 code → UserInfo）
        Map<String, UserInfo> cache = new HashMap<>(codes.size());
        for (String code : codes)
        {
            User user = userService.selectUserByCode(code);
            if (user != null)
            {
                cache.put(code, new UserInfo(user.getUserId(), user.getUserName(), user.getAvatar()));
            }
        }

        // 3. 反射写入 createUser / updateUser
        for (T entity : list)
        {
            UserInfo createInfo = entity.getCreateBy() != null ? cache.get(entity.getCreateBy()) : null;
            UserInfo updateInfo = entity.getUpdateBy() != null ? cache.get(entity.getUpdateBy()) : null;
            invokeSetter(entity, "setCreateUser", createInfo);
            invokeSetter(entity, "setUpdateUser", updateInfo);
        }
    }

    private void invokeSetter(Object target, String methodName, UserInfo value)
    {
        if (value == null)
        {
            return;
        }
        try
        {
            Method method = target.getClass().getMethod(methodName, UserInfo.class);
            method.invoke(target, value);
        }
        catch (NoSuchMethodException e)
        {
            // 该实体没有 createUser/updateUser 字段，跳过
        }
        catch (Exception e)
        {
            log.warn("UserInfoHelper 设置字段失败：methodName={}, targetType={}",
                    methodName, target.getClass().getName(), e);
        }
    }
}
