package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.constant.UserConstants;
import com.bory.common.core.domain.entity.SysDept;
import com.bory.common.core.domain.entity.SysRole;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.domain.PmFileAccessLog;
import com.bory.pm.domain.PmFileObject;
import com.bory.pm.domain.PmFilePermission;
import com.bory.pm.domain.PmFileRelation;
import com.bory.pm.domain.PmFileVersion;
import com.bory.pm.domain.dto.PmFilePermissionDTO;
import com.bory.pm.domain.dto.PmFileScanResultDTO;
import com.bory.pm.mapper.PmFileAccessLogMapper;
import com.bory.pm.mapper.PmFileFolderMapper;
import com.bory.pm.mapper.PmFileObjectMapper;
import com.bory.pm.mapper.PmFilePermissionMapper;
import com.bory.pm.mapper.PmFileRelationMapper;
import com.bory.pm.mapper.PmFileVersionMapper;
import com.bory.pm.service.IPmProjectService;
import com.bory.pm.service.PmFileStorage;
import com.bory.system.service.ISysRoleService;
import com.bory.system.service.ISysUserService;
import com.bory.system.service.ISysDeptService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
class PmFileScanGrantGuardTest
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

    private PmFileObjectMapper objectMapper;
    private PmFileVersionMapper versionMapper;
    private PmFilePermissionMapper permissionMapper;
    private PmFileRelationMapper relationMapper;
    private PmFileAccessLogMapper accessLogMapper;
    private IPmProjectService projectService;
    private ISysRoleService roleService;
    private ISysUserService userService;
    private ISysDeptService deptService;
    private PmFileServiceImpl fileService;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PmFileObject.class);
        TableInfoHelper.initTableInfo(assistant, PmFileVersion.class);
        TableInfoHelper.initTableInfo(assistant, PmFilePermission.class);

        objectMapper = mock(PmFileObjectMapper.class);
        versionMapper = mock(PmFileVersionMapper.class);
        permissionMapper = mock(PmFilePermissionMapper.class);
        relationMapper = mock(PmFileRelationMapper.class);
        accessLogMapper = mock(PmFileAccessLogMapper.class);
        projectService = mock(IPmProjectService.class);
        roleService = mock(ISysRoleService.class);
        userService = mock(ISysUserService.class);
        deptService = mock(ISysDeptService.class);
        fileService = new PmFileServiceImpl(mock(PmFileFolderMapper.class), objectMapper,
                versionMapper, permissionMapper, relationMapper,
                accessLogMapper, mock(PmFileStorage.class), projectService, roleService,
                userService, deptService);
    }

    /* ================= 桩装配 ================= */

    private PmFileObject fileObject(Long uploadedBy)
    {
        PmFileObject object = new PmFileObject();
        object.setId(FILE_ID);
        object.setProjectId(PROJECT_ID);
        object.setUploadedBy(uploadedBy);
        object.setCurrentVersionId(VERSION_ID);
        object.setScanStatus("PENDING");
        return object;
    }

    private static PmFileScanResultDTO scanDto(String scanStatus)
    {
        PmFileScanResultDTO dto = new PmFileScanResultDTO();
        dto.setScanStatus(scanStatus);
        return dto;
    }

    private static PmFilePermissionDTO grantDto()
    {
        PmFilePermissionDTO dto = new PmFilePermissionDTO();
        dto.setProjectId(PROJECT_ID);
        dto.setTargetType("USER");
        dto.setTargetId(TARGET_USER);
        dto.setResourceType("FILE");
        dto.setResourceId(FILE_ID);
        dto.setPermissionCode("DOWNLOAD");
        return dto;
    }

    private static SysUser user(Long userId, String status)
    {
        SysUser user = new SysUser();
        user.setUserId(userId);
        user.setStatus(status);
        user.setIsDeleted("0");
        return user;
    }

    private static SysDept dept(Long deptId, String status)
    {
        SysDept dept = new SysDept();
        dept.setDeptId(deptId);
        dept.setStatus(status);
        dept.setDelFlag("0");
        return dept;
    }

    private static SysRole role(Long roleId, String status)
    {
        SysRole role = new SysRole();
        role.setRoleId(roleId);
        role.setStatus(status);
        role.setDelFlag("0");
        return role;
    }

    private PmFilePermission grantedPermission()
    {
        PmFilePermission permission = new PmFilePermission();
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
            PmFileObject result = fileService.updateScanResult(FILE_ID, scanDto("CLEAN"));
            assertEquals("CLEAN", result.getScanStatus());
        }
        verify(objectMapper).update(isNull(), any(Wrapper.class));
        verify(versionMapper).update(isNull(), any(Wrapper.class));
        ArgumentCaptor<PmFileAccessLog> captor = ArgumentCaptor.forClass(PmFileAccessLog.class);
        verify(accessLogMapper).insert(captor.capture());
        PmFileAccessLog log = captor.getValue();
        assertEquals(PROJECT_ID, log.getProjectId());
        assertEquals(FILE_ID, log.getFileId());
        assertEquals(VERSION_ID, log.getFileVersionId());
        assertEquals("SCAN", log.getActionCode());
        assertEquals("SUCCESS", log.getResultCode());
        assertEquals(SCANNER, log.getOperatorUserId());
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
        verify(permissionMapper, never()).insert(any(PmFilePermission.class));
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
        ArgumentCaptor<PmFilePermission> captor = ArgumentCaptor.forClass(PmFilePermission.class);
        verify(permissionMapper).insert(captor.capture());
        assertEquals(SCANNER, captor.getValue().getGrantedBy());
        assertNotNull(captor.getValue().getGrantedAt());
    }

    @Test
    void grantRejectsSelfTarget()
    {
        PmFilePermissionDTO dto = grantDto();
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
        verify(permissionMapper, never()).insert(any(PmFilePermission.class));
    }

    @Test
    void grantRejectsDisabledUser()
    {
        when(userService.selectUserById(TARGET_USER))
                .thenReturn(user(TARGET_USER, UserConstants.USER_DISABLE));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> fileService.grantPermission(grantDto()));
        assertEquals("授权用户已停用", ex.getMessage());
        verify(permissionMapper, never()).insert(any(PmFilePermission.class));
    }

    @Test
    void grantRejectsUnknownDept()
    {
        PmFilePermissionDTO dto = grantDto();
        dto.setTargetType("DEPT");
        dto.setTargetId(TARGET_DEPT);
        when(deptService.selectDeptById(TARGET_DEPT)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> fileService.grantPermission(dto));
        assertEquals("授权部门不存在", ex.getMessage());
    }

    @Test
    void grantRejectsDisabledRole()
    {
        PmFilePermissionDTO dto = grantDto();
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
        verify(permissionMapper, never()).updateById(any(PmFilePermission.class));
        verify(permissionMapper, never()).deleteById(PERMISSION_ID);
    }

    @Test
    void revokeWritesRevokedAuditThenLogicallyDeletes()
    {
        when(permissionMapper.selectById(PERMISSION_ID)).thenReturn(grantedPermission());
        when(permissionMapper.updateById(any(PmFilePermission.class))).thenReturn(1);
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(SCANNER);
            assertEquals(true, fileService.revokePermission(PERMISSION_ID));
        }
        verify(projectService).requireProjectWriteAccess(PROJECT_ID);
        ArgumentCaptor<PmFilePermission> captor = ArgumentCaptor.forClass(PmFilePermission.class);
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
        when(permissionMapper.updateById(any(PmFilePermission.class))).thenReturn(0);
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
        PmFileRelation relation = new PmFileRelation();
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
        PmFileRelation relation = new PmFileRelation();
        relation.setId(RELATION_ID);
        relation.setProjectId(PROJECT_ID);
        when(relationMapper.selectById(RELATION_ID)).thenReturn(relation);

        assertEquals(true, fileService.removeRelation(RELATION_ID));
        verify(projectService).requireProjectWriteAccess(PROJECT_ID);
        verify(relationMapper).deleteById(RELATION_ID);
    }
}
