package com.bory.gad.canteen.base;

import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.CanteenDish;
import com.bory.gad.canteen.base.domain.CanteenDishCategory;
import com.bory.gad.canteen.base.dto.CanteenDishQuery;
import com.bory.gad.canteen.base.dto.CanteenDishUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.mapper.CanteenDishCategoryMapper;
import com.bory.gad.canteen.base.mapper.CanteenDishMapper;
import com.bory.gad.canteen.base.service.impl.CanteenDishServiceImpl;
import com.bory.gad.canteen.base.service.impl.CanteenDishTxService;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 菜品档案守卫：分类必须存在且启用、营养信息 JSON 校验、编码不可改与启停矩阵。 */
class CanteenDishGuardTest extends CanteenBaseGuardTestBase {

    private CanteenDishTxService txService;

    private CanteenDishMapper dishMapper;

    private CanteenDishCategoryMapper categoryMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private CanteenDishServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(CanteenDishTxService.class);
        dishMapper = mock(CanteenDishMapper.class);
        categoryMapper = mock(CanteenDishCategoryMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new CanteenDishServiceImpl(txService, dishMapper, categoryMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private CanteenDishCategory category(long id, long companyId, String status) {
        CanteenDishCategory category = new CanteenDishCategory();
        category.setId(id);
        category.setCompanyId(companyId);
        category.setCategoryCode("HOT");
        category.setCategoryName("热菜");
        category.setCategoryPath("/HOT");
        category.setStatus(status);
        return category;
    }

    private CanteenDishUpsertRequest createRequest() {
        CanteenDishUpsertRequest request = new CanteenDishUpsertRequest();
        request.setCompanyId(1L);
        request.setDishCode(" D-01 ");
        request.setDishName(" 红烧肉 ");
        request.setCategoryId(60L);
        request.setSpecification("份");
        request.setUnitCode("PORTION");
        request.setStandardPrice(new BigDecimal("28.00"));
        request.setCurrencyCode("CNY");
        request.setAllergenInfo("含大豆");
        request.setNutritionInfo(" { \"kcal\": 500 } ");
        return request;
    }

    private CanteenDish dish(long id, long companyId, long categoryId, String status) {
        CanteenDish dish = new CanteenDish();
        dish.setId(id);
        dish.setCompanyId(companyId);
        dish.setDishCode("D-01");
        dish.setDishName("红烧肉");
        dish.setCategoryId(categoryId);
        dish.setDishType(CanteenBaseConstants.DISH_TYPE_NORMAL);
        dish.setStatus(status);
        return dish;
    }

    private CanteenStatusRequest statusRequest(String targetStatus) {
        CanteenStatusRequest request = new CanteenStatusRequest();
        request.setTargetStatus(targetStatus);
        return request;
    }

    @Test
    void create_normalizesDefaultsValidatesCategoryAndPassesSnapshot() {
        when(categoryMapper.selectById(60L)).thenReturn(
                category(60L, 1L, CanteenBaseConstants.STATUS_ACTIVE));
        when(dishMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(CanteenDish.class), anyString(), anyString(), eq(operator), eq("k"),
                anyString())).thenReturn(61L);

        assertEquals("61", service.create(createRequest(), "k"));

        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<CanteenDish> captor = ArgumentCaptor.forClass(CanteenDish.class);
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).create(captor.capture(), jsonCaptor.capture(), anyString(), eq(operator), eq("k"),
                anyString());
        CanteenDish saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("D-01", saved.getDishCode());
        assertEquals("红烧肉", saved.getDishName());
        assertEquals(60L, saved.getCategoryId());
        assertEquals(CanteenBaseConstants.DISH_TYPE_NORMAL, saved.getDishType());
        assertEquals("{ \"kcal\": 500 }", saved.getNutritionInfo());
        assertEquals(CanteenBaseConstants.STATUS_ACTIVE, saved.getStatus());
        assertEquals(2L, saved.getCreatedBy());
        assertTrue(jsonCaptor.getValue().contains("\"dishCode\":\"D-01\""));
        assertTrue(jsonCaptor.getValue().contains("\"dishType\":\"NORMAL\""));
    }

    @Test
    void create_rejectsMissingFieldsInvalidEnumsBadNutritionAndNegativePrice() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.create(null, "k")).getMessage());

        CanteenDishUpsertRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.create(noCompany, "k")).getMessage());

        CanteenDishUpsertRequest blankCode = createRequest();
        blankCode.setDishCode(" ");
        assertEquals("菜品编码不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankCode, "k")).getMessage());

        CanteenDishUpsertRequest blankName = createRequest();
        blankName.setDishName(" ");
        assertEquals("菜品名称不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankName, "k")).getMessage());

        CanteenDishUpsertRequest badType = createRequest();
        badType.setDishType("FAST");
        assertEquals("菜品类型不正确：FAST", assertThrows(ServiceException.class,
                () -> service.create(badType, "k")).getMessage());

        CanteenDishUpsertRequest badNutrition = createRequest();
        badNutrition.setNutritionInfo("not-json");
        assertEquals("营养信息必须是合法的 JSON", assertThrows(ServiceException.class,
                () -> service.create(badNutrition, "k")).getMessage());

        CanteenDishUpsertRequest negativePrice = createRequest();
        negativePrice.setStandardPrice(new BigDecimal("-1"));
        assertEquals("标准售价不能为负数", assertThrows(ServiceException.class,
                () -> service.create(negativePrice, "k")).getMessage());

        CanteenDishUpsertRequest badStatus = createRequest();
        badStatus.setStatus("CLOSED");
        assertEquals("菜品状态不正确：CLOSED", assertThrows(ServiceException.class,
                () -> service.create(badStatus, "k")).getMessage());

        CanteenDishUpsertRequest badCategoryId = createRequest();
        badCategoryId.setCategoryId(0L);
        assertEquals("菜品分类ID格式不正确", assertThrows(ServiceException.class,
                () -> service.create(badCategoryId, "k")).getMessage());
    }

    @Test
    void create_rejectsDuplicateCodeAndInvalidCategory() {
        when(dishMapper.selectCount(any())).thenReturn(1L);
        assertEquals("菜品编码已存在", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(dishMapper.selectCount(any())).thenReturn(0L);
        assertEquals("菜品分类不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());

        when(categoryMapper.selectById(60L)).thenReturn(
                category(60L, 1L, CanteenBaseConstants.STATUS_INACTIVE));
        assertEquals("菜品分类未启用", assertThrows(ServiceException.class,
                () -> service.create(createRequest(), "k")).getMessage());
        verify(txService, never()).create(any(), anyString(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void create_replaysIdempotentResultWithoutLookups() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(77L);

        assertEquals("77", service.create(createRequest(), "k"));

        verify(dishMapper, never()).selectCount(any());
        verify(txService, never()).create(any(), anyString(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void update_rejectsCodeChangeStatusChangeAndInactiveCategory() {
        CanteenDish current = dish(15L, 1L, 60L, CanteenBaseConstants.STATUS_ACTIVE);
        when(dishMapper.selectById(15L)).thenReturn(current);

        CanteenDishUpsertRequest codeChange = createRequest();
        codeChange.setId(15L);
        codeChange.setDishCode("D-02");
        assertEquals("菜品编码不允许修改", assertThrows(ServiceException.class,
                () -> service.update(codeChange, "k")).getMessage());

        CanteenDishUpsertRequest statusChange = createRequest();
        statusChange.setId(15L);
        statusChange.setStatus("INACTIVE");
        assertEquals("菜品状态请通过状态变更接口维护", assertThrows(ServiceException.class,
                () -> service.update(statusChange, "k")).getMessage());

        when(categoryMapper.selectById(61L)).thenReturn(
                category(61L, 1L, CanteenBaseConstants.STATUS_INACTIVE));
        CanteenDishUpsertRequest categoryChange = createRequest();
        categoryChange.setId(15L);
        categoryChange.setCategoryId(61L);
        assertEquals("菜品分类未启用", assertThrows(ServiceException.class,
                () -> service.update(categoryChange, "k")).getMessage());
        verify(txService, never()).update(any(), any(), anyString(), anyString(), anyString(), any(),
                anyString(), anyString());
    }

    @Test
    void update_passesPatchedDishAndSnapshotsToTx() {
        CanteenDish current = dish(15L, 1L, 60L, CanteenBaseConstants.STATUS_ACTIVE);
        when(dishMapper.selectById(15L)).thenReturn(current);
        CanteenDishUpsertRequest request = createRequest();
        request.setId(15L);
        request.setDishName("红烧肉（新）");
        request.setStandardPrice(new BigDecimal("30.00"));

        service.update(request, "k");

        ArgumentCaptor<CanteenDish> patchCaptor = ArgumentCaptor.forClass(CanteenDish.class);
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).update(eq(current), patchCaptor.capture(), beforeCaptor.capture(),
                afterCaptor.capture(), eq(CanteenBaseConstants.DEFAULT_UPDATE_REASON), eq(operator), eq("k"),
                anyString());
        assertEquals("红烧肉（新）", patchCaptor.getValue().getDishName());
        assertEquals(new BigDecimal("30.00"), patchCaptor.getValue().getStandardPrice());
        assertTrue(beforeCaptor.getValue().contains("\"dishName\":\"红烧肉\""));
        assertTrue(afterCaptor.getValue().contains("\"dishName\":\"红烧肉（新）\""));
    }

    @Test
    void changeStatus_appliesActiveInactiveMatrixAndRejectsInvalid() {
        CanteenDish current = dish(15L, 1L, 60L, CanteenBaseConstants.STATUS_ACTIVE);
        when(dishMapper.selectById(15L)).thenReturn(current);

        service.changeStatus(1L, 15L, statusRequest("INACTIVE"), "k");
        verify(txService).transition(eq(current), eq(CanteenBaseConstants.STATUS_INACTIVE), anyString(),
                anyString(), eq(CanteenBaseConstants.DEFAULT_STATUS_REASON), eq(operator), eq("k"), anyString());

        assertEquals("菜品状态不能从 ACTIVE 变更为 ACTIVE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 15L, statusRequest("ACTIVE"), "k")).getMessage());
        assertEquals("目标状态不正确：BAD", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 15L, statusRequest("BAD"), "k")).getMessage());
        assertEquals("目标状态不能为空", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 15L, statusRequest(null), "k")).getMessage());

        current.setStatus("CLOSED");
        assertEquals("菜品状态不允许从 CLOSED 变更为 ACTIVE", assertThrows(ServiceException.class,
                () -> service.changeStatus(1L, 15L, statusRequest("ACTIVE"), "k")).getMessage());
    }

    @Test
    void pageAndDetailGuardsEnforceCompanyScope() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(new CanteenDishQuery())).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 15L)).getMessage());
        assertEquals("菜品ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        assertEquals("菜品不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 15L)).getMessage());
    }
}
