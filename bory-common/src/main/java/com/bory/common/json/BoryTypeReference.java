package com.bory.common.json;

import tools.jackson.core.type.TypeReference;

/**
 * BORY 泛型类型描述。
 *
 * <p>使用时必须写成带花括号的匿名子类，否则泛型信息会丢失：</p>
 * <pre>
 * new BoryTypeReference&lt;List&lt;Map&lt;String, Object&gt;&gt;&gt;() { }
 * </pre>
 *
 * @param <T> 目标类型
 * @author bory
 */
public abstract class BoryTypeReference<T> extends TypeReference<T>
{
    protected BoryTypeReference()
    {
        super();
    }
}
