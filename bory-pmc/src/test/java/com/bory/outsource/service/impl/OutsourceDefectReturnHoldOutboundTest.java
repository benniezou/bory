package com.bory.outsource.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.inventory.domain.dto.OutboundCommand;
import com.bory.inventory.service.IInventoryPostingService;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.outsource.domain.OsMaterialReturn;
import com.bory.outsource.domain.OsMaterialReturnDetail;
import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.OsOrderDetail;
import com.bory.outsource.domain.OsOrderMaterial;
import com.bory.outsource.mapper.OsOrderDetailMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 不良退修（0185）：确认退修须以 HOLD 状态从本厂仓出库，
 * 过账命令须显式携带 HOLD 白名单，否则 0157 默认仅放行 AVAILABLE 会阻断该路径。
 */
@ExtendWith(MockitoExtension.class)
class OutsourceDefectReturnHoldOutboundTest
{
    private static final Long RETURN_ID = 9001L;
    private static final String RETURN_NO = "OR-202612-0009";
    private static final Long ORDER_ID = 6001L;
    private static final Long ORDER_DETAIL_ID = 7001L;
    private static final Long ORDER_MATERIAL_ID = 8001L;
    private static final Long MATERIAL_ID = 5001L;
    private static final Long WAREHOUSE_ID = 100L;
    private static final Long ZONE_ID = 110L;
    private static final Long LOCATION_ID = 111L;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, OsOrderDetail.class);
    }

    @Mock
    private OsOrderDetailMapper orderDetailMapper;

    @Mock
    private MaterialInfoFiller materialInfoFiller;

    @Mock
    private IInventoryPostingService postingService;

    @InjectMocks
    private OutsourceReturnServiceImpl service;

    @Test
    void defectReturnIssuesHoldStockWithExplicitWhitelist() throws Exception
    {
        OsMaterialReturn materialReturn = new OsMaterialReturn();
        materialReturn.setId(RETURN_ID);
        materialReturn.setReturnNo(RETURN_NO);
        materialReturn.setWarehouseId(WAREHOUSE_ID);
        materialReturn.setReturnDate(LocalDate.of(2026, 12, 12));
        OsOrder order = new OsOrder();
        order.setId(ORDER_ID);
        order.setOrderNo("OS-202612-0006");
        OsMaterialReturnDetail detail = new OsMaterialReturnDetail();
        detail.setId(9101L);
        detail.setReturnId(RETURN_ID);
        detail.setLineNo(1);
        detail.setOrderMaterialId(ORDER_MATERIAL_ID);
        detail.setMaterialId(MATERIAL_ID);
        detail.setMaterialCode("MAT-DEF-1");
        detail.setMaterialName("不良退修成品");
        detail.setQty(new BigDecimal("3"));
        detail.setZoneSiteId(ZONE_ID);
        detail.setLocationSiteId(LOCATION_ID);
        OsOrderMaterial material = new OsOrderMaterial();
        material.setId(ORDER_MATERIAL_ID);
        material.setOrderId(ORDER_ID);
        material.setOrderDetailId(ORDER_DETAIL_ID);
        Map<Long, OsOrderMaterial> materialById = new LinkedHashMap<>();
        materialById.put(ORDER_MATERIAL_ID, material);
        OsOrderDetail orderDetail = new OsOrderDetail();
        orderDetail.setId(ORDER_DETAIL_ID);
        orderDetail.setOrderId(ORDER_ID);
        orderDetail.setMaterialId(MATERIAL_ID);
        orderDetail.setMaterialCode("MAT-DEF-1");
        orderDetail.setUnitName("件");
        orderDetail.setReceivedQty(new BigDecimal("5"));
        when(orderDetailMapper.selectList(any())).thenReturn(List.of(orderDetail));
        // 0323 批次口径：主档缺失按不管控批次处理，HOLD 出库行为空批次
        when(materialInfoFiller.loadMaterials(any())).thenReturn(Map.of());
        when(postingService.postOutbound(any())).thenReturn(1);

        invokeConfirmDefectReturn(materialReturn, order, List.of(detail), materialById);

        ArgumentCaptor<OutboundCommand> command = ArgumentCaptor.forClass(OutboundCommand.class);
        verify(postingService, times(1)).postOutbound(command.capture());
        OutboundCommand outbound = command.getValue();
        assertEquals("OUTSOURCE_DEFECT_RETURN", outbound.getDocType());
        assertEquals(RETURN_NO, outbound.getDocNo());
        assertTrue(outbound.getAllowedStockStatuses().contains("HOLD"));
        assertTrue(outbound.getAllowedStockStatuses().contains("AVAILABLE"));
        assertEquals(1, outbound.getLines().size());
        assertEquals("HOLD", outbound.getLines().get(0).getStockStatus());

        ArgumentCaptor<OsOrderDetail> detailUpdate = ArgumentCaptor.forClass(OsOrderDetail.class);
        verify(orderDetailMapper, times(1)).updateById(detailUpdate.capture());
        assertEquals(ORDER_DETAIL_ID, detailUpdate.getValue().getId());
        assertEquals(0, detailUpdate.getValue().getReceivedQty().compareTo(new BigDecimal("2")));
    }

    private void invokeConfirmDefectReturn(OsMaterialReturn materialReturn, OsOrder order,
            List<OsMaterialReturnDetail> details, Map<Long, OsOrderMaterial> materialById) throws Exception
    {
        Method method = OutsourceReturnServiceImpl.class.getDeclaredMethod("confirmDefectReturn",
                OsMaterialReturn.class, OsOrder.class, List.class, Map.class, String.class);
        method.setAccessible(true);
        try
        {
            method.invoke(service, materialReturn, order, details, materialById, "tester");
        }
        catch (InvocationTargetException e)
        {
            if (e.getTargetException() instanceof RuntimeException runtime)
            {
                throw runtime;
            }
            throw e;
        }
    }
}
