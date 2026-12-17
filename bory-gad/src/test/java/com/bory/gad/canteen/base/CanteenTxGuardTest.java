package com.bory.gad.canteen.base;

import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenArea;
import com.bory.gad.canteen.base.domain.CanteenBusinessHistory;
import com.bory.gad.canteen.base.domain.CanteenDish;
import com.bory.gad.canteen.base.domain.CanteenDishCategory;
import com.bory.gad.canteen.base.domain.CanteenEligibilityRule;
import com.bory.gad.canteen.base.domain.CanteenEmployeeEligibility;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.domain.CanteenMenu;
import com.bory.gad.canteen.base.domain.CanteenMenuLine;
import com.bory.gad.canteen.base.domain.CanteenServicePlan;
import com.bory.gad.canteen.base.mapper.CanteenAreaMapper;
import com.bory.gad.canteen.base.mapper.CanteenBusinessHistoryMapper;
import com.bory.gad.canteen.base.mapper.CanteenDishCategoryMapper;
import com.bory.gad.canteen.base.mapper.CanteenDishMapper;
import com.bory.gad.canteen.base.mapper.CanteenEligibilityRuleMapper;
import com.bory.gad.canteen.base.mapper.CanteenEmployeeEligibilityMapper;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.mapper.CanteenMealPeriodMapper;
import com.bory.gad.canteen.base.mapper.CanteenMenuLineMapper;
import com.bory.gad.canteen.base.mapper.CanteenMenuMapper;
import com.bory.gad.canteen.base.mapper.CanteenServicePlanMapper;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.canteen.base.service.impl.CanteenAreaTxService;
import com.bory.gad.canteen.base.service.impl.CanteenBusinessHistoryTxService;
import com.bory.gad.canteen.base.service.impl.CanteenDishCategoryTxService;
import com.bory.gad.canteen.base.service.impl.CanteenDishTxService;
import com.bory.gad.canteen.base.service.impl.CanteenEligibilityRuleTxService;
import com.bory.gad.canteen.base.service.impl.CanteenEmployeeEligibilityTxService;
import com.bory.gad.canteen.base.service.impl.CanteenMealPeriodTxService;
import com.bory.gad.canteen.base.service.impl.CanteenMenuLineTxService;
import com.bory.gad.canteen.base.service.impl.CanteenMenuTxService;
import com.bory.gad.canteen.base.service.impl.CanteenServicePlanTxService;
import com.bory.gad.canteen.base.service.impl.CanteenTxService;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 员工餐厅写事务守卫：唯一键翻译、CAS 0 行冲突、状态审计/变更历史/幂等键同事务落库。 */
class CanteenTxGuardTest extends CanteenBaseGuardTestBase {

    private ICanteenBusinessHistoryService businessHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private BusinessNumberGenerator numberGenerator;

    private CanteenMapper canteenMapper;

    private CanteenAreaMapper areaMapper;

    private CanteenMealPeriodMapper mealPeriodMapper;

    private CanteenDishCategoryMapper categoryMapper;

    private CanteenDishMapper dishMapper;

    private CanteenMenuMapper menuMapper;

    private CanteenMenuLineMapper lineMapper;

    private CanteenServicePlanMapper planMapper;

    private CanteenEligibilityRuleMapper ruleMapper;

    private CanteenEmployeeEligibilityMapper eligibilityMapper;

    private CanteenTxService canteenTx;

    private CanteenAreaTxService areaTx;

    private CanteenMealPeriodTxService mealPeriodTx;

    private CanteenDishCategoryTxService categoryTx;

    private CanteenDishTxService dishTx;

    private CanteenMenuTxService menuTx;

    private CanteenMenuLineTxService lineTx;

    private CanteenServicePlanTxService planTx;

    private CanteenEligibilityRuleTxService ruleTx;

    private CanteenEmployeeEligibilityTxService eligibilityTx;

    @BeforeEach
    void setUp() {
        businessHistoryService = mock(ICanteenBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        canteenMapper = mock(CanteenMapper.class);
        areaMapper = mock(CanteenAreaMapper.class);
        mealPeriodMapper = mock(CanteenMealPeriodMapper.class);
        categoryMapper = mock(CanteenDishCategoryMapper.class);
        dishMapper = mock(CanteenDishMapper.class);
        menuMapper = mock(CanteenMenuMapper.class);
        lineMapper = mock(CanteenMenuLineMapper.class);
        planMapper = mock(CanteenServicePlanMapper.class);
        ruleMapper = mock(CanteenEligibilityRuleMapper.class);
        eligibilityMapper = mock(CanteenEmployeeEligibilityMapper.class);
        canteenTx = new CanteenTxService(canteenMapper, businessHistoryService, auditTrail, idempotencyGuard);
        areaTx = new CanteenAreaTxService(areaMapper, businessHistoryService, auditTrail, idempotencyGuard);
        mealPeriodTx = new CanteenMealPeriodTxService(mealPeriodMapper, businessHistoryService, auditTrail,
                idempotencyGuard);
        categoryTx = new CanteenDishCategoryTxService(categoryMapper, businessHistoryService, auditTrail,
                idempotencyGuard);
        dishTx = new CanteenDishTxService(dishMapper, businessHistoryService, auditTrail, idempotencyGuard);
        menuTx = new CanteenMenuTxService(menuMapper, businessHistoryService, auditTrail, idempotencyGuard);
        lineTx = new CanteenMenuLineTxService(lineMapper, businessHistoryService, auditTrail, idempotencyGuard);
        planTx = new CanteenServicePlanTxService(planMapper, businessHistoryService, auditTrail,
                idempotencyGuard, numberGenerator);
        ruleTx = new CanteenEligibilityRuleTxService(ruleMapper, businessHistoryService, auditTrail,
                idempotencyGuard);
        eligibilityTx = new CanteenEmployeeEligibilityTxService(eligibilityMapper, businessHistoryService,
                auditTrail, idempotencyGuard);
    }

    private Canteen canteen(long id, long companyId, String status) {
        Canteen canteen = new Canteen();
        canteen.setId(id);
        canteen.setCompanyId(companyId);
        canteen.setCanteenCode("C-01");
        canteen.setCanteenName("一食堂");
        canteen.setStatus(status);
        return canteen;
    }

    private CanteenArea area(long id, long companyId, String status) {
        CanteenArea area = new CanteenArea();
        area.setId(id);
        area.setCompanyId(companyId);
        area.setCanteenId(10L);
        area.setAreaCode("A-01");
        area.setAreaName("大厅");
        area.setStatus(status);
        return area;
    }

    private CanteenMealPeriod mealPeriod(long id, long companyId, String status) {
        CanteenMealPeriod period = new CanteenMealPeriod();
        period.setId(id);
        period.setCompanyId(companyId);
        period.setCanteenId(10L);
        period.setMealCode("LUNCH");
        period.setMealName("午餐");
        period.setStatus(status);
        return period;
    }

    private CanteenDishCategory category(long id, long companyId, String status) {
        CanteenDishCategory category = new CanteenDishCategory();
        category.setId(id);
        category.setCompanyId(companyId);
        category.setCategoryCode("HOT");
        category.setCategoryName("热菜");
        category.setStatus(status);
        return category;
    }

    private CanteenDish dish(long id, long companyId, String status) {
        CanteenDish dish = new CanteenDish();
        dish.setId(id);
        dish.setCompanyId(companyId);
        dish.setDishCode("D-01");
        dish.setDishName("红烧肉");
        dish.setStatus(status);
        return dish;
    }

    private CanteenMenu menu(long id, long companyId, String status) {
        CanteenMenu menu = new CanteenMenu();
        menu.setId(id);
        menu.setCompanyId(companyId);
        menu.setCanteenId(10L);
        menu.setMenuCode("M-01");
        menu.setMenuName("周一菜单");
        menu.setStatus(status);
        return menu;
    }

    private CanteenMenuLine line(long id, long menuId, String status) {
        CanteenMenuLine line = new CanteenMenuLine();
        line.setId(id);
        line.setMenuId(menuId);
        line.setCanteenId(10L);
        line.setMealPeriodId(2L);
        line.setDishId(30L);
        line.setServiceDate(LocalDate.of(2026, 3, 2));
        line.setLineStatus(status);
        return line;
    }

    private CanteenServicePlan plan(long id, long companyId, String status) {
        CanteenServicePlan plan = new CanteenServicePlan();
        plan.setId(id);
        plan.setCompanyId(companyId);
        plan.setCanteenId(10L);
        plan.setPlanName("周一午餐计划");
        plan.setServiceDate(LocalDate.of(2026, 3, 2));
        plan.setMealPeriodId(2L);
        plan.setMenuId(20L);
        plan.setExpectedPeople(100);
        plan.setPlannedPortions(new BigDecimal("100"));
        plan.setServiceStatus(status);
        return plan;
    }

    private CanteenEligibilityRule rule(long id, long companyId, String status) {
        CanteenEligibilityRule rule = new CanteenEligibilityRule();
        rule.setId(id);
        rule.setCompanyId(companyId);
        rule.setRuleCode("R-01");
        rule.setRuleName("正式员工");
        rule.setStatus(status);
        return rule;
    }

    private CanteenEmployeeEligibility eligibility(long id, long companyId, String status) {
        CanteenEmployeeEligibility eligibility = new CanteenEmployeeEligibility();
        eligibility.setId(id);
        eligibility.setCompanyId(companyId);
        eligibility.setEmployeeId(1001L);
        eligibility.setEmployeeName("张三");
        eligibility.setEligibilityStatus(status);
        return eligibility;
    }

    @Test
    void canteenTx_createSetsTimestampsWritesHistoryAuditTruncatesReasonAndRecordsIdempotency() {
        Canteen canteen = canteen(0L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE);
        when(canteenMapper.insert(any(Canteen.class))).thenAnswer(invocation -> {
            Canteen arg = invocation.getArgument(0);
            arg.setId(100L);
            return 1;
        });
        String longReason = "r".repeat(CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN + 30);

        Long id = canteenTx.create(canteen, "{\"canteenCode\":\"C-01\"}", longReason, operator, "k", "fp");

        assertEquals(100L, id);
        assertNotNull(canteen.getCreatedAt());
        assertNotNull(canteen.getUpdatedAt());
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_CANTEEN, 100L,
                CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, "{\"canteenCode\":\"C-01\"}", longReason,
                2L);
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(CanteenBaseConstants.BIZ_CANTEEN), eq(100L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq(CanteenBaseConstants.CANTEEN_STATUS_ACTIVE),
                eq(CanteenBaseConstants.ACTION_CREATE), eq(operator), reasonCaptor.capture());
        assertEquals(CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN, reasonCaptor.getValue().length());
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_CANTEEN, "k", "fp", 100L, 1L, 2L);
    }

    @Test
    void canteenTx_createTranslatesDuplicateKey() {
        when(canteenMapper.insert(any(Canteen.class))).thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> canteenTx.create(canteen(0L, 1L, CanteenBaseConstants.CANTEEN_STATUS_DRAFT), "{}",
                        "新增", operator, "k", "fp"));
        assertEquals("餐厅编码已存在", ex.getMessage());
        verify(businessHistoryService, never()).record(any(), any(), any(), any(), any(), any(), any(),
                any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(),
                any());
    }

    @Test
    void canteenTx_updateAndTransitionAuditAndConflictOnZeroRows() {
        Canteen current = canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE);
        Canteen patch = canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE);
        patch.setCanteenName("一食堂改");
        when(canteenMapper.update(isNull(), any())).thenReturn(1);

        canteenTx.update(current, patch, "{\"canteenName\":\"一食堂\"}", "{\"canteenName\":\"一食堂改\"}",
                "改名", operator, "k", "fp");

        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_CANTEEN, 10L,
                CanteenBaseConstants.HISTORY_CHANGE_UPDATE, "{\"canteenName\":\"一食堂\"}",
                "{\"canteenName\":\"一食堂改\"}", "改名", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_CANTEEN, 10L, StatusLog.DIM_BUSINESS,
                "ACTIVE", "ACTIVE", CanteenBaseConstants.ACTION_UPDATE, operator, "改名");
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_CANTEEN, "k", "fp", 10L, 1L, 2L);

        when(canteenMapper.update(isNull(), any())).thenReturn(0);
        ServiceException updateConflict = assertThrows(ServiceException.class,
                () -> canteenTx.update(current, patch, "{}", "{}", "改名", operator, "k2", "fp2"));
        assertEquals("餐厅档案已被他人修改或删除，请刷新后重试", updateConflict.getMessage());

        when(canteenMapper.update(isNull(), any())).thenReturn(1);
        canteenTx.transition(current, CanteenBaseConstants.CANTEEN_STATUS_SUSPENDED,
                "{\"status\":\"ACTIVE\"}", "{\"status\":\"SUSPENDED\"}", "暂停营业", operator, "k3", "fp3");

        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_CANTEEN, 10L,
                CanteenBaseConstants.HISTORY_CHANGE_STATUS, "{\"status\":\"ACTIVE\"}",
                "{\"status\":\"SUSPENDED\"}", "暂停营业", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_CANTEEN, 10L, StatusLog.DIM_BUSINESS,
                "ACTIVE", "SUSPENDED", CanteenBaseConstants.ACTION_STATUS, operator, "暂停营业");
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_CANTEEN, "k3", "fp3", 10L, 1L, 2L);

        when(canteenMapper.update(isNull(), any())).thenReturn(0);
        ServiceException transitionConflict = assertThrows(ServiceException.class,
                () -> canteenTx.transition(current, CanteenBaseConstants.CANTEEN_STATUS_SUSPENDED, "{}",
                        "{}", "暂停营业", operator, "k4", "fp4"));
        assertEquals("餐厅档案已被他人修改或删除，请刷新后重试", transitionConflict.getMessage());
    }

    @Test
    void areaTx_createUpdateTransitionWriteHistoryAuditAndTranslateDuplicate() {
        CanteenArea area = area(0L, 1L, CanteenBaseConstants.STATUS_ACTIVE);
        when(areaMapper.insert(any(CanteenArea.class))).thenAnswer(invocation -> {
            CanteenArea arg = invocation.getArgument(0);
            arg.setId(200L);
            return 1;
        });

        Long id = areaTx.create(area, "{\"areaCode\":\"A-01\"}", "新增区域", operator, "k", "fp");

        assertEquals(200L, id);
        assertNotNull(area.getCreatedAt());
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_CANTEEN, 200L,
                CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, "{\"areaCode\":\"A-01\"}", "新增区域", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_AREA, 200L, StatusLog.DIM_BUSINESS,
                null, "ACTIVE", CanteenBaseConstants.ACTION_CREATE, operator, "新增区域");
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_AREA, "k", "fp", 200L, 1L, 2L);

        when(areaMapper.insert(any(CanteenArea.class))).thenThrow(new DuplicateKeyException("dup"));
        assertEquals("区域编码已存在", assertThrows(ServiceException.class,
                () -> areaTx.create(area(0L, 1L, "ACTIVE"), "{}", "新增区域", operator, "k2", "fp2"))
                .getMessage());

        CanteenArea current = area(200L, 1L, CanteenBaseConstants.STATUS_ACTIVE);
        CanteenArea patch = area(200L, 1L, CanteenBaseConstants.STATUS_ACTIVE);
        patch.setAreaName("大厅改");
        when(areaMapper.update(isNull(), any())).thenReturn(1);
        areaTx.update(current, patch, "{}", "{}", "改名", operator, "k3", "fp3");
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_CANTEEN, 200L,
                CanteenBaseConstants.HISTORY_CHANGE_UPDATE, "{}", "{}", "改名", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_AREA, 200L, StatusLog.DIM_BUSINESS,
                "ACTIVE", "ACTIVE", CanteenBaseConstants.ACTION_UPDATE, operator, "改名");
        areaTx.transition(current, CanteenBaseConstants.STATUS_INACTIVE, "{}", "{}", "停用", operator,
                "k4", "fp4");
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_CANTEEN, 200L,
                CanteenBaseConstants.HISTORY_CHANGE_STATUS, "{}", "{}", "停用", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_AREA, 200L, StatusLog.DIM_BUSINESS,
                "ACTIVE", "INACTIVE", CanteenBaseConstants.ACTION_STATUS, operator, "停用");
        when(areaMapper.update(isNull(), any())).thenReturn(0);
        assertEquals("餐厅区域已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> areaTx.update(current, patch, "{}", "{}", "改名", operator, "k5", "fp5"))
                .getMessage());
        assertEquals("餐厅区域已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> areaTx.transition(current, "INACTIVE", "{}", "{}", "停用", operator, "k6", "fp6"))
                .getMessage());
    }

    @Test
    void mealPeriodTx_createUpdateTransitionWriteHistoryAuditAndTranslateDuplicate() {
        CanteenMealPeriod period = mealPeriod(0L, 1L, CanteenBaseConstants.STATUS_ACTIVE);
        when(mealPeriodMapper.insert(any(CanteenMealPeriod.class))).thenAnswer(invocation -> {
            CanteenMealPeriod arg = invocation.getArgument(0);
            arg.setId(210L);
            return 1;
        });

        Long id = mealPeriodTx.create(period, "{\"mealCode\":\"LUNCH\"}", "新增餐次", operator, "k", "fp");

        assertEquals(210L, id);
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_CANTEEN, 210L,
                CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, "{\"mealCode\":\"LUNCH\"}", "新增餐次", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_MEAL_PERIOD, 210L,
                StatusLog.DIM_BUSINESS, null, "ACTIVE", CanteenBaseConstants.ACTION_CREATE, operator,
                "新增餐次");
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_MEAL_PERIOD, "k", "fp", 210L, 1L, 2L);

        when(mealPeriodMapper.insert(any(CanteenMealPeriod.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        assertEquals("餐次编码已存在", assertThrows(ServiceException.class,
                () -> mealPeriodTx.create(mealPeriod(0L, 1L, "ACTIVE"), "{}", "新增餐次", operator, "k2",
                        "fp2")).getMessage());

        CanteenMealPeriod current = mealPeriod(210L, 1L, CanteenBaseConstants.STATUS_ACTIVE);
        CanteenMealPeriod patch = mealPeriod(210L, 1L, CanteenBaseConstants.STATUS_ACTIVE);
        patch.setMealName("午餐改");
        when(mealPeriodMapper.update(isNull(), any())).thenReturn(1);
        mealPeriodTx.update(current, patch, "{}", "{}", "改名", operator, "k3", "fp3");
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_CANTEEN, 210L,
                CanteenBaseConstants.HISTORY_CHANGE_UPDATE, "{}", "{}", "改名", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_MEAL_PERIOD, 210L,
                StatusLog.DIM_BUSINESS, "ACTIVE", "ACTIVE", CanteenBaseConstants.ACTION_UPDATE, operator,
                "改名");
        mealPeriodTx.transition(current, CanteenBaseConstants.STATUS_INACTIVE, "{}", "{}", "停用", operator,
                "k4", "fp4");
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_CANTEEN, 210L,
                CanteenBaseConstants.HISTORY_CHANGE_STATUS, "{}", "{}", "停用", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_MEAL_PERIOD, 210L,
                StatusLog.DIM_BUSINESS, "ACTIVE", "INACTIVE", CanteenBaseConstants.ACTION_STATUS, operator,
                "停用");
        when(mealPeriodMapper.update(isNull(), any())).thenReturn(0);
        assertEquals("餐次定义已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> mealPeriodTx.update(current, patch, "{}", "{}", "改名", operator, "k5", "fp5"))
                .getMessage());
        assertEquals("餐次定义已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> mealPeriodTx.transition(current, "INACTIVE", "{}", "{}", "停用", operator, "k6",
                        "fp6")).getMessage());
    }

    @Test
    void dishCategoryTx_createUpdateTransitionWriteHistoryAuditAndTranslateDuplicate() {
        CanteenDishCategory category = category(0L, 1L, CanteenBaseConstants.STATUS_ACTIVE);
        when(categoryMapper.insert(any(CanteenDishCategory.class))).thenAnswer(invocation -> {
            CanteenDishCategory arg = invocation.getArgument(0);
            arg.setId(220L);
            return 1;
        });

        Long id = categoryTx.create(category, "{\"categoryCode\":\"HOT\"}", "新增分类", operator, "k", "fp");

        assertEquals(220L, id);
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_CANTEEN, 220L,
                CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, "{\"categoryCode\":\"HOT\"}", "新增分类",
                2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_DISH_CATEGORY, 220L,
                StatusLog.DIM_BUSINESS, null, "ACTIVE", CanteenBaseConstants.ACTION_CREATE, operator,
                "新增分类");
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_DISH_CATEGORY, "k", "fp", 220L, 1L, 2L);

        when(categoryMapper.insert(any(CanteenDishCategory.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        assertEquals("分类编码已存在", assertThrows(ServiceException.class,
                () -> categoryTx.create(category(0L, 1L, "ACTIVE"), "{}", "新增分类", operator, "k2",
                        "fp2")).getMessage());

        CanteenDishCategory current = category(220L, 1L, CanteenBaseConstants.STATUS_ACTIVE);
        CanteenDishCategory patch = category(220L, 1L, CanteenBaseConstants.STATUS_ACTIVE);
        patch.setCategoryName("热菜改");
        when(categoryMapper.update(isNull(), any())).thenReturn(1);
        categoryTx.update(current, patch, "{}", "{}", "改名", operator, "k3", "fp3");
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_CANTEEN, 220L,
                CanteenBaseConstants.HISTORY_CHANGE_UPDATE, "{}", "{}", "改名", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_DISH_CATEGORY, 220L,
                StatusLog.DIM_BUSINESS, "ACTIVE", "ACTIVE", CanteenBaseConstants.ACTION_UPDATE, operator,
                "改名");
        categoryTx.transition(current, CanteenBaseConstants.STATUS_INACTIVE, "{}", "{}", "停用", operator,
                "k4", "fp4");
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_CANTEEN, 220L,
                CanteenBaseConstants.HISTORY_CHANGE_STATUS, "{}", "{}", "停用", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_DISH_CATEGORY, 220L,
                StatusLog.DIM_BUSINESS, "ACTIVE", "INACTIVE", CanteenBaseConstants.ACTION_STATUS, operator,
                "停用");
        when(categoryMapper.update(isNull(), any())).thenReturn(0);
        assertEquals("菜品分类已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> categoryTx.update(current, patch, "{}", "{}", "改名", operator, "k5", "fp5"))
                .getMessage());
        assertEquals("菜品分类已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> categoryTx.transition(current, "INACTIVE", "{}", "{}", "停用", operator, "k6",
                        "fp6")).getMessage());
    }

    @Test
    void dishTx_createUpdateTransitionWriteHistoryAuditAndTranslateDuplicate() {
        CanteenDish dish = dish(0L, 1L, CanteenBaseConstants.STATUS_ACTIVE);
        when(dishMapper.insert(any(CanteenDish.class))).thenAnswer(invocation -> {
            CanteenDish arg = invocation.getArgument(0);
            arg.setId(230L);
            return 1;
        });

        Long id = dishTx.create(dish, "{\"dishCode\":\"D-01\"}", "新增菜品", operator, "k", "fp");

        assertEquals(230L, id);
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_CANTEEN, 230L,
                CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, "{\"dishCode\":\"D-01\"}", "新增菜品", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_DISH, 230L, StatusLog.DIM_BUSINESS,
                null, "ACTIVE", CanteenBaseConstants.ACTION_CREATE, operator, "新增菜品");
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_DISH, "k", "fp", 230L, 1L, 2L);

        when(dishMapper.insert(any(CanteenDish.class))).thenThrow(new DuplicateKeyException("dup"));
        assertEquals("菜品编码已存在", assertThrows(ServiceException.class,
                () -> dishTx.create(dish(0L, 1L, "ACTIVE"), "{}", "新增菜品", operator, "k2", "fp2"))
                .getMessage());

        CanteenDish current = dish(230L, 1L, CanteenBaseConstants.STATUS_ACTIVE);
        CanteenDish patch = dish(230L, 1L, CanteenBaseConstants.STATUS_ACTIVE);
        patch.setDishName("红烧肉改");
        when(dishMapper.update(isNull(), any())).thenReturn(1);
        dishTx.update(current, patch, "{}", "{}", "改名", operator, "k3", "fp3");
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_CANTEEN, 230L,
                CanteenBaseConstants.HISTORY_CHANGE_UPDATE, "{}", "{}", "改名", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_DISH, 230L, StatusLog.DIM_BUSINESS,
                "ACTIVE", "ACTIVE", CanteenBaseConstants.ACTION_UPDATE, operator, "改名");
        dishTx.transition(current, CanteenBaseConstants.STATUS_INACTIVE, "{}", "{}", "停用", operator,
                "k4", "fp4");
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_CANTEEN, 230L,
                CanteenBaseConstants.HISTORY_CHANGE_STATUS, "{}", "{}", "停用", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_DISH, 230L, StatusLog.DIM_BUSINESS,
                "ACTIVE", "INACTIVE", CanteenBaseConstants.ACTION_STATUS, operator, "停用");
        when(dishMapper.update(isNull(), any())).thenReturn(0);
        assertEquals("菜品档案已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> dishTx.update(current, patch, "{}", "{}", "改名", operator, "k5", "fp5"))
                .getMessage());
        assertEquals("菜品档案已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> dishTx.transition(current, "INACTIVE", "{}", "{}", "停用", operator, "k6", "fp6"))
                .getMessage());
    }

    @Test
    void menuTx_createPublishTransitionWriteHistoryAuditAndTranslateDuplicate() {
        CanteenMenu menu = menu(0L, 1L, CanteenBaseConstants.MENU_STATUS_DRAFT);
        when(menuMapper.insert(any(CanteenMenu.class))).thenAnswer(invocation -> {
            CanteenMenu arg = invocation.getArgument(0);
            arg.setId(400L);
            return 1;
        });

        Long id = menuTx.create(menu, "{\"menuCode\":\"M-01\"}", "新增菜单", operator, "k", "fp");

        assertEquals(400L, id);
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_MENU, 400L,
                CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, "{\"menuCode\":\"M-01\"}", "新增菜单", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_MENU, 400L, StatusLog.DIM_BUSINESS,
                null, "DRAFT", CanteenBaseConstants.ACTION_CREATE, operator, "新增菜单");
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_MENU, "k", "fp", 400L, 1L, 2L);

        when(menuMapper.insert(any(CanteenMenu.class))).thenThrow(new DuplicateKeyException("dup"));
        assertEquals("菜单编码已存在", assertThrows(ServiceException.class,
                () -> menuTx.create(menu(0L, 1L, "DRAFT"), "{}", "新增菜单", operator, "k2", "fp2"))
                .getMessage());

        CanteenMenu current = menu(400L, 1L, CanteenBaseConstants.MENU_STATUS_DRAFT);
        when(menuMapper.update(isNull(), any())).thenReturn(1);
        menuTx.transition(current, CanteenBaseConstants.MENU_STATUS_PUBLISHED, 2L,
                CanteenBaseConstants.HISTORY_CHANGE_PUBLISH, CanteenBaseConstants.ACTION_PUBLISH,
                "{\"status\":\"DRAFT\"}", "{\"status\":\"PUBLISHED\"}", "发布菜单", operator, "k3", "fp3");

        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_MENU, 400L,
                CanteenBaseConstants.HISTORY_CHANGE_PUBLISH, "{\"status\":\"DRAFT\"}",
                "{\"status\":\"PUBLISHED\"}", "发布菜单", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_MENU, 400L, StatusLog.DIM_BUSINESS,
                "DRAFT", "PUBLISHED", CanteenBaseConstants.ACTION_PUBLISH, operator, "发布菜单");
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_MENU, "k3", "fp3", 400L, 1L, 2L);

        when(menuMapper.update(isNull(), any())).thenReturn(0);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> menuTx.transition(current, CanteenBaseConstants.MENU_STATUS_CANCELLED, null,
                        CanteenBaseConstants.HISTORY_CHANGE_CANCEL, CanteenBaseConstants.ACTION_CANCEL,
                        "{}", "{}", "作废", operator, "k4", "fp4"));
        assertEquals("菜单已被他人修改或删除，请刷新后重试", conflict.getMessage());
    }

    @Test
    void menuLineTx_createUpdateTransitionUseMenuIdForHistoryAndTranslateDuplicate() {
        CanteenMenuLine line = line(0L, 300L, CanteenBaseConstants.LINE_STATUS_PLANNED);
        when(lineMapper.insert(any(CanteenMenuLine.class))).thenAnswer(invocation -> {
            CanteenMenuLine arg = invocation.getArgument(0);
            arg.setId(500L);
            return 1;
        });

        Long id = lineTx.create(1L, line, "{\"lineStatus\":\"PLANNED\"}", "新增明细", operator, "k", "fp");

        assertEquals(500L, id);
        assertNotNull(line.getCreatedAt());
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_MENU, 300L,
                CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, "{\"lineStatus\":\"PLANNED\"}", "新增明细",
                2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_MENU_LINE, 500L, StatusLog.DIM_BUSINESS,
                null, "PLANNED", CanteenBaseConstants.ACTION_CREATE, operator, "新增明细");
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_MENU_LINE, "k", "fp", 500L, 1L, 2L);

        when(lineMapper.insert(any(CanteenMenuLine.class))).thenThrow(new DuplicateKeyException("dup"));
        assertEquals("同一菜单同餐次同日期菜品明细已存在", assertThrows(ServiceException.class,
                () -> lineTx.create(1L, line(0L, 300L, "PLANNED"), "{}", "新增明细", operator, "k2", "fp2"))
                .getMessage());

        CanteenMenuLine current = line(500L, 300L, CanteenBaseConstants.LINE_STATUS_PLANNED);
        CanteenMenuLine patch = line(500L, 300L, CanteenBaseConstants.LINE_STATUS_PLANNED);
        patch.setPlannedQuantity(new BigDecimal("50"));
        when(lineMapper.update(isNull(), any())).thenReturn(1);
        lineTx.update(1L, current, patch, "{}", "{}", "改量", operator, "k3", "fp3");
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_MENU, 300L,
                CanteenBaseConstants.HISTORY_CHANGE_UPDATE, "{}", "{}", "改量", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_MENU_LINE, 500L, StatusLog.DIM_BUSINESS,
                "PLANNED", "PLANNED", CanteenBaseConstants.ACTION_UPDATE, operator, "改量");
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_MENU_LINE, "k3", "fp3", 500L, 1L, 2L);

        lineTx.transition(1L, current, CanteenBaseConstants.LINE_STATUS_AVAILABLE,
                CanteenBaseConstants.HISTORY_CHANGE_STATUS, "{}", "{}", "上架", operator, "k4", "fp4");
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_MENU, 300L,
                CanteenBaseConstants.HISTORY_CHANGE_STATUS, "{}", "{}", "上架", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_MENU_LINE, 500L, StatusLog.DIM_BUSINESS,
                "PLANNED", "AVAILABLE", CanteenBaseConstants.ACTION_STATUS, operator, "上架");
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_MENU_LINE, "k4", "fp4", 500L, 1L, 2L);

        when(lineMapper.update(isNull(), any())).thenReturn(0);
        assertEquals("菜单明细已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> lineTx.update(1L, current, patch, "{}", "{}", "改量", operator, "k5", "fp5"))
                .getMessage());
        assertEquals("菜单明细已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> lineTx.transition(1L, current, "AVAILABLE", "STATUS_CHANGE", "{}", "{}", "上架",
                        operator, "k6", "fp6")).getMessage());
    }

    @Test
    void servicePlanTx_createGeneratesNumberWritesHistoryAuditAndTranslatesDuplicate() {
        CanteenServicePlan plan = plan(0L, 1L, CanteenBaseConstants.PLAN_STATUS_PLANNED);
        when(numberGenerator.next(CanteenBaseConstants.BIZ_SERVICE_PLAN, null))
                .thenReturn("GAD-CSP-000001");
        when(planMapper.insert(any(CanteenServicePlan.class))).thenAnswer(invocation -> {
            CanteenServicePlan arg = invocation.getArgument(0);
            arg.setId(600L);
            return 1;
        });

        Long id = planTx.create(plan, "新增供餐计划", operator, "k", "fp");

        assertEquals(600L, id);
        assertEquals("GAD-CSP-000001", plan.getPlanNo());
        assertNotNull(plan.getCreatedAt());
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(CanteenBaseConstants.HISTORY_SERVICE_PLAN), eq(600L),
                eq(CanteenBaseConstants.HISTORY_CHANGE_CREATE), isNull(), jsonCaptor.capture(), eq("新增供餐计划"),
                eq(2L));
        assertTrue(jsonCaptor.getValue().contains("\"planNo\":\"GAD-CSP-000001\""));
        assertTrue(jsonCaptor.getValue().contains("\"serviceStatus\":\"PLANNED\""));
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_SERVICE_PLAN, 600L,
                StatusLog.DIM_BUSINESS, null, "PLANNED", CanteenBaseConstants.ACTION_CREATE, operator,
                "新增供餐计划");
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_SERVICE_PLAN, "k", "fp", 600L, 1L, 2L);

        when(numberGenerator.next(CanteenBaseConstants.BIZ_SERVICE_PLAN, null))
                .thenReturn("GAD-CSP-000002");
        when(planMapper.insert(any(CanteenServicePlan.class))).thenThrow(new DuplicateKeyException("dup"));
        assertEquals("供餐计划编号或同餐厅同日期同餐次计划已存在", assertThrows(ServiceException.class,
                () -> planTx.create(plan(0L, 1L, "PLANNED"), "新增供餐计划", operator, "k2", "fp2"))
                .getMessage());
    }

    @Test
    void servicePlanTx_updateAndTransitionWriteHistoryAuditAndConflictOnZeroRows() {
        CanteenServicePlan current = plan(600L, 1L, CanteenBaseConstants.PLAN_STATUS_PLANNED);
        CanteenServicePlan patch = plan(600L, 1L, CanteenBaseConstants.PLAN_STATUS_PLANNED);
        patch.setPlanName("周一午餐计划改");
        when(planMapper.update(isNull(), any())).thenReturn(1);

        planTx.update(current, patch, "{}", "{}", "改名", operator, "k", "fp");

        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_SERVICE_PLAN, 600L,
                CanteenBaseConstants.HISTORY_CHANGE_UPDATE, "{}", "{}", "改名", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_SERVICE_PLAN, 600L,
                StatusLog.DIM_BUSINESS, "PLANNED", "PLANNED", CanteenBaseConstants.ACTION_UPDATE, operator,
                "改名");
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_SERVICE_PLAN, "k", "fp", 600L, 1L, 2L);

        when(planMapper.update(isNull(), any())).thenReturn(0);
        assertEquals("供餐计划已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> planTx.update(current, patch, "{}", "{}", "改名", operator, "k2", "fp2"))
                .getMessage());

        when(planMapper.update(isNull(), any())).thenReturn(1);
        CanteenServicePlan readyPatch = plan(600L, 1L, CanteenBaseConstants.PLAN_STATUS_READY);
        readyPatch.setConfirmedBy(2L);
        readyPatch.setConfirmedAt(LocalDateTime.of(2026, 3, 2, 9, 0, 0));
        planTx.transition(current, readyPatch, CanteenBaseConstants.HISTORY_CHANGE_CONFIRM,
                CanteenBaseConstants.ACTION_READY, "{\"serviceStatus\":\"PLANNED\"}",
                "{\"serviceStatus\":\"READY\"}", "确认计划", operator, "k3", "fp3");

        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_SERVICE_PLAN, 600L,
                CanteenBaseConstants.HISTORY_CHANGE_CONFIRM, "{\"serviceStatus\":\"PLANNED\"}",
                "{\"serviceStatus\":\"READY\"}", "确认计划", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_SERVICE_PLAN, 600L,
                StatusLog.DIM_BUSINESS, "PLANNED", "READY", CanteenBaseConstants.ACTION_READY, operator,
                "确认计划");
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_SERVICE_PLAN, "k3", "fp3", 600L, 1L, 2L);

        when(planMapper.update(isNull(), any())).thenReturn(0);
        assertEquals("供餐计划已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> planTx.transition(current, readyPatch, "CONFIRM", "READY", "{}", "{}", "确认计划",
                        operator, "k4", "fp4")).getMessage());
    }

    @Test
    void eligibilityRuleTx_createUpdateTransitionWriteHistoryAuditAndTranslateDuplicate() {
        CanteenEligibilityRule rule = rule(0L, 1L, CanteenBaseConstants.RULE_STATUS_ACTIVE);
        when(ruleMapper.insert(any(CanteenEligibilityRule.class))).thenAnswer(invocation -> {
            CanteenEligibilityRule arg = invocation.getArgument(0);
            arg.setId(700L);
            return 1;
        });

        Long id = ruleTx.create(rule, "{\"ruleCode\":\"R-01\"}", "新增规则", operator, "k", "fp");

        assertEquals(700L, id);
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_ELIGIBILITY, 700L,
                CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, "{\"ruleCode\":\"R-01\"}", "新增规则", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_ELIGIBILITY_RULE, 700L,
                StatusLog.DIM_BUSINESS, null, "ACTIVE", CanteenBaseConstants.ACTION_CREATE, operator,
                "新增规则");
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_ELIGIBILITY_RULE, "k", "fp", 700L, 1L,
                2L);

        when(ruleMapper.insert(any(CanteenEligibilityRule.class))).thenThrow(new DuplicateKeyException("dup"));
        assertEquals("资格规则编码已存在", assertThrows(ServiceException.class,
                () -> ruleTx.create(rule(0L, 1L, "ACTIVE"), "{}", "新增规则", operator, "k2", "fp2"))
                .getMessage());

        CanteenEligibilityRule current = rule(700L, 1L, CanteenBaseConstants.RULE_STATUS_INACTIVE);
        CanteenEligibilityRule patch = rule(700L, 1L, CanteenBaseConstants.RULE_STATUS_INACTIVE);
        patch.setRuleName("正式员工改");
        when(ruleMapper.update(isNull(), any())).thenReturn(1);
        ruleTx.update(current, patch, "{}", "{}", "改名", operator, "k3", "fp3");
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_ELIGIBILITY, 700L,
                CanteenBaseConstants.HISTORY_CHANGE_UPDATE, "{}", "{}", "改名", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_ELIGIBILITY_RULE, 700L,
                StatusLog.DIM_BUSINESS, "INACTIVE", "INACTIVE", CanteenBaseConstants.ACTION_UPDATE,
                operator, "改名");
        ruleTx.transition(current, CanteenBaseConstants.RULE_STATUS_ACTIVE, "{}", "{}", "启用", operator,
                "k4", "fp4");
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_ELIGIBILITY, 700L,
                CanteenBaseConstants.HISTORY_CHANGE_STATUS, "{}", "{}", "启用", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_ELIGIBILITY_RULE, 700L,
                StatusLog.DIM_BUSINESS, "INACTIVE", "ACTIVE", CanteenBaseConstants.ACTION_STATUS,
                operator, "启用");
        when(ruleMapper.update(isNull(), any())).thenReturn(0);
        assertEquals("资格规则已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> ruleTx.update(current, patch, "{}", "{}", "改名", operator, "k5", "fp5"))
                .getMessage());
        assertEquals("资格规则已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> ruleTx.transition(current, "ACTIVE", "{}", "{}", "启用", operator, "k6", "fp6"))
                .getMessage());
    }

    @Test
    void employeeEligibilityTx_createConfirmTransitionWriteHistoryAuditAndTranslateDuplicate() {
        CanteenEmployeeEligibility eligibility = eligibility(0L, 1L,
                CanteenBaseConstants.ELIGIBILITY_STATUS_PENDING);
        eligibility.setCreatedBy(3L);
        when(eligibilityMapper.insert(any(CanteenEmployeeEligibility.class))).thenAnswer(invocation -> {
            CanteenEmployeeEligibility arg = invocation.getArgument(0);
            arg.setId(800L);
            return 1;
        });

        Long id = eligibilityTx.create(eligibility, "{\"eligibilityStatus\":\"PENDING\"}", "新增资格",
                operator, "k", "fp");

        assertEquals(800L, id);
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_ELIGIBILITY, 800L,
                CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, "{\"eligibilityStatus\":\"PENDING\"}",
                "新增资格", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_EMPLOYEE_ELIGIBILITY, 800L,
                StatusLog.DIM_BUSINESS, null, "PENDING", CanteenBaseConstants.ACTION_CREATE, operator,
                "新增资格");
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_EMPLOYEE_ELIGIBILITY, "k", "fp", 800L,
                1L, 2L);

        when(eligibilityMapper.insert(any(CanteenEmployeeEligibility.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        assertEquals("就餐资格记录已存在", assertThrows(ServiceException.class,
                () -> eligibilityTx.create(eligibility(0L, 1L, "PENDING"), "{}", "新增资格", operator,
                        "k2", "fp2")).getMessage());

        CanteenEmployeeEligibility current = eligibility(800L, 1L,
                CanteenBaseConstants.ELIGIBILITY_STATUS_PENDING);
        CanteenEmployeeEligibility patch = eligibility(800L, 1L,
                CanteenBaseConstants.ELIGIBILITY_STATUS_PENDING);
        patch.setEmployeeName("张三改");
        when(eligibilityMapper.update(isNull(), any())).thenReturn(1);

        eligibilityTx.update(current, patch, "{}", "{}", "改名", operator, "k3", "fp3");
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_ELIGIBILITY, 800L,
                CanteenBaseConstants.HISTORY_CHANGE_UPDATE, "{}", "{}", "改名", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_EMPLOYEE_ELIGIBILITY, 800L,
                StatusLog.DIM_BUSINESS, "PENDING", "PENDING", CanteenBaseConstants.ACTION_UPDATE, operator,
                "改名");
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_EMPLOYEE_ELIGIBILITY, "k3", "fp3", 800L,
                1L, 2L);

        eligibilityTx.confirm(current, "{\"eligibilityStatus\":\"PENDING\"}",
                "{\"eligibilityStatus\":\"ACTIVE\"}", "确认资格", operator, "k4", "fp4");
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_ELIGIBILITY, 800L,
                CanteenBaseConstants.HISTORY_CHANGE_CONFIRM, "{\"eligibilityStatus\":\"PENDING\"}",
                "{\"eligibilityStatus\":\"ACTIVE\"}", "确认资格", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_EMPLOYEE_ELIGIBILITY, 800L,
                StatusLog.DIM_BUSINESS, "PENDING", "ACTIVE", CanteenBaseConstants.ACTION_CONFIRM,
                operator, "确认资格");
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_EMPLOYEE_ELIGIBILITY, "k4", "fp4", 800L,
                1L, 2L);

        eligibilityTx.transition(current, CanteenBaseConstants.ELIGIBILITY_STATUS_ACTIVE, "{}", "{}",
                "变更", operator, "k5", "fp5");
        verify(businessHistoryService).record(1L, CanteenBaseConstants.HISTORY_ELIGIBILITY, 800L,
                CanteenBaseConstants.HISTORY_CHANGE_STATUS, "{}", "{}", "变更", 2L);
        verify(auditTrail).logStatus(1L, CanteenBaseConstants.BIZ_EMPLOYEE_ELIGIBILITY, 800L,
                StatusLog.DIM_BUSINESS, "PENDING", "ACTIVE", CanteenBaseConstants.ACTION_STATUS, operator,
                "变更");
        verify(idempotencyGuard).record(CanteenBaseConstants.BIZ_EMPLOYEE_ELIGIBILITY, "k5", "fp5", 800L,
                1L, 2L);

        when(eligibilityMapper.update(isNull(), any())).thenReturn(0);
        assertEquals("就餐资格已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> eligibilityTx.update(current, patch, "{}", "{}", "改名", operator, "k6", "fp6"))
                .getMessage());
        assertEquals("就餐资格已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> eligibilityTx.confirm(current, "{}", "{}", "确认资格", operator, "k7", "fp7"))
                .getMessage());
        assertEquals("就餐资格已被他人修改或删除，请刷新后重试", assertThrows(ServiceException.class,
                () -> eligibilityTx.transition(current, "ACTIVE", "{}", "{}", "变更", operator, "k8",
                        "fp8")).getMessage());
    }

    @Test
    void historyTx_stampsTimestampsAndInserts() {
        CanteenBusinessHistoryMapper historyMapper = mock(CanteenBusinessHistoryMapper.class);
        when(historyMapper.insert(any(CanteenBusinessHistory.class))).thenAnswer(invocation -> {
            CanteenBusinessHistory arg = invocation.getArgument(0);
            arg.setId(900L);
            return 1;
        });
        CanteenBusinessHistoryTxService historyTx = new CanteenBusinessHistoryTxService(historyMapper);
        CanteenBusinessHistory history = new CanteenBusinessHistory();
        LocalDateTime before = LocalDateTime.now().minusSeconds(1);

        Long id = historyTx.createHistory(history);

        assertEquals(900L, id);
        assertNotNull(history.getOperatedAt());
        assertNotNull(history.getCreatedAt());
        assertTrue(history.getOperatedAt().isAfter(before));
        verify(historyMapper).insert(history);
        verify(businessHistoryService, times(0)).record(any(), any(), any(), any(), any(), any(), any(),
                any());
    }
}
