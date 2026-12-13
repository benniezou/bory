package com.bory.pm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.constant.HttpStatus;
import com.bory.common.constant.UserConstants;
import com.bory.common.core.domain.entity.SysDept;
import com.bory.common.core.domain.entity.SysRole;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.common.utils.ip.IpUtils;
import com.bory.pm.constant.PmConstants;
import com.bory.pm.domain.PmFileAccessLog;
import com.bory.pm.domain.PmFileFolder;
import com.bory.pm.domain.PmFileObject;
import com.bory.pm.domain.PmFilePermission;
import com.bory.pm.domain.PmFileRelation;
import com.bory.pm.domain.PmFileVersion;
import com.bory.pm.domain.dto.PmFileFolderDTO;
import com.bory.pm.domain.dto.PmFilePermissionDTO;
import com.bory.pm.domain.dto.PmFileRelationDTO;
import com.bory.pm.domain.dto.PmFileScanResultDTO;
import com.bory.pm.domain.vo.PmFileDetailVO;
import com.bory.pm.domain.vo.PmFileDownloadVO;
import com.bory.pm.mapper.PmFileAccessLogMapper;
import com.bory.pm.mapper.PmFileFolderMapper;
import com.bory.pm.mapper.PmFileObjectMapper;
import com.bory.pm.mapper.PmFilePermissionMapper;
import com.bory.pm.mapper.PmFileRelationMapper;
import com.bory.pm.mapper.PmFileVersionMapper;
import com.bory.pm.service.IPmFileService;
import com.bory.pm.service.IPmProjectService;
import com.bory.pm.service.PmFileStorage;
import com.bory.system.service.ISysRoleService;
import com.bory.system.service.ISysUserService;
import com.bory.system.service.ISysDeptService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 项目文件中心服务实现
 * <p>
 * 存储：本地磁盘（storage_provider=LOCAL），storage_key 形如
 * /profile/pm-file/{projectId}/yyyy/MM/dd/{uuid}.{ext}，摘要 SHA-256。
 * 版本：pm_file_object 指当前版本（current_version_id），历史版本只追加不覆盖；
 * 每次上传/追加版本都回到 PENDING，扫描 CLEAN 之前下载被强制拒绝并计入访问审计。
 * 目录：表无业务唯一键，同级同名由服务层拦截；删除目录前要求子目录与文件为空。
 * </p>
 *
 * @author bory
 * @date 2026-12-08
 */
@Service
public class PmFileServiceImpl implements IPmFileService
{
    private static final Logger log = LoggerFactory.getLogger(PmFileServiceImpl.class);

    /** 目录类型（字典 erp_pm_file_folder_type） */
    private static final Set<String> FOLDER_TYPES = Set.of("PROJECT", "TASK", "DELIVERABLE", "TEMP");

    /** 授权对象类型（字典 erp_pm_file_target_type） */
    private static final Set<String> TARGET_TYPES = Set.of("USER", "DEPT", "ROLE");

    /** 资源类型（字典 erp_pm_file_resource_type） */
    private static final Set<String> RESOURCE_TYPES = Set.of("FILE", "FOLDER");

    /** 文件权限码（库内未种子化，按 VIEW/DOWNLOAD/EDIT/MANAGE 规则映射） */
    private static final Set<String> PERMISSION_CODES = Set.of("VIEW", "DOWNLOAD", "EDIT", "MANAGE");

    /** 权限码强弱（VIEW < DOWNLOAD < EDIT < MANAGE），高权限覆盖低权限 */
    private static final List<String> PERMISSION_RANK = List.of("VIEW", "DOWNLOAD", "EDIT", "MANAGE");

    /** 业务对象类型（字典 erp_pm_file_object_type） */
    private static final Set<String> OBJECT_TYPES = Set.of("PROJECT", "TASK", "DELIVERABLE",
            "REQUIREMENT", "PROTOTYPE", "ISSUE", "CHANGE", "OTHER");

    /** 文件关系类型（字典 erp_pm_file_relation_type） */
    private static final Set<String> RELATION_TYPES = Set.of("ATTACHMENT", "REFERENCE", "DELIVERABLE");

    /** 允许人工回写的扫描结果（字典 erp_pm_file_scan_status，PENDING 由系统置位） */
    private static final Set<String> SCAN_RESULTS = Set.of(PmConstants.FILE_SCAN_CLEAN,
            PmConstants.FILE_SCAN_INFECTED, PmConstants.FILE_SCAN_ERROR, PmConstants.FILE_SCAN_SKIPPED);

    /** 访问动作：下载（字典 erp_pm_file_access_action） */
    private static final String ACCESS_ACTION_DOWNLOAD = "DOWNLOAD";

    /** 访问动作：扫描结果回写（Q119，字典 erp_pm_file_access_action 需补种子） */
    private static final String ACCESS_ACTION_SCAN = "SCAN";

    /** 访问结果（字典 erp_pm_file_access_result） */
    private static final String ACCESS_RESULT_SUCCESS = "SUCCESS";
    private static final String ACCESS_RESULT_DENIED = "DENIED";
    private static final String ACCESS_RESULT_NOT_FOUND = "NOT_FOUND";

    /** 默认 MIME */
    private static final String DEFAULT_MIME_TYPE = "application/octet-stream";

    /** 目录名称上限（pm_file_folder.folder_name varchar(150)） */
    private static final int MAX_FOLDER_NAME_LENGTH = 150;

    /** 目录路径上限（pm_file_folder.folder_path varchar(1000)） */
    private static final int MAX_FOLDER_PATH_LENGTH = 1000;

    private final PmFileFolderMapper folderMapper;
    private final PmFileObjectMapper objectMapper;
    private final PmFileVersionMapper versionMapper;
    private final PmFilePermissionMapper permissionMapper;
    private final PmFileRelationMapper relationMapper;
    private final PmFileAccessLogMapper accessLogMapper;
    private final PmFileStorage fileStorage;
    private final IPmProjectService projectService;
    private final ISysRoleService roleService;
    private final ISysUserService userService;
    private final ISysDeptService deptService;

    public PmFileServiceImpl(PmFileFolderMapper folderMapper,
                             PmFileObjectMapper objectMapper,
                             PmFileVersionMapper versionMapper,
                             PmFilePermissionMapper permissionMapper,
                             PmFileRelationMapper relationMapper,
                             PmFileAccessLogMapper accessLogMapper,
                             PmFileStorage fileStorage,
                             IPmProjectService projectService,
                             ISysRoleService roleService,
                             ISysUserService userService,
                             ISysDeptService deptService)
    {
        this.folderMapper = folderMapper;
        this.objectMapper = objectMapper;
        this.versionMapper = versionMapper;
        this.permissionMapper = permissionMapper;
        this.relationMapper = relationMapper;
        this.accessLogMapper = accessLogMapper;
        this.fileStorage = fileStorage;
        this.projectService = projectService;
        this.roleService = roleService;
        this.userService = userService;
        this.deptService = deptService;
    }

    /* ==================== 目录 ==================== */

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PmFileFolder createFolder(PmFileFolderDTO dto)
    {
        if (dto == null || dto.getProjectId() == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        projectService.requireEditableProject(dto.getProjectId());
        String folderName = requireFolderName(dto.getFolderName());
        String folderType = StringUtils.hasText(dto.getFolderType()) ? dto.getFolderType() : "PROJECT";
        if (!FOLDER_TYPES.contains(folderType))
        {
            throw new ServiceException("不支持的目录类型：" + folderType);
        }
        PmFileFolder parent = null;
        if (dto.getParentFolderId() != null)
        {
            parent = requireFolder(dto.getParentFolderId(), dto.getProjectId());
        }
        checkFolderNameUnique(dto.getProjectId(), dto.getParentFolderId(), folderName, null);

        String folderPath = resolveChildPath(parent, folderName);
        PmFileFolder folder = new PmFileFolder();
        folder.setProjectId(dto.getProjectId());
        folder.setParentFolderId(dto.getParentFolderId());
        folder.setFolderName(folderName);
        folder.setFolderPath(folderPath);
        folder.setFolderType(folderType);
        folder.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
        folder.setRemark(dto.getRemark());
        folderMapper.insert(folder);
        return folder;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean renameFolder(Long id, PmFileFolderDTO dto)
    {
        if (dto == null)
        {
            throw new ServiceException("目录名称不能为空");
        }
        PmFileFolder folder = requireFolderById(id);
        projectService.requireEditableProject(folder.getProjectId());
        String folderName = requireFolderName(dto.getFolderName());
        if (folderName.equals(folder.getFolderName()))
        {
            return true;
        }
        checkFolderNameUnique(folder.getProjectId(), folder.getParentFolderId(), folderName, folder.getId());
        PmFileFolder parent = folder.getParentFolderId() == null
                ? null : requireFolder(folder.getParentFolderId(), folder.getProjectId());
        String oldPath = folder.getFolderPath();
        String newPath = resolveChildPath(parent, folderName);
        folder.setFolderName(folderName);
        folder.setFolderPath(newPath);
        folderMapper.updateById(folder);

        // 后代目录路径前缀同步，否则树展示与实际路径会脱节
        if (StringUtils.hasText(oldPath))
        {
            LambdaQueryWrapper<PmFileFolder> wrapper = Wrappers.lambdaQuery();
            wrapper.eq(PmFileFolder::getProjectId, folder.getProjectId())
                    .likeRight(PmFileFolder::getFolderPath, oldPath + "/");
            for (PmFileFolder descendant : folderMapper.selectList(wrapper))
            {
                String descendantPath = newPath + descendant.getFolderPath().substring(oldPath.length());
                checkFolderPathLength(descendantPath);
                descendant.setFolderPath(descendantPath);
                folderMapper.updateById(descendant);
            }
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteFolder(Long id)
    {
        PmFileFolder folder = requireFolderById(id);
        projectService.requireEditableProject(folder.getProjectId());

        LambdaQueryWrapper<PmFileFolder> childWrapper = Wrappers.lambdaQuery();
        childWrapper.eq(PmFileFolder::getParentFolderId, folder.getId());
        if (folderMapper.selectCount(childWrapper) > 0)
        {
            throw new ServiceException("目录下存在子目录，请先删除子目录");
        }
        LambdaQueryWrapper<PmFileObject> fileWrapper = Wrappers.lambdaQuery();
        fileWrapper.eq(PmFileObject::getFolderId, folder.getId());
        if (objectMapper.selectCount(fileWrapper) > 0)
        {
            throw new ServiceException("目录下存在文件，请先移出或删除文件");
        }
        folderMapper.deleteById(folder.getId());
        return true;
    }

    @Override
    public List<PmFileFolder> listFolderTree(Long projectId)
    {
        if (projectId == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        projectService.requireProjectReadAccess(projectId);
        LambdaQueryWrapper<PmFileFolder> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmFileFolder::getProjectId, projectId)
                .orderByAsc(PmFileFolder::getParentFolderId)
                .orderByAsc(PmFileFolder::getSortOrder)
                .orderByAsc(PmFileFolder::getFolderName);
        return folderMapper.selectList(wrapper);
    }

    /* ==================== 文件对象 / 版本 ==================== */

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PmFileObject upload(Long projectId, Long folderId, String remark, MultipartFile file)
    {
        if (projectId == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        projectService.requireEditableProject(projectId);
        if (folderId != null)
        {
            requireFolder(folderId, projectId);
        }
        PmFileStorage.StoredFile stored = fileStorage.store(projectId, file);
        try
        {
            LocalDateTime now = LocalDateTime.now();
            Long userId = SecurityUtils.getUserId();
            String mimeType = resolveMimeType(file);

            PmFileObject object = new PmFileObject();
            object.setProjectId(projectId);
            object.setFolderId(folderId);
            object.setFileName(stored.getFileName());
            object.setFileExt(stored.getExt());
            object.setMimeType(mimeType);
            object.setFileSize(stored.getSize());
            object.setStorageProvider(PmFileStorage.STORAGE_LOCAL);
            object.setStorageKey(stored.getFileKey());
            object.setSha256(stored.getSha256());
            object.setScanStatus(PmConstants.FILE_SCAN_PENDING);
            object.setFileStatus(PmConstants.FILE_AVAILABLE);
            object.setUploadedBy(userId);
            object.setUploadedAt(now);
            object.setRemark(remark);
            objectMapper.insert(object);

            PmFileVersion version = new PmFileVersion();
            version.setFileId(object.getId());
            version.setVersionNo(1);
            version.setStorageKey(stored.getFileKey());
            version.setFileSize(stored.getSize());
            version.setSha256(stored.getSha256());
            version.setMimeType(mimeType);
            version.setVersionRemark(remark);
            version.setUploadedBy(userId);
            version.setUploadedAt(now);
            version.setScanStatus(PmConstants.FILE_SCAN_PENDING);
            versionMapper.insert(version);

            LambdaUpdateWrapper<PmFileObject> update = Wrappers.lambdaUpdate();
            update.set(PmFileObject::getCurrentVersionId, version.getId())
                    .eq(PmFileObject::getId, object.getId());
            objectMapper.update(null, update);
            object.setCurrentVersionId(version.getId());
            return object;
        }
        catch (RuntimeException e)
        {
            // 入库失败不能留下孤儿文件
            fileStorage.deleteQuietly(stored.getFileKey());
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PmFileVersion uploadVersion(Long fileId, String remark, MultipartFile file)
    {
        PmFileObject object = requireObject(fileId);
        projectService.requireEditableProject(object.getProjectId());
        PmFileStorage.StoredFile stored = fileStorage.store(object.getProjectId(), file);
        try
        {
            LocalDateTime now = LocalDateTime.now();
            Long userId = SecurityUtils.getUserId();
            String mimeType = resolveMimeType(file);

            PmFileVersion version = new PmFileVersion();
            version.setFileId(object.getId());
            version.setVersionNo(nextVersionNo(object.getId()));
            version.setStorageKey(stored.getFileKey());
            version.setFileSize(stored.getSize());
            version.setSha256(stored.getSha256());
            version.setMimeType(mimeType);
            version.setVersionRemark(remark);
            version.setUploadedBy(userId);
            version.setUploadedAt(now);
            version.setScanStatus(PmConstants.FILE_SCAN_PENDING);
            versionMapper.insert(version);

            // 文件对象切到新版本：名称保留，其余文件指纹跟随当前版本，并回到待扫描
            LambdaUpdateWrapper<PmFileObject> update = Wrappers.lambdaUpdate();
            update.set(PmFileObject::getCurrentVersionId, version.getId())
                    .set(PmFileObject::getStorageKey, stored.getFileKey())
                    .set(PmFileObject::getSha256, stored.getSha256())
                    .set(PmFileObject::getFileSize, stored.getSize())
                    .set(PmFileObject::getMimeType, mimeType)
                    .set(PmFileObject::getScanStatus, PmConstants.FILE_SCAN_PENDING)
                    .eq(PmFileObject::getId, object.getId());
            objectMapper.update(null, update);
            return version;
        }
        catch (RuntimeException e)
        {
            fileStorage.deleteQuietly(stored.getFileKey());
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PmFileObject updateScanResult(Long fileId, PmFileScanResultDTO dto)
    {
        if (dto == null || !StringUtils.hasText(dto.getScanStatus()))
        {
            throw new ServiceException("扫描状态不能为空");
        }
        String scanStatus = dto.getScanStatus().trim();
        if (!SCAN_RESULTS.contains(scanStatus))
        {
            throw new ServiceException("不支持的扫描状态：" + scanStatus);
        }
        PmFileObject object = requireObject(fileId);
        // 扫描回写属于扫描器专用通道（Q119：接口权限已解耦为 pm:file:scan），
        // 不按项目可编辑性拦截（结项项目也需完成在途扫描），但要求项目存在
        projectService.getProjectById(object.getProjectId());
        // Q119/BORY-12-0335：职责分离守卫——上传人不得自行回写扫描状态（含 CLEAN 绕过下载封锁），
        // 即使其账号被误授 pm:file:scan；拒绝尝试经 sys_oper_log 留痕
        Long operator = SecurityUtils.getUserId();
        if (Objects.equals(operator, object.getUploadedBy()))
        {
            // 本方法带事务，拒绝若落 pm_file_access_log 会随回滚消失；
            // 拒绝尝试由 Controller @Log 的 sys_oper_log（含异常信息）留痕
            throw new ServiceException("扫描结果须由扫描专用账号回写，文件上传人不能自行回写扫描状态",
                    HttpStatus.FORBIDDEN);
        }

        LambdaUpdateWrapper<PmFileObject> objectUpdate = Wrappers.lambdaUpdate();
        objectUpdate.set(PmFileObject::getScanStatus, scanStatus)
                .eq(PmFileObject::getId, object.getId());
        if (StringUtils.hasText(dto.getRemark()))
        {
            objectUpdate.set(PmFileObject::getRemark, dto.getRemark());
            object.setRemark(dto.getRemark());
        }
        objectMapper.update(null, objectUpdate);

        if (object.getCurrentVersionId() != null)
        {
            LambdaUpdateWrapper<PmFileVersion> versionUpdate = Wrappers.lambdaUpdate();
            versionUpdate.set(PmFileVersion::getScanStatus, scanStatus)
                    .eq(PmFileVersion::getId, object.getCurrentVersionId());
            versionMapper.update(null, versionUpdate);
        }
        // Q119：回写留审计——操作人、时间、来源IP 与回写后状态
        writeAccessLog(object.getProjectId(), object.getId(), object.getCurrentVersionId(),
                ACCESS_ACTION_SCAN, ACCESS_RESULT_SUCCESS);
        object.setScanStatus(scanStatus);
        return object;
    }

    @Override
    public PmFileDownloadVO prepareDownload(Long fileId)
    {
        PmFileObject object = objectMapper.selectById(fileId);
        if (object == null)
        {
            // pm_file_access_log.project_id 非空，对象缺失时无法落审计，按不存在直接拒绝
            throw new ServiceException("文件不存在或已删除");
        }
        PmFileVersion version = object.getCurrentVersionId() == null
                ? null : versionMapper.selectById(object.getCurrentVersionId());
        Long versionId = version == null ? null : version.getId();

        if (!canAccessFile(object, "DOWNLOAD"))
        {
            writeAccessLog(object.getProjectId(), object.getId(), versionId,
                    ACCESS_ACTION_DOWNLOAD, ACCESS_RESULT_DENIED);
            throw new ServiceException("无权下载该文件", HttpStatus.FORBIDDEN);
        }

        if (!PmConstants.FILE_SCAN_CLEAN.equals(object.getScanStatus()))
        {
            writeAccessLog(object.getProjectId(), object.getId(), versionId,
                    ACCESS_ACTION_DOWNLOAD, ACCESS_RESULT_DENIED);
            throw new ServiceException("文件未通过安全扫描，禁止下载");
        }

        String storageKey = version != null && StringUtils.hasText(version.getStorageKey())
                ? version.getStorageKey() : object.getStorageKey();
        PmFileDownloadVO vo = new PmFileDownloadVO();
        vo.setFileId(object.getId());
        vo.setVersionId(versionId);
        vo.setFileName(object.getFileName());
        vo.setMimeType(StringUtils.hasText(object.getMimeType()) ? object.getMimeType() : DEFAULT_MIME_TYPE);
        try
        {
            Path path = fileStorage.resolve(storageKey);
            vo.setPath(path);
        }
        catch (RuntimeException e)
        {
            writeAccessLog(object.getProjectId(), object.getId(), versionId,
                    ACCESS_ACTION_DOWNLOAD, ACCESS_RESULT_NOT_FOUND);
            throw e;
        }
        writeAccessLog(object.getProjectId(), object.getId(), versionId,
                ACCESS_ACTION_DOWNLOAD, ACCESS_RESULT_SUCCESS);
        return vo;
    }

    @Override
    public PmFileDetailVO getFileMeta(Long fileId)
    {
        PmFileObject object = requireObject(fileId);
        if (!canAccessFile(object, "VIEW"))
        {
            throw new ServiceException("无权访问该文件", HttpStatus.FORBIDDEN);
        }
        LambdaQueryWrapper<PmFileVersion> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmFileVersion::getFileId, fileId)
                .orderByDesc(PmFileVersion::getVersionNo);
        PmFileDetailVO vo = new PmFileDetailVO();
        vo.setFile(object);
        vo.setVersions(versionMapper.selectList(wrapper));
        return vo;
    }

    @Override
    public IPage<PmFileObject> pageFiles(Page<PmFileObject> page, PmFileObject query)
    {
        LambdaQueryWrapper<PmFileObject> wrapper = Wrappers.lambdaQuery();
        if (query != null)
        {
            wrapper.eq(query.getProjectId() != null, PmFileObject::getProjectId, query.getProjectId())
                    .eq(query.getFolderId() != null, PmFileObject::getFolderId, query.getFolderId())
                    .like(StringUtils.hasText(query.getFileName()), PmFileObject::getFileName, query.getFileName())
                    .eq(StringUtils.hasText(query.getFileStatus()), PmFileObject::getFileStatus, query.getFileStatus())
                    .eq(StringUtils.hasText(query.getScanStatus()), PmFileObject::getScanStatus, query.getScanStatus());
        }
        if (query != null && query.getProjectId() != null)
        {
            Long projectId = query.getProjectId();
            if (!projectService.canReadProject(projectId))
            {
                // 非项目成员只能列出被显式授权的文件（含授权目录下的后代文件）
                Set<Long> grantedFileIds = listGrantedFileIds(projectId);
                if (grantedFileIds.isEmpty())
                {
                    throw new ServiceException("无权访问该项目文件", HttpStatus.FORBIDDEN);
                }
                wrapper.in(PmFileObject::getId, grantedFileIds);
            }
        }
        else
        {
            List<Long> readableProjectIds = projectService.listReadableProjectIds();
            if (readableProjectIds != null)
            {
                if (readableProjectIds.isEmpty())
                {
                    wrapper.eq(PmFileObject::getId, -1L);
                }
                else
                {
                    wrapper.in(PmFileObject::getProjectId, readableProjectIds);
                }
            }
        }
        wrapper.orderByDesc(PmFileObject::getUploadedAt);
        return objectMapper.selectPage(page, wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteFiles(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的文件");
        }
        for (Long id : ids)
        {
            PmFileObject object = requireObject(id);
            projectService.requireEditableProject(object.getProjectId());
        }
        for (Long id : ids)
        {
            LambdaQueryWrapper<PmFileVersion> versionWrapper = Wrappers.lambdaQuery();
            versionWrapper.eq(PmFileVersion::getFileId, id);
            versionMapper.delete(versionWrapper);
            // 逻辑删除，物理文件保留（审计证据）
            objectMapper.deleteById(id);
        }
        return true;
    }

    /* ==================== 权限 ==================== */

    private void validateGrantTarget(PmFilePermissionDTO dto)
    {
        if ("USER".equals(dto.getTargetType()))
        {
            SysUser user = userService.selectUserById(dto.getTargetId());
            if (user == null || "2".equals(user.getIsDeleted()))
            {
                throw new ServiceException("授权用户不存在");
            }
            if (!UserConstants.NORMAL.equals(user.getStatus()))
            {
                throw new ServiceException("授权用户已停用");
            }
            if (Objects.equals(dto.getTargetId(), SecurityUtils.getUserId()))
            {
                throw new ServiceException("不允许向本人授予文件权限", HttpStatus.FORBIDDEN);
            }
        }
        else if ("DEPT".equals(dto.getTargetType()))
        {
            SysDept dept = deptService.selectDeptById(dto.getTargetId());
            if (dept == null || "2".equals(dept.getDelFlag()))
            {
                throw new ServiceException("授权部门不存在");
            }
            if (!UserConstants.DEPT_NORMAL.equals(dept.getStatus()))
            {
                throw new ServiceException("授权部门已停用");
            }
        }
        else if ("ROLE".equals(dto.getTargetType()))
        {
            SysRole role = roleService.selectRoleById(dto.getTargetId());
            if (role == null || "2".equals(role.getDelFlag()))
            {
                throw new ServiceException("授权角色不存在");
            }
            if (!UserConstants.ROLE_NORMAL.equals(role.getStatus()))
            {
                throw new ServiceException("授权角色已停用");
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PmFilePermission grantPermission(PmFilePermissionDTO dto)
    {
        if (dto == null || dto.getProjectId() == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        // Q119/BORY-12-0335：授权必须先过项目归属守卫（管理员/负责人/在项成员），
        // 堵住"持有 pm:file:permission 即可为任意项目授权"
        projectService.getProjectById(dto.getProjectId());
        projectService.requireProjectWriteAccess(dto.getProjectId());
        validateGrantTarget(dto);
        if (!TARGET_TYPES.contains(dto.getTargetType()))
        {
            throw new ServiceException("不支持的授权对象类型：" + dto.getTargetType());
        }
        if (dto.getTargetId() == null)
        {
            throw new ServiceException("授权对象ID不能为空");
        }
        if (!RESOURCE_TYPES.contains(dto.getResourceType()))
        {
            throw new ServiceException("不支持的资源类型：" + dto.getResourceType());
        }
        if (dto.getResourceId() == null)
        {
            throw new ServiceException("资源ID不能为空");
        }
        if (!PERMISSION_CODES.contains(dto.getPermissionCode()))
        {
            throw new ServiceException("不支持的权限码：" + dto.getPermissionCode());
        }
        if ("FILE".equals(dto.getResourceType()))
        {
            requireObject(dto.getResourceId(), dto.getProjectId());
        }
        else
        {
            requireFolder(dto.getResourceId(), dto.getProjectId());
        }
        LambdaQueryWrapper<PmFilePermission> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmFilePermission::getProjectId, dto.getProjectId())
                .eq(PmFilePermission::getTargetType, dto.getTargetType())
                .eq(PmFilePermission::getTargetId, dto.getTargetId())
                .eq(PmFilePermission::getResourceType, dto.getResourceType())
                .eq(PmFilePermission::getResourceId, dto.getResourceId())
                .eq(PmFilePermission::getPermissionCode, dto.getPermissionCode());
        if (permissionMapper.selectCount(wrapper) > 0)
        {
            throw new ServiceException("该授权已存在，请勿重复授权");
        }

        PmFilePermission permission = new PmFilePermission();
        permission.setProjectId(dto.getProjectId());
        permission.setTargetType(dto.getTargetType());
        permission.setTargetId(dto.getTargetId());
        permission.setResourceType(dto.getResourceType());
        permission.setResourceId(dto.getResourceId());
        permission.setPermissionCode(dto.getPermissionCode());
        permission.setGrantedBy(SecurityUtils.getUserId());
        permission.setGrantedAt(LocalDateTime.now());
        permission.setExpiresAt(dto.getExpiresAt());
        permission.setRemark(dto.getRemark());
        permissionMapper.insert(permission);
        return permission;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean revokePermission(Long id)
    {
        PmFilePermission permission = permissionMapper.selectById(id);
        if (permission == null)
        {
            throw new ServiceException("授权记录不存在或已撤销");
        }
        // Q119/BORY-12-0335：撤销同样接入项目成员/管理员校验，不得按 id 直删任意项目授权
        projectService.requireProjectWriteAccess(permission.getProjectId());
        // 撤销留审计：先落撤销人/撤销时间（update_by/update_by_name 由填充器补充），
        // 再逻辑删除（is_deleted=2，行保留可追溯）
        PmFilePermission audit = new PmFilePermission();
        audit.setId(permission.getId());
        audit.setVersion(permission.getVersion());
        audit.setRevokedBy(SecurityUtils.getUserId());
        audit.setRevokedAt(LocalDateTime.now());
        int rows = permissionMapper.updateById(audit);
        OptimisticLockUtils.checkUpdated(rows, "文件授权撤销");
        permissionMapper.deleteById(id);
        return true;
    }

    @Override
    public List<PmFilePermission> listPermissions(Long projectId)
    {
        if (projectId == null)
        {
            throw new ServiceException("项目ID不能为空");
        }
        projectService.requireProjectReadAccess(projectId);
        LambdaQueryWrapper<PmFilePermission> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmFilePermission::getProjectId, projectId)
                .orderByDesc(PmFilePermission::getGrantedAt);
        return permissionMapper.selectList(wrapper);
    }

    /* ==================== 业务关联 ==================== */

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PmFileRelation addRelation(Long fileId, PmFileRelationDTO dto)
    {
        if (dto == null)
        {
            throw new ServiceException("关联信息不能为空");
        }
        PmFileObject object = requireObject(fileId);
        if (dto.getProjectId() != null && !Objects.equals(dto.getProjectId(), object.getProjectId()))
        {
            throw new ServiceException("文件不属于该项目，无法关联");
        }
        if (!OBJECT_TYPES.contains(dto.getObjectType()))
        {
            throw new ServiceException("不支持的业务对象类型：" + dto.getObjectType());
        }
        if (dto.getObjectId() == null)
        {
            throw new ServiceException("业务对象ID不能为空");
        }
        if (!RELATION_TYPES.contains(dto.getRelationType()))
        {
            throw new ServiceException("不支持的文件关系类型：" + dto.getRelationType());
        }
        Integer isPrimary = dto.getIsPrimary() == null ? 0 : dto.getIsPrimary();
        if (isPrimary != 0 && isPrimary != 1)
        {
            throw new ServiceException("是否主文件只能为 0 或 1");
        }
        projectService.requireEditableProject(object.getProjectId());

        PmFileRelation relation = new PmFileRelation();
        relation.setProjectId(object.getProjectId());
        relation.setFileId(object.getId());
        relation.setObjectType(dto.getObjectType());
        relation.setObjectId(dto.getObjectId());
        relation.setRelationType(dto.getRelationType());
        relation.setIsPrimary(isPrimary);
        relation.setLinkedBy(SecurityUtils.getUserId());
        relation.setLinkedAt(LocalDateTime.now());
        relation.setRemark(dto.getRemark());
        relationMapper.insert(relation);
        return relation;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeRelation(Long id)
    {
        PmFileRelation relation = relationMapper.selectById(id);
        if (relation == null)
        {
            throw new ServiceException("文件关联不存在或已解除");
        }
        projectService.requireProjectWriteAccess(relation.getProjectId());
        relationMapper.deleteById(id);
        return true;
    }

    @Override
    public List<PmFileRelation> listRelations(Long projectId, String objectType, Long objectId)
    {
        LambdaQueryWrapper<PmFileRelation> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(projectId != null, PmFileRelation::getProjectId, projectId)
                .eq(StringUtils.hasText(objectType), PmFileRelation::getObjectType, objectType)
                .eq(objectId != null, PmFileRelation::getObjectId, objectId)
                .orderByDesc(PmFileRelation::getLinkedAt);
        if (projectId != null)
        {
            projectService.requireProjectReadAccess(projectId);
        }
        else
        {
            List<Long> readableProjectIds = projectService.listReadableProjectIds();
            if (readableProjectIds != null)
            {
                if (readableProjectIds.isEmpty())
                {
                    wrapper.eq(PmFileRelation::getId, -1L);
                }
                else
                {
                    wrapper.in(PmFileRelation::getProjectId, readableProjectIds);
                }
            }
        }
        return relationMapper.selectList(wrapper);
    }

    /* ==================== 访问审计 ==================== */

    @Override
    public IPage<PmFileAccessLog> pageAccessLogs(Page<PmFileAccessLog> page, Long projectId, Long fileId)
    {
        LambdaQueryWrapper<PmFileAccessLog> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(projectId != null, PmFileAccessLog::getProjectId, projectId)
                .eq(fileId != null, PmFileAccessLog::getFileId, fileId)
                .orderByDesc(PmFileAccessLog::getOperatedAt);
        if (projectId != null)
        {
            projectService.requireProjectReadAccess(projectId);
        }
        else
        {
            List<Long> readableProjectIds = projectService.listReadableProjectIds();
            if (readableProjectIds != null)
            {
                if (readableProjectIds.isEmpty())
                {
                    wrapper.eq(PmFileAccessLog::getId, -1L);
                }
                else
                {
                    wrapper.in(PmFileAccessLog::getProjectId, readableProjectIds);
                }
            }
        }
        return accessLogMapper.selectPage(page, wrapper);
    }

    /* ==================== 内部方法 ==================== */

    /**
     * 文件访问判定：项目负责人/在项成员/管理员/全量数据权限视为拥有全部文件权限；
     * 其他用户必须命中 pm_file_permission 授权（USER/DEPT/ROLE，FILE 或目录继承，含有效期）。
     */
    private boolean canAccessFile(PmFileObject object, String permissionCode)
    {
        if (projectService.canReadProject(object.getProjectId()))
        {
            return true;
        }
        return hasFileGrant(object, permissionCode);
    }

    private boolean hasFileGrant(PmFileObject object, String permissionCode)
    {
        LambdaQueryWrapper<PmFilePermission> wrapper = grantWrapper(object.getProjectId());
        wrapper.in(PmFilePermission::getPermissionCode, codesCovering(permissionCode));
        List<PmFilePermission> grants = permissionMapper.selectList(wrapper);
        if (grants.isEmpty())
        {
            return false;
        }
        Set<Long> folderIds = object.getFolderId() == null
                ? Set.of() : folderChain(object.getFolderId());
        for (PmFilePermission grant : grants)
        {
            if ("FILE".equalsIgnoreCase(grant.getResourceType())
                    && Objects.equals(grant.getResourceId(), object.getId()))
            {
                return true;
            }
            if ("FOLDER".equalsIgnoreCase(grant.getResourceType())
                    && folderIds.contains(grant.getResourceId()))
            {
                return true;
            }
        }
        return false;
    }

    /** 当前用户在项目内被授权的文件ID（含授权目录下的后代文件） */
    private Set<Long> listGrantedFileIds(Long projectId)
    {
        LambdaQueryWrapper<PmFilePermission> wrapper = grantWrapper(projectId);
        wrapper.in(PmFilePermission::getPermissionCode, codesCovering("VIEW"));
        Set<Long> grantedFileIds = new HashSet<>();
        Set<Long> grantedFolderIds = new HashSet<>();
        for (PmFilePermission grant : permissionMapper.selectList(wrapper))
        {
            if ("FILE".equalsIgnoreCase(grant.getResourceType()))
            {
                grantedFileIds.add(grant.getResourceId());
            }
            else if ("FOLDER".equalsIgnoreCase(grant.getResourceType()))
            {
                grantedFolderIds.add(grant.getResourceId());
            }
        }
        if (!grantedFolderIds.isEmpty())
        {
            Set<Long> folderIds = descendantFolderIds(projectId, grantedFolderIds);
            LambdaQueryWrapper<PmFileObject> fileWrapper = Wrappers.lambdaQuery();
            fileWrapper.eq(PmFileObject::getProjectId, projectId)
                    .in(PmFileObject::getFolderId, folderIds);
            for (PmFileObject object : objectMapper.selectList(fileWrapper))
            {
                grantedFileIds.add(object.getId());
            }
        }
        return grantedFileIds;
    }

    /** 当前用户生效中的授权（未过期；命中 USER/DEPT/ROLE 任一授权对象） */
    private LambdaQueryWrapper<PmFilePermission> grantWrapper(Long projectId)
    {
        Long userId = SecurityUtils.getUserId();
        Long deptId = SecurityUtils.getDeptId();
        List<Long> roleIds = roleService.selectRoleListByUserId(userId);
        LambdaQueryWrapper<PmFilePermission> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmFilePermission::getProjectId, projectId)
                .and(w -> w.isNull(PmFilePermission::getExpiresAt)
                        .or()
                        .gt(PmFilePermission::getExpiresAt, LocalDateTime.now()))
                .and(w -> {
                    w.and(x -> x.eq(PmFilePermission::getTargetType, "USER")
                            .eq(PmFilePermission::getTargetId, userId));
                    if (deptId != null)
                    {
                        w.or(x -> x.eq(PmFilePermission::getTargetType, "DEPT")
                                .eq(PmFilePermission::getTargetId, deptId));
                    }
                    if (roleIds != null && !roleIds.isEmpty())
                    {
                        w.or(x -> x.eq(PmFilePermission::getTargetType, "ROLE")
                                .in(PmFilePermission::getTargetId, roleIds));
                    }
                });
        return wrapper;
    }

    /** 覆盖指定权限码的授权码：VIEW 命中全部，DOWNLOAD 命中 DOWNLOAD/EDIT/MANAGE，以此类推 */
    private List<String> codesCovering(String permissionCode)
    {
        int rank = PERMISSION_RANK.indexOf(permissionCode);
        if (rank < 0)
        {
            return List.of();
        }
        return new ArrayList<>(PERMISSION_RANK.subList(rank, PERMISSION_RANK.size()));
    }

    /** 文件所在目录及其全部祖先目录ID */
    private Set<Long> folderChain(Long folderId)
    {
        Set<Long> chain = new HashSet<>();
        Long current = folderId;
        while (current != null && chain.add(current))
        {
            PmFileFolder folder = folderMapper.selectById(current);
            current = folder == null ? null : folder.getParentFolderId();
        }
        return chain;
    }

    /** 授权目录及其全部后代目录ID */
    private Set<Long> descendantFolderIds(Long projectId, Set<Long> rootIds)
    {
        LambdaQueryWrapper<PmFileFolder> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmFileFolder::getProjectId, projectId);
        Map<Long, List<Long>> children = new HashMap<>();
        for (PmFileFolder folder : folderMapper.selectList(wrapper))
        {
            Long parentId = folder.getParentFolderId() == null ? 0L : folder.getParentFolderId();
            children.computeIfAbsent(parentId, key -> new ArrayList<>()).add(folder.getId());
        }
        Set<Long> result = new HashSet<>(rootIds);
        Deque<Long> queue = new ArrayDeque<>(rootIds);
        while (!queue.isEmpty())
        {
            Long current = queue.poll();
            for (Long childId : children.getOrDefault(current, List.of()))
            {
                if (result.add(childId))
                {
                    queue.add(childId);
                }
            }
        }
        return result;
    }

    private PmFileFolder requireFolderById(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("目录ID不能为空");
        }
        PmFileFolder folder = folderMapper.selectById(id);
        if (folder == null)
        {
            throw new ServiceException("目录不存在或已删除");
        }
        return folder;
    }

    private PmFileFolder requireFolder(Long id, Long projectId)
    {
        PmFileFolder folder = requireFolderById(id);
        if (projectId != null && !Objects.equals(folder.getProjectId(), projectId))
        {
            throw new ServiceException("目录不属于该项目");
        }
        return folder;
    }

    private PmFileObject requireObject(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("文件ID不能为空");
        }
        PmFileObject object = objectMapper.selectById(id);
        if (object == null)
        {
            throw new ServiceException("文件不存在或已删除");
        }
        return object;
    }

    private PmFileObject requireObject(Long id, Long projectId)
    {
        PmFileObject object = requireObject(id);
        if (projectId != null && !Objects.equals(object.getProjectId(), projectId))
        {
            throw new ServiceException("文件不属于该项目");
        }
        return object;
    }

    private String requireFolderName(String folderName)
    {
        String name = StringUtils.trimWhitespace(folderName);
        if (!StringUtils.hasText(name))
        {
            throw new ServiceException("文件夹名称不能为空");
        }
        if (name.length() > MAX_FOLDER_NAME_LENGTH)
        {
            throw new ServiceException("文件夹名称不能超过 150 个字符");
        }
        return name;
    }

    /** 同级同名拦截：pm_file_folder 无业务唯一键，只能服务层保证 */
    private void checkFolderNameUnique(Long projectId, Long parentFolderId, String folderName, Long excludeId)
    {
        LambdaQueryWrapper<PmFileFolder> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmFileFolder::getProjectId, projectId)
                .eq(PmFileFolder::getFolderName, folderName)
                .eq(parentFolderId != null, PmFileFolder::getParentFolderId, parentFolderId)
                .isNull(parentFolderId == null, PmFileFolder::getParentFolderId)
                .ne(excludeId != null, PmFileFolder::getId, excludeId);
        if (folderMapper.selectCount(wrapper) > 0)
        {
            throw new ServiceException("同级目录下已存在同名文件夹：" + folderName);
        }
    }

    /** 路径 = 父路径 + "/" + 名称；根目录为 "/" + 名称 */
    private String resolveChildPath(PmFileFolder parent, String folderName)
    {
        String parentPath = parent == null ? "" : StringUtils.trimTrailingCharacter(
                parent.getFolderPath() == null ? "" : parent.getFolderPath(), '/');
        String folderPath = parentPath + "/" + folderName;
        checkFolderPathLength(folderPath);
        return folderPath;
    }

    private void checkFolderPathLength(String folderPath)
    {
        if (folderPath.length() > MAX_FOLDER_PATH_LENGTH)
        {
            throw new ServiceException("目录层级过深，路径超过 1000 个字符");
        }
    }

    private String resolveMimeType(MultipartFile file)
    {
        String mimeType = file == null ? null : file.getContentType();
        if (!StringUtils.hasText(mimeType))
        {
            return DEFAULT_MIME_TYPE;
        }
        return mimeType.length() > 120 ? mimeType.substring(0, 120) : mimeType;
    }

    private int nextVersionNo(Long fileId)
    {
        LambdaQueryWrapper<PmFileVersion> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(PmFileVersion::getFileId, fileId)
                .orderByDesc(PmFileVersion::getVersionNo)
                .last("LIMIT 1");
        List<PmFileVersion> latest = versionMapper.selectList(wrapper);
        if (latest.isEmpty() || latest.get(0).getVersionNo() == null)
        {
            return 1;
        }
        return latest.get(0).getVersionNo() + 1;
    }

    /**
     * 写访问审计：动作维度可扩展（DOWNLOAD/SCAN），成功与失败都必须留痕。
     * 调用方不带事务或事务回滚时异常路径不落库的场景由调用点自行保证。
     */
    private void writeAccessLog(Long projectId, Long fileId, Long versionId,
                                String actionCode, String resultCode)
    {
        PmFileAccessLog accessLog = new PmFileAccessLog();
        accessLog.setProjectId(projectId);
        accessLog.setFileId(fileId);
        accessLog.setFileVersionId(versionId);
        accessLog.setActionCode(actionCode);
        accessLog.setOperatorUserId(SecurityUtils.getUserId());
        accessLog.setOperatedAt(LocalDateTime.now());
        accessLog.setResultCode(resultCode);
        accessLog.setIpAddress(currentIp());
        accessLogMapper.insert(accessLog);
    }

    private String currentIp()
    {
        try
        {
            return IpUtils.getIpAddr();
        }
        catch (RuntimeException e)
        {
            log.warn("获取访问来源IP失败", e);
            return null;
        }
    }
}
