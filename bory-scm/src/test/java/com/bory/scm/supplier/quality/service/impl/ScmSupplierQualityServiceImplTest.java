package com.bory.scm.supplier.quality.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.quality.domain.ScmSupplierQualityAction;
import com.bory.scm.supplier.quality.domain.ScmSupplierQualityIssue;
import com.bory.scm.supplier.quality.domain.ScmSupplierQualityIssueRel;
import com.bory.scm.supplier.quality.domain.ScmSupplierQualityResponse;
import com.bory.scm.supplier.quality.dto.ScmSupplierQualityDtos.ActionCreateRequest;
import com.bory.scm.supplier.quality.dto.ScmSupplierQualityDtos.IssueCreateRequest;
import com.bory.scm.supplier.quality.dto.ScmSupplierQualityDtos.ResponsibilityRequest;
import com.bory.scm.supplier.quality.dto.ScmSupplierQualityDtos.ResponseCreateRequest;
import com.bory.scm.supplier.quality.dto.ScmSupplierQualityDtos.ResponseReviewRequest;
import com.bory.scm.supplier.quality.mapper.ScmSupplierQualityActionMapper;
import com.bory.scm.supplier.quality.mapper.ScmSupplierQualityIssueMapper;
import com.bory.scm.supplier.quality.mapper.ScmSupplierQualityIssueRelMapper;
import com.bory.scm.supplier.quality.mapper.ScmSupplierQualityResponseMapper;
import com.bory.scm.supplier.quality.vo.ScmSupplierQualityVOs.ActionVO;
import com.bory.scm.supplier.quality.vo.ScmSupplierQualityVOs.IssueVO;
import com.bory.scm.supplier.quality.vo.ScmSupplierQualityVOs.ResponseVO;

class ScmSupplierQualityServiceImplTest
{
    private ScmSupplierQualityIssueMapper issueMapper;
    private ScmSupplierQualityResponseMapper responseMapper;
    private ScmSupplierQualityActionMapper actionMapper;
    private ScmSupplierQualityIssueRelMapper relMapper;
    private ScmNumberService numberService;
    private ScmSupplierQualityServiceImpl service;

    @BeforeEach
    void setUp()
    {
        initTableInfo(ScmSupplierQualityIssue.class);
        initTableInfo(ScmSupplierQualityResponse.class);
        initTableInfo(ScmSupplierQualityAction.class);
        initTableInfo(ScmSupplierQualityIssueRel.class);
        issueMapper = mock(ScmSupplierQualityIssueMapper.class);
        responseMapper = mock(ScmSupplierQualityResponseMapper.class);
        actionMapper = mock(ScmSupplierQualityActionMapper.class);
        relMapper = mock(ScmSupplierQualityIssueRelMapper.class);
        numberService = mock(ScmNumberService.class);
        when(issueMapper.insert(any(ScmSupplierQualityIssue.class))).thenReturn(1);
        when(responseMapper.insert(any(ScmSupplierQualityResponse.class))).thenReturn(1);
        when(responseMapper.updateById(any(ScmSupplierQualityResponse.class))).thenReturn(1);
        when(actionMapper.insert(any(ScmSupplierQualityAction.class))).thenReturn(1);
        when(actionMapper.updateById(any(ScmSupplierQualityAction.class))).thenReturn(1);
        when(relMapper.insert(any(ScmSupplierQualityIssueRel.class))).thenReturn(1);
        when(numberService.next(eq("SCM_SUPPLIER_QUALITY_ISSUE"), anyLong()))
                .thenReturn("SCM-QI-202612-000001");
        when(numberService.next(eq("SCM_SUPPLIER_QUALITY_RESPONSE"), anyLong()))
                .thenReturn("SCM-QR-202612-000001");
        when(numberService.next(eq("SCM_SUPPLIER_QUALITY_ACTION"), anyLong()))
                .thenReturn("SCM-QA-202612-000001");
        service = new ScmSupplierQualityServiceImpl(issueMapper, responseMapper, actionMapper,
                relMapper, numberService);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    private static ScmSupplierQualityIssue issue(Long id)
    {
        ScmSupplierQualityIssue issue = new ScmSupplierQualityIssue();
        issue.setId(id);
        issue.setIssueCode("SCM-QI-202612-000001");
        issue.setSourceSystem("QMS");
        issue.setSourceIssueId("SRC-1");
        issue.setIssueType("INCOMING");
        issue.setIssueLevel("MAJOR");
        issue.setIssueDescription("来料外观不合格");
        issue.setIssueStatus("OPEN");
        issue.setDiscoveredAt(LocalDateTime.of(2026, 12, 20, 9, 0));
        issue.setCreatedAt(LocalDateTime.of(2026, 12, 20, 9, 0));
        return issue;
    }

    private static IssueCreateRequest issueRequest()
    {
        return new IssueCreateRequest("QMS", "SRC-1", "QMS-001", "2", "INCOMING", "MAJOR",
                200L, 10L, "SB-1", "MB-1", 420L, 430L, 900L, 901L, "来料外观不合格",
                new BigDecimal("10"), LocalDateTime.of(2026, 12, 20, 9, 0));
    }

    @Test
    void createIssueIsIdempotentBySourceIssue()
    {
        when(issueMapper.selectBySourceIssue("QMS", "SRC-1")).thenReturn(null);

        IssueVO created = service.createIssue(issueRequest());

        assertEquals("SCM-QI-202612-000001", created.issueCode());
        assertEquals("OPEN", created.issueStatus());
        verify(issueMapper).insert(any(ScmSupplierQualityIssue.class));

        when(issueMapper.selectBySourceIssue("QMS", "SRC-1")).thenReturn(issue(100L));
        IssueVO replay = service.createIssue(issueRequest());
        assertEquals(100L, replay.id());
        verify(issueMapper, times(1)).insert(any(ScmSupplierQualityIssue.class));

        IssueCreateRequest bad = new IssueCreateRequest("QMS", "SRC-2", null, null, "INCOMING",
                "MAJOR", null, null, null, null, null, null, null, null, " ",
                null, LocalDateTime.of(2026, 12, 20, 9, 0));
        assertThrows(ServiceException.class, () -> service.createIssue(bad));
    }

    @Test
    void responsibilitySupportsMultipleSuppliersWithinTotalRatioLimit()
    {
        when(issueMapper.selectById(100L)).thenReturn(issue(100L));
        when(relMapper.selectByIssueSupplierType(100L, 10L, "SUPPLIER")).thenReturn(null);
        when(relMapper.selectByIssueId(100L)).thenReturn(List.of());

        service.addResponsibility(100L, new ResponsibilityRequest(10L, "SUPPLIER",
                new BigDecimal("0.6"), "CONFIRMED", 420L, 430L, "主要责任", 9L));

        ArgumentCaptor<ScmSupplierQualityIssueRel> cap = ArgumentCaptor.forClass(
                ScmSupplierQualityIssueRel.class);
        verify(relMapper).insert(cap.capture());
        assertEquals(0, cap.getValue().getResponsibilityRatio().compareTo(new BigDecimal("0.6")));

        ScmSupplierQualityIssueRel existing = new ScmSupplierQualityIssueRel();
        existing.setIssueId(100L);
        existing.setSupplierId(10L);
        existing.setResponsibilityType("SUPPLIER");
        existing.setResponsibilityRatio(new BigDecimal("0.6"));
        when(relMapper.selectByIssueId(100L)).thenReturn(List.of(existing));
        when(relMapper.selectByIssueSupplierType(100L, 11L, "LOGISTICS")).thenReturn(null);
        ServiceException over = assertThrows(ServiceException.class,
                () -> service.addResponsibility(100L, new ResponsibilityRequest(11L, "LOGISTICS",
                        new BigDecimal("0.5"), "CONFIRMED", null, null, null, 9L)));
        assertEquals("责任比例合计不能超过1", over.getMessage());
        service.addResponsibility(100L, new ResponsibilityRequest(11L, "LOGISTICS",
                new BigDecimal("0.4"), "CONFIRMED", null, null, null, 9L));
        verify(relMapper, times(2)).insert(any(ScmSupplierQualityIssueRel.class));

        when(relMapper.selectByIssueSupplierType(100L, 10L, "SUPPLIER")).thenReturn(existing);
        assertThrows(ServiceException.class, () -> service.addResponsibility(100L,
                new ResponsibilityRequest(10L, "SUPPLIER", new BigDecimal("0.1"), "CONFIRMED",
                        null, null, null, 9L)));
    }

    @Test
    void responseSupportsMultipleRoundsAndRejectsReplay()
    {
        when(issueMapper.selectById(100L)).thenReturn(issue(100L));
        when(responseMapper.selectBySourceRequest("REQ-1")).thenReturn(null);
        when(responseMapper.selectMaxRound(100L, 10L)).thenReturn(0);
        ResponseCreateRequest first = new ResponseCreateRequest(10L, "REQ-1", "INITIAL",
                "材料硬度不足", "隔离库存", "更换供应商", "增加来料检验",
                LocalDateTime.of(2026, 12, 26, 18, 0), "SUPPLIER", "SUP-1",
                LocalDateTime.of(2026, 12, 21, 10, 0));

        ResponseVO created = service.submitResponse(100L, first);

        assertEquals("SCM-QR-202612-000001", created.responseCode());
        assertEquals(1, created.responseRound());
        assertEquals("SUBMITTED", created.responseStatus());
        verify(responseMapper).insert(any(ScmSupplierQualityResponse.class));

        ScmSupplierQualityResponse existing = new ScmSupplierQualityResponse();
        existing.setId(200L);
        existing.setResponseCode("SCM-QR-202612-000001");
        existing.setIssueId(100L);
        existing.setSupplierId(10L);
        existing.setResponseRound(1);
        existing.setResponseStatus("SUBMITTED");
        when(responseMapper.selectBySourceRequest("REQ-1")).thenReturn(existing);
        ResponseVO replay = service.submitResponse(100L, first);
        assertEquals(200L, replay.id());
        verify(responseMapper, times(1)).insert(any(ScmSupplierQualityResponse.class));

        when(responseMapper.selectBySourceRequest("REQ-2")).thenReturn(null);
        when(responseMapper.selectMaxRound(100L, 10L)).thenReturn(1);
        ResponseCreateRequest second = new ResponseCreateRequest(10L, "REQ-2", "REWORK",
                "补充分析", "补充遏制", "补充纠正", "补充预防",
                LocalDateTime.of(2026, 12, 28, 18, 0), "SUPPLIER", "SUP-1",
                LocalDateTime.of(2026, 12, 22, 10, 0));
        ResponseVO round2 = service.submitResponse(100L, second);
        assertEquals(2, round2.responseRound());
        verify(responseMapper, times(2)).insert(any(ScmSupplierQualityResponse.class));
    }

    @Test
    void reviewResponseGuardsStatusAndActionTracksCompletion()
    {
        ScmSupplierQualityResponse response = new ScmSupplierQualityResponse();
        response.setId(200L);
        response.setIssueId(100L);
        response.setSupplierId(10L);
        response.setResponseStatus("SUBMITTED");
        when(responseMapper.selectByIdForUpdate(200L)).thenReturn(response);

        ResponseVO reviewed = service.reviewResponse(200L,
                new ResponseReviewRequest("ACCEPTED", "回复充分"), 9L);
        assertEquals("ACCEPTED", reviewed.responseStatus());
        assertEquals(9L, reviewed.reviewedBy());
        verify(responseMapper).updateById(response);
        assertThrows(ServiceException.class, () -> service.reviewResponse(200L,
                new ResponseReviewRequest("REJECTED", "再次驳回"), 9L));

        when(issueMapper.selectById(100L)).thenReturn(issue(100L));
        when(responseMapper.selectById(200L)).thenReturn(response);
        ActionVO action = service.createAction(100L, new ActionCreateRequest(200L, 10L,
                "CORRECTIVE", "更换热处理供应商", 300L, 400L,
                LocalDateTime.of(2026, 12, 30, 18, 0)));
        assertEquals("SCM-QA-202612-000001", action.actionCode());
        assertEquals("OPEN", action.actionStatus());

        ScmSupplierQualityAction entity = new ScmSupplierQualityAction();
        entity.setId(500L);
        entity.setIssueId(100L);
        entity.setSupplierId(10L);
        entity.setActionStatus("OPEN");
        when(actionMapper.selectByIdForUpdate(500L)).thenReturn(entity);
        ActionVO completed = service.completeAction(500L, 9001L,
                LocalDateTime.of(2026, 12, 29, 18, 0));
        assertEquals("COMPLETED", completed.actionStatus());
        assertEquals(9001L, completed.evidenceFileId());
        assertNotNull(completed.actualFinishAt());
        verify(actionMapper).updateById(entity);
        assertThrows(ServiceException.class,
                () -> service.completeAction(500L, 9001L, LocalDateTime.now()));
    }
}
