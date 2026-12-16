package com.bory.fms.gl.service.impl;

import java.util.List;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.base.domain.CashFlowItem;
import com.bory.fms.gl.domain.GlSubject;
import com.bory.fms.gl.domain.GlVoucherRule;
import com.bory.fms.gl.domain.GlVoucherTemplate;
import com.bory.fms.gl.domain.dto.VoucherTemplateSaveRequest;
import com.bory.fms.base.mapper.CashFlowItemMapper;
import com.bory.fms.gl.mapper.GlSubjectMapper;
import com.bory.fms.gl.mapper.GlVoucherRuleMapper;
import com.bory.fms.gl.mapper.GlVoucherTemplateMapper;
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
class VoucherTemplateServiceImplTest
{
    private static final Long TEMPLATE_ID = 700L;
    private static final Long SUBJECT_ID = 1001L;
    private static final Long CASH_FLOW_ITEM_ID = 300L;

    @Mock
    private GlVoucherTemplateMapper templateMapper;
    @Mock
    private GlVoucherRuleMapper ruleMapper;
    @Mock
    private GlSubjectMapper subjectMapper;
    @Mock
    private CashFlowItemMapper cashFlowItemMapper;

    @InjectMocks
    private VoucherTemplateServiceImpl service;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, GlVoucherTemplate.class);
        TableInfoHelper.initTableInfo(assistant, GlVoucherRule.class);
    }

    @BeforeEach
    void setUp()
    {
        MockitoAnnotations.openMocks(this);
        when(templateMapper.selectCount(any())).thenReturn(0L);
        doAnswer(invocation -> {
            GlVoucherTemplate template = invocation.getArgument(0);
            template.setId(TEMPLATE_ID);
            return 1;
        }).when(templateMapper).insert(any(GlVoucherTemplate.class));
        when(subjectMapper.selectById(SUBJECT_ID)).thenReturn(leafSubject());
    }

    @Test
    void createPersistsRuleCashFlowItem()
    {
        when(cashFlowItemMapper.selectById(CASH_FLOW_ITEM_ID)).thenReturn(cashFlowItem(1));

        Long id = service.create(request(CASH_FLOW_ITEM_ID));

        assertEquals(TEMPLATE_ID, id);
        ArgumentCaptor<GlVoucherRule> captor = ArgumentCaptor.forClass(GlVoucherRule.class);
        verify(ruleMapper).insert(captor.capture());
        assertEquals(TEMPLATE_ID, captor.getValue().getTemplateId());
        assertEquals(CASH_FLOW_ITEM_ID, captor.getValue().getCashFlowItemId());
    }

    @Test
    void createKeepsRuleWithoutCashFlowItem()
    {
        service.create(request(null));

        ArgumentCaptor<GlVoucherRule> captor = ArgumentCaptor.forClass(GlVoucherRule.class);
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
        verify(ruleMapper, never()).insert(any(GlVoucherRule.class));
    }

    @Test
    void createRejectsDisabledCashFlowItem()
    {
        when(cashFlowItemMapper.selectById(CASH_FLOW_ITEM_ID)).thenReturn(cashFlowItem(0));

        ServiceException exception = assertThrows(ServiceException.class,
                () -> service.create(request(CASH_FLOW_ITEM_ID)));
        assertTrue(exception.getMessage().contains("已停用"));
        verify(ruleMapper, never()).insert(any(GlVoucherRule.class));
    }

    private VoucherTemplateSaveRequest request(Long cashFlowItemId)
    {
        VoucherTemplateSaveRequest.Rule rule = new VoucherTemplateSaveRequest.Rule();
        rule.setLineNo(1);
        rule.setSubjectId(SUBJECT_ID);
        rule.setDirection(FinanceConstants.DIRECTION_DEBIT);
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

    private GlSubject leafSubject()
    {
        GlSubject subject = new GlSubject();
        subject.setId(SUBJECT_ID);
        subject.setSubjectCode("1001");
        subject.setSubjectName("库存现金");
        subject.setEnabled(1);
        subject.setIsLeaf(1);
        return subject;
    }

    private CashFlowItem cashFlowItem(int enabled)
    {
        CashFlowItem item = new CashFlowItem();
        item.setId(CASH_FLOW_ITEM_ID);
        item.setItemCode("CF01");
        item.setItemName("销售商品收到的现金");
        item.setEnabled(enabled);
        return item;
    }
}
