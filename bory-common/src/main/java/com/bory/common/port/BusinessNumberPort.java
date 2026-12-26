package com.bory.common.port;

import java.util.Map;

/**
 * 统一业务编码只读端口：业务模块通过 {@code BusinessNumberGenerator} 取号，
 * 不直接依赖 bory-system 的实现。
 */
public interface BusinessNumberPort
{
    String generate(String businessType, Map<String, Object> context, Long businessId);
}
