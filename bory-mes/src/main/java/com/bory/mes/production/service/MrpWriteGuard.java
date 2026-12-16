package com.bory.mes.production.service;

import com.bory.common.exception.ServiceException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * MRP 写操作灰度闸门
 * <p>
 * 上线初期先只读：查询、批次历史、对比、溯源全部开放；
 * 计划运算（会生成建议/快照）、建议忽略、下推工单、转采购申请等变更入口
 * 由 bory.mrp.write-enabled 控制，默认 false。观察无误后再通过配置打开。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
@Component
public class MrpWriteGuard
{
    private final boolean writeEnabled;

    public MrpWriteGuard(@Value("${bory.mrp.write-enabled:false}") boolean writeEnabled)
    {
        this.writeEnabled = writeEnabled;
    }

    /**
     * 写操作前置校验；只读灰度期抛业务异常并给出提示。
     */
    public void checkWritable()
    {
        if (!writeEnabled)
        {
            throw new ServiceException("MRP 写操作灰度中：当前仅开放查询，计划运算/建议忽略/下推/转采购暂不可用");
        }
    }
}
