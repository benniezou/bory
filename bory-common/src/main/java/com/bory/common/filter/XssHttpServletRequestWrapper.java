package com.bory.common.filter;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import org.apache.commons.io.IOUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.html.EscapeUtil;

/**
 * XSS过滤处理
 * 
 * @author bory
 */
public class XssHttpServletRequestWrapper extends HttpServletRequestWrapper
{
    /**
     * 是否按富文本白名单清洗（true 保留安全排版标签，false 全量去标签）
     */
    private final boolean richText;

    /**
     * @param request
     */
    public XssHttpServletRequestWrapper(HttpServletRequest request)
    {
        this(request, false);
    }

    /**
     * @param request 原始请求
     * @param richText 是否为富文本端点（使用白名单清洗而非全量去标签）
     */
    public XssHttpServletRequestWrapper(HttpServletRequest request, boolean richText)
    {
        super(request);
        this.richText = richText;
    }

    /**
     * 按端点类型选择清洗策略
     */
    private String sanitize(String value)
    {
        return richText ? EscapeUtil.cleanRichText(value) : EscapeUtil.clean(value);
    }

    @Override
    public String[] getParameterValues(String name)
    {
        // multipart 表单字段不清洗，避免破坏文件上传等请求参数
        if (isMultipartRequest())
        {
            return super.getParameterValues(name);
        }
        String[] values = super.getParameterValues(name);
        if (values != null)
        {
            int length = values.length;
            String[] escapesValues = new String[length];
            for (int i = 0; i < length; i++)
            {
                // 防xss攻击和过滤前后空格
                escapesValues[i] = sanitize(values[i]).trim();
            }
            return escapesValues;
        }
        return super.getParameterValues(name);
    }

    @Override
    public ServletInputStream getInputStream() throws IOException
    {
        // 非json类型，直接返回
        if (!isJsonRequest())
        {
            return super.getInputStream();
        }

        // 为空，直接返回
        String json = IOUtils.toString(super.getInputStream(), "utf-8");
        if (StringUtils.isEmpty(json))
        {
            return super.getInputStream();
        }

        // xss过滤
        json = sanitize(json).trim();
        byte[] jsonBytes = json.getBytes("utf-8");
        final ByteArrayInputStream bis = new ByteArrayInputStream(jsonBytes);
        return new ServletInputStream()
        {
            @Override
            public boolean isFinished()
            {
                return true;
            }

            @Override
            public boolean isReady()
            {
                return true;
            }

            @Override
            public int available() throws IOException
            {
                return jsonBytes.length;
            }

            @Override
            public void setReadListener(ReadListener readListener)
            {
            }

            @Override
            public int read() throws IOException
            {
                return bis.read();
            }
        };
    }

    /**
     * 是否是Json请求
     * 
     * @param request
     */
    public boolean isJsonRequest()
    {
        String header = super.getHeader(HttpHeaders.CONTENT_TYPE);
        return StringUtils.startsWithIgnoreCase(header, MediaType.APPLICATION_JSON_VALUE);
    }

    /**
     * 是否是 multipart 请求（文件上传等，请求体与表单字段均不做清洗）
     */
    public boolean isMultipartRequest()
    {
        String header = super.getHeader(HttpHeaders.CONTENT_TYPE);
        return StringUtils.startsWithIgnoreCase(header, MediaType.MULTIPART_FORM_DATA_VALUE);
    }
}