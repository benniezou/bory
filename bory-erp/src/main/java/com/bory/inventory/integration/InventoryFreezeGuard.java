package com.bory.inventory.integration;

import java.math.BigDecimal;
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
 * QC 状态搬运出 HOLD 走 {@link #assertHoldReleaseAuthorized}：搬运必须绑定
 * 冻结单核准的 QUALITY_RELEASE 事件，且累计量不超核准口径（BORY-12-0190）。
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

    /**
     * QC 状态搬运的冻结一致性校验（BORY-12-0190）：任何把数量搬出 HOLD 的转换
     * （HOLD→AVAILABLE / HOLD→IQC_PENDING，两者都是解除质量隔离）必须以冻结单核准的
     * QUALITY_RELEASE 发件箱事件为依据——搬运命令的 eventKey 即该事件 id，inspId/inspNo
     * 即冻结单 id/单号；无事件背书（导入工具、MES 处置等旁路调用）一律拒绝。
     * 核准口径：RELEASED/CANCELLED 终态视同整单核准（hold_qty），HELD/PARTIAL_RELEASE
     * 只认已核准释放量（released_qty）；历史已搬出量（inv_transaction 台账）加本次搬运量
     * 不得超过核准口径，防止同一释放事件被反复套用量额。
     * <p>
     * 本方法只读 qm_quality_hold 不写：冻结台账唯一写权在 QMS（释放/取消动作自带审批留痕），
     * ERP 侧搬运留痕由 QC 搬运流水（inv_transaction，remark 记录状态对与单据备注）承担。
     */
    public void assertHoldReleaseAuthorized(Long holdId, String holdNo, String eventKey, BigDecimal moveQty)
    {
        long eventId;
        try
        {
            eventId = Long.parseLong(eventKey == null ? "" : eventKey.trim());
        }
        catch (NumberFormatException e)
        {
            throw new ServiceException("冻结(HOLD)库存搬出缺少放行依据：搬运动作标识[" + eventKeyText(eventKey)
                    + "]不是质量冻结释放事件号，HOLD 库存只能随冻结单核准的释放/取消动作搬出（冻结单["
                    + holdNoText(holdNo) + "]）");
        }
        if (holdGuardMapper.countReleaseEventBacked(holdId, holdNo, eventId) == 0)
        {
            throw new ServiceException("冻结库存搬出无放行单据：冻结单[" + holdNoText(holdNo) + "]事件[" + eventId
                    + "]不存在或不是该冻结单的 QUALITY_RELEASE 释放事件，禁止从 HOLD 搬运库存（BORY-12-0190）");
        }
        BigDecimal authorized = holdGuardMapper.selectReleaseAuthorizedQty(holdId, holdNo);
        if (authorized == null)
        {
            throw new ServiceException("冻结库存搬出无放行单据：冻结单[" + holdNoText(holdNo)
                    + "]不存在或单号与冻结记录不符，禁止从 HOLD 搬运库存");
        }
        BigDecimal applied = holdGuardMapper.sumAppliedHoldReleaseQty(holdNo);
        if (applied == null)
        {
            applied = BigDecimal.ZERO;
        }
        BigDecimal move = moveQty == null ? BigDecimal.ZERO : moveQty;
        if (applied.add(move).compareTo(authorized) > 0)
        {
            throw new ServiceException("冻结库存搬出超过核准释放量：冻结单[" + holdNoText(holdNo) + "]核准口径 "
                    + plain(authorized) + "，历史已搬出 " + plain(applied) + "，本次搬运 " + plain(move)
                    + "；请等待新的释放审批完成后再搬运");
        }
    }

    private String holdNoText(String holdNo)
    {
        return holdNo == null || holdNo.isBlank() ? "-" : holdNo;
    }

    private String eventKeyText(String eventKey)
    {
        return eventKey == null || eventKey.isBlank() ? "-" : eventKey;
    }

    private String plain(BigDecimal value)
    {
        return value.stripTrailingZeros().toPlainString();
    }
}
