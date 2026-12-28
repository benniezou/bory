package com.bory.web.controller.production.esop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;

import com.bory.common.core.domain.AjaxResult;
import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.MesEsopApplicability;
import com.bory.mes.production.domain.dto.EsopMatchReplayDTO;
import com.bory.mes.production.domain.vo.EsopMatchResultVO;
import com.bory.mes.production.service.IEsopApplicabilityService;
import com.bory.mes.production.service.IEsopMatchService;

/**
 * FE-02 §八 / FE-03 §七 契约路径补齐守卫：规则版本路径形态与 POST replay 只读载荷。
 * 两个别名端点均只委托既有只读服务方法（versions / replay），无新增写路径。
 */
class EsopReadContractEndpointTest
{
    @Test
    void ruleVersionsExposesDocumentedPathAndDelegatesReadOnly() throws Exception
    {
        MesEsopRuleController controller = new MesEsopRuleController();
        IEsopApplicabilityService service = mock(IEsopApplicabilityService.class);
        inject(controller, "ruleService", service);
        MesEsopApplicability row = new MesEsopApplicability();
        row.setApplicabilityCode("ESOP-RULE-000001");
        when(service.versions("ESOP-RULE-000001")).thenReturn(List.of(row));

        Method m = MesEsopRuleController.class.getMethod("versionsByCode", String.class);
        assertEquals(List.of("/{applicabilityCode}/versions"), List.of(m.getAnnotation(GetMapping.class).value()));
        assertTrue(m.getAnnotation(PreAuthorize.class).value().contains("mes:esop:rule:version"));

        AjaxResult res = controller.versionsByCode("ESOP-RULE-000001");
        verify(service).versions("ESOP-RULE-000001");
        verifyNoMoreInteractions(service);
        assertEquals(List.of(row), res.get("data"));
    }

    @Test
    void replayPostIsReadOnlySnapshotAndRequiresMatchId() throws Exception
    {
        MesEsopMatchController controller = new MesEsopMatchController();
        IEsopMatchService service = mock(IEsopMatchService.class);
        inject(controller, "matchService", service);
        EsopMatchResultVO vo = new EsopMatchResultVO();
        vo.setMatchId(884L);
        when(service.replay(884L)).thenReturn(vo);

        Method m = MesEsopMatchController.class.getMethod("replayByBody", EsopMatchReplayDTO.class);
        assertEquals(List.of("/replay"), List.of(m.getAnnotation(PostMapping.class).value()));
        assertTrue(m.getAnnotation(PreAuthorize.class).value().contains("mes:esop:match:replay"));

        assertThrows(ServiceException.class, () -> controller.replayByBody(null));
        assertThrows(ServiceException.class, () -> controller.replayByBody(new EsopMatchReplayDTO()));

        EsopMatchReplayDTO dto = new EsopMatchReplayDTO();
        dto.setMatchId(884L);
        AjaxResult res = controller.replayByBody(dto);
        verify(service).replay(884L);
        verifyNoMoreInteractions(service);
        assertEquals(884L, ((EsopMatchResultVO) res.get("data")).getMatchId());
    }

    private static void inject(Object target, String fieldName, Object value)
    {
        try
        {
            Field field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }
}
