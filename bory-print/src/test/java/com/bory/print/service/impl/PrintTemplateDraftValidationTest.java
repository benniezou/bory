package com.bory.print.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.print.domain.PrintTemplate;
import com.bory.print.mapper.PrintTemplateMapper;

/**
 * 打印模板草稿编辑/批准必填校验（P4-028 零约束接口补最小校验）：
 * edit 通道整体覆盖名称/业务类型，必须在合并态上复用必填校验；
 * approve 对存量草稿再守一次，防止空名称/空业务类型流入已批准版本。
 *
 * @author bory
 */
@ExtendWith(MockitoExtension.class)
class PrintTemplateDraftValidationTest
{
    private static final Long ID = 1L;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PrintTemplate.class);
    }

    @Mock
    private PrintTemplateMapper printTemplateMapper;

    @InjectMocks
    private PrintTemplateServiceImpl service;

    @Test
    void updateDraftRejectsBlankTemplateName()
    {
        when(printTemplateMapper.selectById(ID)).thenReturn(draft("旧名称", "PURCHASE_ORDER"));
        PrintTemplate req = new PrintTemplate();
        req.setId(ID);
        req.setTemplateName("");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            lenient().when(SecurityUtils.getUsername()).thenReturn("tester");

            ServiceException e = assertThrows(ServiceException.class, () -> service.updateDraft(req));
            assertEquals("模板名称不能为空", e.getMessage());
            verify(printTemplateMapper, never()).updateById(any(PrintTemplate.class));
        }
    }

    @Test
    void updateDraftRejectsBlankBizType()
    {
        when(printTemplateMapper.selectById(ID)).thenReturn(draft("旧名称", "PURCHASE_ORDER"));
        PrintTemplate req = new PrintTemplate();
        req.setId(ID);
        req.setBizType("");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            lenient().when(SecurityUtils.getUsername()).thenReturn("tester");

            ServiceException e = assertThrows(ServiceException.class, () -> service.updateDraft(req));
            assertEquals("业务类型不能为空", e.getMessage());
            verify(printTemplateMapper, never()).updateById(any(PrintTemplate.class));
        }
    }

    @Test
    void updateDraftKeepsPartialUpdateSemantics()
    {
        when(printTemplateMapper.selectById(ID)).thenReturn(draft("旧名称", "PURCHASE_ORDER"));
        when(printTemplateMapper.updateById(any(PrintTemplate.class))).thenReturn(1);
        PrintTemplate req = new PrintTemplate();
        req.setId(ID);
        req.setBizType("SHIPMENT_NOTE");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            lenient().when(SecurityUtils.getUsername()).thenReturn("tester");

            service.updateDraft(req);
            verify(printTemplateMapper).updateById(any(PrintTemplate.class));
        }
    }

    @Test
    void approveRejectsLegacyDraftWithBlankName()
    {
        when(printTemplateMapper.selectById(ID)).thenReturn(draft("", "PURCHASE_ORDER"));
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            lenient().when(SecurityUtils.getUsername()).thenReturn("tester");

            ServiceException e = assertThrows(ServiceException.class, () -> service.approve(ID));
            assertEquals("模板名称不能为空", e.getMessage());
            verify(printTemplateMapper, never()).update(isNull(), any());
            verify(printTemplateMapper, never()).updateById(any(PrintTemplate.class));
        }
    }

    @Test
    void approvePublishesValidDraft()
    {
        PrintTemplate draft = draft("采购单模板", "PURCHASE_ORDER");
        when(printTemplateMapper.selectById(ID)).thenReturn(draft);
        when(printTemplateMapper.updateById(any(PrintTemplate.class))).thenReturn(1);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            lenient().when(SecurityUtils.getUsername()).thenReturn("tester");

            service.approve(ID);
            assertEquals(PrintTemplate.STAT_APPROVED, draft.getStat());
            verify(printTemplateMapper).update(isNull(), any());
            verify(printTemplateMapper).updateById(draft);
        }
    }

    private static PrintTemplate draft(String name, String bizType)
    {
        PrintTemplate template = new PrintTemplate();
        template.setId(ID);
        template.setTemplateCode("T1");
        template.setTemplateName(name);
        template.setBizType(bizType);
        template.setStat(PrintTemplate.STAT_DRAFT);
        template.setVersion(1);
        return template;
    }
}
