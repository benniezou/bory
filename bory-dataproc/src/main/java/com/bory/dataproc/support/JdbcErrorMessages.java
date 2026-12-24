package com.bory.dataproc.support;

import java.util.Locale;

/**
 * JDBC 连接异常的可读化：把驱动/协议层错误翻译成页面能直接展示的处置建议。
 *
 * <p>典型场景是 SQL Server 只开 TLS 1.0/1.1：mssql-jdbc 13.x 的客户端偏好只有
 * TLS1.2/1.3，握手阶段直接失败，原始异常是一长串英文加 ClientConnectionId，
 * 用户在「测试连接」里看不出该改哪里。连接串里的 encrypt/trustServerCertificate
 * 只影响证书校验，不改变协议版本，解决不了这个问题。</p>
 */
public final class JdbcErrorMessages
{
    private JdbcErrorMessages()
    {
    }

    /**
     * 连接失败的可展示文案：TLS 协议不匹配时给出明确处置建议，其余错误保持驱动原话。
     */
    public static String connectionMessage(Throwable e)
    {
        if (e == null)
        {
            return "未知错误";
        }
        if (isOldTlsProtocol(e))
        {
            return "不支持相应的加密协议：目标数据库仅提供 TLS 1.0/1.1，当前 JDBC 驱动要求 TLS 1.2 及以上，"
                    + "无法建立加密连接。请在数据库服务端启用 TLS 1.2 后重试；"
                    + "连接串中的 encrypt/trustServerCertificate 参数无法绕过协议版本限制。";
        }
        return firstMessage(e);
    }

    /**
     * 是否为「服务端 TLS 版本过低」这一类错误。
     * 驱动报错形如：The server selected protocol version TLS10 is not accepted by client
     * preferences [TLS13, TLS12]，错误里通常同时带 protocol_version / SSL 字样。
     */
    static boolean isOldTlsProtocol(Throwable e)
    {
        String text = messageChain(e).toLowerCase(Locale.ROOT);
        if (text.contains("protocol_version"))
        {
            return true;
        }
        boolean oldVersion = text.contains("tls10") || text.contains("tls11")
                || text.contains("tlsv1.0") || text.contains("tlsv1.1")
                || text.contains("tls1.0") || text.contains("tls1.1")
                || text.contains("tls 1.0") || text.contains("tls 1.1");
        return oldVersion && (text.contains("ssl") || text.contains("secure connection") || text.contains("tls"));
    }

    /** 收集异常链上的文本，只看最外层会漏掉驱动包在 cause 里的握手原因 */
    private static String messageChain(Throwable e)
    {
        StringBuilder sb = new StringBuilder();
        Throwable cur = e;
        for (int depth = 0; cur != null && depth < 10; depth++)
        {
            if (cur.getMessage() != null)
            {
                sb.append(cur.getMessage()).append('\n');
            }
            if (cur.getCause() == cur)
            {
                break;
            }
            cur = cur.getCause();
        }
        return sb.toString();
    }

    /** 非协议类错误沿用驱动原话；message 为空时回退到 cause，避免前端显示 null */
    private static String firstMessage(Throwable e)
    {
        Throwable cur = e;
        for (int depth = 0; cur != null && depth < 10; depth++)
        {
            String msg = cur.getMessage();
            if (msg != null && !msg.trim().isEmpty())
            {
                return msg;
            }
            if (cur.getCause() == cur)
            {
                break;
            }
            cur = cur.getCause();
        }
        return e.getClass().getSimpleName();
    }
}