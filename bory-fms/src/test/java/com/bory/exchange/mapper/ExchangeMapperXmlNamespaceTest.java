package com.bory.exchange.mapper;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * BORY-00.02.01.07 START-03-01：FMS 汇率 Mapper XML namespace 必须绑定到真实接口，
 * 自定义语句 id 必须对应接口声明的方法，避免运行期 Invalid bound statement。
 */
class ExchangeMapperXmlNamespaceTest
{
    private static final List<String> XML_RESOURCES = List.of(
            "/mapper/exchange/MdCurrencyMapper.xml",
            "/mapper/exchange/MdExchangeRateMapper.xml",
            "/mapper/exchange/MdExchangeRateProviderMapper.xml",
            "/mapper/exchange/MdExchangeRateSyncDetailMapper.xml",
            "/mapper/exchange/MdExchangeRateSyncMapper.xml");

    @Test
    void exchangeMapperXmlNamespacesBindToRealInterfaces() throws Exception
    {
        for (String resource : XML_RESOURCES)
        {
            Element mapper = readMapperRoot(resource);
            String namespace = mapper.getAttribute("namespace");
            Class<?> mapperType;
            try
            {
                mapperType = Class.forName(namespace);
            }
            catch (ClassNotFoundException ex)
            {
                throw new AssertionError(resource + " 的 namespace 指向不存在的类: " + namespace, ex);
            }
            assertTrue(mapperType.isInterface(), resource + " namespace 不是接口: " + namespace);

            Set<String> methodNames = Arrays.stream(mapperType.getDeclaredMethods())
                    .filter(method -> !method.isSynthetic() && !Modifier.isStatic(method.getModifiers()))
                    .map(Method::getName)
                    .collect(Collectors.toSet());
            for (String statementId : statementIds(mapper))
            {
                assertTrue(methodNames.contains(statementId),
                        resource + " 语句 " + statementId + " 在接口 " + namespace + " 中不存在对应方法");
            }
        }
    }

    @Test
    void maxEffectiveDateSelectsTableMaxFromExchangeRate() throws Exception
    {
        Element mapper = readMapperRoot("/mapper/exchange/MdExchangeRateMapper.xml");
        Element select = statements(mapper).stream()
                .filter(element -> "select".equals(element.getTagName()))
                .filter(element -> "selectMaxEffectiveDate".equals(element.getAttribute("id")))
                .findFirst().orElse(null);
        assertNotNull(select, "缺少 selectMaxEffectiveDate 查询");
        String sql = select.getTextContent().replaceAll("\\s+", " ").toLowerCase();
        assertTrue(sql.contains("max(effective_date)"), "查询应为表内最大生效日期");
        assertTrue(sql.contains("from md_exchange_rate"), "查询对象应为汇率档案表");
    }

    private static Element readMapperRoot(String resource) throws Exception
    {
        try (InputStream in = ExchangeMapperXmlNamespaceTest.class.getResourceAsStream(resource))
        {
            assertNotNull(in, "缺少 Mapper XML 资源: " + resource);
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setValidating(false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            Document document = factory.newDocumentBuilder().parse(in);
            return document.getDocumentElement();
        }
    }

    private static List<Element> statements(Element mapper)
    {
        NodeList statements = mapper.getElementsByTagName("*");
        return java.util.stream.IntStream.range(0, statements.getLength())
                .mapToObj(i -> (Element) statements.item(i))
                .filter(element -> List.of("select", "insert", "update", "delete").contains(element.getTagName()))
                .collect(Collectors.toList());
    }

    private static List<String> statementIds(Element mapper)
    {
        return statements(mapper).stream()
                .map(element -> element.getAttribute("id"))
                .collect(Collectors.toList());
    }
}
