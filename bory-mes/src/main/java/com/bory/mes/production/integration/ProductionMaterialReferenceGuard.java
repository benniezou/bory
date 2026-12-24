package com.bory.mes.production.integration;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.material.service.MaterialReferenceGuard;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionOrderMaterial;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.mapper.ProductionOrderMaterialMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 物料业务引用守卫（生产侧）：存在未完结工单用料（草稿/已下达/生产中/部分完工/已暂停）即阻断。
 * 已完工/已关闭/已取消工单不阻断——历史单据可追溯，物料删除不应被历史数据永久锁死。
 *
 * @author bory
 * @date 2026-12-12
 */
@Component
public class ProductionMaterialReferenceGuard implements MaterialReferenceGuard
{
    /** 未完结工单状态（Q096：PAUSED 仍持有用料需求，同样阻断物料变更） */
    private static final Set<String> OPEN_MO_STATUS =
            Set.of("DRAFT", "RELEASED", "IN_PROGRESS", "PARTIAL_COMPLETED", "PAUSED");

    @Autowired
    private ProductionOrderMaterialMapper materialMapper;

    @Autowired
    private ProductionOrderMapper orderMapper;

    @Override
    public String blockingReason(Collection<Long> materialIds)
    {
        if (materialIds == null || materialIds.isEmpty())
        {
            return null;
        }
        List<ProductionOrderMaterial> rows = materialMapper.selectList(
                new LambdaQueryWrapper<ProductionOrderMaterial>()
                        .select(ProductionOrderMaterial::getMoId)
                        .in(ProductionOrderMaterial::getMaterialId, materialIds));
        if (rows == null || rows.isEmpty())
        {
            return null;
        }
        Set<Long> moIds = rows.stream()
                .map(ProductionOrderMaterial::getMoId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (moIds.isEmpty())
        {
            return null;
        }
        Long count = orderMapper.selectCount(new LambdaQueryWrapper<ProductionOrder>()
                .in(ProductionOrder::getId, moIds)
                .in(ProductionOrder::getMoStatus, OPEN_MO_STATUS));
        return count != null && count > 0 ? "存在未完结生产工单用料引用" : null;
    }
}
