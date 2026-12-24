package com.bory.common.json;

import java.time.LocalDateTime;

import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * BORY 统一 JSON 数据规则。
 *
 * <p>规则原样取自 bory-framework 的 JacksonConfig，现有接口输出不变：</p>
 * <ul>
 *   <li>包装类型 Long 输出为 JSON 字符串；原始类型 long 保持 JSON 数字</li>
 *   <li>LocalDateTime 入参兼容三种格式</li>
 * </ul>
 * <p>BigDecimal、日期出参、枚举保持 Jackson 3 默认行为，未额外配置。</p>
 *
 * @author bory
 */
public class BoryJsonModule extends SimpleModule
{
    private static final long serialVersionUID = 1L;

    public BoryJsonModule()
    {
        super("BoryJsonModule");
        addSerializer(Long.class, ToStringSerializer.instance);
        addDeserializer(LocalDateTime.class, new FlexibleLocalDateTimeDeserializer());
    }
}
