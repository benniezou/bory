package com.bory.web.controller.pm.delivery;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.utils.file.FileUtils;
import com.bory.pm.domain.PmFileObject;
import com.bory.pm.domain.dto.PmFileFolderDTO;
import com.bory.pm.domain.dto.PmFilePermissionDTO;
import com.bory.pm.domain.dto.PmFileRelationDTO;
import com.bory.pm.domain.dto.PmFileScanResultDTO;
import com.bory.pm.domain.vo.PmFileDownloadVO;
import com.bory.pm.service.IPmFileService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;

/**
 * 项目文件中心Controller
 * <p>
 * 提供目录维护、文件上传/追加版本/扫描回写/下载与预览元信息、逻辑删除，
 * 以及文件授权、业务关联、访问审计查询。下载在业务层强制扫描通过（CLEAN），
 * 每次下载成功或失败都写 pm_file_access_log。扫描结果回写走独立权限码
 * pm:file:scan（Q119，扫描器专用账号），与上传权限解耦。
 * </p>
 *
 * @author bory
 * @date 2026-12-08
 */
@RestController
@RequestMapping("/pm/file")
public class PmFileController extends BaseController
{
    private final IPmFileService fileService;

    public PmFileController(IPmFileService fileService)
    {
        this.fileService = fileService;
    }

    /* ---------------- 目录 ---------------- */

    @PreAuthorize("@ss.hasPermi('pm:file:list')")
    @GetMapping("/folder/tree")
    public AjaxResult folderTree(@RequestParam Long projectId)
    {
        return success(fileService.listFolderTree(projectId));
    }

    @PreAuthorize("@ss.hasPermi('pm:file:folder')")
    @Log(title = "项目文件目录", businessType = BusinessType.INSERT)
    @PostMapping("/folder")
    public AjaxResult createFolder(@Valid @RequestBody PmFileFolderDTO dto)
    {
        return success(fileService.createFolder(dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:file:folder')")
    @Log(title = "项目文件目录", businessType = BusinessType.UPDATE)
    @PutMapping("/folder/{id}")
    public AjaxResult renameFolder(@PathVariable Long id, @Valid @RequestBody PmFileFolderDTO dto)
    {
        return toAjax(fileService.renameFolder(id, dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:file:folder')")
    @Log(title = "项目文件目录", businessType = BusinessType.DELETE)
    @DeleteMapping("/folder/{id}")
    public AjaxResult deleteFolder(@PathVariable Long id)
    {
        return toAjax(fileService.deleteFolder(id));
    }

    /* ---------------- 文件对象 / 版本 ---------------- */

    @PreAuthorize("@ss.hasPermi('pm:file:list')")
    @GetMapping("/list")
    public TableDataInfo list(PmFileObject query)
    {
        return getDataTable(fileService.pageFiles(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('pm:file:query')")
    @GetMapping("/{id}/meta")
    public AjaxResult meta(@PathVariable Long id)
    {
        return success(fileService.getFileMeta(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:file:upload')")
    @Log(title = "项目文件", businessType = BusinessType.INSERT)
    @PostMapping("/upload")
    public AjaxResult upload(@RequestParam Long projectId,
                             @RequestParam(required = false) Long folderId,
                             @RequestParam(required = false) String remark,
                             @RequestParam("file") MultipartFile file)
    {
        return success(fileService.upload(projectId, folderId, remark, file));
    }

    @PreAuthorize("@ss.hasPermi('pm:file:upload')")
    @Log(title = "项目文件版本", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/version")
    public AjaxResult uploadVersion(@PathVariable Long id,
                                    @RequestParam(required = false) String remark,
                                    @RequestParam("file") MultipartFile file)
    {
        return success(fileService.uploadVersion(id, remark, file));
    }

    /**
     * 扫描结果回写（Q119/BORY-12-0335）：独立权限码 pm:file:scan，与 pm:file:upload 解耦。
     * 仅供扫描器专用账号（内部服务账号）调用；上传人即使持有上传权限也无法回写，
     * 服务层再做"回写人 ≠ 上传人"守卫并落 pm_file_access_log 审计。
     */
    @PreAuthorize("@ss.hasPermi('pm:file:scan')")
    @Log(title = "项目文件扫描", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/scan-result")
    public AjaxResult scanResult(@PathVariable Long id, @Valid @RequestBody PmFileScanResultDTO dto)
    {
        return success(fileService.updateScanResult(id, dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:file:download')")
    @GetMapping("/{id}/download")
    public void download(@PathVariable Long id, HttpServletResponse response) throws Exception
    {
        PmFileDownloadVO download = fileService.prepareDownload(id);
        response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
        FileUtils.setAttachmentResponseHeader(response, download.getFileName());
        Files.copy(download.getPath(), response.getOutputStream());
    }

    @PreAuthorize("@ss.hasPermi('pm:file:remove')")
    @Log(title = "项目文件", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(fileService.deleteFiles(ids));
    }

    /* ---------------- 授权 ---------------- */

    @PreAuthorize("@ss.hasPermi('pm:file:permission')")
    @Log(title = "项目文件授权", businessType = BusinessType.INSERT)
    @PostMapping("/permission")
    public AjaxResult grantPermission(@Valid @RequestBody PmFilePermissionDTO dto)
    {
        return AjaxResult.success("授权成功", String.valueOf(fileService.grantPermission(dto).getId()));
    }

    @PreAuthorize("@ss.hasPermi('pm:file:permission')")
    @Log(title = "项目文件授权", businessType = BusinessType.DELETE)
    @DeleteMapping("/permission/{id}")
    public AjaxResult revokePermission(@PathVariable Long id)
    {
        return toAjax(fileService.revokePermission(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:file:query')")
    @GetMapping("/permission/list")
    public AjaxResult permissionList(@RequestParam Long projectId)
    {
        return success(fileService.listPermissions(projectId));
    }

    /* ---------------- 业务关联 ---------------- */

    @PreAuthorize("@ss.hasPermi('pm:file:upload')")
    @Log(title = "项目文件关联", businessType = BusinessType.INSERT)
    @PostMapping("/{fileId}/relation")
    public AjaxResult addRelation(@PathVariable Long fileId, @Valid @RequestBody PmFileRelationDTO dto)
    {
        return AjaxResult.success("关联成功", String.valueOf(fileService.addRelation(fileId, dto).getId()));
    }

    @PreAuthorize("@ss.hasPermi('pm:file:upload')")
    @Log(title = "项目文件关联", businessType = BusinessType.DELETE)
    @DeleteMapping("/relation/{id}")
    public AjaxResult removeRelation(@PathVariable Long id)
    {
        return toAjax(fileService.removeRelation(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:file:query')")
    @GetMapping("/relation/list")
    public AjaxResult relationList(@RequestParam(required = false) Long projectId,
                                   @RequestParam(required = false) String objectType,
                                   @RequestParam(required = false) Long objectId)
    {
        return success(fileService.listRelations(projectId, objectType, objectId));
    }

    /* ---------------- 访问审计 ---------------- */

    @PreAuthorize("@ss.hasPermi('pm:file:query')")
    @GetMapping("/access-log/list")
    public TableDataInfo accessLogList(@RequestParam(required = false) Long projectId,
                                       @RequestParam(required = false) Long fileId)
    {
        return getDataTable(fileService.pageAccessLogs(startPage(), projectId, fileId));
    }
}
