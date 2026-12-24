package com.bory.common.utils;

import java.security.SecureRandom;

/**
 * 一次性随机初始密码生成器（P4-046）
 * <p>
 * 用于用户导入等“管理员代设初始密码”场景：生成结果保证通过 {@link PasswordPolicy}
 * （长度 12、四类字符各至少一个、不在弱口令黑名单内），首次登录由服务端强制改密。
 * </p>
 *
 * @author bory
 */
public final class PasswordGenerator
{
    /** 生成长度 */
    public static final int LENGTH = 12;

    private static final SecureRandom RANDOM = new SecureRandom();

    /** 去掉易混淆字符（I/O/l/0/1） */
    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";

    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";

    private static final String DIGIT = "23456789";

    private static final String SYMBOL = "@#$%&*!?";

    private PasswordGenerator()
    {
    }

    /**
     * 生成一次性随机初始密码
     *
     * @return 满足密码策略的明文密码
     */
    public static String generate()
    {
        String all = UPPER + LOWER + DIGIT + SYMBOL;
        char[] chars = new char[LENGTH];
        chars[0] = pick(UPPER);
        chars[1] = pick(LOWER);
        chars[2] = pick(DIGIT);
        chars[3] = pick(SYMBOL);
        for (int i = 4; i < LENGTH; i++)
        {
            chars[i] = pick(all);
        }
        for (int i = chars.length - 1; i > 0; i--)
        {
            int j = RANDOM.nextInt(i + 1);
            char tmp = chars[i];
            chars[i] = chars[j];
            chars[j] = tmp;
        }
        return new String(chars);
    }

    private static char pick(String pool)
    {
        return pool.charAt(RANDOM.nextInt(pool.length()));
    }
}
