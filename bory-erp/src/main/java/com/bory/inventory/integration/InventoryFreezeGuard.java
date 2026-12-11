package com.bory.inventory.integration;

import java.util.List;

import com.bory.common.exception.ServiceException;
import com.bory.inventory.mapper.QmHoldGuardMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 质量冻结库存防御闸门
 * <p>
 * 预占与出库前按活动冻结单（HELD/PARTIAL_RELEASE 且有未释放数量）直接拦截；
 * 与发件箱同步互为兜底：事件延迟或失败时，仍不允许动用被冻结物料/批次。
 * </p>
 *
 * @author bory
 * @date 2026-12-12
 */
@Component
public class InventoryFreezeGuard
{
    @Autowired
    private QmHoldGuardMapper holdGuardMapper;

    public void assertNotHeld(Long materialId, String materialCode, String batchNo,
            Long warehouseSiteId, Long locationSiteId)
    {
        if (materialId == null)
        {
            return;
        }
        List<String> holdNos = holdGuardMapper.selectActiveHoldNos(materialId, batchNo,
                warehouseSiteId, locationSiteId);
        if (holdNos.isEmpty())
        {
            return;
        }
        String material = materialCode == null ? String.valueOf(materialId) : materialCode;
        String batch = batchNo == null ? "-" : batchNo;
        throw new ServiceException("物料[" + material + "]批次[" + batch + "]存在生效中的质量冻结（冻结单："
                + String.join("、", holdNos) + "），禁止预占或出库");
    }
}
