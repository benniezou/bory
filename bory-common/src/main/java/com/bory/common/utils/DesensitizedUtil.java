package com.bory.common.utils;

/**
 * 脱敏工具类
 *
 * @author bory
 */
public class DesensitizedUtil
{
    /**
     * 密码的全部字符都用*代替，比如：******
     *
     * @param password 密码
     * @return 脱敏后的密码
     */
    public static String password(String password)
    {
        if (StringUtils.isBlank(password))
        {
            return StringUtils.EMPTY;
        }
        return StringUtils.repeat('*', password.length());
    }

    /**
     * 电话号码脱敏：11 位手机号保留前3后4，其余固定电话形态只保留末4位
     *
     * @param telephone 电话号码
     * @return 脱敏后的电话号码
     */
    public static String telephone(String telephone)
    {
        if (StringUtils.isBlank(telephone))
        {
            return StringUtils.EMPTY;
        }
        String value = telephone.trim();
        if (value.matches("\\d{11}"))
        {
            return value.replaceAll("(\\d{3})\\d{4}(\\d{4})", "$1****$2");
        }
        if (value.length() <= 4)
        {
            return StringUtils.repeat('*', value.length());
        }
        return StringUtils.repeat('*', value.length() - 4) + value.substring(value.length() - 4);
    }

    /**
     * 纳税人识别号脱敏：确定性地保留前后少量字符，中间使用星号替代
     *
     * @param taxpayerNo 纳税人识别号
     * @return 脱敏后的纳税人识别号
     */
    public static String taxpayerNo(String taxpayerNo)
    {
        return maskMiddleIdentifier(taxpayerNo);
    }

    /**
     * 注册号脱敏：确定性地保留前后少量字符，中间使用星号替代
     *
     * @param registrationNo 注册号
     * @return 脱敏后的注册号
     */
    public static String registrationNo(String registrationNo)
    {
        return maskMiddleIdentifier(registrationNo);
    }

    /**
     * 标识号按长度分级保留前后少量字符，其余使用星号替代；空串返回空串，短串全掩码
     */
    private static String maskMiddleIdentifier(String identifier)
    {
        if (StringUtils.isBlank(identifier))
        {
            return StringUtils.EMPTY;
        }
        String value = identifier.trim();
        int length = value.length();
        if (length <= 4)
        {
            return StringUtils.repeat('*', length);
        }
        int keep = length <= 8 ? 1 : (length <= 12 ? 2 : 4);
        return StringUtils.hide(value, keep, length - keep);
    }

    /**
     * 车牌中间用*代替，如果是错误的车牌，不处理
     *
     * @param carLicense 完整的车牌号
     * @return 脱敏后的车牌
     */
    public static String carLicense(String carLicense)
    {
        if (StringUtils.isBlank(carLicense))
        {
            return StringUtils.EMPTY;
        }
        // 普通车牌
        if (carLicense.length() == 7)
        {
            carLicense = StringUtils.hide(carLicense, 3, 6);
        }
        else if (carLicense.length() == 8)
        {
            // 新能源车牌
            carLicense = StringUtils.hide(carLicense, 3, 7);
        }
        return carLicense;
    }
}
