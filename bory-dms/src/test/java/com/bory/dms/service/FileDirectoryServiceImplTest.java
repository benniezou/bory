package com.bory.dms.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Date;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.dms.config.FileProperties;
import com.bory.dms.domain.dto.DirectoryMoveRequest;
import com.bory.dms.domain.dto.DirectoryStatusRequest;
import com.bory.dms.domain.entity.SysFileDirectory;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.dms.mapper.SysFileDirectoryMapper;
import com.bory.dms.mapper.SysFileMapper;
import com.bory.dms.support.FileOperator;
import com.bory.dms.support.FileOperatorProvider;

class FileDirectoryServiceImplTest
{
    private FileProperties properties;

    private FileOperatorProvider operatorProvider;

    private SysFileDirectoryMapper directoryMapper;

    private SysFileMapper fileMapper;

    private FileDirectoryServiceImpl service;

    @BeforeAll
    static void initTableInfo()
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                SysFileDirectory.class);
    }

    @BeforeEach
    void setUp()
    {
        properties = new FileProperties();
        properties.setCompanyId(1L);
        operatorProvider = mock(FileOperatorProvider.class);
        directoryMapper = mock(SysFileDirectoryMapper.class);
        fileMapper = mock(SysFileMapper.class);
        service = new FileDirectoryServiceImpl(properties, operatorProvider, directoryMapper, fileMapper);
    }

    @Test
    void resolveDirectoryForUploadWithoutDirectoryUsesRoot()
    {
        SysFileDirectory root = directory(1L, 0L, "SYS_ROOT", "SYSTEM", "ENABLED", "0");
        when(directoryMapper.selectActiveByCode(eq(1L), anyString())).thenReturn(root);

        SysFileDirectory resolved = service.resolveDirectoryForUpload(1L, null);

        assertSame(root, resolved);
        verify(directoryMapper, never()).insert(any(SysFileDirectory.class));
    }

    @Test
    void resolveDirectoryForUploadRejectsDisabledDirectory()
    {
        SysFileDirectory disabled = directory(10L, 1L, "DIR10", "CUSTOM", "DISABLED", "0,1");
        when(directoryMapper.selectActiveByIdAndCompany(10L, 1L)).thenReturn(disabled);

        FileException ex = assertThrows(FileException.class, () -> service.resolveDirectoryForUpload(1L, 10L));

        assertEquals(FileErrorCode.DIRECTORY_DISABLED, ex.getErrorCode());
    }

    @Test
    void resolveDirectoryForUploadRejectsDisabledAncestor()
    {
        SysFileDirectory child = directory(10L, 5L, "DIR10", "CUSTOM", "ENABLED", "0,5");
        SysFileDirectory disabledParent = directory(5L, 0L, "SYS_ROOT", "SYSTEM", "DISABLED", "0");
        when(directoryMapper.selectActiveByIdAndCompany(10L, 1L)).thenReturn(child);
        when(directoryMapper.selectActiveByIdAndCompany(5L, 1L)).thenReturn(disabledParent);

        FileException ex = assertThrows(FileException.class, () -> service.resolveDirectoryForUpload(1L, 10L));

        assertEquals(FileErrorCode.DIRECTORY_DISABLED, ex.getErrorCode());
        assertTrue(ex.getMessage().contains("上级目录"));
    }

    @Test
    void requireUploadableDirectoryIsCompanyScoped()
    {
        when(directoryMapper.selectActiveByIdAndCompany(10L, 1L)).thenReturn(null);

        FileException ex = assertThrows(FileException.class, () -> service.requireUploadableDirectory(1L, 10L));

        assertEquals(FileErrorCode.DIRECTORY_NOT_FOUND, ex.getErrorCode());
        verify(directoryMapper).selectActiveByIdAndCompany(10L, 1L);
    }

    @Test
    void deleteRejectsDirectoryWithActiveChildren()
    {
        SysFileDirectory dir = directory(10L, 1L, "DIR10", "CUSTOM", "ENABLED", "0,1");
        when(operatorProvider.current()).thenReturn(new FileOperator(1L, "admin", true));
        when(directoryMapper.selectActiveForUpdate(10L, 1L)).thenReturn(dir);
        when(directoryMapper.countActiveChildren(1L, 10L)).thenReturn(1);

        FileException ex = assertThrows(FileException.class, () -> service.delete(10L));

        assertEquals(FileErrorCode.DIRECTORY_NOT_EMPTY, ex.getErrorCode());
        verify(fileMapper, never()).countLiveByDirectory(anyLong(), anyLong());
        verify(directoryMapper, never()).update(isNull(), any());
    }

    @Test
    void deleteRejectsDirectoryWithLiveFiles()
    {
        SysFileDirectory dir = directory(10L, 1L, "DIR10", "CUSTOM", "ENABLED", "0,1");
        when(operatorProvider.current()).thenReturn(new FileOperator(1L, "admin", true));
        when(directoryMapper.selectActiveForUpdate(10L, 1L)).thenReturn(dir);
        when(directoryMapper.countActiveChildren(1L, 10L)).thenReturn(0);
        when(fileMapper.countLiveByDirectory(1L, 10L)).thenReturn(2L);

        FileException ex = assertThrows(FileException.class, () -> service.delete(10L));

        assertEquals(FileErrorCode.DIRECTORY_NOT_EMPTY, ex.getErrorCode());
        verify(directoryMapper, never()).update(isNull(), any());
    }

    @Test
    void deleteRejectsSystemAndRootDirectories()
    {
        SysFileDirectory root = directory(1L, 0L, "SYS_ROOT", "SYSTEM", "ENABLED", "0");
        when(operatorProvider.current()).thenReturn(new FileOperator(1L, "admin", true));
        when(directoryMapper.selectActiveForUpdate(1L, 1L)).thenReturn(root);

        FileException ex = assertThrows(FileException.class, () -> service.delete(1L));

        assertEquals(FileErrorCode.DIRECTORY_PROTECTED, ex.getErrorCode());
        verify(directoryMapper, never()).update(isNull(), any());
    }

    @Test
    void deleteRejectsBusinessDirectoryForNonAdmin()
    {
        SysFileDirectory business = directory(10L, 1L, "SYS_HR", "BUSINESS", "ENABLED", "0,1");
        when(operatorProvider.current()).thenReturn(new FileOperator(2L, "user", false));
        when(directoryMapper.selectActiveForUpdate(10L, 1L)).thenReturn(business);

        FileException ex = assertThrows(FileException.class, () -> service.delete(10L));

        assertEquals(FileErrorCode.DIRECTORY_TYPE_NOT_ALLOWED, ex.getErrorCode());
        verify(directoryMapper, never()).countActiveChildren(anyLong(), anyLong());
    }

    @Test
    void deleteSoftDeletesEmptyCustomDirectory()
    {
        SysFileDirectory custom = directory(10L, 1L, "DIR10", "CUSTOM", "ENABLED", "0,1");
        when(operatorProvider.current()).thenReturn(new FileOperator(2L, "user", false));
        when(directoryMapper.selectActiveForUpdate(10L, 1L)).thenReturn(custom);
        when(directoryMapper.countActiveChildren(1L, 10L)).thenReturn(0);
        when(fileMapper.countLiveByDirectory(1L, 10L)).thenReturn(0L);

        service.delete(10L);

        verify(directoryMapper).update(isNull(), any());
        verify(fileMapper, never()).updateDirectory(anyLong(), anyLong(), anyLong(), any(Date.class));
    }

    @Test
    void moveRejectsTargetInsideOwnSubtree()
    {
        SysFileDirectory dir = directory(10L, 1L, "DIR10", "CUSTOM", "ENABLED", "0,1");
        SysFileDirectory child = directory(20L, 10L, "DIR20", "CUSTOM", "ENABLED", "0,1,10");
        DirectoryMoveRequest request = new DirectoryMoveRequest();
        request.setParentId(20L);
        when(operatorProvider.current()).thenReturn(new FileOperator(1L, "admin", true));
        when(directoryMapper.selectActiveForUpdate(10L, 1L)).thenReturn(dir);
        when(directoryMapper.selectActiveForUpdate(20L, 1L)).thenReturn(child);

        FileException ex = assertThrows(FileException.class, () -> service.move(10L, request));

        assertEquals(FileErrorCode.DIRECTORY_MOVE_INVALID, ex.getErrorCode());
        verify(directoryMapper, never()).updateParentAndAncestors(anyLong(), anyLong(), anyLong(), any(), any(),
                any(Date.class));
    }

    @Test
    void moveUpdatesSelfAndDescendantAncestors()
    {
        SysFileDirectory root = directory(1L, 0L, "SYS_ROOT", "SYSTEM", "ENABLED", "0");
        SysFileDirectory dir = directory(10L, 1L, "DIR10", "CUSTOM", "ENABLED", "0,1");
        SysFileDirectory newParent = directory(30L, 1L, "DIR30", "CUSTOM", "ENABLED", "0,1");
        DirectoryMoveRequest request = new DirectoryMoveRequest();
        request.setParentId(30L);
        when(operatorProvider.current()).thenReturn(new FileOperator(1L, "admin", true));
        when(directoryMapper.selectActiveForUpdate(1L, 1L)).thenReturn(root);
        when(directoryMapper.selectActiveForUpdate(10L, 1L)).thenReturn(dir);
        when(directoryMapper.selectActiveForUpdate(30L, 1L)).thenReturn(newParent);
        when(directoryMapper.selectActiveByIdAndCompany(1L, 1L)).thenReturn(root);
        when(directoryMapper.countSiblingName(1L, 30L, "D10", 10L)).thenReturn(0);
        when(directoryMapper.maxDescendantAncestorsLength(1L, 10L)).thenReturn(0L);
        when(directoryMapper.updateParentAndAncestors(eq(10L), eq(1L), eq(30L), eq("0,1,30"), eq("admin"),
                any(Date.class))).thenReturn(1);

        service.move(10L, request);

        verify(directoryMapper).updateParentAndAncestors(eq(10L), eq(1L), eq(30L), eq("0,1,30"), eq("admin"),
                any(Date.class));
        verify(directoryMapper).updateDescendantAncestors(eq(1L), eq(10L), eq("0,1,10"), eq("0,1,30,10"),
                eq("admin"), any(Date.class));
    }

    @Test
    void changeStatusRejectsDisablingRoot()
    {
        SysFileDirectory root = directory(1L, 0L, "SYS_ROOT", "SYSTEM", "ENABLED", "0");
        DirectoryStatusRequest request = new DirectoryStatusRequest();
        request.setStatus("DISABLED");
        when(operatorProvider.current()).thenReturn(new FileOperator(1L, "admin", true));
        when(directoryMapper.selectActiveForUpdate(1L, 1L)).thenReturn(root);

        FileException ex = assertThrows(FileException.class, () -> service.changeStatus(1L, request));

        assertEquals(FileErrorCode.DIRECTORY_PROTECTED, ex.getErrorCode());
        verify(directoryMapper, never()).update(isNull(), any());
    }

    @Test
    void changeStatusRejectsBusinessDirectoryForNonAdmin()
    {
        SysFileDirectory business = directory(10L, 1L, "SYS_HR", "BUSINESS", "ENABLED", "0,1");
        DirectoryStatusRequest request = new DirectoryStatusRequest();
        request.setStatus("DISABLED");
        when(operatorProvider.current()).thenReturn(new FileOperator(2L, "user", false));
        when(directoryMapper.selectActiveForUpdate(10L, 1L)).thenReturn(business);

        FileException ex = assertThrows(FileException.class, () -> service.changeStatus(10L, request));

        assertEquals(FileErrorCode.DIRECTORY_TYPE_NOT_ALLOWED, ex.getErrorCode());
        verify(directoryMapper, never()).update(isNull(), any());
    }

    private SysFileDirectory directory(long id, long parentId, String code, String type, String status,
            String ancestors)
    {
        SysFileDirectory dir = new SysFileDirectory();
        dir.setId(id);
        dir.setCompanyId(1L);
        dir.setParentId(parentId);
        dir.setAncestors(ancestors);
        dir.setDirectoryCode(code);
        dir.setDirectoryName("D" + id);
        dir.setDirectoryType(type);
        dir.setSortOrder(0);
        dir.setStatus(status);
        dir.setDelFlag("0");
        return dir;
    }
}
