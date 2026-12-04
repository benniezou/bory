package com.bory.system.number.engine;

import com.bory.system.number.domain.SysNumberRuleSegment;
import com.bory.system.number.enums.NumberSegmentType;

/**
 * 编码片段处理器（策略模式）
 * <p>
 * 新增片段类型 = 新增一个 @Component 实现，不改业务模块、不改引擎主流程。
 *
 * @author bory
 */
public interface NumberSegmentProcessor
{
    /** 处理的片段类型 */
    NumberSegmentType type();

    /**
     * 渲染片段文本
     *
     * @param segment 片段配置
     * @param context 渲染上下文
     * @return 片段文本（非空校验由实现负责）
     */
    String render(SysNumberRuleSegment segment, NumberRenderContext context);
}
