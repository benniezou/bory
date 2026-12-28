package com.bory.pmc.mrp.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.bory.inventory.service.IInventoryPostingService;
import com.bory.mes.production.domain.ProductionOrderMaterial;
import com.bory.mes.production.domain.vo.MoShortageSuggestionVO;
import com.bory.mes.production.service.ProductionOrderMrpPort.ReleaseShortageCommand;
import com.bory.pmc.mrp.domain.MrpPurchaseSuggestion;
import com.bory.pmc.mrp.mapper.MrpProductionSuggestionMapper;
import com.bory.pmc.mrp.mapper.MrpPurchaseSuggestionMapper;
import com.bory.pmc.mrp.mapper.ProductionOrderMrpRelMapper;
import com.bory.pmc.mrp.service.MrpLinkedRecalcService;
import com.bory.pmc.mrp.service.impl.MrpServiceImpl;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.IBusinessCodeService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * N-231：MRP 采购建议号的两条写入路径（全量运算与工单齐套下推）必须共用同一发号引擎，
 * 否则两个独立流水各自按表内 max 对齐后并发发出同一个号，撞 uk_mrp_no。
 * 本组用例钉住工单下推侧已收敛到引擎 B，并保留「先对齐、后取号」的取号守卫。
 */
@ExtendWith(MockitoExtension.class)
class ProductionOrderMrpPortAdapterNumberTest
{
    private static final String RULE = "MRP_SUGGESTION";

    private static final String PREFIX = "MRP-202612-";

    private static final Long MO_ID = 100L;

    private static final Long MATERIAL_ID = 11L;

    @Mock
    private MrpPurchaseSuggestionMapper suggestionMapper;

    @Mock
    private MrpProductionSuggestionMapper productionSuggestionMapper;

    @Mock
    private ProductionOrderMrpRelMapper relMapper;

    @Mock
    private MrpLinkedRecalcService linkedRecalcService;

    @Mock
    private IInventoryPostingService postingService;

    @Mock
    private IBusinessCodeService businessCodeService;

    @InjectMocks
    private ProductionOrderMrpPortAdapter adapter;

    @Test
    void releaseShortageAlignsEngineBSequenceBeforeIssuingNumber()
    {
        when(suggestionMapper.selectList(any())).thenReturn(List.of());
        when(businessCodeService.currentPrefix(RULE)).thenReturn(PREFIX);
        when(suggestionMapper.selectMaxSuggestionSerial(PREFIX)).thenReturn(47L);
        when(businessCodeService.generate(RULE)).thenReturn(PREFIX + "0048");
        when(postingService.sumAvailable(MATERIAL_ID, null)).thenReturn(BigDecimal.ZERO);

        List<MoShortageSuggestionVO> result = adapter.applyReleaseShortage(command());

        InOrder order = inOrder(businessCodeService, suggestionMapper);
        order.verify(businessCodeService).currentPrefix(RULE);
        order.verify(suggestionMapper).selectMaxSuggestionSerial(PREFIX);
        order.verify(businessCodeService).ensureMinimum(RULE, 47L);
        order.verify(businessCodeService).generate(RULE);

        ArgumentCaptor<MrpPurchaseSuggestion> captor = ArgumentCaptor.forClass(MrpPurchaseSuggestion.class);
        order.verify(suggestionMapper).insert(captor.capture());
        assertEquals(PREFIX + "0048", captor.getValue().getSuggestionNo());
        assertNotNull(captor.getValue().getId());
        assertEquals(PREFIX + "0048", result.get(0).getSuggestionNo());
    }

    @Test
    void releaseShortageSkipsAlignWhenTableHasNoSerialUnderPrefix()
    {
        when(suggestionMapper.selectList(any())).thenReturn(List.of());
        when(businessCodeService.currentPrefix(RULE)).thenReturn(PREFIX);
        when(suggestionMapper.selectMaxSuggestionSerial(PREFIX)).thenReturn(0L);
        when(businessCodeService.generate(RULE)).thenReturn(PREFIX + "0001");
        when(postingService.sumAvailable(MATERIAL_ID, null)).thenReturn(BigDecimal.ZERO);

        adapter.applyReleaseShortage(command());

        verify(businessCodeService, never()).ensureMinimum(anyString(), anyLong());
        verify(businessCodeService).generate(RULE);
        verify(suggestionMapper).insert(any(MrpPurchaseSuggestion.class));
    }

    @Test
    void releaseShortageSkipsAlignWhenTableHasNoSerialRow()
    {
        when(suggestionMapper.selectList(any())).thenReturn(List.of());
        when(businessCodeService.currentPrefix(RULE)).thenReturn(PREFIX);
        when(suggestionMapper.selectMaxSuggestionSerial(PREFIX)).thenReturn(null);
        when(businessCodeService.generate(RULE)).thenReturn(PREFIX + "0001");
        when(postingService.sumAvailable(MATERIAL_ID, null)).thenReturn(BigDecimal.ZERO);

        adapter.applyReleaseShortage(command());

        verify(businessCodeService, never()).ensureMinimum(anyString(), anyLong());
        verify(businessCodeService).generate(RULE);
    }

    @Test
    void bothMrpSuggestionWritersUseSameNumberEngine()
    {
        Set<String> expected = Set.of("IBusinessCodeService businessCodeService");
        assertEquals(expected, engineFields(MrpServiceImpl.class));
        assertEquals(expected, engineFields(ProductionOrderMrpPortAdapter.class));
    }

    private Set<String> engineFields(Class<?> type)
    {
        return Arrays.stream(type.getDeclaredFields())
                .filter(field -> field.getType() == IBusinessCodeService.class
                        || field.getType() == BusinessNumberService.class)
                .map(field -> field.getType().getSimpleName() + " " + field.getName())
                .collect(Collectors.toSet());
    }

    private ReleaseShortageCommand command()
    {
        ProductionOrderMaterial ref = new ProductionOrderMaterial();
        ref.setMaterialId(MATERIAL_ID);
        ref.setMaterialCode("M-0011");
        ref.setMaterialName("支架");
        ref.setBaseUnitId(2L);
        ref.setBaseUom("PCS");
        return new ReleaseShortageCommand(MO_ID, "MO-001", LocalDate.of(2026, 12, 30), "tester",
                Map.of(MATERIAL_ID, new BigDecimal("8")),
                Map.of(MATERIAL_ID, new BigDecimal("5")),
                Map.of(MATERIAL_ID, ref));
    }
}
