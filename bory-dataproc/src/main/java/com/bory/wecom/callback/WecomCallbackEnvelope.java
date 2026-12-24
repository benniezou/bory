package com.bory.wecom.callback;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/**
 * 企业微信回调请求信封解析与被动回复 XML 构造。
 *
 * <p>同时支持两种官方回调格式：
 * <ul>
 *   <li>自建应用 XML：{@code <xml><ToUserName>...</ToUserName><Encrypt><![CDATA[...]]></Encrypt>...</xml>}</li>
 *   <li>JSON（如智能机器人）：{@code {"encrypt": "msg_encrypt"}}</li>
 * </ul>
 *
 * <p>XML 解析显式禁用 DTD、外部实体与 XInclude，杜绝 XXE /  Billion Laughs；
 * 请求体大小上限由调用方在进入本类前强制校验。
 *
 * @author bory
 */
public final class WecomCallbackEnvelope
{
    private static final String ENCRYPT_FIELD = "encrypt";

    private WecomCallbackEnvelope()
    {
    }

    /** 从 XML 或 JSON 回调体中提取密文 Encrypt 字段。 */
    public static String extractEncrypt(String body)
    {
        if (body == null || body.isBlank())
        {
            throw new WecomCallbackException("EMPTY_BODY", "回调请求体为空");
        }
        // 去掉可能的 UTF-8 BOM 与前后空白
        String trimmed = stripBom(body).trim();
        if (trimmed.startsWith("{"))
        {
            return extractJsonEncrypt(trimmed);
        }
        if (trimmed.startsWith("<"))
        {
            return extractXmlEncrypt(trimmed);
        }
        throw new WecomCallbackException("UNSUPPORTED_BODY", "回调请求体格式不支持");
    }

    private static String extractXmlEncrypt(String xml)
    {
        try
        {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new org.xml.sax.helpers.DefaultHandler()
            {
                @Override
                public void fatalError(org.xml.sax.SAXParseException e) throws org.xml.sax.SAXException
                {
                    throw e;
                }
            });
            Document doc = builder.parse(new InputSource(
                    new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8))));
            Element root = doc.getDocumentElement();
            if (root == null)
            {
                throw new WecomCallbackException("BAD_XML", "回调 XML 无根元素");
            }
            NodeList children = root.getChildNodes();
            for (int i = 0; i < children.getLength(); i++)
            {
                Node n = children.item(i);
                if (n.getNodeType() == Node.ELEMENT_NODE && ENCRYPT_FIELD.equalsIgnoreCase(n.getNodeName()))
                {
                    String value = n.getTextContent();
                    if (value == null || value.isBlank())
                    {
                        throw new WecomCallbackException("MISSING_ENCRYPT", "回调 XML 缺少 Encrypt 内容");
                    }
                    return value.trim();
                }
            }
            throw new WecomCallbackException("MISSING_ENCRYPT", "回调 XML 缺少 Encrypt 节点");
        }
        catch (WecomCallbackException e)
        {
            throw e;
        }
        catch (Exception e)
        {
            throw new WecomCallbackException("BAD_XML", "回调 XML 解析失败", e);
        }
    }

    /** 提取 JSON 顶层字符串字段 "encrypt"（大小写不敏感），不构建完整对象树。 */
    private static String extractJsonEncrypt(String json)
    {
        int i = 1;
        int n = json.length();
        while (i < n)
        {
            i = skipWs(json, i);
            if (i >= n)
            {
                break;
            }
            if (json.charAt(i) != '"')
            {
                i++;
                continue;
            }
            int keyStart = i + 1;
            int keyEnd = findClosingQuote(json, keyStart);
            if (keyEnd < 0)
            {
                break;
            }
            String key = unescapeJson(json.substring(keyStart, keyEnd));
            i = skipWs(json, keyEnd + 1);
            if (i < n && json.charAt(i) == ':')
            {
                i = skipWs(json, i + 1);
                if (i < n && json.charAt(i) == '"')
                {
                    int valStart = i + 1;
                    int valEnd = findClosingQuote(json, valStart);
                    if (valEnd < 0)
                    {
                        break;
                    }
                    if (ENCRYPT_FIELD.equalsIgnoreCase(key))
                    {
                        String value = unescapeJson(json.substring(valStart, valEnd));
                        if (value.isBlank())
                        {
                            throw new WecomCallbackException("MISSING_ENCRYPT", "回调 JSON 缺少 encrypt 内容");
                        }
                        return value;
                    }
                    i = valEnd + 1;
                    continue;
                }
                // 非字符串值：跳过直到逗号或右括号
                while (i < n && json.charAt(i) != ',' && json.charAt(i) != '}')
                {
                    i++;
                }
            }
            else
            {
                i = keyEnd + 1;
            }
        }
        throw new WecomCallbackException("MISSING_ENCRYPT", "回调 JSON 缺少 encrypt 字段");
    }

    private static int skipWs(String s, int from)
    {
        int i = from;
        while (i < s.length() && Character.isWhitespace(s.charAt(i)))
        {
            i++;
        }
        return i;
    }

    private static int findClosingQuote(String s, int from)
    {
        for (int i = from; i < s.length(); i++)
        {
            char c = s.charAt(i);
            if (c == '\\')
            {
                i++;
            }
            else if (c == '"')
            {
                return i;
            }
        }
        return -1;
    }

    private static String unescapeJson(String s)
    {
        if (s.indexOf('\\') < 0)
        {
            return s;
        }
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++)
        {
            char c = s.charAt(i);
            if (c != '\\' || i + 1 >= s.length())
            {
                out.append(c);
                continue;
            }
            char next = s.charAt(++i);
            switch (next)
            {
                case '"' -> out.append('"');
                case '\\' -> out.append('\\');
                case '/' -> out.append('/');
                case 'b' -> out.append('\b');
                case 'f' -> out.append('\f');
                case 'n' -> out.append('\n');
                case 'r' -> out.append('\r');
                case 't' -> out.append('\t');
                case 'u' -> {
                    if (i + 4 >= s.length())
                    {
                        throw new WecomCallbackException("BAD_JSON", "非法 Unicode 转义");
                    }
                    try
                    {
                        out.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                    }
                    catch (NumberFormatException e)
                    {
                        throw new WecomCallbackException("BAD_JSON", "非法 Unicode 转义", e);
                    }
                    i += 4;
                }
                default -> throw new WecomCallbackException("BAD_JSON", "非法 JSON 转义");
            }
        }
        return out.toString();
    }

    /** 构造被动回复 XML 包。 */
    public static String passiveReplyXml(String encrypt, String msgSignature, String timestamp, String nonce)
    {
        return "<xml>"
                + "<Encrypt><![CDATA[" + encrypt + "]]></Encrypt>"
                + "<MsgSignature><![CDATA[" + escapeXml(msgSignature) + "]]></MsgSignature>"
                + "<TimeStamp>" + escapeXml(timestamp) + "</TimeStamp>"
                + "<Nonce><![CDATA[" + escapeXml(nonce) + "]]></Nonce>"
                + "</xml>";
    }

    /** XML 文本转义（不含 CDATA 内容，CDATA 内容仅允许 Base64 字符）。 */
    public static String escapeXml(String s)
    {
        if (s == null)
        {
            return "";
        }
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++)
        {
            switch (s.charAt(i))
            {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&apos;");
                default -> out.append(s.charAt(i));
            }
        }
        return out.toString();
    }

    private static String stripBom(String s)
    {
        return s.isEmpty() || s.charAt(0) != '\uFEFF' ? s : s.substring(1);
    }
}
