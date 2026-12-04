package com.bory.outsource.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.alibaba.fastjson2.JSON;
import com.bory.common.exception.ServiceException;
import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.OsOrderChange;
import com.bory.outsource.domain.OsOrderDetail;
import com.bory.outsource.domain.OsReceipt;
import com.bory.outsource.domain.OsReceiptDetail;
import com.bory.outsource.domain.dto.OsChangeLineDTO;
import com.bory.outsource.mapper.OsOrderChangeMapper;
import com.bory.outsource.mapper.OsOrderDetailMapper;
import com.bory.outsource.mapper.OsOrderMapper;
import com.bory.outsource.mapper.OsOrderMaterialMapper;
import com.bory.outsource.mapper.OsReceiptDetailMapper;
import com.bory.outsource.mapper.OsReceiptMapper;
import com.bory.outsource.service.impl.OutsourceOrderChangeServiceImpl;
import com.bory.outsource.support.OutsourceTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 变更审批在途守卫单测：spec §5.7.3 变更后计划量不得低于已收货+在途（草稿收货量）。
 *
 * @author bory
 * @date 2026-12-03
 */
class OutsourceOrderChangeServiceImplTest
{
    private OsOrderChange change;
    private OsOrder order;
    private OsOrderDetail detail;
    private final List<OsOrderChange> changeUpdates = new ArrayList<>();
    private final List<OsOrder> orderUpdates = new ArrayList<>();

    @BeforeEach
    void setUp()
    {
        change = new OsOrderChange();
        change.setId(501L);
        change.setOrderId(201L);
        change.setAuditStatus("DRAFT");

        order = new OsOrder();
        order.setId(201L);
        order.setOrderNo("OO-INTRANSIT");
        order.setOrderStatus("APPROVED");

        detail = new OsOrderDetail();
        detail.setId(401L);
        detail.setOrderId(201L);
        detail.setLineNo(1);
        detail.setPlanQty(new BigDecimal("100"));
        detail.setReceivedQty(new BigDecimal("40"));
        detail.setUnitPrice(BigDecimal.ZERO);
        detail.setTaxRate(BigDecimal.ZERO);
    }

    private void snapshot(String planQty)
    {
        OsChangeLineDTO line = new OsChangeLineDTO();
        line.setOrderDetailId(401L);
        line.setPlanQty(new BigDecimal(planQty));
        line.setUnitPrice(new BigDecimal("10"));
        change.setAfterSnapshot(JSON.toJSONString(List.of(line)));
    }

    private OutsourceOrderChangeServiceImpl buildService(boolean hasDraftReceipt) throws Exception
    {
        OsReceipt draft = new OsReceipt();
        draft.setId(301L);
        draft.setOrderId(201L);
        draft.setReceiptStatus("DRAFT");
        OsReceiptDetail draftDetail = new OsReceiptDetail();
        draftDetail.setId(302L);
        draftDetail.setReceiptId(301L);
        draftDetail.setOrderDetailId(401L);
        draftDetail.setQty(new BigDecimal("60"));

        OutsourceOrderChangeServiceImpl impl = new OutsourceOrderChangeServiceImpl();
        OutsourceTestSupport.inject(impl, "changeMapper", OutsourceTestSupport.proxy(OsOrderChangeMapper.class,
                (proxy, method, args) -> {
                    if ("selectByIdForUpdate".equals(method.getName()))
                    {
                        return change;
                    }
                    if ("updateById".equals(method.getName()))
                    {
                        changeUpdates.add((OsOrderChange) args[0]);
                        return 1;
                    }
                    return null;
                }));
        OutsourceTestSupport.inject(impl, "orderMapper", OutsourceTestSupport.proxy(OsOrderMapper.class,
                (proxy, method, args) -> {
                    if ("selectByIdForUpdate".equals(method.getName()))
                    {
                        return order;
                    }
                    if ("updateById".equals(method.getName()))
                    {
                        orderUpdates.add((OsOrder) args[0]);
                        return 1;
                    }
                    return null;
                }));
        OutsourceTestSupport.inject(impl, "detailMapper", OutsourceTestSupport.proxy(OsOrderDetailMapper.class,
                (proxy, method, args) -> {
                    if ("selectList".equals(method.getName()))
                    {
                        return List.of(detail);
                    }
                    if ("updateById".equals(method.getName()))
                    {
                        return 1;
                    }
                    return null;
                }));
        OutsourceTestSupport.inject(impl, "materialMapper", OutsourceTestSupport.proxy(OsOrderMaterialMapper.class,
                (proxy, method, args) -> {
                    if ("selectList".equals(method.getName()))
                    {
                        return List.of();
                    }
                    if ("updateById".equals(method.getName()))
                    {
                        return 1;
                    }
                    return null;
                }));
        OutsourceTestSupport.inject(impl, "receiptMapper", OutsourceTestSupport.proxy(OsReceiptMapper.class,
                (proxy, method, args) -> {
                    if ("selectList".equals(method.getName()))
                    {
                        return hasDraftReceipt ? List.of(draft) : List.of();
                    }
                    return null;
                }));
        OutsourceTestSupport.inject(impl, "receiptDetailMapper",
                OutsourceTestSupport.proxy(OsReceiptDetailMapper.class, (proxy, method, args) -> {
                    if ("selectList".equals(method.getName()))
                    {
                        return hasDraftReceipt ? List.of(draftDetail) : List.of();
                    }
                    return null;
                }));
        return impl;
    }

    @Test
    @DisplayName("变更后计划量低于已收货+在途（40+60）被拒")
    void approveRejectsPlanBelowReceivedPlusInTransit() throws Exception
    {
        snapshot("50");
        OutsourceOrderChangeServiceImpl service = buildService(true);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.approveChange(501L, "tester"));
        assertEquals(true, ex.getMessage().contains("OS_ORDER_CHANGE_QTY_BELOW_IN_TRANSIT"),
                ex.getMessage());
        assertEquals(true, ex.getMessage().contains("100"), ex.getMessage());
        assertEquals(0, changeUpdates.size());
    }

    @Test
    @DisplayName("变更后计划量等于已收货+在途（40+60）放行并按新单价回写总额")
    void approveAllowsPlanEqualReceivedPlusInTransit() throws Exception
    {
        snapshot("100");
        OutsourceOrderChangeServiceImpl service = buildService(true);

        service.approveChange(501L, "tester");

        assertEquals(1, changeUpdates.size());
        assertEquals("APPROVED", changeUpdates.get(0).getAuditStatus());
        assertEquals(1, orderUpdates.size());
        assertNotNull(orderUpdates.get(0).getTotalAmount());
        assertEquals(0, new BigDecimal("1000.00").compareTo(orderUpdates.get(0).getTotalAmount()));
    }

    @Test
    @DisplayName("无在途时仅受已收货约束：50 ≥ 40 放行")
    void approveAllowsPlanAboveReceivedWhenNoInTransit() throws Exception
    {
        snapshot("50");
        OutsourceOrderChangeServiceImpl service = buildService(false);

        service.approveChange(501L, "tester");

        assertEquals(1, changeUpdates.size());
        assertEquals("APPROVED", changeUpdates.get(0).getAuditStatus());
    }
}
