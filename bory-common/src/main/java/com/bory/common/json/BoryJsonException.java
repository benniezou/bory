package com.bory.common.json;

/**
 * BORY 统一 JSON 异常。
 *
 * <p>异常信息只包含操作、目标类型和出错位置，不包含输入的 JSON 原文；
 * 原始异常作为 cause 保留。</p>
 *
 * @author bory
 */
public class BoryJsonException extends RuntimeException
{
    private static final long serialVersionUID = 1L;

    /**
     * 构造异常。
     *
     * @param action 操作：serialize、deserialize、convert
     * @param targetType 目标类型，可为 null
     * @param path 出错位置，可为 null
     * @param cause 原始异常
     */
    public BoryJsonException(String action, Class<?> targetType, String path, Throwable cause)
    {
        super(buildSafeMessage(action, targetType, path, cause), cause);
    }

    private static String buildSafeMessage(String action, Class<?> targetType, String path, Throwable cause)
    {
        return "JSON " + action + " 失败: 目标类型="
                + (targetType == null ? "未指定" : targetType.getName())
                + ", 位置=" + (path == null ? "未提供" : path)
                + ", 原因类型=" + (cause == null ? "无" : cause.getClass().getSimpleName());
    }
}
