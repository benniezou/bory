package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 项目文件中心服务（目录 / 文件对象 / 版本 / 权限 / 业务关联 / 访问审计）
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IPmFileService
{
    /* ---------------- 目录 ---------------- */

    /** 新建目录：同级同名拒绝，folder_path = 父路径 + "/" + 名称 */
    PmFileFolder createFolder(PmFileFolderDTO dto);

    /** 重命名目录：同步刷新本身及后代目录的 folder_path */
    boolean renameFolder(Long id, PmFileFolderDTO dto);

    /** 删除目录：仅当没有子目录和文件时允许（逻辑删除） */
    boolean deleteFolder(Long id);

    /** 目录树（扁平列表，父目录在前，同级按 sort_order/名称排序） */
    List<PmFileFolder> listFolderTree(Long projectId);

    /* ---------------- 文件对象 / 版本 ---------------- */

    /** 上传文件：落盘 + pm_file_object + pm_file_version(v1) + 回写 current_version_id */
    PmFileObject upload(Long projectId, Long folderId, String remark, MultipartFile file);

    /** 上传新版本：version_no = max+1，文件对象切到新版本并回到待扫描 */
    PmFileVersion uploadVersion(Long fileId, String remark, MultipartFile file);

    /**
     * 回写安全扫描结果（CLEAN/INFECTED/ERROR/SKIPPED），同步当前版本。
     * Q119：入口权限为独立码 pm:file:scan（扫描器专用账号），与上传解耦；
     * 服务层拒绝上传人本人回写，成功回写落 pm_file_access_log(SCAN) 审计。
     */
    PmFileObject updateScanResult(Long fileId, PmFileScanResultDTO dto);

    /** 下载准备：扫描未通过禁止下载；无论成功失败都写访问审计 */
    PmFileDownloadVO prepareDownload(Long fileId);

    /** 文件详情（对象 + 版本列表） */
    PmFileDetailVO getFileMeta(Long fileId);

    /** 分页查询文件（projectId/folderId/fileName/fileStatus） */
    IPage<PmFileObject> pageFiles(Page<PmFileObject> page, PmFileObject query);

    /** 逻辑删除文件对象及其版本（物理文件保留） */
    boolean deleteFiles(Long[] ids);

    /* ---------------- 权限 ---------------- */

    /** 授权：targetType USER/DEPT/ROLE，resourceType FILE/FOLDER，permissionCode VIEW/DOWNLOAD/EDIT/MANAGE；Q119 要求调用方为目标项目成员/负责人/管理员 */
    PmFilePermission grantPermission(PmFilePermissionDTO dto);

    /** 撤销授权（逻辑删除）：Q119 要求同 grant 的项目归属守卫，并回填 revoked_by/revoked_at 留审计 */
    boolean revokePermission(Long id);

    /** 项目下的授权列表 */
    List<PmFilePermission> listPermissions(Long projectId);

    /* ---------------- 业务关联 ---------------- */

    /** 文件挂到业务对象（导入即挂接，不单独设权限） */
    PmFileRelation addRelation(Long fileId, PmFileRelationDTO dto);

    /** 解除业务关联（逻辑删除） */
    boolean removeRelation(Long id);

    /** 业务对象反查文件关联 */
    List<PmFileRelation> listRelations(Long projectId, String objectType, Long objectId);

    /* ---------------- 访问审计 ---------------- */

    /** 分页查询访问审计 */
    IPage<PmFileAccessLog> pageAccessLogs(Page<PmFileAccessLog> page, Long projectId, Long fileId);
}
