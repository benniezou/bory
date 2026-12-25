package com.bory.eam.inspection;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.eam.inspection.domain.InspTemplate;
import com.bory.eam.inspection.mapper.*;
import com.bory.eam.inspection.service.InspLibraryService;
import com.bory.eam.inspection.support.InspObjectPort;
import com.bory.eam.inspection.support.InspSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InspLibraryServiceQueryTest {

    private InspTemplateMapper templateMapper;
    private InspLibraryService service;

    @BeforeAll
    static void initTableInfo() {
        InspTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        templateMapper = mock(InspTemplateMapper.class);
        when(templateMapper.selectPage(any(IPage.class), any(Wrapper.class))).thenAnswer(invocation -> {
            IPage<InspTemplate> page = invocation.getArgument(0);
            page.setRecords(new ArrayList<>());
            return page;
        });
        service = new InspLibraryService(
                mock(InspItemMapper.class), mock(InspItemOptionMapper.class), mock(InspItemRuleMapper.class),
                mock(InspApiConfigMapper.class), mock(InspApiMappingMapper.class), templateMapper,
                mock(InspTemplateItemMapper.class), mock(InspObjectConfigMapper.class),
                mock(InspObjectItemMapper.class), mock(InspPlanMapper.class), mock(InspPlanObjectMapper.class),
                new InspSupport(new ObjectMapper()), mock(InspObjectPort.class),
                mock(BusinessNumberGenerator.class));
    }

    @Test
    void pageTemplatesAcceptsEmptyOptionalFilters() {
        IPage<InspTemplate> page = service.pageTemplates(1, 10, null, null, null, null, null, null, null);

        assertEquals(0, page.getRecords().size());
        ArgumentCaptor<LambdaQueryWrapper<InspTemplate>> captor = wrapperCaptor();
        verify(templateMapper).selectPage(any(IPage.class), captor.capture());
        assertTrue(captor.getValue().getParamNameValuePairs().isEmpty());
    }

    @Test
    void pageTemplatesNormalizesOptionalFilters() {
        service.pageTemplates(1, 10, null, null, " active ", null, " equipment ", " Safety ", " checklist ");

        ArgumentCaptor<LambdaQueryWrapper<InspTemplate>> captor = wrapperCaptor();
        verify(templateMapper).selectPage(any(IPage.class), captor.capture());
        assertTrue(captor.getValue().getSqlSegment().contains("category_code"));
        assertTrue(captor.getValue().getSqlSegment().contains("JSON_CONTAINS"));
        List<Object> values = List.copyOf(captor.getValue().getParamNameValuePairs().values());
        assertEquals(4, values.size());
        assertTrue(values.contains("ACTIVE"));
        assertTrue(values.contains("EQUIPMENT"));
        assertTrue(values.contains("Safety"));
        assertTrue(values.contains("CHECKLIST"));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private ArgumentCaptor<LambdaQueryWrapper<InspTemplate>> wrapperCaptor() {
        return (ArgumentCaptor) ArgumentCaptor.forClass(LambdaQueryWrapper.class);
    }
}
