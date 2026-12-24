package com.bory.mes.production.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.InventoryIssue;
import com.bory.inventory.domain.InventoryIssueItem;
import com.bory.mes.production.domain.ProductionOrderMaterial;
import com.bory.mes.production.integration.ProductionPickReverseLedgerHandler;
import com.bory.mes.production.mapper.ProductionOrderMaterialMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 生产领料红冲的工单用料台账回写（BORY-12-0178）：
 * 回退量 = 明细行实际出库量，按 source_line_id 精确匹配用料行；
 * 台账量不足夹紧 0（绝不写负数）；匹配不到来源行跳过留痕不回滚主流程；
 * 回写用 issued_qty 条件更新（CAS）避免丢失更新。纯 Mockito，不启 Spring。
 */
@ExtendWith(MockitoExtension.class)
class ProductionPickReverseLedgerHandlerTest
{
    private static final Long MO_ID = 500L;
    private static final String OPERATOR = "tester";

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ProductionOrderMaterial.class);
    }

    @Mock
    private ProductionOrderMaterialMapper moMaterialMapper;

    @InjectMocks
    private ProductionPickReverseLedgerHandler handler;

    private static InventoryIssue pickIssue()
    {
        InventoryIssue issue = new InventoryIssue();
        issue.setId(9001L);
        issue.setIssueNo("CK20261213001");
        issue.setIssueType("PRODUCTION_PICK");
        issue.setSourceDocType("PRODUCTION_ORDER");
        issue.setSourceDocId(MO_ID);
        issue.setSourceDocNo("MO20261213001");
        issue.setDocStatus("POSTED");
        return issue;
    }

    private static InventoryIssueItem item(Long sourceLineId, String qty)
    {
        InventoryIssueItem item = new InventoryIssueItem();
        item.setIssueId(9001L);
        item.setLineNo(sourceLineId == null ? 9 : sourceLineId.intValue() % 100);
        item.setSourceLineId(sourceLineId);
        item.setIssueQty(qty == null ? null : new BigDecimal(qty));
        item.setMaterialId(6001L);
        return item;
    }

    private static ProductionOrderMaterial line(Long id, String issuedQty)
    {
        ProductionOrderMaterial line = new ProductionOrderMaterial();
        line.setId(id);
        line.setMoId(MO_ID);
        line.setLineNo(id.intValue() % 100 * 10);
        line.setRequiredQty(new BigDecimal("10.0000"));
        line.setIssuedQty(issuedQty == null ? null : new BigDecimal(issuedQty));
        line.setReturnedQty(BigDecimal.ZERO);
        line.setDelFlag("0");
        return line;
    }

    /** MP 生成的 SQL 片段空格口径不稳定，断言前统一去空格。 */
    private static String norm(String sql)
    {
        return sql == null ? "" : sql.replace(" ", "");
    }

    /** 取 wrapper 落库参数里的数量列（BigDecimal 参数，按 compareTo 命中）。 */
    private static BigDecimal findQty(Collection<Object> params, String expected)
    {
        for (Object param : params)
        {
            if (param instanceof BigDecimal value && value.compareTo(new BigDecimal(expected)) == 0)
            {
                return value;
            }
        }
        return null;
    }

    @Test
    void supportsOnlyProductionPickFromProductionOrder()
    {
        assertTrue(handler.supports(pickIssue()));

        InventoryIssue sales = pickIssue();
        sales.setIssueType("SALES_OUT");
        assertFalse(handler.supports(sales));

        InventoryIssue otherSource = pickIssue();
        otherSource.setSourceDocType("ASSET_REPAIR");
        assertFalse(handler.supports(otherSource));

        InventoryIssue noSource = pickIssue();
        noSource.setSourceDocId(null);
        assertFalse(handler.supports(noSource));
    }

    @Test
    void reversalRollsBackIssuedQtyPerSourceLine()
    {
        List<InventoryIssueItem> items = List.of(item(701L, "2.0000"), item(702L, "4.0000"));
        when(moMaterialMapper.selectById(701L)).thenReturn(line(701L, "5.0000"));
        when(moMaterialMapper.selectById(702L)).thenReturn(line(702L, "4.0000"));
        when(moMaterialMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        handler.onIssueReversed(pickIssue(), items, OPERATOR);

        ArgumentCaptor<LambdaUpdateWrapper<ProductionOrderMaterial>> updates =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(moMaterialMapper, times(2)).update(isNull(), updates.capture());

        LambdaUpdateWrapper<ProductionOrderMaterial> first = updates.getAllValues().get(0);
        String firstSet = norm(first.getSqlSet());
        String firstSeg = norm(first.getSqlSegment());
        assertTrue(firstSet.contains("issued_qty="), "回写必须显式更新 issued_qty");
        // 5 − 2 = 3 落库
        assertEquals(0, findQty(first.getParamNameValuePairs().values(), "3").compareTo(new BigDecimal("3")));
        // where 带读到的 issued_qty 原值做 CAS：set 只占前三个参数位，守卫条件在第四/五位
        assertTrue(firstSeg.contains("id=") && firstSeg.contains("issued_qty="),
                "更新必须带主键与 issued_qty 条件，避免丢失更新：" + first.getSqlSegment());
        assertTrue(firstSeg.contains("MPGENVAL5") && !firstSet.contains("MPGENVAL5"),
                "issued_qty 原值必须作为 where 条件下推：" + first.getSqlSegment());

        LambdaUpdateWrapper<ProductionOrderMaterial> second = updates.getAllValues().get(1);
        assertEquals(0, findQty(second.getParamNameValuePairs().values(), "0").compareTo(BigDecimal.ZERO));
        // 操作人留痕
        assertTrue(second.getParamNameValuePairs().containsValue(OPERATOR));
    }

    @Test
    void multipleLinesOfSameMaterialRollBackOnceWithSummedQty()
    {
        List<InventoryIssueItem> items = List.of(item(701L, "2.0000"), item(701L, "1.0000"));
        when(moMaterialMapper.selectById(701L)).thenReturn(line(701L, "8.0000"));
        when(moMaterialMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        handler.onIssueReversed(pickIssue(), items, OPERATOR);

        ArgumentCaptor<LambdaUpdateWrapper<ProductionOrderMaterial>> updates =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        // 同一来源行合并为一条条件更新，避免同事务内二次 CAS 撞自己的旧值
        verify(moMaterialMapper, times(1)).update(isNull(), updates.capture());
        assertEquals(0, findQty(updates.getValue().getParamNameValuePairs().values(), "5")
                .compareTo(new BigDecimal("5")));
    }

    @Test
    void ledgerSmallerThanReversalQtyClampsToZeroWithoutNegative()
    {
        when(moMaterialMapper.selectById(701L)).thenReturn(line(701L, "1.0000"));
        when(moMaterialMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        handler.onIssueReversed(pickIssue(), List.of(item(701L, "5.0000")), OPERATOR);

        ArgumentCaptor<LambdaUpdateWrapper<ProductionOrderMaterial>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(moMaterialMapper, times(1)).update(isNull(), captor.capture());
        Collection<Object> params = captor.getValue().getParamNameValuePairs().values();
        assertTrue(findQty(params, "0") != null, "台账量不足必须按 0 落库");
        for (Object param : params)
        {
            if (param instanceof BigDecimal value)
            {
                assertTrue(value.signum() >= 0, "红冲回写不得产生负数：" + value);
            }
        }
    }

    @Test
    void ledgerAlreadyZeroSkipsUpdate()
    {
        when(moMaterialMapper.selectById(701L)).thenReturn(line(701L, "0.0000"));

        handler.onIssueReversed(pickIssue(), List.of(item(701L, "2.0000")), OPERATOR);

        verify(moMaterialMapper, never()).update(any(), any());
    }

    @Test
    void missingSourceLineIsSkippedAndMainFlowContinues()
    {
        List<InventoryIssueItem> items = new ArrayList<>();
        items.add(item(null, "2.0000"));
        items.add(item(702L, "3.0000"));
        // 702 已被删除或从未存在：匹配不到来源行只留痕，不把红冲整笔搞成静默失败
        when(moMaterialMapper.selectById(702L)).thenReturn(null);

        handler.onIssueReversed(pickIssue(), items, OPERATOR);

        verify(moMaterialMapper, never()).update(any(), any());
        verify(moMaterialMapper, times(1)).selectById(702L);
    }

    @Test
    void foreignMoLineIsNotRolledBack()
    {
        ProductionOrderMaterial foreign = line(701L, "6.0000");
        foreign.setMoId(999L);
        when(moMaterialMapper.selectById(701L)).thenReturn(foreign);

        handler.onIssueReversed(pickIssue(), List.of(item(701L, "2.0000")), OPERATOR);

        verify(moMaterialMapper, never()).update(any(), any());
    }

    @Test
    void lostCasUpdateAbortsReversal()
    {
        when(moMaterialMapper.selectById(701L)).thenReturn(line(701L, "5.0000"));
        when(moMaterialMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> handler.onIssueReversed(pickIssue(), List.of(item(701L, "2.0000")), OPERATOR));

        assertTrue(ex.getMessage().contains("并发"), "CAS 未命中必须抛错让整笔红冲回滚");
    }

    @Test
    void invalidItemQtyIsSkippedWithoutUpdate()
    {
        handler.onIssueReversed(pickIssue(), List.of(item(701L, null), item(702L, "0")), OPERATOR);

        verify(moMaterialMapper, never()).selectById(any());
        verify(moMaterialMapper, never()).update(any(), any());
    }
}
