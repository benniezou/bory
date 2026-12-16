package com.bory.mes.production.service.impl;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.MrpPurchaseSuggestion;
import com.bory.mes.production.domain.dto.MrpConvertRequest;
import com.bory.mes.production.mapper.MrpPurchaseSuggestionMapper;
import com.bory.mes.production.service.impl.MrpServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * MRP 采购建议的可追溯性（BORY-12-0086）：
 * 引擎路径必须带运算批次，null 批次直接拒绝；
 * 转采购时建议至少要能回溯到计算批次或工单来源之一，两者都缺失的建议不得进入采购流程。
 */
@ExtendWith(MockitoExtension.class)
class MrpSuggestionTraceGuardTest
{
    @Mock
    private MrpPurchaseSuggestionMapper suggestionMapper;

    @InjectMocks
    private MrpServiceImpl mrpService;

    @Test
    void runGlobalMrpRejectsNullPlanRunId()
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> mrpService.runGlobalMrp("tester", null));
        assertTrue(ex.getMessage().contains("MRP 运算批次不能为空"), ex.getMessage());
    }

    @Test
    void convertRejectedWhenSuggestionHasNoTraceAtAll()
    {
        MrpPurchaseSuggestion suggestion = new MrpPurchaseSuggestion();
        suggestion.setId(5L);
        suggestion.setSuggestionNo("MPS-0005");
        suggestion.setStatus("OPEN");
        when(suggestionMapper.selectByIdForUpdate(5L)).thenReturn(suggestion);

        MrpConvertRequest.Line line = new MrpConvertRequest.Line();
        line.setSuggestionId(5L);
        MrpConvertRequest request = new MrpConvertRequest();
        request.setLines(List.of(line));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> mrpService.convertToRequisition(request, "tester"));
        assertTrue(ex.getMessage().contains("缺少计算批次与工单来源"), ex.getMessage());
        verify(suggestionMapper, never()).updateById(any(MrpPurchaseSuggestion.class));
    }
}
