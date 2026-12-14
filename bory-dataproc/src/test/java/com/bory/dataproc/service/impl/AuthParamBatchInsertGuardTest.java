package com.bory.dataproc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.exception.ServiceException;
import com.bory.dataproc.domain.AuthDefinition;
import com.bory.dataproc.domain.AuthParam;
import com.bory.dataproc.mapper.AuthParamMapper;

/**
 * P4-022：接口参数批量插入上限与分批保护。
 * 覆盖：低于分批阈值单次插入；超过阈值按 200 行分批且行数守恒；
 * 超过单定义参数上限在删除旧参数前拒绝；空列表不触发空 VALUES 插入。
 */
@ExtendWith(MockitoExtension.class)
class AuthParamBatchInsertGuardTest
{
    private static final int CHUNK_SIZE = 200;
    private static final int MAX_PARAMS = 1000;

    @Mock
    private AuthParamMapper apiParamMapper;

    @InjectMocks
    private AuthDefinitionServiceImpl service;

    @Test
    void belowChunkThresholdInsertsInOneStatement() throws Exception
    {
        AuthDefinition definition = definitionWithParams(150, 9L);

        invokeInsertApiParam(definition);

        verify(apiParamMapper).deleteByDefinitionId(9L);
        ArgumentCaptor<List<AuthParam>> captor = listCaptor();
        verify(apiParamMapper, times(1)).insertBatch(captor.capture());
        assertEquals(150, captor.getValue().size());
        assertTrue(captor.getValue().stream().allMatch(p -> p.getApiId().equals(9L) && p.getId() == null));
    }

    @Test
    void aboveChunkThresholdSplitsIntoBoundedStatements() throws Exception
    {
        AuthDefinition definition = definitionWithParams(450, 7L);

        invokeInsertApiParam(definition);

        ArgumentCaptor<List<AuthParam>> captor = listCaptor();
        verify(apiParamMapper, times(3)).insertBatch(captor.capture());
        List<List<AuthParam>> chunks = captor.getAllValues();
        assertEquals(200, chunks.get(0).size());
        assertEquals(200, chunks.get(1).size());
        assertEquals(50, chunks.get(2).size());
        assertEquals(450, chunks.stream().mapToInt(List::size).sum());
    }

    @Test
    void exactlyAtLimitSplitsIntoMaxChunks() throws Exception
    {
        AuthDefinition definition = definitionWithParams(MAX_PARAMS, 11L);

        invokeInsertApiParam(definition);

        verify(apiParamMapper, times(MAX_PARAMS / CHUNK_SIZE)).insertBatch(anyList());
    }

    @Test
    void overLimitRejectedBeforeDeletingExistingRows() throws Exception
    {
        AuthDefinition definition = definitionWithParams(MAX_PARAMS + 1, 13L);

        ServiceException ex = assertThrows(ServiceException.class, () -> invokeInsertApiParam(definition));

        assertTrue(ex.getMessage().contains(String.valueOf(MAX_PARAMS)));
        verify(apiParamMapper, never()).deleteByDefinitionId(any());
        verify(apiParamMapper, never()).insertBatch(anyList());
    }

    @Test
    void emptyListDeletesOldRowsWithoutInsertingEmptyValues() throws Exception
    {
        AuthDefinition definition = definitionWithParams(0, 17L);

        invokeInsertApiParam(definition);

        verify(apiParamMapper).deleteByDefinitionId(17L);
        verify(apiParamMapper, never()).insertBatch(anyList());
    }

    private static AuthDefinition definitionWithParams(int count, Long definitionId)
    {
        AuthDefinition definition = new AuthDefinition();
        definition.setId(definitionId);
        List<AuthParam> params = new ArrayList<>();
        for (int i = 0; i < count; i++)
        {
            AuthParam param = new AuthParam();
            param.setId(1000L + i);
            param.setParamName("p" + i);
            param.setApiId(-1L);
            params.add(param);
        }
        definition.setApiParamList(params);
        return definition;
    }

    @SuppressWarnings("unchecked")
    private static ArgumentCaptor<List<AuthParam>> listCaptor()
    {
        return (ArgumentCaptor<List<AuthParam>>) (ArgumentCaptor<?>) ArgumentCaptor.forClass(List.class);
    }

    private void invokeInsertApiParam(AuthDefinition definition) throws Exception
    {
        Method method = AuthDefinitionServiceImpl.class.getDeclaredMethod("insertApiParam", AuthDefinition.class);
        method.setAccessible(true);
        try
        {
            method.invoke(service, definition);
        }
        catch (InvocationTargetException e)
        {
            Throwable cause = e.getCause();
            assertInstanceOf(RuntimeException.class, cause);
            throw (RuntimeException) cause;
        }
    }
}
