package com.bory.mes.production.integration;

import com.bory.common.port.ProductionOrderProjectRefPort;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * {@link ProductionOrderProjectRefPort} 的 MES 侧适配（QMS 检验任务显式继承上游用）。
 * <p>
 * 只回传 project_id 一个归属字段；工单不存在或已删除（@TableLogic）返回 null，
 * 与「未关联」同口径，由调用方决定拒绝继承。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@Component
public class ProductionOrderProjectRefAdapter implements ProductionOrderProjectRefPort
{
    @Autowired
    private ProductionOrderMapper moMapper;

    @Override
    public Long findProjectIdByOrderId(Long orderId)
    {
        if (orderId == null)
        {
            return null;
        }
        ProductionOrder mo = moMapper.selectById(orderId);
        return mo == null ? null : mo.getProjectId();
    }
}
