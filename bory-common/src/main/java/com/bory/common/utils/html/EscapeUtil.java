package com.bory.common.utils.html;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.bory.common.utils.StringUtils;

/**
 * 转义和反转义工具类
 * 
 * @author bory
 */
public class EscapeUtil
{
    public static final String RE_HTML_MARK = "(<[^<]*?>)|(<[\\s]*?/[^<]*?>)|(<[^<]*?/[\\s]*?>)";

    private static final char[][] TEXT = new char[64][];

    static
    {
        for (int i = 0; i < 64; i++)
        {
            TEXT[i] = new char[] { (char) i };
        }

        // special HTML characters
        TEXT['\''] = "&#039;".toCharArray(); // 单引号
        TEXT['"'] = "&#34;".toCharArray(); // 双引号
        TEXT['&'] = "&#38;".toCharArray(); // &符
        TEXT['<'] = "&#60;".toCharArray(); // 小于号
        TEXT['>'] = "&#62;".toCharArray(); // 大于号
    }

    /**
     * 转义文本中的HTML字符为安全的字符
     * 
     * @param text 被转义的文本
     * @return 转义后的文本
     */
    public static String escape(String text)
    {
        return encode(text);
    }

    /**
     * 还原被转义的HTML特殊字符
     * 
     * @param content 包含转义符的HTML内容
     * @return 转换后的字符串
     */
    public static String unescape(String content)
    {
        return decode(content);
    }

    /**
     * 清除所有HTML标签，但是不删除标签内的内容
     * 
     * @param content 文本
     * @return 清除标签后的文本
     */
    public static String clean(String content)
    {
        return new HTMLFilter().filter(content);
    }

    /**
     * 富文本白名单清洗：保留排版类安全标签（段落、加粗、列表、表格、图片、链接等），
     * 剔除脚本、事件属性与非白名单标签，用于公告、打印模板等合法富文本端点。
     * 与 {@link #clean(String)} 不同，本方法不会把全部 HTML 标签抹掉。
     *
     * @param content 富文本内容
     * @return 白名单清洗后的内容
     */
    public static String cleanRichText(String content)
    {
        return new HTMLFilter(richTextConf()).filter(content);
    }

    /**
     * 构造富文本白名单配置（HTMLFilter 的 Map 构造器要求传入 HashMap）
     */
    private static Map<String, Object> richTextConf()
    {
        HashMap<String, List<String>> allowed = new HashMap<>();

        List<String> none = new ArrayList<>();
        for (String tag : new String[] { "p", "div", "span", "strong", "b", "i", "em", "u", "s", "strike", "sub",
                "sup", "blockquote", "ul", "ol", "li", "h1", "h2", "h3", "h4", "h5", "h6", "table", "thead",
                "tbody", "tfoot", "tr", "td", "th", "code", "pre" })
        {
            List<String> atts = new ArrayList<>();
            atts.add("class");
            allowed.put(tag, atts);
        }
        for (String tag : new String[] { "br", "hr" })
        {
            allowed.put(tag, none);
        }

        List<String> aAtts = new ArrayList<>();
        aAtts.add("href");
        aAtts.add("target");
        aAtts.add("rel");
        allowed.put("a", aAtts);

        List<String> imgAtts = new ArrayList<>();
        imgAtts.add("src");
        imgAtts.add("alt");
        imgAtts.add("width");
        imgAtts.add("height");
        allowed.put("img", imgAtts);

        Map<String, Object> conf = new HashMap<>();
        conf.put("vAllowed", allowed);
        conf.put("vSelfClosingTags", new String[] { "img", "br", "hr" });
        List<String> needClosing = new ArrayList<>(allowed.keySet());
        needClosing.removeAll(List.of("img", "br", "hr"));
        conf.put("vNeedClosingTags", needClosing.toArray(new String[0]));
        conf.put("vDisallowed", new String[] { "script", "style", "iframe", "object", "embed", "form", "link", "meta" });
        conf.put("vAllowedProtocols", new String[] { "http", "https", "mailto" });
        conf.put("vProtocolAtts", new String[] { "src", "href" });
        conf.put("vRemoveBlanks", new String[] { "a", "b", "strong", "i", "em" });
        conf.put("vAllowedEntities", new String[] { "amp", "gt", "lt", "quot" });
        conf.put("stripComment", Boolean.TRUE);
        conf.put("encodeQuotes", Boolean.FALSE);
        conf.put("alwaysMakeTags", Boolean.FALSE);
        return conf;
    }

    /**
     * Escape编码
     * 
     * @param text 被编码的文本
     * @return 编码后的字符
     */
    private static String encode(String text)
    {
        if (StringUtils.isEmpty(text))
        {
            return StringUtils.EMPTY;
        }

        final StringBuilder tmp = new StringBuilder(text.length() * 6);
        char c;
        for (int i = 0; i < text.length(); i++)
        {
            c = text.charAt(i);
            if (c < 256)
            {
                tmp.append("%");
                if (c < 16)
                {
                    tmp.append("0");
                }
                tmp.append(Integer.toString(c, 16));
            }
            else
            {
                tmp.append("%u");
                if (c <= 0xfff)
                {
                    // issue#I49JU8@Gitee
                    tmp.append("0");
                }
                tmp.append(Integer.toString(c, 16));
            }
        }
        return tmp.toString();
    }

    /**
     * Escape解码
     * 
     * @param content 被转义的内容
     * @return 解码后的字符串
     */
    public static String decode(String content)
    {
        if (StringUtils.isEmpty(content))
        {
            return content;
        }

        StringBuilder tmp = new StringBuilder(content.length());
        int lastPos = 0, pos = 0;
        char ch;
        while (lastPos < content.length())
        {
            pos = content.indexOf("%", lastPos);
            if (pos == lastPos)
            {
                if (content.charAt(pos + 1) == 'u')
                {
                    ch = (char) Integer.parseInt(content.substring(pos + 2, pos + 6), 16);
                    tmp.append(ch);
                    lastPos = pos + 6;
                }
                else
                {
                    ch = (char) Integer.parseInt(content.substring(pos + 1, pos + 3), 16);
                    tmp.append(ch);
                    lastPos = pos + 3;
                }
            }
            else
            {
                if (pos == -1)
                {
                    tmp.append(content.substring(lastPos));
                    lastPos = content.length();
                }
                else
                {
                    tmp.append(content.substring(lastPos, pos));
                    lastPos = pos;
                }
            }
        }
        return tmp.toString();
    }
}
