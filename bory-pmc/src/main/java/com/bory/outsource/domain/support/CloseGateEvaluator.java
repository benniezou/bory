package com.bory.outsource.domain.support;

import com.bory.outsource.domain.OsOrderDetail;
import com.bory.outsource.domain.OsOrderMaterial;
import com.bory.outsource.domain.OsOrderMold;
import com.bory.outsource.domain.vo.CloseCheckVO;

import java.math.BigDecimal;
import java.util.List;

/**
 * 结案「三清」门禁：单清、料清账平、模归。
 * <p>单清三类条件由服务层查库后以布尔传入；料清逐本厂供料行断言
 * 发料 - 消耗 - 退回 = 0，并检查超损已处理与外协仓库存非负；模归逐模具断言
 * 不在供应商处且无未归还 OUT 流转单。任一失败都把对应明细写进
 * {@link CloseCheckVO#getDetails()}。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public final class CloseGateEvaluator
{
    private static final String SUPPLY_COMPANY = "COMPANY";
    private static final String MOLD_AT_SUPPLIER = "AT_SUPPLIER";

    private CloseGateEvaluator() { }

    /**
     * @param orderDetails 订单行，V1 三清判定不依赖行级数量，保留参数用于后续扩展
     * @param materials    订单用料
     * @param molds        订单模具
     * @param hasDraftDoc  是否存在 DRAFT 状态的发料/收货单
     * @param hasPendingQc 是否存在 PENDING 状态的质检记录
     * @param hasUnconfirmedReturn 是否存在未确认的退补料单
     * @param hasUnhandledOverLoss 是否存在未处理（未生成 MATERIAL_DEDUCT）的超损预警，计入料清
     * @param hasNegativeOutsideStock 外协仓该供应商+物料实际库存是否为负，计入料清
     * @param hasOpenMoldTransfer 是否存在未归还的 OUT 模具流转单，计入模归
     */
    public static CloseCheckVO evaluate(List<OsOrderDetail> orderDetails, List<OsOrderMaterial> materials,
            List<OsOrderMold> molds, boolean hasDraftDoc, boolean hasPendingQc, boolean hasUnconfirmedReturn,
            boolean hasUnhandledOverLoss, boolean hasNegativeOutsideStock, boolean hasOpenMoldTransfer)
    {
        CloseCheckVO vo = new CloseCheckVO();

        vo.addItem("DOC_DRAFT", "无草稿单据", !hasDraftDoc, hasDraftDoc ? "存在未确认的发料/收货单" : "");
        vo.addItem("QC_PENDING", "无待检记录", !hasPendingQc, hasPendingQc ? "存在待判定的质检记录" : "");
        vo.addItem("RETURN_UNCONFIRMED", "无未确认退补料", !hasUnconfirmedReturn,
                hasUnconfirmedReturn ? "存在未确认的退补料单" : "");
        vo.setSingleClear(!hasDraftDoc && !hasPendingQc && !hasUnconfirmedReturn);

        boolean materialClear = !hasUnhandledOverLoss && !hasNegativeOutsideStock;
        vo.addItem("OVER_LOSS_UNHANDLED", "超损已处理", !hasUnhandledOverLoss,
                hasUnhandledOverLoss ? "存在未处理（未生成扣款费用）的超损预警" : "");
        vo.addItem("OUTSIDE_STOCK_NEGATIVE", "外协仓库存非负", !hasNegativeOutsideStock,
                hasNegativeOutsideStock ? "外协仓该供应商物料实际库存为负" : "");
        if (materials != null)
        {
            for (OsOrderMaterial material : materials)
            {
                if (!SUPPLY_COMPANY.equals(material.getSupplyMode()))
                {
                    continue;
                }
                BigDecimal balance = nz(material.getIssuedQty()).subtract(nz(material.getConsumedQty()))
                        .subtract(nz(material.getReturnedQty()));
                boolean pass = balance.signum() == 0;
                if (!pass)
                {
                    materialClear = false;
                }
                vo.addItem("MATERIAL_BALANCE", "用料账平", pass, pass ? "" : String.format(
                        "用料行 %s（物料 %s）未平：发料 %s - 消耗 %s - 退回 %s = %s", material.getLineNo(),
                        material.getMaterialCode(), nz(material.getIssuedQty()).toPlainString(),
                        nz(material.getConsumedQty()).toPlainString(), nz(material.getReturnedQty()).toPlainString(),
                        balance.toPlainString()));
            }
        }
        vo.setMaterialClear(materialClear);

        boolean moldReturned = !hasOpenMoldTransfer;
        vo.addItem("MOLD_TRANSFER_OPEN", "无未归还模具流转", !hasOpenMoldTransfer,
                hasOpenMoldTransfer ? "存在未归还的 OUT 模具流转单" : "");
        if (molds != null)
        {
            for (OsOrderMold mold : molds)
            {
                boolean pass = !MOLD_AT_SUPPLIER.equals(mold.getMoldStatus());
                if (!pass)
                {
                    moldReturned = false;
                }
                vo.addItem("MOLD_RETURN", "模具已归还", pass,
                        pass ? "" : String.format("模具 %s 仍在供应商处", mold.getAssetCode()));
            }
        }
        vo.setMoldReturned(moldReturned);

        return vo;
    }

    private static BigDecimal nz(BigDecimal v)
    {
        return v == null ? BigDecimal.ZERO : v;
    }
}
