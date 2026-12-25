package com.bory.common.utils;

/**
 * 密码强度策略（BORY-12-0070）
 * <p>
 * 仅约束“设置/重置新密码”的入口（注册、新增用户、管理员重置、自助改密）。
 * 登录侧的长度校验下限保持 {@code UserConstants} 的更低口径（5 位），避免历史短密码账号被直接锁死；
 * 上限与 {@link #MAX_LENGTH} 对齐，避免设置侧允许的口令在登录前置校验被拒。
 * </p>
 *
 * @author bory
 */
public final class PasswordPolicy
{
    /** 最短长度 */
    public static final int MIN_LENGTH = 8;

    /** 最长长度（BCrypt 72 字节上限内） */
    public static final int MAX_LENGTH = 32;

    /** 常见弱口令（小写比对） */
    private static final String[] WEAK_PASSWORDS = {
            "12345678", "123456789", "1234567890", "password", "password1",
            "passw0rd", "admin123", "admin@123", "qwerty123", "abc12345",
            "11111111", "88888888", "a1234567", "1qaz2wsx"
    };

    private PasswordPolicy()
    {
    }

    /**
     * 校验密码强度（默认要求复杂度：弱口令黑名单 + 至少两类字符）
     *
     * @param password 明文密码
     * @return null 表示通过；否则返回可直接展示给用户的失败原因
     */
    public static String check(String password)
    {
        return check(password, true);
    }

    /**
     * 校验密码强度
     * <p>
     * 复杂度开关（BORY-12-0070）：{@code requireComplexity} 来自参数配置
     * {@code sys.account.passwordComplexity}，关闭时仅校验非空与长度；
     * 长度下限 8 始终强制，不随开关回落。
     * </p>
     *
     * @param password          明文密码
     * @param requireComplexity 是否要求复杂度
     * @return null 表示通过；否则返回可直接展示给用户的失败原因
     */
    public static String check(String password, boolean requireComplexity)
    {
        if (StringUtils.isEmpty(password))
        {
            return "密码不能为空";
        }
        if (password.length() < MIN_LENGTH || password.length() > MAX_LENGTH)
        {
            return "密码长度须为" + MIN_LENGTH + "-" + MAX_LENGTH + "位";
        }
        if (!requireComplexity)
        {
            return null;
        }
        String lower = password.toLowerCase();
        for (String weak : WEAK_PASSWORDS)
        {
            if (weak.equals(lower))
            {
                return "密码过于简单，请更换更复杂的密码";
            }
        }
        int classes = 0;
        if (password.chars().anyMatch(Character::isUpperCase))
        {
            classes++;
        }
        if (password.chars().anyMatch(Character::isLowerCase))
        {
            classes++;
        }
        if (password.chars().anyMatch(Character::isDigit))
        {
            classes++;
        }
        if (password.chars().anyMatch(c -> !Character.isLetterOrDigit(c)))
        {
            classes++;
        }
        if (classes < 2)
        {
            return "密码须至少包含大写字母、小写字母、数字、特殊字符中的两类";
        }
        return null;
    }
}
