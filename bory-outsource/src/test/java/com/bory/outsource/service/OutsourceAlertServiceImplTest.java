package com.bory.outsource.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationHandler;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.outsource.domain.OsAlertLog;
import com.bory.outsource.domain.OsOrder;
import com.bory.outsource.domain.OsOrderMaterial;
import com.bory.outsource.domain.OsOrderMold;
import com.bory.outsource.mapper.OsAlertLogMapper;
import com.bory.outsource.mapper.OsOrderMapper;
import com.bory.outsource.mapper.OsOrderMaterialMapper;
import com.bory.outsource.mapper.OsOrderMoldMapper;
import com.bory.outsource.service.impl.OutsourceAlertServiceImpl;
import com.bory.outsource.support.OutsourceTestSupport;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

/**
 * 预警服务单测：五类巡检 upsert、已关闭重开、自动消警、人工处理与并发撞键。
 *
 * @author bory
 * @date 2026-12-02
 */
class OutsourceAlertServiceImplTest
{
    private final Map<String, OsAlertLog> alertByKey = new LinkedHashMap<>();

    private final Map<Long, OsAlertLog> alertById = new LinkedHashMap<>();

    private final List<OsAlertLog> inserted = new ArrayList<>();

    private final List<OsAlertLog> updatesById = new ArrayList<>();

    private final List<LambdaUpdateWrapper<OsAlertLog>> updateWrappers = new ArrayList<>();

    private final List<OsOrder> deliveryOverdueOrders = new ArrayList<>();

    private final List<OsOrder> deliveryDueOrders = new ArrayList<>();

    private final List<OsOrder> shortageOrders = new ArrayList<>();

    private final Map<Long, List<OsOrderMaterial>> shortageMaterials = new LinkedHashMap<>();

    private final List<OsOrderMaterial> overLossMaterials = new ArrayList<>();

    private final List<OsOrderMold> lifeMolds = new ArrayList<>();

    private final Map<Long, OsOrder> allOrders = new LinkedHashMap<>();

    private final AtomicLong ids = new AtomicLong(7000);

    private final AtomicLong codeSeq = new AtomicLong();

    private boolean duplicateOnInsert;

    private OsAlertLog duplicateExisting;

    private Object pageWrapper;

    private OutsourceAlertServiceImpl service;

    @BeforeEach
    void setUp() throws Exception
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                OsAlertLog.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                OsOrder.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                OsOrderMaterial.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                OsOrderMold.class);

        service = new OutsourceAlertServiceImpl();
        OutsourceTestSupport.inject(service, "alertLogMapper", alertLogMapper());
        OutsourceTestSupport.inject(service, "orderMapper", orderMapper());
        OutsourceTestSupport.inject(service, "orderMaterialMapper", orderMaterialMapper());
        OutsourceTestSupport.inject(service, "orderMoldMapper", orderMoldMapper());
        OutsourceTestSupport.inject(service, "businessCodeService", businessCodeService());
    }

    private OsOrder order(Long id, String orderNo, Long supplierId, LocalDate expectedDate, String status)
    {
        OsOrder order = new OsOrder();
        order.setId(id);
        order.setOrderNo(orderNo);
        order.setSupplierId(supplierId);
        order.setExpectedDate(expectedDate);
        order.setOrderStatus(status);
        allOrders.put(id, order);
        return order;
    }

    private OsOrderMaterial material(Long id, Long orderId, Long detailId, int lineNo, String code,
            String issued, String plan, String consumed)
    {
        OsOrderMaterial material = new OsOrderMaterial();
        material.setId(id);
        material.setOrderId(orderId);
        material.setOrderDetailId(detailId);
        material.setLineNo(lineNo);
        material.setSupplyMode("COMPANY");
        material.setMaterialCode(code);
        material.setMaterialName(code + "-名称");
        material.setIssuedQty(new BigDecimal(issued));
        material.setPlanQty(new BigDecimal(plan));
        material.setConsumedQty(new BigDecimal(consumed));
        return material;
    }

    private OsOrderMold mold(Long id, Long orderId, Long detailId, String code, int life, int accumulated)
    {
        OsOrderMold mold = new OsOrderMold();
        mold.setId(id);
        mold.setOrderId(orderId);
        mold.setOrderDetailId(detailId);
        mold.setAssetId(id + 1000);
        mold.setAssetCode(code);
        mold.setAssetName(code + "-模具");
        mold.setMoldOwner("COMPANY");
        mold.setLifeShots(life);
        mold.setAccumulatedShots(accumulated);
        mold.setMoldStatus("AT_SUPPLIER");
        return mold;
    }

    private OsAlertLog alert(Long id, String type, String key, String status)
    {
        OsAlertLog alert = new OsAlertLog();
        alert.setId(id);
        alert.setAlertNo("OSA-" + id);
        alert.setAlertType(type);
        alert.setAlertLevel("WARN");
        alert.setAlertKey(key);
        alert.setAlertMessage("旧消息");
        alert.setAlertDate(LocalDate.of(2026, 11, 1));
        alert.setHandleStatus(status);
        alertByKey.put(key, alert);
        alertById.put(id, alert);
        return alert;
    }

    @Test
    @DisplayName("巡检：五类预警按 key/级别/明细落库")
    void monitorCreatesAllFiveAlertTypes()
    {
        LocalDate today = LocalDate.now();
        OsOrder overdue = order(1L, "OS-1", 11L, today.minusDays(1), "IN_PROGRESS");
        OsOrder due = order(2L, "OS-2", 12L, today.plusDays(3), "APPROVED");
        OsOrder shortage = order(3L, "OS-3", 13L, today.plusDays(5), "IN_PROGRESS");
        deliveryOverdueOrders.add(overdue);
        deliveryDueOrders.add(due);
        shortageOrders.add(shortage);
        shortageMaterials.put(3L, List.of(material(301L, 3L, 31L, 1, "M-1", "2", "5", "0")));
        overLossMaterials.add(material(401L, 1L, 41L, 1, "M-2", "10", "10", "12"));
        lifeMolds.add(mold(501L, 3L, 33L, "MOLD-A", 1000, 1000));

        service.monitor();

        assertEquals(5, inserted.size());
        Map<String, OsAlertLog> byKey = new LinkedHashMap<>();
        for (OsAlertLog alert : inserted)
        {
            byKey.put(alert.getAlertKey(), alert);
            assertTrue(alert.getAlertNo().startsWith("OSA-"), alert.getAlertNo());
            assertEquals("UNHANDLED", alert.getHandleStatus());
            assertEquals(today, alert.getAlertDate());
            assertEquals("SYSTEM", alert.getCreateBy());
        }

        OsAlertLog overdueAlert = byKey.get("1:DELIVERY_OVERDUE:1");
        assertNotNull(overdueAlert);
        assertEquals("ERROR", overdueAlert.getAlertLevel());
        assertEquals(11L, overdueAlert.getSupplierId());
        assertTrue(overdueAlert.getAlertMessage().contains("交付已逾期"), overdueAlert.getAlertMessage());

        OsAlertLog dueAlert = byKey.get("2:DELIVERY_DUE:2");
        assertNotNull(dueAlert);
        assertEquals("WARN", dueAlert.getAlertLevel());
        assertTrue(dueAlert.getAlertMessage().contains("3 天内到期"), dueAlert.getAlertMessage());

        OsAlertLog shortageAlert = byKey.get("3:MATERIAL_SHORTAGE:301");
        assertNotNull(shortageAlert);
        assertEquals("WARN", shortageAlert.getAlertLevel());
        assertEquals(31L, shortageAlert.getOrderDetailId());
        assertEquals(13L, shortageAlert.getSupplierId());
        assertTrue(shortageAlert.getAlertMessage().contains("缺料"), shortageAlert.getAlertMessage());

        OsAlertLog overLossAlert = byKey.get("1:OVER_LOSS:401");
        assertNotNull(overLossAlert);
        assertEquals("ERROR", overLossAlert.getAlertLevel());
        assertEquals(41L, overLossAlert.getOrderDetailId());
        assertTrue(overLossAlert.getAlertMessage().contains("超损"), overLossAlert.getAlertMessage());

        OsAlertLog lifeAlert = byKey.get("3:MOLD_LIFE:501");
        assertNotNull(lifeAlert);
        assertEquals("ERROR", lifeAlert.getAlertLevel());
        assertEquals(33L, lifeAlert.getOrderDetailId());
        assertTrue(lifeAlert.getAlertMessage().contains("已达寿命"), lifeAlert.getAlertMessage());
        assertEquals(0, updateWrappers.size());
    }

    @Test
    @DisplayName("巡检：已关闭预警重开并刷新消息，未关闭预警不动")
    void monitorReopensClosedAndSkipsUnhandled()
    {
        LocalDate today = LocalDate.now();
        OsOrder overdue = order(1L, "OS-1", 11L, today.minusDays(1), "IN_PROGRESS");
        deliveryOverdueOrders.add(overdue);
        alert(9901L, "DELIVERY_OVERDUE", "1:DELIVERY_OVERDUE:1", "CLOSED");

        OsOrder shortage = order(3L, "OS-3", 13L, today.plusDays(5), "IN_PROGRESS");
        shortageOrders.add(shortage);
        shortageMaterials.put(3L, List.of(material(301L, 3L, 31L, 1, "M-1", "2", "5", "0")));
        alert(9902L, "MATERIAL_SHORTAGE", "3:MATERIAL_SHORTAGE:301", "UNHANDLED");

        service.monitor();

        assertEquals(0, inserted.size());
        assertEquals(1, updateWrappers.size());
        LambdaUpdateWrapper<OsAlertLog> wrapper = updateWrappers.get(0);
        String sqlSet = wrapper.getSqlSet();
        String sqlSegment = wrapper.getSqlSegment();
        assertTrue(sqlSet.contains("handle_status"), sqlSet);
        assertTrue(sqlSet.contains("handled_by"), sqlSet);
        assertTrue(sqlSet.contains("handled_time"), sqlSet);
        assertTrue(sqlSet.contains("update_time"), sqlSet);
        assertEquals("UNHANDLED", paramAfter(sqlSet, "handle_status", wrapper), sqlSet);
        assertEquals("CLOSED", paramAfter(sqlSegment, "handle_status", wrapper), sqlSegment);
        assertEquals(2L, wrapper.getParamNameValuePairs().values().stream().filter(v -> v == null).count(),
                "重开必须把 handled_by / handled_time 置空");
        assertTrue(wrapper.getParamNameValuePairs().containsValue("UNHANDLED"), sqlSet);
        assertTrue(wrapper.getParamNameValuePairs().containsValue("ERROR"), sqlSet);
        assertTrue(wrapper.getParamNameValuePairs().containsValue(today), sqlSet);
        boolean messageRefreshed = false;
        for (Object value : wrapper.getParamNameValuePairs().values())
        {
            if (value instanceof String && ((String) value).contains("交付已逾期"))
            {
                messageRefreshed = true;
            }
        }
        assertTrue(messageRefreshed, sqlSet);
        assertTrue(sqlSegment.contains("handle_status"), sqlSegment);
        assertEquals(0, updatesById.size());
    }

    @Test
    @DisplayName("巡检：条件解除后同类 UNHANDLED 预警置 CLOSED")
    void monitorClosesStaleActiveAlerts()
    {
        alert(9911L, "DELIVERY_OVERDUE", "9:DELIVERY_OVERDUE:9", "UNHANDLED");
        alert(9912L, "DELIVERY_DUE", "9:DELIVERY_DUE:9", "UNHANDLED");
        alert(9913L, "MATERIAL_SHORTAGE", "9:MATERIAL_SHORTAGE:9", "UNHANDLED");
        alert(9914L, "OVER_LOSS", "9:OVER_LOSS:9", "UNHANDLED");
        alert(9915L, "MOLD_LIFE", "9:MOLD_LIFE:9", "UNHANDLED");

        service.monitor();

        assertEquals(0, inserted.size());
        assertEquals(5, updateWrappers.size());
        for (LambdaUpdateWrapper<OsAlertLog> wrapper : updateWrappers)
        {
            String sqlSet = wrapper.getSqlSet();
            String sqlSegment = wrapper.getSqlSegment();
            assertTrue(sqlSet.contains("handle_status"), sqlSet);
            assertTrue(sqlSet.contains("update_time"), sqlSet);
            assertEquals("CLOSED", paramAfter(sqlSet, "handle_status", wrapper), sqlSet);
            assertEquals("UNHANDLED", paramAfter(sqlSegment, "handle_status", wrapper), sqlSegment);
            assertTrue(wrapper.getParamNameValuePairs().containsValue("SYSTEM"), sqlSet);
            assertTrue(sqlSegment.contains("handle_status"), sqlSegment);
        }
        assertEquals(0, updatesById.size());
    }

    @Test
    @DisplayName("巡检：并发撞 alert_key 且已关闭时重开")
    void monitorReopensWhenDuplicateKeyHitsClosedRow()
    {
        LocalDate today = LocalDate.now();
        deliveryOverdueOrders.add(order(1L, "OS-1", 11L, today.minusDays(1), "IN_PROGRESS"));
        duplicateOnInsert = true;
        duplicateExisting = alert(9921L, "DELIVERY_OVERDUE", "1:DELIVERY_OVERDUE:1", "CLOSED");

        service.monitor();

        assertEquals(0, inserted.size());
        assertEquals(1, updateWrappers.size());
    }

    @Test
    @DisplayName("人工处理：UNHANDLED 置 HANDLED 并记录处理人/时间")
    void handleAlertMarksHandled()
    {
        alert(700L, "OVER_LOSS", "1:OVER_LOSS:401", "UNHANDLED");

        service.handleAlert(700L, "alice");

        assertEquals(1, updatesById.size());
        OsAlertLog update = updatesById.get(0);
        assertEquals("HANDLED", update.getHandleStatus());
        assertEquals("alice", update.getHandledBy());
        assertNotNull(update.getHandledTime());
        assertEquals("alice", update.getUpdateBy());
    }

    @Test
    @DisplayName("人工处理：非 UNHANDLED 拒绝")
    void handleAlertRejectsNonUnhandled()
    {
        alert(701L, "OVER_LOSS", "1:OVER_LOSS:402", "HANDLED");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.handleAlert(701L, "alice"));

        assertTrue(ex.getMessage().contains("OS_ALERT_STATUS_INVALID"), ex.getMessage());
        assertEquals(0, updatesById.size());
    }

    @Test
    @DisplayName("人工处理：预警不存在拒绝")
    void handleAlertRejectsMissing()
    {
        ServiceException ex = assertThrows(ServiceException.class, () -> service.handleAlert(999L, "alice"));

        assertTrue(ex.getMessage().contains("OS_ALERT_NOT_FOUND"), ex.getMessage());
    }

    @Test
    @DisplayName("分页：按订单/状态/类型/日期范围过滤")
    void selectAlertPageFilters()
    {
        alert(710L, "OVER_LOSS", "1:OVER_LOSS:401", "UNHANDLED");
        Page<OsAlertLog> page = new Page<>(1, 10);
        OsAlertLog query = new OsAlertLog();
        query.setOrderId(1L);
        query.setHandleStatus("UNHANDLED");
        query.setAlertType("OVER_LOSS");
        query.getParams().put("beginTime", "2026-11-01");
        query.getParams().put("endTime", "2026-11-30");

        service.selectAlertPage(page, query);

        assertEquals(1, page.getRecords().size());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) pageWrapper;
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("order_id"), sql);
        assertTrue(sql.contains("handle_status"), sql);
        assertTrue(sql.contains("alert_type"), sql);
        assertTrue(sql.contains("alert_date"), sql);
        assertTrue(wrapper.getParamNameValuePairs().containsValue(LocalDate.of(2026, 11, 1)), sql);
        assertTrue(wrapper.getParamNameValuePairs().containsValue(LocalDate.of(2026, 12, 1)), sql);
    }

    private OsAlertLogMapper alertLogMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            String name = method.getName();
            if ("selectByAlertKey".equals(name))
            {
                String key = (String) args[0];
                if (duplicateOnInsert)
                {
                    return null;
                }
                return alertByKey.get(key);
            }
            if ("selectByAlertKeyForUpdate".equals(name))
            {
                return duplicateOnInsert ? duplicateExisting : alertByKey.get((String) args[0]);
            }
            if ("selectActiveByType".equals(name))
            {
                String type = (String) args[0];
                List<OsAlertLog> result = new ArrayList<>();
                for (OsAlertLog alert : alertByKey.values())
                {
                    if (type.equals(alert.getAlertType()) && "UNHANDLED".equals(alert.getHandleStatus()))
                    {
                        result.add(alert);
                    }
                }
                return result;
            }
            if ("selectByIdForUpdate".equals(name) || "selectById".equals(name))
            {
                return alertById.get((Long) args[0]);
            }
            if ("insert".equals(name))
            {
                if (duplicateOnInsert)
                {
                    throw new DuplicateKeyException("uk_os_alert_key");
                }
                OsAlertLog insert = (OsAlertLog) args[0];
                if (insert.getId() == null)
                {
                    insert.setId(ids.incrementAndGet());
                }
                inserted.add(insert);
                alertByKey.put(insert.getAlertKey(), insert);
                alertById.put(insert.getId(), insert);
                return 1;
            }
            if ("updateById".equals(name))
            {
                OsAlertLog update = (OsAlertLog) args[0];
                updatesById.add(update);
                OsAlertLog stored = alertById.get(update.getId());
                if (stored != null && update.getHandleStatus() != null)
                {
                    stored.setHandleStatus(update.getHandleStatus());
                }
                return 1;
            }
            if ("update".equals(name))
            {
                updateWrappers.add((LambdaUpdateWrapper<OsAlertLog>) args[1]);
                return 1;
            }
            if ("selectPage".equals(name))
            {
                pageWrapper = args[1];
                Page<OsAlertLog> page = (Page<OsAlertLog>) args[0];
                page.setRecords(new ArrayList<>(alertByKey.values()));
                return page;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsAlertLogMapper.class, handler);
    }

    private OsOrderMapper orderMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            String name = method.getName();
            if ("selectList".equals(name))
            {
                String sql = ((AbstractWrapper<?, ?, ?>) args[0]).getSqlSegment();
                if (sql.contains("expected_date ="))
                {
                    assertTrue(sql.contains("NOT IN"), sql);
                    return new ArrayList<>(deliveryDueOrders);
                }
                if (sql.contains("NOT IN"))
                {
                    assertTrue(sql.contains("expected_date <"), sql);
                    return new ArrayList<>(deliveryOverdueOrders);
                }
                assertTrue(sql.contains("order_status ="), sql);
                assertTrue(sql.contains("expected_date <="), sql);
                return new ArrayList<>(shortageOrders);
            }
            if ("selectBatchIds".equals(name))
            {
                List<OsOrder> result = new ArrayList<>();
                for (Long id : (Collection<Long>) args[0])
                {
                    OsOrder order = allOrders.get(id);
                    if (order != null)
                    {
                        result.add(order);
                    }
                }
                return result;
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsOrderMapper.class, handler);
    }

    private OsOrderMaterialMapper orderMaterialMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectList".equals(method.getName()))
            {
                AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) args[0];
                String sql = wrapper.getSqlSegment();
                if (sql.contains("issued_qty < plan_qty"))
                {
                    assertTrue(sql.contains("supply_mode"), sql);
                    assertTrue(sql.contains("order_id"), sql);
                    Long orderId = firstLongParam(wrapper);
                    List<OsOrderMaterial> result = shortageMaterials.get(orderId);
                    return result == null ? new ArrayList<>() : new ArrayList<>(result);
                }
                assertTrue(sql.contains("consumed_qty > plan_qty"), sql);
                return new ArrayList<>(overLossMaterials);
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsOrderMaterialMapper.class, handler);
    }

    private OsOrderMoldMapper orderMoldMapper()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("selectList".equals(method.getName()))
            {
                return new ArrayList<>(lifeMolds);
            }
            return null;
        };
        return OutsourceTestSupport.proxy(OsOrderMoldMapper.class, handler);
    }

    private IBusinessCodeService businessCodeService()
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("generate".equals(method.getName()))
            {
                return "OSA-" + codeSeq.incrementAndGet();
            }
            return null;
        };
        return OutsourceTestSupport.proxy(IBusinessCodeService.class, handler);
    }

    private static Long firstLongParam(AbstractWrapper<?, ?, ?> wrapper)
    {
        for (Object value : wrapper.getParamNameValuePairs().values())
        {
            if (value instanceof Long)
            {
                return (Long) value;
            }
        }
        return null;
    }

    /**
     * 从 SQL 片段中取指定列后第一个占位符对应的参数值。
     */
    private static Object paramAfter(String sql, String column, LambdaUpdateWrapper<OsAlertLog> wrapper)
    {
        int columnIndex = sql.indexOf(column);
        int refStart = sql.indexOf("#{", columnIndex);
        int refEnd = sql.indexOf("}", refStart);
        String reference = sql.substring(refStart + 2, refEnd);
        return wrapper.getParamNameValuePairs().get(reference.substring(reference.lastIndexOf('.') + 1));
    }
}
