package com.bory.dms.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.dms.domain.dto.FileAdminQuery;
import com.bory.dms.domain.dto.FileMoveRequest;
import com.bory.dms.domain.vo.FileAdminVO;
import com.bory.dms.domain.vo.FileOperationLogVO;
import com.bory.dms.service.FileAdminService;

/**
 * 文件管理后台接口：文件台账、详情、统计、审计日志、隔离/恢复/逻辑删除与手动清理。
 */
@RestController
@ConditionalOnProperty(prefix = "bory.file", name = "enabled", havingValue = "true", matchIfMissing = true)
@RequestMapping("/api/common/v1/files/admin")
public class FileAdminController
{
    private final FileAdminService adminService;

    public FileAdminController(FileAdminService adminService)
    {
        this.adminService = adminService;
    }

    @PreAuthorize("@ss.hasPermi('common:file:admin')")
    @GetMapping("/files")
    public TableDataInfo page(FileAdminQuery query,
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") int pageSize)
    {
        IPage<FileAdminVO> page = adminService.page(query, pageNum, pageSize);
        TableDataInfo table = new TableDataInfo(page.getRecords(), page.getTotal());
        table.setCode(200);
        table.setMsg("查询成功");
        return table;
    }

    @PreAuthorize("@ss.hasPermi('common:file:admin')")
    @GetMapping("/files/{fileId}")
    public AjaxResult detail(@PathVariable("fileId") Long fileId)
    {
        return AjaxResult.success(adminService.detail(fileId));
    }

    @PreAuthorize("@ss.hasPermi('common:file:admin')")
    @GetMapping("/upload-users")
    public AjaxResult uploadUsers(@RequestParam(value = "keyword", required = false) String keyword)
    {
        return AjaxResult.success(adminService.searchUploadUsers(keyword));
    }

    @PreAuthorize("@ss.hasPermi('common:file:admin')")
    @GetMapping("/stats")
    public AjaxResult stats()
    {
        return AjaxResult.success(adminService.stats());
    }

    @PreAuthorize("@ss.hasPermi('common:file:admin')")
    @GetMapping("/logs")
    public TableDataInfo logs(@RequestParam(value = "fileId", required = false) Long fileId,
            @RequestParam(value = "operationType", required = false) String operationType,
            @RequestParam(value = "operatorId", required = false) String operatorId,
            @RequestParam(value = "beginTime", required = false) String beginTime,
            @RequestParam(value = "endTime", required = false) String endTime,
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") int pageSize)
    {
        IPage<FileOperationLogVO> page = adminService.logs(fileId, operationType, operatorId, beginTime, endTime,
                pageNum, pageSize);
        TableDataInfo table = new TableDataInfo(page.getRecords(), page.getTotal());
        table.setCode(200);
        table.setMsg("查询成功");
        return table;
    }

    @PreAuthorize("@ss.hasPermi('common:file:admin')")
    @PostMapping("/files/{fileId}/quarantine")
    public AjaxResult quarantine(@PathVariable("fileId") Long fileId)
    {
        adminService.quarantine(fileId);
        return AjaxResult.success("已隔离");
    }

    @PreAuthorize("@ss.hasPermi('common:file:restore')")
    @PostMapping("/files/{fileId}/restore")
    public AjaxResult restore(@PathVariable("fileId") Long fileId)
    {
        adminService.restore(fileId);
        return AjaxResult.success("已恢复");
    }

    @PreAuthorize("@ss.hasPermi('common:file:admin')")
    @PostMapping("/files/{fileId}/move")
    public AjaxResult moveFile(@PathVariable("fileId") Long fileId, @RequestBody FileMoveRequest request)
    {
        adminService.moveFile(fileId, request);
        return AjaxResult.success("已移动");
    }

    @PreAuthorize("@ss.hasPermi('common:file:admin')")
    @DeleteMapping("/files/{fileId}")
    public AjaxResult logicalDelete(@PathVariable("fileId") Long fileId)
    {
        adminService.logicalDelete(fileId);
        return AjaxResult.success("已删除");
    }

    @PreAuthorize("@ss.hasPermi('common:file:cleanup')")
    @PostMapping("/cleanup")
    public AjaxResult cleanup()
    {
        return AjaxResult.success("清理完成", adminService.triggerCleanup());
    }
}
