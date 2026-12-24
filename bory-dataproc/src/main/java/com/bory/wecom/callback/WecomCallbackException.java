package com.bory.wecom.callback;

/**
 * 回调验签/解密失败异常。
 *
 * <p>对外只映射为稳定的 HTTP 拒绝码，异常消息不回传密文、明文、密钥或内部路径。
 *
 * @author bory
 */
public class WecomCallbackException extends RuntimeException
{
    private final String code;

    public WecomCallbackException(String code, String message)
    {
        super(message);
        this.code = code;
    }

    public WecomCallbackException(String code, String message, Throwable cause)
    {
        super(message, cause);
        this.code = code;
    }

    public String code()
    {
        return code;
    }
}
