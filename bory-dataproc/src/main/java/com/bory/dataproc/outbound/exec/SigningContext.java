package com.bory.dataproc.outbound.exec;

import java.net.URI;
import java.util.Map;

/**
 * 请求增强上下文：Header 白名单过滤之后、字节定稿之后、真正发送之前。
 *
 * <p>{@code headers} 是可变的（装饰器要往里写），{@code bodyBytes} 只读——
 * 签名必须基于「实际发出的字节」，所以装饰器拿到的就是那份字节。
 * 注意装饰器<b>改不了 URI</b>：URI 在此之前已定稿。对端若要求 {@code ?token=xxx}
 * （泛微 Ecology 常见），注入点必须前移，这是执行器的已知限制，不在这里硬凑。
 *
 * @author bory
 */
public record SigningContext(String method, URI uri, Map<String, String> headers,
                             byte[] bodyBytes, String contentType,
                             String tenantId, String authType, String credentialKey)
{
}
