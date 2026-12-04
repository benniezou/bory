package com.bory.outsource.domain;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import com.bory.outsource.domain.support.CloseGateEvaluator;
import com.bory.outsource.domain.vo.CloseCheckVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 三清门禁单测：单清（草稿单/待检/未确认退补料）、料清（本厂供料账平、超损、
 * 外协仓负库存）、模归（模具状态、未归还流转单）。
 *
 * @author bory
 * @date 2026-12-02
 */
class CloseGateEvaluatorTest
{
    private static BigDecimal d(String v) { return new BigDecimal(v); }

    private static OsOrderMaterial companyMaterial(String issued, String consumed, String returned)
    {
        OsOrderMaterial m = new OsOrderMaterial();
        m.setSupplyMode("COMPANY");
        m.setMaterialCode("M-001");
        m.setLineNo(1);
        m.setIssuedQty(d(issued));
        m.setConsumedQty(d(consumed));
        m.setReturnedQty(d(returned));
        return m;
    }

    private static OsOrderMold mold(String status)
    {
        OsOrderMold m = new OsOrderMold();
        m.setAssetCode("MOLD-01");
        m.setMoldStatus(status);
        return m;
    }

    private static CloseCheckVO evaluate(List<OsOrderMaterial> materials, List<OsOrderMold> molds,
            boolean draftDoc, boolean pendingQc, boolean unconfirmedReturn)
    {
        return CloseGateEvaluator.evaluate(List.of(), materials, molds, draftDoc, pendingQc, unconfirmedReturn,
                false, false, false);
    }

    private static boolean hasCode(CloseCheckVO vo, String code)
    {
        return vo.getDetails().stream().anyMatch(i -> code.equals(i.getCode()) && !i.isPass());
    }

    @Test
    @DisplayName("全部满足：三清均为 true，details 无失败项")
    void allClear()
    {
        CloseCheckVO vo = evaluate(List.of(companyMaterial("100", "90", "10")), List.of(mold("AT_COMPANY")),
                false, false, false);
        assertTrue(vo.isSingleClear());
        assertTrue(vo.isMaterialClear());
        assertTrue(vo.isMoldReturned());
        assertTrue(vo.isPass());
        assertFalse(hasCode(vo, "MATERIAL_BALANCE"));
    }

    @Test
    @DisplayName("有草稿发料单：单清失败并给出 DOC_DRAFT")
    void draftDocBlocksClose()
    {
        CloseCheckVO vo = evaluate(List.of(), List.of(), true, false, false);
        assertFalse(vo.isSingleClear());
        assertFalse(vo.isPass());
        assertTrue(hasCode(vo, "DOC_DRAFT"));
    }

    @Test
    @DisplayName("有待检记录 / 未确认退补料：单清各自失败并给出对应码")
    void pendingQcAndReturnBlockClose()
    {
        CloseCheckVO qc = evaluate(List.of(), List.of(), false, true, false);
        assertFalse(qc.isSingleClear());
        assertTrue(hasCode(qc, "QC_PENDING"));

        CloseCheckVO rt = evaluate(List.of(), List.of(), false, false, true);
        assertFalse(rt.isSingleClear());
        assertTrue(hasCode(rt, "RETURN_UNCONFIRMED"));
    }

    @Test
    @DisplayName("料清：本厂用料账平通过；consumed=85 时失败并给出 MATERIAL_BALANCE 与行号")
    void materialBalance()
    {
        CloseCheckVO ok = evaluate(List.of(companyMaterial("100", "90", "10")), List.of(), false, false, false);
        assertTrue(ok.isMaterialClear());

        CloseCheckVO bad = evaluate(List.of(companyMaterial("100", "85", "10")), List.of(), false, false, false);
        assertFalse(bad.isMaterialClear());
        assertFalse(bad.isPass());
        assertTrue(hasCode(bad, "MATERIAL_BALANCE"));
        assertTrue(bad.getDetails().stream().anyMatch(
                i -> "MATERIAL_BALANCE".equals(i.getCode()) && i.getMessage().contains("用料行 1")));
    }

    @Test
    @DisplayName("供应商自备料不参与料清：账不平也被忽略")
    void supplierMaterialIgnored()
    {
        OsOrderMaterial supplier = companyMaterial("100", "0", "0");
        supplier.setSupplyMode("SUPPLIER");
        CloseCheckVO vo = evaluate(List.of(supplier), List.of(), false, false, false);
        assertTrue(vo.isMaterialClear());
        assertFalse(hasCode(vo, "MATERIAL_BALANCE"));
    }

    @Test
    @DisplayName("超损未处理 / 外协仓负库存：料清失败并给出对应码")
    void overLossAndNegativeStockBlockMaterialClear()
    {
        CloseCheckVO loss = CloseGateEvaluator.evaluate(List.of(), List.of(), List.of(),
                false, false, false, true, false, false);
        assertFalse(loss.isMaterialClear());
        assertFalse(loss.isPass());
        assertTrue(hasCode(loss, "OVER_LOSS_UNHANDLED"));

        CloseCheckVO negative = CloseGateEvaluator.evaluate(List.of(), List.of(), List.of(),
                false, false, false, false, true, false);
        assertFalse(negative.isMaterialClear());
        assertTrue(hasCode(negative, "OUTSIDE_STOCK_NEGATIVE"));
    }

    @Test
    @DisplayName("模具仍在供应商：模归失败并给出 MOLD_RETURN")
    void moldAtSupplierBlocksClose()
    {
        CloseCheckVO vo = evaluate(List.of(), List.of(mold("AT_SUPPLIER")), false, false, false);
        assertFalse(vo.isMoldReturned());
        assertTrue(hasCode(vo, "MOLD_RETURN"));
    }

    @Test
    @DisplayName("存在未归还 OUT 流转单：模归失败并给出 MOLD_TRANSFER_OPEN")
    void openMoldTransferBlocksClose()
    {
        CloseCheckVO vo = CloseGateEvaluator.evaluate(List.of(), List.of(), List.of(),
                false, false, false, false, false, true);
        assertFalse(vo.isMoldReturned());
        assertFalse(vo.isPass());
        assertTrue(hasCode(vo, "MOLD_TRANSFER_OPEN"));
    }
}
