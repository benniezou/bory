package com.bory.fms.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.event.BusinessDocumentPostedEvent;
import com.bory.common.exception.ServiceException;
import com.bory.fms.domain.FmGlVoucherTemplate;
import com.bory.fms.domain.dto.VoucherGenerateCommand;
import com.bory.fms.mapper.FmGlVoucherTemplateMapper;
import com.bory.fms.service.IFmVoucherGenerateService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 过账事件 → 凭证生成监听器：未配置启用模板时零行为（不调 generate、不抛错），
 * 配置后按事件字段原样映射命令，生成失败原样抛出（同事务回滚语义）。
 */
@ExtendWith(MockitoExtension.class)
class BusinessDocumentPostedVoucherListenerTest
{
    private static final String SOURCE_SYSTEM = "ERP";
    private static final String SOURCE_TYPE = "STOCK_ISSUE";
    private static final Long SOURCE_ID = 9001L;
    private static final String SOURCE_NO = "SI-2026-001";
    private static final LocalDate BIZ_DATE = LocalDate.of(2026, 12, 11);
    private static final String OPERATOR = "tester";
    private static final String SUMMARY = "库存出库";

    @BeforeAll
    static void initTableInfo()
    {
        // 纯单测没有 Spring 容器，LambdaQueryWrapper 解析列名依赖 TableInfo 静态缓存
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, FmGlVoucherTemplate.class);
    }

    @Mock
    private FmGlVoucherTemplateMapper templateMapper;

    @Mock
    private IFmVoucherGenerateService voucherGenerateService;

    @InjectMocks
    private BusinessDocumentPostedVoucherListener listener;

    @Test
    void noEnabledTemplateSkipsGenerateSilently()
    {
        when(templateMapper.selectCount(any())).thenReturn(0L);

        listener.onBusinessDocumentPosted(event(BIZ_DATE));

        verify(voucherGenerateService, never()).generate(any());
    }

    @Test
    void nullTemplateCountSkipsGenerateSilently()
    {
        when(templateMapper.selectCount(any())).thenReturn(null);

        listener.onBusinessDocumentPosted(event(BIZ_DATE));

        verify(voucherGenerateService, never()).generate(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void enabledTemplateMapsEventFieldsToGenerateCommand()
    {
        when(templateMapper.selectCount(any())).thenReturn(1L);
        when(voucherGenerateService.generate(any())).thenReturn(88L);
        BusinessDocumentPostedEvent event = event(BIZ_DATE);

        listener.onBusinessDocumentPosted(event);

        ArgumentCaptor<Wrapper<FmGlVoucherTemplate>> wrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(templateMapper).selectCount(wrapperCaptor.capture());
        LambdaQueryWrapper<FmGlVoucherTemplate> wrapper =
                (LambdaQueryWrapper<FmGlVoucherTemplate>) wrapperCaptor.getValue();
        assertTrue(wrapper.getSqlSegment().contains("source_system"));
        assertTrue(wrapper.getSqlSegment().contains("source_type"));
        assertTrue(wrapper.getSqlSegment().contains("enabled"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(SOURCE_SYSTEM));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(SOURCE_TYPE));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(1));

        ArgumentCaptor<VoucherGenerateCommand> commandCaptor = ArgumentCaptor.forClass(VoucherGenerateCommand.class);
        verify(voucherGenerateService).generate(commandCaptor.capture());
        VoucherGenerateCommand command = commandCaptor.getValue();
        assertEquals(SOURCE_SYSTEM, command.getSourceSystem());
        assertEquals(SOURCE_TYPE, command.getSourceType());
        assertEquals(SOURCE_ID, command.getSourceId());
        assertEquals(SOURCE_NO, command.getSourceNo());
        assertEquals(BIZ_DATE, command.getVoucherDate());
        assertNull(command.getPeriodId());
        assertEquals(SUMMARY, command.getSummary());
        assertEquals(OPERATOR, command.getOperator());
        assertSame(event.getVariables(), command.getVariables());
        assertEquals(new BigDecimal("12.50"), command.getVariables().get("outAmount"));
        assertEquals(new BigDecimal("-12.50"), command.getVariables().get("amount"));
        assertEquals(new BigDecimal("5.000000"), command.getVariables().get("qty"));
    }

    @Test
    void missingBizDateFallsBackToToday()
    {
        when(templateMapper.selectCount(any())).thenReturn(1L);
        when(voucherGenerateService.generate(any())).thenReturn(88L);

        listener.onBusinessDocumentPosted(event(null));

        ArgumentCaptor<VoucherGenerateCommand> commandCaptor = ArgumentCaptor.forClass(VoucherGenerateCommand.class);
        verify(voucherGenerateService).generate(commandCaptor.capture());
        assertEquals(LocalDate.now(), commandCaptor.getValue().getVoucherDate());
    }

    @Test
    void generateFailureIsRethrownUnchanged()
    {
        when(templateMapper.selectCount(any())).thenReturn(1L);
        ServiceException failure = new ServiceException("凭证模板【T-STOCK-ISSUE】生成的借贷合计不相等：借方 12.50，贷方 0.00");
        when(voucherGenerateService.generate(any())).thenThrow(failure);

        ServiceException thrown = assertThrows(ServiceException.class,
                () -> listener.onBusinessDocumentPosted(event(BIZ_DATE)));

        // 不包装不吞：同一异常实例抛回发布方，让库存过账事务一起回滚
        assertSame(failure, thrown);
    }

    private static BusinessDocumentPostedEvent event(LocalDate bizDate)
    {
        Map<String, BigDecimal> variables = new LinkedHashMap<>();
        variables.put("amount", new BigDecimal("-12.50"));
        variables.put("inAmount", new BigDecimal("0.00"));
        variables.put("outAmount", new BigDecimal("12.50"));
        variables.put("qty", new BigDecimal("5.000000"));
        return new BusinessDocumentPostedEvent(SOURCE_SYSTEM, SOURCE_TYPE, SOURCE_ID, SOURCE_NO, bizDate,
                SUMMARY, OPERATOR, variables);
    }
}
