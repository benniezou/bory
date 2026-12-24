package com.bory.pmc.mrp.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.bory.material.service.MaterialInfoFiller;
import com.bory.pmc.mrp.domain.MrpPurchaseSuggestion;
import com.bory.pmc.mrp.domain.MrpShortage;
import com.bory.pmc.mrp.domain.vo.MrpRunResultVO;
import com.bory.pmc.mrp.mapper.MrpPurchaseSuggestionMapper;
import com.bory.pmc.mrp.mapper.MrpSourceMapper;
import com.bory.pmc.mrp.service.mrp.MrpDemandExpander;
import com.bory.pmc.mrp.service.mrp.MrpExpansionResult;
import com.bory.pmc.mrp.service.mrp.MrpSnapshotWriter;
import com.bory.system.service.IBusinessCodeService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * N-215：MRP 采购建议号有引擎 A（工单齐套下推，ProductionOrderMrpPortAdapter）与
 * 引擎 B（本服务 businessCodeService.generate）两个写入点，同表同列同码空间，
 * 但「按存量最大流水抬升序列下界」的取号守卫只装在引擎 A 一侧（BORY-12-0119）。
 * 本组用例钉住引擎 B 侧补齐后的三件事：对齐先于发号、无存量时不改行为、无缺口时不做无谓对齐。
 */
@ExtendWith(MockitoExtension.class)
class MrpSuggestionNumberAlignGuardTest
{
    private static final String RULE = "MRP_SUGGESTION";

    private static final String PREFIX = "MRP-202612-";

    private static final Long RUN_ID = 9001L;

    @Mock
    private MrpPurchaseSuggestionMapper suggestionMapper;

    @Mock
    private MrpSourceMapper sourceMapper;

    @Mock
    private MrpDemandExpander demandExpander;

    @Mock
    private MrpSnapshotWriter snapshotWriter;

    @Mock
    private MaterialInfoFiller materialInfoFiller;

    @Mock
    private IBusinessCodeService businessCodeService;

    @InjectMocks
    private MrpServiceImpl mrpService;

    @Test
    void runGlobalMrpAlignsSequenceBeforeIssuingSuggestionNumbers()
    {
        stubExpansion(expansionWithShortage());
        when(businessCodeService.currentPrefix(RULE)).thenReturn(PREFIX);
        when(suggestionMapper.selectMaxSuggestionSerial(PREFIX)).thenReturn(47L);
        when(businessCodeService.generate(RULE)).thenReturn(PREFIX + "0048");

        MrpRunResultVO result = mrpService.runGlobalMrp("tester", RUN_ID);

        InOrder order = inOrder(businessCodeService);
        order.verify(businessCodeService).ensureMinimum(RULE, 47L);
        order.verify(businessCodeService).generate(RULE);
        assertEquals(1, result.getCreatedCount());
    }

    @Test
    void runGlobalMrpKeepsOldBehaviourWhenTableHasNoSerialUnderPrefix()
    {
        stubExpansion(expansionWithShortage());
        when(businessCodeService.currentPrefix(RULE)).thenReturn(PREFIX);
        when(suggestionMapper.selectMaxSuggestionSerial(PREFIX)).thenReturn(0L);
        when(businessCodeService.generate(RULE)).thenReturn(PREFIX + "0001");

        mrpService.runGlobalMrp("tester", RUN_ID);

        verify(businessCodeService, never()).ensureMinimum(anyString(), anyLong());
        verify(businessCodeService).generate(RULE);
    }

    @Test
    void runGlobalMrpSkipsAlignWhenExpansionHasNoShortage()
    {
        stubExpansion(new MrpExpansionResult());

        MrpRunResultVO result = mrpService.runGlobalMrp("tester", RUN_ID);

        verifyNoInteractions(businessCodeService);
        assertEquals(0, result.getCreatedCount());
    }

    @Test
    void generatedSuggestionCarriesNumberFromCodeService()
    {
        stubExpansion(expansionWithShortage());
        when(businessCodeService.currentPrefix(RULE)).thenReturn(PREFIX);
        when(suggestionMapper.selectMaxSuggestionSerial(PREFIX)).thenReturn(null);
        when(businessCodeService.generate(RULE)).thenReturn(PREFIX + "0049");

        mrpService.runGlobalMrp("tester", RUN_ID);

        verify(suggestionMapper).insert(org.mockito.ArgumentMatchers.<MrpPurchaseSuggestion>argThat(row ->
                (PREFIX + "0049").equals(row.getSuggestionNo())));
        verify(businessCodeService, never()).ensureMinimum(anyString(), anyLong());
    }

    private void stubExpansion(MrpExpansionResult expansion)
    {
        when(sourceMapper.selectOpenRequirementLines()).thenReturn(List.of());
        when(demandExpander.expand(any(), eq(RUN_ID), eq("tester"))).thenReturn(expansion);
    }

    private MrpExpansionResult expansionWithShortage()
    {
        MrpShortage shortage = new MrpShortage();
        shortage.setMaterialId(11L);
        shortage.setMaterialCode("M-0011");
        shortage.setMaterialName("支架");
        shortage.setBaseUom("PCS");
        shortage.setShortageQty(new BigDecimal("5.0000"));
        shortage.setRequiredDate(LocalDate.of(2026, 12, 30));

        MrpExpansionResult result = new MrpExpansionResult();
        result.getShortages().add(shortage);
        return result;
    }
}
