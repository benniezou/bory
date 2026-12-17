package com.bory.gad.affair.catalog;

import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.AffairTestSupport;
import com.bory.gad.affair.catalog.constants.ServiceCatalogConstants;
import com.bory.gad.affair.catalog.domain.ServiceCategory;
import com.bory.gad.affair.catalog.domain.ServiceItem;
import com.bory.gad.affair.catalog.domain.ServiceItemRequirement;
import com.bory.gad.affair.catalog.dto.ServiceItemRequirementInput;
import com.bory.gad.affair.catalog.dto.ServiceItemUpsertRequest;
import com.bory.gad.affair.catalog.mapper.ServiceCategoryMapper;
import com.bory.gad.affair.catalog.mapper.ServiceItemMapper;
import com.bory.gad.affair.catalog.mapper.ServiceItemRequirementMapper;
import com.bory.gad.affair.catalog.service.impl.ServiceItemServiceImpl;
import com.bory.gad.affair.catalog.service.impl.ServiceItemTxService;
import com.bory.gad.base.BaseGuardTestBase;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 行政服务项目：分类必须启用、编码唯一、渠道/时长/标志位校验、办理要求类型白名单与整体替换、
 * 启停同状态拦截。
 */
class ServiceItemGuardTest extends BaseGuardTestBase {

    private ServiceItemTxService txService;

    private ServiceItemMapper itemMapper;

    private ServiceItemRequirementMapper requirementMapper;

    private ServiceCategoryMapper categoryMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private ServiceItemServiceImpl service;

    @BeforeAll
    static void initTables() {
        AffairTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        txService = mock(ServiceItemTxService.class);
        itemMapper = mock(ServiceItemMapper.class);
        requirementMapper = mock(ServiceItemRequirementMapper.class);
        categoryMapper = mock(ServiceCategoryMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new ServiceItemServiceImpl(txService, itemMapper, requirementMapper, categoryMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private ServiceItemUpsertRequest createRequest() {
        ServiceItemUpsertRequest request = new ServiceItemUpsertRequest();
        request.setCompanyId(1L);
        request.setServiceCode("SRV-001");
        request.setServiceName("工牌补办");
        request.setCategoryId(3L);
        request.setExpectedHours(new BigDecimal("2.50"));
        return request;
    }

    private ServiceCategory category(long id, String status) {
        ServiceCategory category = new ServiceCategory();
        category.setId(id);
        category.setCompanyId(1L);
        category.setCategoryCode("CAT-" + id);
        category.setCategoryName("分类" + id);
        category.setStatus(status);
        return category;
    }

    private ServiceItem item(long id, String status) {
        ServiceItem item = new ServiceItem();
        item.setId(id);
        item.setCompanyId(1L);
        item.setServiceCode("SRV-001");
        item.setServiceName("工牌补办");
        item.setCategoryId(3L);
        item.setStatus(status);
        return item;
    }

    @Test
    void create_rejectsInactiveOrForeignCategory() {
        when(categoryMapper.selectOne(any())).thenReturn(category(3L, ServiceCatalogConstants.STATUS_INACTIVE));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(ex.getMessage().contains("服务分类已停用，不能选择"));

        when(categoryMapper.selectOne(any())).thenReturn(null);

        ServiceException foreign = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertTrue(foreign.getMessage().contains("服务分类不存在或不属于当前公司"));
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsDuplicateCode() {
        when(categoryMapper.selectOne(any())).thenReturn(category(3L, ServiceCatalogConstants.STATUS_ACTIVE));
        when(itemMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));

        assertTrue(ex.getMessage().contains("服务项目编码已存在"));
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void create_appliesDefaultsAndDelegates() {
        when(categoryMapper.selectOne(any())).thenReturn(category(3L, ServiceCatalogConstants.STATUS_ACTIVE));
        when(itemMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(ServiceItem.class), eq(operator), eq("k"), anyString())).thenReturn(88L);

        String result = service.create(createRequest(), "k");

        assertEquals("88", result);
        ArgumentCaptor<ServiceItem> captor = ArgumentCaptor.forClass(ServiceItem.class);
        verify(txService).create(captor.capture(), eq(operator), eq("k"), anyString());
        ServiceItem saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("SRV-001", saved.getServiceCode());
        assertEquals("工牌补办", saved.getServiceName());
        assertEquals(3L, saved.getCategoryId());
        assertEquals(ServiceCatalogConstants.CHANNEL_INTERNAL, saved.getServiceChannel());
        assertEquals(new BigDecimal("2.50"), saved.getExpectedHours());
        assertEquals(1, saved.getRequireConfirmation());
        assertEquals(0, saved.getRequireReview());
        assertEquals(ServiceCatalogConstants.STATUS_ACTIVE, saved.getStatus());
        assertEquals(0, saved.getSortOrder());
    }

    @Test
    void create_rejectsInvalidChannelHoursAndFlags() {
        when(categoryMapper.selectOne(any())).thenReturn(category(3L, ServiceCatalogConstants.STATUS_ACTIVE));

        ServiceItemUpsertRequest badChannel = createRequest();
        badChannel.setServiceChannel("PHONE");
        ServiceException exChannel = assertThrows(ServiceException.class, () -> service.create(badChannel, "k"));
        assertTrue(exChannel.getMessage().contains("服务渠道不正确"));

        ServiceItemUpsertRequest badHours = createRequest();
        badHours.setExpectedHours(new BigDecimal("-1"));
        ServiceException exHours = assertThrows(ServiceException.class, () -> service.create(badHours, "k"));
        assertTrue(exHours.getMessage().contains("参考处理时长不能为负数"));

        ServiceItemUpsertRequest badFlag = createRequest();
        badFlag.setRequireConfirmation(2);
        ServiceException exFlag = assertThrows(ServiceException.class, () -> service.create(badFlag, "k"));
        assertTrue(exFlag.getMessage().contains("是否需要申请人确认只能为 0 或 1"));

        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void replaceRequirements_rejectsInvalidInput() {
        ServiceItem item = item(10L, ServiceCatalogConstants.STATUS_ACTIVE);
        when(txService.selectInCompany(1L, 10L)).thenReturn(item);

        ServiceItemRequirementInput badType = new ServiceItemRequirementInput();
        badType.setRequirementType("FILE");
        badType.setRequirementName("身份证复印件");
        ServiceException exType = assertThrows(ServiceException.class,
                () -> service.replaceRequirements(1L, 10L, List.of(badType), "k"));
        assertTrue(exType.getMessage().contains("要求类型不正确"));

        ServiceItemRequirementInput blankName = new ServiceItemRequirementInput();
        blankName.setRequirementType("MATERIAL");
        blankName.setRequirementName("  ");
        ServiceException exName = assertThrows(ServiceException.class,
                () -> service.replaceRequirements(1L, 10L, List.of(blankName), "k"));
        assertTrue(exName.getMessage().contains("要求名称不能为空"));

        verify(txService, never()).replaceRequirements(any(), any(), anyList(), any(), anyString(), anyString());
    }

    @Test
    void replaceRequirements_buildsRowsAndDelegates() {
        ServiceItem item = item(10L, ServiceCatalogConstants.STATUS_ACTIVE);
        when(txService.selectInCompany(1L, 10L)).thenReturn(item);

        ServiceItemRequirementInput first = new ServiceItemRequirementInput();
        first.setRequirementType("material");
        first.setRequirementName("身份证复印件");
        first.setRequirementDesc("正反面");
        ServiceItemRequirementInput second = new ServiceItemRequirementInput();
        second.setRequirementType("INFORMATION");
        second.setRequirementName("补办说明");
        second.setIsRequired(0);
        second.setSortOrder(5);

        service.replaceRequirements(1L, 10L, Arrays.asList(first, second), "k");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ServiceItemRequirement>> rowsCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).replaceRequirements(eq(1L), eq(item), rowsCaptor.capture(), eq(operator), eq("k"),
                anyString());
        List<ServiceItemRequirement> rows = rowsCaptor.getValue();
        assertEquals(2, rows.size());
        assertEquals("MATERIAL", rows.get(0).getRequirementType());
        assertEquals("身份证复印件", rows.get(0).getRequirementName());
        assertEquals("正反面", rows.get(0).getRequirementDesc());
        assertEquals(1, rows.get(0).getIsRequired());
        assertEquals(1, rows.get(0).getSortOrder());
        assertEquals("INFORMATION", rows.get(1).getRequirementType());
        assertEquals(0, rows.get(1).getIsRequired());
        assertEquals(5, rows.get(1).getSortOrder());
    }

    @Test
    void disable_rejectsSameStatusAndToggles() {
        ServiceItem inactive = item(20L, ServiceCatalogConstants.STATUS_INACTIVE);
        when(txService.selectInCompany(1L, 20L)).thenReturn(inactive);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.disable(1L, 20L, null, "k"));
        assertTrue(ex.getMessage().contains("服务项目已处于停用状态"));
        verify(txService, never()).toggle(any(), any(), any(), anyString(), any(), any(), anyString(), anyString());

        ServiceItem active = item(21L, ServiceCatalogConstants.STATUS_ACTIVE);
        when(txService.selectInCompany(1L, 21L)).thenReturn(active);

        service.disable(1L, 21L, "业务下线", "k");

        ArgumentCaptor<ServiceItem> patchCaptor = ArgumentCaptor.forClass(ServiceItem.class);
        verify(txService).toggle(eq(1L), eq(active), patchCaptor.capture(),
                eq(ServiceCatalogConstants.ACTION_DISABLE), eq("业务下线"), eq(operator), eq("k"), anyString());
        assertEquals(ServiceCatalogConstants.STATUS_INACTIVE, patchCaptor.getValue().getStatus());
        assertNotNull(patchCaptor.getValue().getUpdatedAt());
    }
}
