package com.bory.inventory.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.InventoryReservation;
import com.bory.inventory.domain.dto.ReserveCommand;
import com.bory.inventory.domain.dto.ReserveFifoCommand;
import com.bory.inventory.domain.vo.ReserveFifoResult;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.mapper.InventoryReservationMapper;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * FIFO 锁料批次口径（BORY-12-0118 残留缺口）：非批次物料（is_batch != "1"）的预占
 * 只能绑定空批次余额行，历史脏的带批次余额行不参与锁料；批次物料行为保持不变。
 * <p>
 * 否则锁料绑到带批次行后，出库侧对非批次物料按空批次解析余额，两行 id 不同，
 * settleReservation 恒定抛「预占关联的库存余额与出库库位/批次不一致」。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class InventoryAllocationReserveFifoLotScopeTest
{
    private static final Long WAREHOUSE_ID = 9124L;
    private static final Long MATERIAL_ID = 2126896019760640065L;
    private static final Long LOT_BALANCE_ID = 2131703847733825538L;
    private static final Long EMPTY_LOT_BALANCE_ID = 2131703847733825539L;

    @Mock
    private InventoryBalanceMapper balanceMapper;

    @Mock
    private InventoryReservationMapper reservationMapper;

    @Mock
    private IInventoryPostingService postingService;

    @Mock
    private MaterialInfoFiller materialInfoFiller;

    @InjectMocks
    private InventoryAllocationServiceImpl allocationService;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, InventoryBalance.class);
    }

    @BeforeEach
    void primeBalanceReads()
    {
        // 锁料逐行 selectByIdForUpdate 后按权威可用量分配，这里回填与候选同 id 的行
        // （lenient：候选被批次口径全部过滤时不会逐行加锁）
        org.mockito.Mockito.lenient().when(balanceMapper.selectByIdForUpdate(anyLong()))
                .thenAnswer(invocation -> balance(invocation.getArgument(0), null, "100"));
    }

    @Test
    void nonBatchMaterialBindsOnlyEmptyLotBalance()
    {
        stubMaterial("0");
        // 候选：脏的带批次行在前（FIFO 更早创建），空批次行在后
        when(balanceMapper.selectList(any())).thenReturn(List.of(
                balance(LOT_BALANCE_ID, "E2E127-20261212185256-LOT1", "100"),
                balance(EMPTY_LOT_BALANCE_ID, "", "100")));
        when(postingService.reserve(any(ReserveCommand.class))).thenReturn(new InventoryReservation());

        ReserveFifoResult result = allocationService.reserveFifo(command("60"));

        ArgumentCaptor<ReserveCommand> captor = ArgumentCaptor.forClass(ReserveCommand.class);
        verify(postingService, times(1)).reserve(captor.capture());
        assertEquals(EMPTY_LOT_BALANCE_ID, captor.getValue().getBalanceId(),
                "非批次物料不得绑定带批次余额行");
        assertEquals(0, new BigDecimal("60").compareTo(result.getLockedQty()), String.valueOf(result.getLockedQty()));
        assertEquals(1, result.getReservations().size());
    }

    @Test
    void batchMaterialKeepsBindingLotBalanceUnchanged()
    {
        stubMaterial("1");
        when(balanceMapper.selectList(any())).thenReturn(Collections.singletonList(
                balance(LOT_BALANCE_ID, "E2E127-20261212185256-LOT1", "100")));
        when(postingService.reserve(any(ReserveCommand.class))).thenReturn(new InventoryReservation());

        ReserveFifoResult result = allocationService.reserveFifo(command("60"));

        ArgumentCaptor<ReserveCommand> captor = ArgumentCaptor.forClass(ReserveCommand.class);
        verify(postingService, times(1)).reserve(captor.capture());
        assertEquals(LOT_BALANCE_ID, captor.getValue().getBalanceId(), "批次物料候选必须原样参与锁料");
        assertEquals(0, new BigDecimal("60").compareTo(result.getLockedQty()));
        // 批次物料不需要读主档之外的口径，主档只取一次，无 N+1
        verify(materialInfoFiller, times(1)).loadMaterials(any());
    }

    @Test
    void nonBatchMaterialWithOnlyDirtyLotRowsLocksNothingAndDoesNotThrow()
    {
        stubMaterial(null);
        when(balanceMapper.selectList(any())).thenReturn(List.of(
                balance(LOT_BALANCE_ID, "R19-Q011-NBATCH", "100"),
                balance(LOT_BALANCE_ID + 1, "ANOTHER-LOT", "50")));

        ReserveFifoResult result = allocationService.reserveFifo(command("120"));

        verify(postingService, never()).reserve(any(ReserveCommand.class));
        assertEquals(0, BigDecimal.ZERO.compareTo(result.getLockedQty()), String.valueOf(result.getLockedQty()));
        assertTrue(result.getReservations().isEmpty());
    }

    @Test
    void nullMaterialIdKeepsOriginalBindingBehaviour()
    {
        // 防御：命令缺物料时不查主档也不误删候选（下游 reserve 负责拒绝）
        InventoryBalance candidate = balance(EMPTY_LOT_BALANCE_ID, "", "100");
        when(balanceMapper.selectList(any())).thenReturn(new ArrayList<>(List.of(candidate)));
        when(postingService.reserve(any(ReserveCommand.class))).thenReturn(new InventoryReservation());

        ReserveFifoCommand command = command("30");
        command.setMaterialId(null);
        ReserveFifoResult result = allocationService.reserveFifo(command);

        verify(materialInfoFiller, never()).loadMaterials(any());
        assertEquals(0, new BigDecimal("30").compareTo(result.getLockedQty()));
    }

    private void stubMaterial(String isBatch)
    {
        Material material = new Material();
        material.setId(MATERIAL_ID);
        material.setIsBatch(isBatch);
        when(materialInfoFiller.loadMaterials(any())).thenReturn(Collections.singletonMap(MATERIAL_ID, material));
    }

    private ReserveFifoCommand command(String needQty)
    {
        ReserveFifoCommand command = new ReserveFifoCommand();
        command.setMaterialId(MATERIAL_ID);
        command.setWarehouseSiteId(WAREHOUSE_ID);
        command.setNeedQty(new BigDecimal(needQty));
        command.setSourceDocType("PRODUCTION_ORDER");
        command.setSourceDocId(777L);
        command.setSourceDocNo("MO-202612-00046");
        command.setSourceLineId(888L);
        command.setOperator("tester");
        return command;
    }

    private InventoryBalance balance(Long id, String lotNo, String availableQty)
    {
        InventoryBalance balance = new InventoryBalance();
        balance.setId(id);
        balance.setMaterialId(MATERIAL_ID);
        balance.setWarehouseSiteId(WAREHOUSE_ID);
        balance.setLotNo(lotNo);
        balance.setStockStatus("AVAILABLE");
        balance.setAvailableQty(new BigDecimal(availableQty));
        return balance;
    }
}
