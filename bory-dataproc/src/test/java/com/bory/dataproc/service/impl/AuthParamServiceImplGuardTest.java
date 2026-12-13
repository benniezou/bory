package com.bory.dataproc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.exception.ServiceException;
import com.bory.dataproc.domain.AuthParam;
import com.bory.dataproc.mapper.AuthParamMapper;

/**
 * 接口参数写通道守卫（P4-028 零约束接口补最小校验）：
 * edit 的历史实现是「物理删除 + 重插」，id 传错会静默插出一行重复参数，
 * 必须在删除前校验 id 存在与 apiId 归属；add 不得落孤儿参数行。
 *
 * @author bory
 */
@ExtendWith(MockitoExtension.class)
class AuthParamServiceImplGuardTest
{
    private static final Long PARAM_ID = 11L;
    private static final Long API_ID = 5L;

    @Mock
    private AuthParamMapper apiParamMapper;

    @InjectMocks
    private AuthParamServiceImpl service;

    @Test
    void insertRejectsMissingApiId()
    {
        AuthParam param = new AuthParam();
        param.setParamName("token");

        ServiceException e = assertThrows(ServiceException.class, () -> service.insertApiParam(param));
        assertEquals("所属接口ID不能为空", e.getMessage());
        verify(apiParamMapper, never()).insert(any(AuthParam.class));
    }

    @Test
    void updateRejectsMissingId()
    {
        AuthParam param = new AuthParam();
        param.setApiId(API_ID);

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateApiParam(param));
        assertEquals("参数ID不能为空", e.getMessage());
        verify(apiParamMapper, never()).physicalDeleteById(any());
        verify(apiParamMapper, never()).insert(any(AuthParam.class));
    }

    @Test
    void updateRejectsUnknownId()
    {
        AuthParam param = new AuthParam();
        param.setId(PARAM_ID);
        param.setApiId(API_ID);
        when(apiParamMapper.selectById(PARAM_ID)).thenReturn(null);

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateApiParam(param));
        assertEquals("接口参数不存在或已删除", e.getMessage());
        verify(apiParamMapper, never()).physicalDeleteById(any());
        verify(apiParamMapper, never()).insert(any(AuthParam.class));
    }

    @Test
    void updateRejectsMissingApiId()
    {
        AuthParam param = new AuthParam();
        param.setId(PARAM_ID);

        ServiceException e = assertThrows(ServiceException.class, () -> service.updateApiParam(param));
        assertEquals("所属接口ID不能为空", e.getMessage());
        verify(apiParamMapper, never()).physicalDeleteById(any());
        verify(apiParamMapper, never()).insert(any(AuthParam.class));
    }

    @Test
    void updateReplacesExistingRow()
    {
        AuthParam existing = new AuthParam();
        existing.setId(PARAM_ID);
        existing.setApiId(API_ID);
        when(apiParamMapper.selectById(PARAM_ID)).thenReturn(existing);
        when(apiParamMapper.insert(any(AuthParam.class))).thenReturn(1);

        AuthParam param = new AuthParam();
        param.setId(PARAM_ID);
        param.setApiId(API_ID);
        param.setParamName("token");

        service.updateApiParam(param);

        verify(apiParamMapper).physicalDeleteById(PARAM_ID);
        ArgumentCaptor<AuthParam> captor = ArgumentCaptor.forClass(AuthParam.class);
        verify(apiParamMapper).insert(captor.capture());
        assertNull(captor.getValue().getId(), "重插行由数据库重新分配主键");
    }
}
