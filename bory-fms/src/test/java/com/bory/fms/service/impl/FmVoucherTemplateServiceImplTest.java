package com.bory.fms.service.impl;

import java.util.List;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmCashFlowItem;
import com.bory.fms.domain.FmGlSubject;
import com.bory.fms.domain.FmGlVoucherRule;
import com.bory.fms.domain.FmGlVoucherTemplate;
import com.bory.fms.domain.dto.VoucherTemplateSaveRequest;
import com.bory.fms.mapper.FmCashFlowItemMapper;
import com.bory.fms.mapper.FmGlSubjectMapper;
import com.bory.fms.mapper.FmGlVoucherRuleMapper;
import com.bory.fms.mapper.FmGlVoucherTemplateMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 模板规则保存时的现金流量项目：落库继承 + 存在性/启用校验。
 */
class FmVoucherTemplateServiceImplTest
{
    private static final Long TEMPLATE_ID = 700L;
    private static final Long SUBJECT_ID = 1001L;
    private static final Long CASH_FLOW_ITEM_ID = 300L;

    @Mock
    private FmGlVoucherTemplateMapper templateMapper;
    @Mock
    private FmGlVoucherRuleMapper ruleMapper;
    @Mock
    private FmGlSubjectMapper subjectMapper;
    @Mock
    private FmCashFlowItemMapper cashFlowItemMapper;

    @InjectMocks
    private FmVoucherTemplateServiceImpl service;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, FmGlVoucherTemplate.class);
        TableInfoHelper.initTableInfo(assistant, FmGlVoucherRule.class);
    }

    @BeforeEach
    void setUp()
    {
        MockitoAnnotations.openMocks(this);
        when(templateMapper.selectCount(any())).thenReturn(0L);
        doAnswer(invocation -> {
            FmGlVoucherTemplate template = invocation.getArgument(0);
            template.setId(TEMPLATE_ID);
            return 1;
        }).when(templateMapper).insert(any(FmGlVoucherTemplate.class));
        when(subjectMapper.selectById(SUBJECT_ID)).thenReturn(leafSubject());
    }

    @Test
    void createPersistsRuleCashFlowItem()
    {
        when(cashFlowItemMapper.selectById(CASH_FLOW_ITEM_ID)).thenReturn(cashFlowItem(1));

        Long id = service.create(request(CASH_FLOW_ITEM_ID));

        assertEquals(TEMPLATE_ID, id);
        ArgumentCaptor<FmGlVoucherRule> captor = ArgumentCaptor.forClass(FmGlVoucherRule.class);
        verify(ruleMapper).insert(captor.capture());
        assertEquals(TEMPLATE_ID, captor.getValue().getTemplateId());
        assertEquals(CASH_FLOW_ITEM_ID, captor.getValue().getCashFlowItemId());
    }

    @Test
    void createKeepsRuleWithoutCashFlowItem()
    {
        service.create(request(null));

        ArgumentCaptor<FmGlVoucherRule> captor = ArgumentCaptor.forClass(FmGlVoucherRule.class);
        verify(ruleMapper).insert(captor.capture());
        assertNull(captor.getValue().getCashFlowItemId());
        verify(cashFlowItemMapper, never()).selectById(any());
    }

    @Test
    void createRejectsMissingCashFlowItem()
    {
        when(cashFlowItemMapper.selectById(CASH_FLOW_ITEM_ID)).thenReturn(null);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.create(request(CASH_FLOW_ITEM_ID)));
        assertTrue(exception.getMessage().contains("现金流量项目不存在"));
        verify(ruleMapper, never()).insert(any(FmGlVoucherRule.class));
    }

    @Test
    void createRejectsDisabledCashFlowItem()
    {
        when(cashFlowItemMapper.selectById(CASH_FLOW_ITEM_ID)).thenReturn(cashFlowItem(0));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.create(request(CASH_FLOW_ITEM_ID)));
        assertTrue(exception.getMessage().contains("已停用"));
        verify(ruleMapper, never()).insert(any(FmGlVoucherRule.class));
    }

    private VoucherTemplateSaveRequest request(Long cashFlowItemId)
    {
        VoucherTemplateSaveRequest.Rule rule = new VoucherTemplateSaveRequest.Rule();
        rule.setLineNo(1);
        rule.setSubjectId(SUBJECT_ID);
        rule.setDirection(FmsConstants.DIRECTION_DEBIT);
        rule.setAmountExpression("amount");
        rule.setCashFlowItemId(cashFlowItemId);

        VoucherTemplateSaveRequest request = new VoucherTemplateSaveRequest();
        request.setTemplateCode("T-STOCK-IN");
        request.setTemplateName("库存入库凭证");
        request.setSourceSystem("ERP");
        request.setSourceType("STOCK_IN");
        request.setRules(List.of(rule));
        return request;
    }

    private FmGlSubject leafSubject()
    {
        FmGlSubject subject = new FmGlSubject();
        subject.setId(SUBJECT_ID);
        subject.setSubjectCode("1001");
        subject.setSubjectName("库存现金");
        subject.setEnabled(1);
        subject.setIsLeaf(1);
        return subject;
    }

    private FmCashFlowItem cashFlowItem(int enabled)
    {
        FmCashFlowItem item = new FmCashFlowItem();
        item.setId(CASH_FLOW_ITEM_ID);
        item.setItemCode("CF01");
        item.setItemName("销售商品收到的现金");
        item.setEnabled(enabled);
        return item;
    }
}
