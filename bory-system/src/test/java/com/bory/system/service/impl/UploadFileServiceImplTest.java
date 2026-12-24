package com.bory.system.service.impl;

import java.lang.reflect.Field;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.system.domain.UploadFile;
import com.bory.system.mapper.UploadFileMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * BORY-12-0066 上传文件登记服务单测：
 * 登记字段落库（owner/业务类型缺省）、重复登记幂等、登记失败必须抛出（不静默产生不可下载文件）、
 * 下载授权口径（管理员放行、未登记拒绝、非归属人拒绝、归属人放行）。
 */
class UploadFileServiceImplTest
{
    private static final String PATH = "/profile/upload/2026-12-22/图纸_1.png";

    private UploadFileServiceImpl newService(UploadFileMapper mapper) throws Exception
    {
        UploadFileServiceImpl service = new UploadFileServiceImpl();
        Field f = UploadFileServiceImpl.class.getDeclaredField("uploadFileMapper");
        f.setAccessible(true);
        f.set(service, mapper);
        return service;
    }

    @Test
    void registerPersistsOwnerDeptAndDefaultBusinessType() throws Exception
    {
        UploadFileMapper mapper = mock(UploadFileMapper.class);
        UploadFileServiceImpl service = newService(mapper);
        when(mapper.selectOne(any())).thenReturn(null);
        when(mapper.insert(any(UploadFile.class))).thenReturn(1);

        try (MockedStatic<SecurityUtils> su = mockStatic(SecurityUtils.class))
        {
            su.when(SecurityUtils::getUserId).thenReturn(101L);
            su.when(SecurityUtils::getDeptId).thenReturn(200L);
            su.when(SecurityUtils::getUsername).thenReturn("zhangsan");

            service.register(PATH, "图纸.png", null);
        }

        ArgumentCaptor<UploadFile> captor = ArgumentCaptor.forClass(UploadFile.class);
        verify(mapper).insert(captor.capture());
        UploadFile saved = captor.getValue();
        assertEquals(PATH, saved.getResourcePath());
        assertEquals("图纸.png", saved.getOriginalName());
        assertEquals(UploadFileServiceImpl.DEFAULT_BUSINESS_TYPE, saved.getBusinessType(), "业务类型为空必须落缺省 common");
        assertEquals(101L, saved.getOwnerUserId());
        assertEquals(200L, saved.getOwnerDeptId());
        assertEquals("zhangsan", saved.getCreateBy());
        assertNotNull(saved.getCreateTime());
    }

    @Test
    void registerKeepsExplicitBusinessType() throws Exception
    {
        UploadFileMapper mapper = mock(UploadFileMapper.class);
        UploadFileServiceImpl service = newService(mapper);
        when(mapper.selectOne(any())).thenReturn(null);
        when(mapper.insert(any(UploadFile.class))).thenReturn(1);

        try (MockedStatic<SecurityUtils> su = mockStatic(SecurityUtils.class))
        {
            su.when(SecurityUtils::getUserId).thenReturn(101L);
            su.when(SecurityUtils::getDeptId).thenReturn(200L);
            su.when(SecurityUtils::getUsername).thenReturn("zhangsan");

            service.register(PATH, "图纸.png", "MOLD_ATTACHMENT");
        }

        ArgumentCaptor<UploadFile> captor = ArgumentCaptor.forClass(UploadFile.class);
        verify(mapper).insert(captor.capture());
        assertEquals("MOLD_ATTACHMENT", captor.getValue().getBusinessType());
    }

    @Test
    void duplicateRegisterIsIdempotent() throws Exception
    {
        UploadFileMapper mapper = mock(UploadFileMapper.class);
        UploadFileServiceImpl service = newService(mapper);
        UploadFile existing = ownedBy(101L);
        when(mapper.selectOne(any())).thenReturn(existing);

        UploadFile result = service.register(PATH, "图纸.png", "common");
        assertSame(existing, result, "同路径重复登记必须复用既有记录，不产生第二归属");
        verify(mapper, never()).insert(any(UploadFile.class));
    }

    @Test
    void registerFailureMustThrowNotSilentlySkip() throws Exception
    {
        UploadFileMapper mapper = mock(UploadFileMapper.class);
        UploadFileServiceImpl service = newService(mapper);
        when(mapper.selectOne(any())).thenReturn(null);
        when(mapper.insert(any(UploadFile.class))).thenThrow(new RuntimeException("table missing"));

        try (MockedStatic<SecurityUtils> su = mockStatic(SecurityUtils.class))
        {
            su.when(SecurityUtils::getUserId).thenReturn(101L);
            su.when(SecurityUtils::getDeptId).thenReturn(200L);
            su.when(SecurityUtils::getUsername).thenReturn("zhangsan");

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.register(PATH, "图纸.png", "common"),
                    "登记失败必须让上传调用方感知，不能静默产生不可下载文件");
            assertEquals("上传文件登记失败，请稍后重试", ex.getMessage());
            assertFalse(ex.getMessage().contains("table missing"), "登记异常文案不得携带底层数据库异常原文");
        }
    }

    @Test
    void emptyPathRegisterRejected() throws Exception
    {
        UploadFileMapper mapper = mock(UploadFileMapper.class);
        UploadFileServiceImpl service = newService(mapper);
        assertThrows(ServiceException.class, () -> service.register("", "x.png", "common"));
    }

    @Test
    void adminAlwaysAllowed() throws Exception
    {
        UploadFileMapper mapper = mock(UploadFileMapper.class);
        UploadFileServiceImpl service = newService(mapper);
        try (MockedStatic<SecurityUtils> su = mockStatic(SecurityUtils.class))
        {
            su.when(SecurityUtils::isAdmin).thenReturn(true);
            assertTrue(service.allowsDownload(null), "管理员走应急兜底通道");
            assertTrue(service.allowsDownload(ownedBy(999L)));
        }
    }

    @Test
    void unregisteredFileDeniedForNonAdmin() throws Exception
    {
        UploadFileMapper mapper = mock(UploadFileMapper.class);
        UploadFileServiceImpl service = newService(mapper);
        try (MockedStatic<SecurityUtils> su = mockStatic(SecurityUtils.class))
        {
            su.when(SecurityUtils::isAdmin).thenReturn(false);
            assertFalse(service.allowsDownload(null), "未登记文件（存量/直取路径尝试）必须拒绝");
        }
    }

    @Test
    void crossUserDownloadDeniedOwnerAllowed() throws Exception
    {
        UploadFileMapper mapper = mock(UploadFileMapper.class);
        UploadFileServiceImpl service = newService(mapper);
        try (MockedStatic<SecurityUtils> su = mockStatic(SecurityUtils.class))
        {
            su.when(SecurityUtils::isAdmin).thenReturn(false);
            su.when(SecurityUtils::getUserId).thenReturn(102L);
            assertFalse(service.allowsDownload(ownedBy(101L)), "他人登记文件必须拒绝（横向越权断言）");

            su.when(SecurityUtils::getUserId).thenReturn(101L);
            assertTrue(service.allowsDownload(ownedBy(101L)));
        }
    }

    private UploadFile ownedBy(long userId)
    {
        UploadFile file = new UploadFile();
        file.setFileId(1L);
        file.setResourcePath(PATH);
        file.setOwnerUserId(userId);
        return file;
    }
}
