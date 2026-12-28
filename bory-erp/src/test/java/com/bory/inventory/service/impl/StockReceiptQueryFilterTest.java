package com.bory.inventory.service.impl;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.inventory.domain.StockReceipt;
import com.bory.inventory.mapper.StockReceiptMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 入库单列表高级筛选：入库日期范围、来源单据号与过账状态必须真正落到查询条件，
 * 未传时不得产生多余过滤。避免前端筛选栏有字段、后端却静默忽略。
 */
@ExtendWith(MockitoExtension.class)
class StockReceiptQueryFilterTest
{
    @Mock
    private StockReceiptMapper receiptMapper;

    @InjectMocks
    private StockReceiptServiceImpl receiptService;

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, StockReceipt.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void advancedFiltersAreAppliedToQueryWrapper()
    {
        when(receiptMapper.selectPage(any(Page.class), any(Wrapper.class))).thenReturn(new Page<>());
        StockReceipt query = new StockReceipt();
        query.setReceiptNo("RK");
        query.setBeginDate(LocalDate.of(2026, 12, 1));
        query.setEndDate(LocalDate.of(2026, 12, 31));
        query.setSourceDocNo("SO-001");
        query.setPostStatus("POSTED");

        receiptService.selectReceiptPage(new Page<>(1, 10), query);

        ArgumentCaptor<Wrapper<StockReceipt>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(receiptMapper).selectPage(any(Page.class), captor.capture());
        LambdaQueryWrapper<StockReceipt> wrapper = (LambdaQueryWrapper<StockReceipt>) captor.getValue();
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("receipt_no LIKE"), "缺少入库单号过滤: " + sql);
        assertTrue(sql.contains("source_doc_no LIKE"), "缺少来源单据号过滤: " + sql);
        assertTrue(sql.contains("receipt_date >="), "缺少入库开始日期过滤: " + sql);
        assertTrue(sql.contains("receipt_date <="), "缺少入库结束日期过滤: " + sql);
        assertTrue(sql.contains("posted_time IS NOT NULL"), "POSTED 过账状态过滤不正确: " + sql);
        assertTrue(wrapper.getParamNameValuePairs().containsValue(LocalDate.of(2026, 12, 1)));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(LocalDate.of(2026, 12, 31)));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("%SO-001%"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void unpostedFilterTargetsNullPostedTime()
    {
        when(receiptMapper.selectPage(any(Page.class), any(Wrapper.class))).thenReturn(new Page<>());
        StockReceipt query = new StockReceipt();
        query.setPostStatus("UNPOSTED");

        receiptService.selectReceiptPage(new Page<>(1, 10), query);

        ArgumentCaptor<Wrapper<StockReceipt>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(receiptMapper).selectPage(any(Page.class), captor.capture());
        LambdaQueryWrapper<StockReceipt> wrapper = (LambdaQueryWrapper<StockReceipt>) captor.getValue();
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("posted_time IS NULL"), "UNPOSTED 过账状态过滤不正确: " + sql);
        assertFalse(sql.contains("IS NOT NULL"), sql);
    }

    @Test
    @SuppressWarnings("unchecked")
    void noAdvancedFiltersLeavesWrapperClean()
    {
        when(receiptMapper.selectPage(any(Page.class), any(Wrapper.class))).thenReturn(new Page<>());

        receiptService.selectReceiptPage(new Page<>(1, 10), new StockReceipt());

        ArgumentCaptor<Wrapper<StockReceipt>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(receiptMapper).selectPage(any(Page.class), captor.capture());
        LambdaQueryWrapper<StockReceipt> wrapper = (LambdaQueryWrapper<StockReceipt>) captor.getValue();
        String sql = wrapper.getSqlSegment();
        assertFalse(sql.contains("receipt_date"), sql);
        assertFalse(sql.contains("posted_time"), sql);
        assertFalse(sql.contains("source_doc_no"), sql);
    }
}
