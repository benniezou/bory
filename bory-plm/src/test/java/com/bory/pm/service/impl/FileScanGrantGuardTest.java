package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.constant.UserConstants;
import com.bory.common.core.domain.entity.Role;
import com.bory.common.core.domain.entity.User;
import com.bory.common.exception.ServiceException;
import com.bory.common.filter.TraceIdFilter;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.domain.FileAccessLog;
import com.bory.pm.domain.FileObject;
import com.bory.pm.domain.FilePermission;
import com.bory.pm.domain.FileRelation;
import com.bory.pm.domain.FileVersion;
import com.bory.pm.domain.dto.FilePermissionDTO;
import com.bory.pm.domain.dto.FileScanResultDTO;
import com.bory.pm.mapper.FileAccessLogMapper;
import com.bory.pm.mapper.FileFolderMapper;
import com.bory.pm.mapper.FileObjectMapper;
import com.bory.pm.mapper.FilePermissionMapper;
import com.bory.pm.mapper.FileRelationMapper;
import com.bory.pm.mapper.FileVersionMapper;
import com.bory.pm.service.IProjectService;
import com.bory.pm.service.FileStorage;
import com.bory.system.service.IRoleService;
import com.bory.system.service.IUserService;
import com.bory.system.domain.PlatformOrg;
import com.bory.system.organization.IOrgReadService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.slf4j.MDC;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * BORY-12-0335（Q119）：文件扫描回写与授权守卫。
 * <p>
 * updateScanResult 与上传解耦后仍要求"回写人 ≠ 上传人"（防 pm:file:scan 误授后
 * 上传人自行改 CLEAN 绕过下载封锁），成功回写落 pm_file_access_log(SCAN) 审计；
 * grantPermission/revokePermission 接入项目成员/管理员守卫（requireProjectWriteAccess），
 * 撤销先回填 revoked_by/revoked_at 再逻辑删除留审计。
 */
class FileScanGrantGuardTest
{
    private static final Long PROJECT_ID = 7L;
    private static final Long FILE_ID = 100L;
    private static final Long VERSION_ID = 200L;
    private static final Long PERMISSION_ID = 300L;
    private static final Long RELATION_ID = 400L;
    private static final Long UPLOADER = 11L;
    private static final Long SCANNER = 22L;
    private static final Long TARGET_USER = 33L;
    private static final Long TARGET_DEPT = 44L;
    private static final Long TARGET_ROLE = 55L;
    /** 模拟 HTTP 请求线程上 TraceIdFilter 已写入的 traceId */
    private static final String TRACE_ID = "req-trace-n181";

    private FileObjectMapper objectMapper;
    private FileVersionMapper versionMapper;
    private FilePermissionMapper permissionMapper;
    private FileRelationMapper relationMapper;
    private FileAccessLogMapper accessLogMapper;
    private IProjectService projectService;
    private IRoleService roleService;
    private IUserService userService;
    private IOrgReadService orgReadService;
    private FileServiceImpl fileService;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, FileObject.class);
        TableInfoHelper.initTableInfo(assistant, FileVersion.class);
        TableInfoHelper.initTableInfo(assistant, FilePermission.class);

        objectMapper = mock(FileObjectMapper.class);
        versionMapper = mock(FileVersionMapper.class);
        permissionMapper = mock(FilePermissionMapper.class);
        relationMapper = mock(FileRelationMapper.class);
        accessLogMapper = mock(FileAccessLogMapper.class);
        projectService = mock(IProjectService.class);
        roleService = mock(IRoleService.class);
        userService = mock(IUserService.class);
        orgReadService = mock(IOrgReadService.class);
        fileService = new FileServiceImpl(mock(FileFolderMapper.class), objectMapper,
                versionMapper, permissionMapper, relationMapper,
                accessLogMapper, mock(FileStorage.class), projectService, roleService,
                userService, orgReadService);
        MDC.put(TraceIdFilter.TRACE_ID_KEY, TRACE_ID);
    }

    @AfterEach
    void clearTrace()
    {
        MDC.remove(TraceIdFilter.TRACE_ID_KEY);
    }

    /* ================= 桩装配 ================= */

    private FileObject fileObject(Long uploadedBy)
    {
        FileObject object = new FileObject();
        object.setId(FILE_ID);
        object.setProjectId(PROJECT_ID);
        object.setUploadedBy(uploadedBy);
        object.setCurrentVersionId(VERSION_ID);
        object.setScanStatus("PENDING");
        return object;
    }

    private static FileScanResultDTO scanDto(String scanStatus)
    {
        FileScanResultDTO dto = new FileScanResultDTO();
        dto.setScanStatus(scanStatus);
        return dto;
    }

    private static FilePermissionDTO grantDto()
    {
        FilePermissionDTO dto = new FilePermissionDTO();
        dto.setProjectId(PROJECT_ID);
        dto.setTargetType("USER");
        dto.setTargetId(TARGET_USER);
        dto.setResourceType("FILE");
        dto.setResourceId(FILE_ID);
        dto.setPermissionCode("DOWNLOAD");
        return dto;
    }

    private static User user(Long userId, String status)
    {
        User user = new User();
        user.setUserId(userId);
        user.setStatus(status);
        user.setIsDeleted("0");
        return user;
    }

    private static PlatformOrg dept(Long deptId, String status)
    {
        PlatformOrg dept = new PlatformOrg();
        dept.setId(deptId);
        dept.setStatus(status);
        return dept;
    }

    private static Role role(Long roleId, String status)
    {
        Role role = new Role();
        role.setRoleId(roleId);
        role.setStatus(status);
        role.setDelFlag("0");
        return role;
    }

    private FilePermission grantedPermission()
    {
        FilePermission permission = new FilePermission();
        permission.setId(PERMISSION_ID);
        permission.setProjectId(PROJECT_ID);
        permission.setResourceType("FILE");
        permission.setResourceId(FILE_ID);
        permission.setPermissionCode("DOWNLOAD");
        permission.setVersion(3);
        return permission;
    }

    /* ================= updateScanResult ================= */

    @Test
    void scanResultRejectsUploaderSelfWriteback()
    {
        when(objectMapper.selectById(FILE_ID)).thenReturn(fileObject(UPLOADER));
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(UPLOADER);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> fileService.updateScanResult(FILE_ID, scanDto("CLEAN")));
            assertEquals(HttpStatus.FORBIDDEN, ex.getCode().intValue());
            assertEquals("扫描结果须由扫描专用账号回写，文件上传人不能自行回写扫描状态", ex.getMessage());
        }
        verify(objectMapper, never()).update(isNull(), any(Wrapper.class));
        verify(versionMapper, never()).update(isNull(), any(Wrapper.class));
    }

    @Test
    void scanResultFromScannerAccountPersistsAndWritesAudit()
    {
        when(objectMapper.selectById(FILE_ID)).thenReturn(fileObject(UPLOADER));
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(SCANNER);
            FileObject result = fileService.updateScanResult(FILE_ID, scanDto("CLEAN"));
            assertEquals("CLEAN", result.getScanStatus());
        }
        verify(objectMapper).update(isNull(), any(Wrapper.class));
        verify(versionMapper).update(isNull(), any(Wrapper.class));
        ArgumentCaptor<FileAccessLog> captor = ArgumentCaptor.forClass(FileAccessLog.class);
        verify(accessLogMapper).insert(captor.capture());
        FileAccessLog log = captor.getValue();
        assertEquals(PROJECT_ID, log.getProjectId());
        assertEquals(FILE_ID, log.getFileId());
        assertEquals(VERSION_ID, log.getFileVersionId());
        assertEquals("SCAN", log.getActionCode());
        assertEquals("SUCCESS", log.getResultCode());
        assertEquals(SCANNER, log.getOperatorUserId());
        assertEquals(TRACE_ID, log.getTraceId());
    }

    /** 非 HTTP 线程（无 MDC）时 trace_id 留空——宁可空一列，也不能伪造一个串不上任何日志的 id。 */
    @Test
    void scanAuditRowLeavesTraceIdNullWithoutRequestContext()
    {
        MDC.remove(TraceIdFilter.TRACE_ID_KEY);
        when(objectMapper.selectById(FILE_ID)).thenReturn(fileObject(UPLOADER));
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(SCANNER);
            fileService.updateScanResult(FILE_ID, scanDto("CLEAN"));
        }
        ArgumentCaptor<FileAccessLog> captor = ArgumentCaptor.forClass(FileAccessLog.class);
        verify(accessLogMapper).insert(captor.capture());
        assertNull(captor.getValue().getTraceId());
    }

    @Test
    void scanResultStillRejectsUnknownStatus()
    {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> fileService.updateScanResult(FILE_ID, scanDto("WORM")));
        assertEquals("不支持的扫描状态：WORM", ex.getMessage());
    }

    /* ================= grantPermission ================= */

    @Test
    void grantRejectsNonMemberOfProject()
    {
        doThrow(new ServiceException("无权操作该项目", HttpStatus.FORBIDDEN))
                .when(projectService).requireProjectWriteAccess(PROJECT_ID);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(SCANNER);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> fileService.grantPermission(grantDto()));
            assertEquals("无权操作该项目", ex.getMessage());
        }
        verify(permissionMapper, never()).insert(any(FilePermission.class));
    }

    @Test
    void grantPersistsForProjectMember()
    {
        when(objectMapper.selectById(FILE_ID)).thenReturn(fileObject(UPLOADER));
        when(permissionMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(userService.selectUserById(TARGET_USER)).thenReturn(user(TARGET_USER, UserConstants.NORMAL));
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(SCANNER);
            fileService.grantPermission(grantDto());
        }
        verify(projectService).requireProjectWriteAccess(PROJECT_ID);
        ArgumentCaptor<FilePermission> captor = ArgumentCaptor.forClass(FilePermission.class);
        verify(permissionMapper).insert(captor.capture());
        assertEquals(SCANNER, captor.getValue().getGrantedBy());
        assertNotNull(captor.getValue().getGrantedAt());
    }

    @Test
    void grantRejectsSelfTarget()
    {
        FilePermissionDTO dto = grantDto();
        dto.setTargetId(SCANNER);
        when(userService.selectUserById(SCANNER)).thenReturn(user(SCANNER, UserConstants.NORMAL));
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(SCANNER);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> fileService.grantPermission(dto));
            assertEquals(HttpStatus.FORBIDDEN, ex.getCode().intValue());
            assertEquals("不允许向本人授予文件权限", ex.getMessage());
        }
        verify(permissionMapper, never()).insert(any(FilePermission.class));
    }

    @Test
    void grantRejectsDisabledUser()
    {
        when(userService.selectUserById(TARGET_USER))
                .thenReturn(user(TARGET_USER, UserConstants.USER_DISABLE));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> fileService.grantPermission(grantDto()));
        assertEquals("授权用户已停用", ex.getMessage());
        verify(permissionMapper, never()).insert(any(FilePermission.class));
    }

    @Test
    void grantRejectsUnknownDept()
    {
        FilePermissionDTO dto = grantDto();
        dto.setTargetType("DEPT");
        dto.setTargetId(TARGET_DEPT);
        when(orgReadService.getById(TARGET_DEPT)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> fileService.grantPermission(dto));
        assertEquals("授权部门不存在", ex.getMessage());
    }

    @Test
    void grantRejectsDisabledRole()
    {
        FilePermissionDTO dto = grantDto();
        dto.setTargetType("ROLE");
        dto.setTargetId(TARGET_ROLE);
        when(roleService.selectRoleById(TARGET_ROLE))
                .thenReturn(role(TARGET_ROLE, UserConstants.ROLE_DISABLE));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> fileService.grantPermission(dto));
        assertEquals("授权角色已停用", ex.getMessage());
    }

    /* ================= revokePermission ================= */

    @Test
    void revokeRejectsMissingRecord()
    {
        when(permissionMapper.selectById(PERMISSION_ID)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> fileService.revokePermission(PERMISSION_ID));
        assertEquals("授权记录不存在或已撤销", ex.getMessage());
    }

    @Test
    void revokeRejectsNonMemberOfProject()
    {
        when(permissionMapper.selectById(PERMISSION_ID)).thenReturn(grantedPermission());
        doThrow(new ServiceException("无权操作该项目", HttpStatus.FORBIDDEN))
                .when(projectService).requireProjectWriteAccess(PROJECT_ID);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> fileService.revokePermission(PERMISSION_ID));
        assertEquals("无权操作该项目", ex.getMessage());
        verify(permissionMapper, never()).updateById(any(FilePermission.class));
        verify(permissionMapper, never()).deleteById(PERMISSION_ID);
    }

    @Test
    void revokeWritesRevokedAuditThenLogicallyDeletes()
    {
        when(permissionMapper.selectById(PERMISSION_ID)).thenReturn(grantedPermission());
        when(permissionMapper.updateById(any(FilePermission.class))).thenReturn(1);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(SCANNER);
            assertEquals(true, fileService.revokePermission(PERMISSION_ID));
        }
        verify(projectService).requireProjectWriteAccess(PROJECT_ID);
        ArgumentCaptor<FilePermission> captor = ArgumentCaptor.forClass(FilePermission.class);
        verify(permissionMapper).updateById(captor.capture());
        assertEquals(PERMISSION_ID, captor.getValue().getId());
        assertEquals(SCANNER, captor.getValue().getRevokedBy());
        assertNotNull(captor.getValue().getRevokedAt());
        verify(permissionMapper).deleteById(PERMISSION_ID);
    }

    @Test
    void revokeConflictAbortsBeforeDelete()
    {
        when(permissionMapper.selectById(PERMISSION_ID)).thenReturn(grantedPermission());
        when(permissionMapper.updateById(any(FilePermission.class))).thenReturn(0);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(SCANNER);
            assertThrows(ServiceException.class, () -> fileService.revokePermission(PERMISSION_ID));
        }
        verify(permissionMapper, never()).deleteById(PERMISSION_ID);
    }

    /* ================= removeRelation ================= */

    @Test
    void removeRelationRejectsNonMemberOfProject()
    {
        FileRelation relation = new FileRelation();
        relation.setId(RELATION_ID);
        relation.setProjectId(PROJECT_ID);
        when(relationMapper.selectById(RELATION_ID)).thenReturn(relation);
        doThrow(new ServiceException("无权操作该项目", HttpStatus.FORBIDDEN))
                .when(projectService).requireProjectWriteAccess(PROJECT_ID);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> fileService.removeRelation(RELATION_ID));
        assertEquals("无权操作该项目", ex.getMessage());
        verify(relationMapper, never()).deleteById(RELATION_ID);
    }

    @Test
    void removeRelationDeletesForProjectWriter()
    {
        FileRelation relation = new FileRelation();
        relation.setId(RELATION_ID);
        relation.setProjectId(PROJECT_ID);
        when(relationMapper.selectById(RELATION_ID)).thenReturn(relation);

        assertEquals(true, fileService.removeRelation(RELATION_ID));
        verify(projectService).requireProjectWriteAccess(PROJECT_ID);
        verify(relationMapper).deleteById(RELATION_ID);
    }
}
