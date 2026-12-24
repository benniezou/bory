package com.bory.wecom.callback;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.xml.XMLConstants;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

/**
 * 回调业务的默认消费实现：把解密后的明文转成 {@link WecomCallbackEvent} 发布出去。
 *
 * <p>补齐 {@link WecomCallbackListener} 此前「SPI 已有但零实现」的缺口：不实现的话，
 * 验签与解密全部通过后明文直接被丢弃，只剩 {@code default-reply}。
 * 本实现<b>永远返回 null</b>，不抢占被动回复；业务侧可另加更高优先级的 listener
 * 返回明文 XML，或订阅 {@link WecomCallbackEvent} 做异步处理。
 *
 * <p>XML 解析沿用 {@link WecomCallbackEnvelope} 的 XXE 防护口径（禁 DTD、禁外部实体、
 * 禁 XInclude），解析失败也发布一个 {@code unknown} 事件而不是抛异常 —— 监听器抛异常
 * 只会让 handler 记 error 后回默认响应，反而丢掉这条已验签的消息。
 *
 * @author bory
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
@ConditionalOnProperty(prefix = "bory.wecom.callback", name = "enabled", havingValue = "true")
public class WecomCallbackEventPublishingListener implements WecomCallbackListener
{
    private static final Logger log = LoggerFactory.getLogger(WecomCallbackEventPublishingListener.class);

    private static final String UNKNOWN = "unknown";

    private final ApplicationEventPublisher publisher;

    @Autowired
    public WecomCallbackEventPublishingListener(ApplicationEventPublisher publisher)
    {
        this.publisher = publisher;
    }

    @Override
    public String onMessage(String plainXml, String timestamp, String nonce)
    {
        Map<String, String> fields = parse(plainXml);
        publisher.publishEvent(new WecomCallbackEvent(
                fields.getOrDefault("msgtype", UNKNOWN),
                fields.get("event"),
                fields.get("fromusername"),
                fields.get("agentid"),
                plainXml, timestamp, nonce));
        log.info("企业微信回调事件已发布: msgType={} hasEvent={}",
                fields.getOrDefault("msgtype", UNKNOWN), fields.containsKey("event"));
        return null;
    }

    /** 只取一层子节点文本，键统一小写，避免官方不同版本的大小写差异 */
    private static Map<String, String> parse(String plainXml)
    {
        Map<String, String> out = new LinkedHashMap<>();
        if (plainXml == null || plainXml.isBlank() || !plainXml.trim().startsWith("<"))
        {
            return out;
        }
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
                    new ByteArrayInputStream(plainXml.getBytes(StandardCharsets.UTF_8))));
            Element root = doc.getDocumentElement();
            if (root == null)
            {
                return out;
            }
            NodeList children = root.getChildNodes();
            for (int i = 0; i < children.getLength(); i++)
            {
                Node n = children.item(i);
                if (n.getNodeType() == Node.ELEMENT_NODE && n.getNodeName() != null)
                {
                    String value = n.getTextContent();
                    if (value != null && !value.isBlank())
                    {
                        out.put(n.getNodeName().toLowerCase(java.util.Locale.ROOT), value.trim());
                    }
                }
            }
        }
        catch (Exception e)
        {
            // 明文已验签解密，属于可信来源的格式问题：记类型即可，不回显内容
            log.warn("企业微信回调明文解析失败: {}", e.getClass().getSimpleName());
        }
        return out;
    }
}
