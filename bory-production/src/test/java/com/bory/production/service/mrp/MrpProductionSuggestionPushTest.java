package com.bory.production.service.mrp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import com.bory.production.domain.MrpPlanRun;
import com.bory.production.domain.MrpProductionSuggestion;
import com.bory.production.domain.ProductionOrder;
import com.bory.production.domain.ProductionOrderMrpRel;
import com.bory.production.domain.dto.MrpPushRequest;
import com.bory.production.domain.vo.MrpPushResultVO;
import com.bory.production.mapper.MrpPlanRunMapper;
import com.bory.production.mapper.MrpProductionSuggestionMapper;
import com.bory.production.mapper.ProductionOrderMapper;
import com.bory.production.mapper.ProductionOrderMrpRelMapper;
import com.bory.production.service.IProductionOrderService;
import com.bory.production.service.impl.MrpProductionSuggestionServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 生产建议下推单测：合单数量口径与工单-建议关系幂等。
 * <p>
 * 历史缺陷：分组壳对象在构造器里先塞首行、computeIfAbsent 后又 add 一次，
 * 导致首行重复计数（计划量翻倍）并重复插 rel 撞 uk_pomr_suggestion。
 * 这里用动态代理替身验证「一条建议只算一次、只落一行关系」。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
class MrpProductionSuggestionPushTest
{
    private static final long ROOT_MO_ID = 9001L;

    private static final long WORKSHOP_SITE_ID = 88L;

    private static final long PLAN_RUN_ID = 7001L;

    @Test
    @DisplayName("单条建议下推：计划量不翻倍、建议只转换一次、rel 只落一行")
    void singleSuggestionPushedOnce() throws Exception
    {
        Fixture fixture = new Fixture(List.of(suggestion(11L, 10)));
        fixture.push(List.of(11L));

        assertEquals(1, fixture.result.getOrderCount());
        assertEquals(1, fixture.result.getSuggestionCount());
        assertEquals(1, fixture.orders.size());
        assertEquals(0, fixture.orders.get(0).getPlanQty().compareTo(new BigDecimal("10")));
        assertEquals(1, fixture.convertedIds.size());
        assertEquals(1, fixture.relInserts.size());
        assertEquals(Long.valueOf(11L), fixture.relInserts.get(0).getSuggestionId());
        assertEquals(Long.valueOf(WORKSHOP_SITE_ID), fixture.orders.get(0).getWorkshopSiteId());
    }

    @Test
    @DisplayName("同物料同层级同周同父工单：两条建议合并一张工单，数量相加、各落一行 rel")
    void sameGroupSuggestionsMerged() throws Exception
    {
        Fixture fixture = new Fixture(List.of(suggestion(21L, 10), suggestion(22L, 5)));
        fixture.push(List.of(21L, 22L));

        assertEquals(1, fixture.result.getOrderCount());
        assertEquals(2, fixture.result.getSuggestionCount());
        assertEquals(0, fixture.orders.get(0).getPlanQty().compareTo(new BigDecimal("15")));
        assertEquals(2, fixture.convertedIds.size());
        assertEquals(2, fixture.relInserts.size());
        assertEquals(List.of("MPS-TEST-00021", "MPS-TEST-00022"), fixture.result.getOrders().get(0)
                .getSuggestionNos());
    }

    @Test
    @DisplayName("已下推过的建议再次提交：预查拦截，不再建单")
    void alreadyPushedRejected() throws Exception
    {
        Fixture fixture = new Fixture(List.of(suggestion(31L, 10)));
        fixture.relCount.set(1);

        boolean rejected = false;
        try
        {
            fixture.push(List.of(31L));
        }
        catch (RuntimeException e)
        {
            rejected = true;
        }
        assertTrue(rejected);
        assertEquals(0, fixture.orders.size());
        assertEquals(0, fixture.relInserts.size());
    }

    @Test
    @DisplayName("无父建议的工单不挂父单号")
    void topLevelOrderHasNoParent() throws Exception
    {
        Fixture fixture = new Fixture(List.of(suggestion(41L, 3)));
        fixture.push(List.of(41L));

        assertNull(fixture.orders.get(0).getParentOrderId());
        assertNull(fixture.orders.get(0).getParentOrderNo());
        assertEquals(Integer.valueOf(0), fixture.orders.get(0).getBomLevel());
    }

    @Test
    @DisplayName("同批下推父子建议：子工单挂接到本批新建的父工单")
    void sameBatchChildLinkedToNewParent() throws Exception
    {
        MrpProductionSuggestion parent = suggestion(51L, 10);
        MrpProductionSuggestion child = suggestion(52L, 4);
        child.setBomLevel(1);
        child.setMaterialId(302L);
        child.setMaterialCode("M-302");
        child.setParentSuggestionId(51L);
        Fixture fixture = new Fixture(List.of(child, parent));
        fixture.push(List.of(52L, 51L));

        assertEquals(2, fixture.orders.size());
        ProductionOrder parentOrder = fixture.orders.get(0);
        ProductionOrder childOrder = fixture.orders.get(1);
        assertEquals("MO-TEST-0001", parentOrder.getMoNo());
        assertEquals(parentOrder.getId(), childOrder.getParentOrderId());
        assertEquals(parentOrder.getMoNo(), childOrder.getParentOrderNo());
        assertEquals(parentOrder.getMoNo(), fixture.result.getOrders().get(1).getParentOrderNo());
    }

    private static MrpProductionSuggestion suggestion(long id, int qty)
    {
        MrpProductionSuggestion row = new MrpProductionSuggestion();
        row.setId(id);
        row.setSuggestionNo("MPS-TEST-000" + id);
        row.setPlanRunId(PLAN_RUN_ID);
        row.setBomLevel(0);
        row.setRootMoId(ROOT_MO_ID);
        row.setMaterialId(301L);
        row.setMaterialCode("M-301");
        row.setMaterialName("测试制造件");
        row.setBaseUnitId(1L);
        row.setBaseUom("件");
        row.setNetQty(new BigDecimal(qty));
        row.setSuggestedQty(new BigDecimal(qty));
        row.setRequiredDate(LocalDate.of(2026, 12, 2));
        row.setLeadTimeDays(1);
        row.setStatus("OPEN");
        return row;
    }

    /** 用动态代理替身装配服务，只回答下推链路实际用到的方法 */
    private static final class Fixture
    {
        private final List<ProductionOrder> orders = new ArrayList<>();

        private final List<ProductionOrderMrpRel> relInserts = new ArrayList<>();

        private final List<Long> convertedIds = new ArrayList<>();

        private final AtomicInteger relCount = new AtomicInteger();

        private final MrpProductionSuggestionServiceImpl service = new MrpProductionSuggestionServiceImpl();

        private MrpPushResultVO result;

        private Fixture(List<MrpProductionSuggestion> suggestions) throws Exception
        {
            ProductionOrder root = new ProductionOrder();
            root.setId(ROOT_MO_ID);
            root.setMoNo("MO-ROOT-0001");
            root.setWorkshopSiteId(WORKSHOP_SITE_ID);
            MrpPlanRun run = new MrpPlanRun();
            run.setId(PLAN_RUN_ID);
            run.setRunNo("MR-TEST-0001");

            inject(service, "suggestionMapper", stub(MrpProductionSuggestionMapper.class, Map.of(
                    "selectByIdsForUpdate", args -> new ArrayList<>(suggestions),
                    "updateById", args -> {
                        convertedIds.add(((MrpProductionSuggestion) args[0]).getId());
                        return 1;
                    })));
            inject(service, "relMapper", stub(ProductionOrderMrpRelMapper.class, Map.of(
                    "countBySuggestionId", args -> relCount.get(),
                    "selectBySuggestionId", args -> {
                        Long suggestionId = (Long) args[0];
                        return relInserts.stream().filter(r -> suggestionId.equals(r.getSuggestionId()))
                                .findFirst().orElse(null);
                    },
                    "insert", args -> {
                        relInserts.add((ProductionOrderMrpRel) args[0]);
                        return 1;
                    })));
            inject(service, "orderMapper", stub(ProductionOrderMapper.class, Map.of(
                    "selectByMrpSuggestionId", args -> null,
                    "selectBatchIds", args -> List.of(root),
                    "selectById", args -> {
                        Long id = (Long) args[0];
                        return orders.stream().filter(o -> id.equals(o.getId())).findFirst().orElse(root);
                    })));
            inject(service, "runMapper", stub(MrpPlanRunMapper.class, Map.of(
                    "selectBatchIds", args -> List.of(run))));
            inject(service, "productionOrderService", stub(IProductionOrderService.class, Map.of(
                    "createMo", args -> {
                        ProductionOrder mo = (ProductionOrder) args[0];
                        long id = 500L + orders.size() + 1;
                        mo.setId(id);
                        mo.setMoNo("MO-TEST-000" + (orders.size() + 1));
                        orders.add(mo);
                        return id;
                    })));
        }

        private void push(List<Long> ids) throws Exception
        {
            MrpPushRequest request = new MrpPushRequest();
            request.setSuggestionIds(ids);
            request.setAutoRelease(Boolean.FALSE);
            request.setRemark("单测下推");
            result = service.pushToWorkOrders(request, "tester");
        }
    }

    private static <T> T stub(Class<T> type, Map<String, Answer> answers)
    {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type },
                (proxy, method, args) -> {
                    Answer answer = answers.get(method.getName());
                    if (answer != null)
                    {
                        return answer.answer(args);
                    }
                    Class<?> returnType = method.getReturnType();
                    if (returnType == int.class || returnType == Integer.class)
                    {
                        return 0;
                    }
                    if (returnType == long.class || returnType == Long.class)
                    {
                        return 0L;
                    }
                    if (returnType == boolean.class || returnType == Boolean.class)
                    {
                        return false;
                    }
                    return null;
                }));
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    @FunctionalInterface
    private interface Answer
    {
        Object answer(Object[] args) throws Throwable;
    }
}
