package com.bory.system.number.engine;

import java.util.List;

/**
 * 业务字段目录提供者
 * <p>
 * 业务模块可注册自己的可编码字段（实现本接口并标注 @Component），
 * 编码引擎只接受目录内字段，普通管理员不能通过接口注册任意 Java 属性。
 *
 * @author bory
 */
public interface NumberFieldProvider
{
    /** 业务类型，如 PURCHASE_ORDER */
    String businessType();

    /** 该业务可用的编码字段 */
    List<NumberFieldDef> fields();
}
