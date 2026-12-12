package com.bory.inventory.integration;

import java.util.List;

import com.bory.common.exception.ServiceException;
import com.bory.inventory.mapper.QmHoldGuardMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 质量冻结库存防御闸门
 * <p>
 * 预占/出库/调拨与盘亏核销、双向红冲等处置通道前按活动冻结单
 * （HELD/PARTIAL_RELEASE 且有未释放数量）直接拦截；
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

    /**
     * 默认口径：预占/出库/调拨通道命中冻结即拒绝。盘亏核销、红冲等处置通道
     * 使用带 action 的重载，保证报错文案与当前被拦截的动作一致（BORY-12-0189）。
     */
    public void assertNotHeld(Long materialId, String materialCode, String batchNo,
            Long warehouseSiteId, Long locationSiteId)
    {
        assertNotHeld(materialId, materialCode, batchNo, warehouseSiteId, locationSiteId, "预占或出库");
    }

    /**
     * @param forbiddenAction 被拦截动作的展示文案（如"预占或出库""盘亏核销""入库红冲""出库红冲"），
     *                        报错尾句输出"禁止{forbiddenAction}"，与调用方所在通道对齐
     */
    public void assertNotHeld(Long materialId, String materialCode, String batchNo,
            Long warehouseSiteId, Long locationSiteId, String forbiddenAction)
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
        String action = (forbiddenAction == null || forbiddenAction.isBlank()) ? "动用该库存" : forbiddenAction;
        throw new ServiceException("物料[" + material + "]批次[" + batch + "]存在生效中的质量冻结（冻结单："
                + String.join("、", holdNos) + "），禁止" + action);
    }
}
