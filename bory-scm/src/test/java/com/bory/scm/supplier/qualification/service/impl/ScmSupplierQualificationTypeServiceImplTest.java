package com.bory.scm.supplier.qualification.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.dao.DuplicateKeyException;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationType;
import com.bory.scm.supplier.qualification.dto.ScmSupplierQualificationDtos.TypeQuery;
import com.bory.scm.supplier.qualification.dto.ScmSupplierQualificationDtos.TypeSaveRequest;
import com.bory.scm.supplier.qualification.mapper.ScmSupplierQualificationTypeMapper;
import com.bory.scm.supplier.qualification.vo.ScmSupplierQualificationVOs.TypeVO;

class ScmSupplierQualificationTypeServiceImplTest
{
    private ScmSupplierQualificationTypeMapper typeMapper;
    private ScmSupplierQualificationTypeServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ScmSupplierQualificationType.class);
        typeMapper = mock(ScmSupplierQualificationTypeMapper.class);
        service = new ScmSupplierQualificationTypeServiceImpl(typeMapper);
    }

    @Test
    void createNormalizesFieldsAndPersistsActiveType()
    {
        when(typeMapper.insert(any(ScmSupplierQualificationType.class))).thenReturn(1);

        TypeVO vo = service.create(request(" ql_biz ", " 营业执照 ", "business_license", "supplier",
                " 主体证照 ", 1, 1, 60, "block_new_qualification", 20));

        ArgumentCaptor<ScmSupplierQualificationType> captor =
                ArgumentCaptor.forClass(ScmSupplierQualificationType.class);
        verify(typeMapper).insert(captor.capture());
        ScmSupplierQualificationType saved = captor.getValue();
        assertNotNull(saved.getId());
        assertEquals("QL_BIZ", saved.getQualificationTypeCode());
        assertEquals("营业执照", saved.getQualificationTypeName());
        assertEquals("BUSINESS_LICENSE", saved.getQualificationCategory());
        assertEquals("SUPPLIER", saved.getOwnerType());
        assertEquals("主体证照", saved.getDescription());
        assertEquals(1, saved.getRequiredReview());
        assertEquals(1, saved.getExpiryRequired());
        assertEquals(60, saved.getDefaultWarningDays());
        assertEquals("BLOCK_NEW_QUALIFICATION", saved.getDefaultExpiryAction());
        assertEquals("ACTIVE", saved.getStatus());
        assertEquals(20, saved.getSortOrder());
        assertNotNull(saved.getCreatedAt());
        assertEquals(vo.id(), saved.getId());
        assertEquals("ACTIVE", vo.status());
    }

    @Test
    void createAppliesDefaultsWhenOptionalValuesMissing()
    {
        when(typeMapper.insert(any(ScmSupplierQualificationType.class))).thenReturn(1);

        TypeVO vo = service.create(new TypeSaveRequest("QL_TAX", "税务登记", "TAX", "SOURCE",
                null, null, null, null, null, null));

        assertEquals(1, vo.requiredReview());
        assertEquals(0, vo.expiryRequired());
        assertEquals(30, vo.defaultWarningDays());
        assertEquals("WARNING_ONLY", vo.defaultExpiryAction());
        assertEquals(0, vo.sortOrder());
    }

    @Test
    void createRejectsInvalidFields()
    {
        assertEquals("资质类型编码不能为空", assertThrows(ServiceException.class,
                () -> service.create(request(" ", "营业执照", "BUSINESS_LICENSE", "SUPPLIER",
                        null, 1, 0, 30, "WARNING_ONLY", 0))).getMessage());
        assertEquals("资质类型名称不能为空", assertThrows(ServiceException.class,
                () -> service.create(request("QL_BIZ", " ", "BUSINESS_LICENSE", "SUPPLIER",
                        null, 1, 0, 30, "WARNING_ONLY", 0))).getMessage());
        assertThrows(ServiceException.class, () -> service.create(request("QL_BIZ", "营业执照",
                "BAD_CATEGORY", "SUPPLIER", null, 1, 0, 30, "WARNING_ONLY", 0)));
        assertThrows(ServiceException.class, () -> service.create(request("QL_BIZ", "营业执照",
                "BUSINESS_LICENSE", "BAD_OWNER", null, 1, 0, 30, "WARNING_ONLY", 0)));
        assertEquals("是否必须审核只能是0或1", assertThrows(ServiceException.class,
                () -> service.create(request("QL_BIZ", "营业执照", "BUSINESS_LICENSE", "SUPPLIER",
                        null, 2, 0, 30, "WARNING_ONLY", 0))).getMessage());
        assertEquals("是否必填有效期只能是0或1", assertThrows(ServiceException.class,
                () -> service.create(request("QL_BIZ", "营业执照", "BUSINESS_LICENSE", "SUPPLIER",
                        null, 1, 2, 30, "WARNING_ONLY", 0))).getMessage());
        assertEquals("默认预警天数不能小于0", assertThrows(ServiceException.class,
                () -> service.create(request("QL_BIZ", "营业执照", "BUSINESS_LICENSE", "SUPPLIER",
                        null, 1, 0, -1, "WARNING_ONLY", 0))).getMessage());
        assertThrows(ServiceException.class, () -> service.create(request("QL_BIZ", "营业执照",
                "BUSINESS_LICENSE", "SUPPLIER", null, 1, 0, 30, "BAD_ACTION", 0)));
        assertEquals("排序号不能小于0", assertThrows(ServiceException.class,
                () -> service.create(request("QL_BIZ", "营业执照", "BUSINESS_LICENSE", "SUPPLIER",
                        null, 1, 0, 30, "WARNING_ONLY", -1))).getMessage());
        verify(typeMapper, never()).insert(any(ScmSupplierQualificationType.class));
    }

    @Test
    void createRejectsDuplicateCode()
    {
        when(typeMapper.selectByCode("QL_BIZ")).thenReturn(type(1L, "QL_BIZ", "ACTIVE"));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(request("ql_biz", "营业执照", "BUSINESS_LICENSE", "SUPPLIER",
                        null, 1, 0, 30, "WARNING_ONLY", 0)));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
        verify(typeMapper, never()).insert(any(ScmSupplierQualificationType.class));
    }

    @Test
    void createConvertsDuplicateKeyToConflict()
    {
        when(typeMapper.insert(any(ScmSupplierQualificationType.class)))
                .thenThrow(new DuplicateKeyException("dup"));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.create(request("QL_BIZ", "营业执照", "BUSINESS_LICENSE", "SUPPLIER",
                        null, 1, 0, 30, "WARNING_ONLY", 0)));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
    }

    @Test
    void updateLocksTypeAndPreservesIdentity()
    {
        ScmSupplierQualificationType existing = type(100L, "QL_BIZ", "ACTIVE");
        existing.setOwnerType("SUPPLIER");
        existing.setQualificationTypeName("旧名称");
        when(typeMapper.selectByIdForUpdate(100L)).thenReturn(existing);
        when(typeMapper.selectByCode("QL_BIZ")).thenReturn(existing);

        TypeVO vo = service.update(100L, request(" ql_biz ", " 新名称 ", "tax", "supplier",
                " 新说明 ", 0, 1, 45, "require_review", 8));

        assertEquals(100L, vo.id());
        assertEquals("QL_BIZ", vo.qualificationTypeCode());
        assertEquals("新名称", vo.qualificationTypeName());
        assertEquals("TAX", vo.qualificationCategory());
        assertEquals("SUPPLIER", vo.ownerType());
        assertEquals("新说明", vo.description());
        assertEquals(0, vo.requiredReview());
        assertEquals(45, vo.defaultWarningDays());
        assertEquals("REQUIRE_REVIEW", vo.defaultExpiryAction());
        assertEquals("ACTIVE", vo.status());
        assertNotNull(existing.getUpdatedAt());
        verify(typeMapper).updateById(existing);
    }

    @Test
    void updateRejectsMissingRecordIdentityChangeAndDuplicateCode()
    {
        ServiceException notFound = assertThrows(ServiceException.class,
                () -> service.update(999L, request("QL_BIZ", "名称", "TAX", "SUPPLIER",
                        null, 1, 0, 30, "WARNING_ONLY", 0)));
        assertEquals(HttpStatus.NOT_FOUND, notFound.getCode());

        ScmSupplierQualificationType existing = type(100L, "QL_BIZ", "ACTIVE");
        existing.setOwnerType("SUPPLIER");
        when(typeMapper.selectByIdForUpdate(100L)).thenReturn(existing);
        assertEquals("资质类型编码不允许修改", assertThrows(ServiceException.class,
                () -> service.update(100L, request("QL_TAX", "名称", "TAX", "SUPPLIER",
                        null, 1, 0, 30, "WARNING_ONLY", 0))).getMessage());
        assertEquals("资质归属主体类型不允许修改", assertThrows(ServiceException.class,
                () -> service.update(100L, request("QL_BIZ", "名称", "TAX", "SOURCE",
                        null, 1, 0, 30, "WARNING_ONLY", 0))).getMessage());

        when(typeMapper.selectByCode("QL_BIZ")).thenReturn(type(200L, "QL_BIZ", "ACTIVE"));
        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.update(100L, request("QL_BIZ", "名称", "TAX", "SUPPLIER",
                        null, 1, 0, 30, "WARNING_ONLY", 0)));
        assertEquals(HttpStatus.CONFLICT, duplicate.getCode());
        verify(typeMapper, never()).updateById(any(ScmSupplierQualificationType.class));
    }

    @Test
    void enableAndDisableEnforceStatusTransitions()
    {
        ScmSupplierQualificationType inactive = type(100L, "QL_BIZ", "INACTIVE");
        when(typeMapper.selectByIdForUpdate(100L)).thenReturn(inactive);
        TypeVO enabled = service.enable(100L);
        assertEquals("ACTIVE", enabled.status());
        assertNotNull(inactive.getUpdatedAt());
        verify(typeMapper).updateById(inactive);
        assertEquals("已启用的资质类型不能重复启用", assertThrows(ServiceException.class,
                () -> service.enable(100L)).getMessage());

        ScmSupplierQualificationType active = type(101L, "QL_TAX", "ACTIVE");
        when(typeMapper.selectByIdForUpdate(101L)).thenReturn(active);
        TypeVO disabled = service.disable(101L);
        assertEquals("INACTIVE", disabled.status());
        assertEquals("已停用的资质类型不能重复停用", assertThrows(ServiceException.class,
                () -> service.disable(101L)).getMessage());

        ServiceException notFound = assertThrows(ServiceException.class, () -> service.disable(999L));
        assertEquals(HttpStatus.NOT_FOUND, notFound.getCode());
    }

    @Test
    void detailAndPageReturnMappedTypes()
    {
        when(typeMapper.selectById(1L)).thenReturn(type(1L, "QL_BIZ", "ACTIVE"));
        assertEquals("QL_BIZ", service.detail(1L).qualificationTypeCode());
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ServiceException.class, () -> service.detail(999L)).getCode());

        Page<ScmSupplierQualificationType> page = new Page<>(1, 10);
        Page<ScmSupplierQualificationType> result = new Page<>(1, 10, 1);
        result.setRecords(List.of(type(1L, "QL_BIZ", "ACTIVE")));
        when(typeMapper.selectPage(eqPage(), any())).thenReturn(result);
        TypeQuery query = new TypeQuery();
        query.setOwnerType("supplier");
        query.setQualificationCategory("business_license");
        query.setStatus("active");
        query.setKeyword(" 营业 ");
        IPage<TypeVO> voPage = service.page(page, query);
        assertEquals(1, voPage.getTotal());
        assertEquals("QL_BIZ", voPage.getRecords().get(0).qualificationTypeCode());

        query.setStatus("BAD");
        assertThrows(ServiceException.class, () -> service.page(page, query));
        query.setStatus(null);
        query.setOwnerType("BAD");
        assertThrows(ServiceException.class, () -> service.page(page, query));
    }

    private Page<ScmSupplierQualificationType> eqPage()
    {
        return any();
    }

    private TypeSaveRequest request(String code, String name, String category, String ownerType,
            String description, Integer requiredReview, Integer expiryRequired, Integer warningDays,
            String expiryAction, Integer sortOrder)
    {
        return new TypeSaveRequest(code, name, category, ownerType, description, requiredReview,
                expiryRequired, warningDays, expiryAction, sortOrder);
    }

    private ScmSupplierQualificationType type(Long id, String code, String status)
    {
        ScmSupplierQualificationType type = new ScmSupplierQualificationType();
        type.setId(id);
        type.setQualificationTypeCode(code);
        type.setQualificationTypeName("营业执照");
        type.setQualificationCategory("BUSINESS_LICENSE");
        type.setOwnerType("SUPPLIER");
        type.setRequiredReview(1);
        type.setExpiryRequired(0);
        type.setDefaultWarningDays(30);
        type.setDefaultExpiryAction("WARNING_ONLY");
        type.setStatus(status);
        type.setSortOrder(0);
        type.setCreatedAt(LocalDateTime.now());
        return type;
    }
}
