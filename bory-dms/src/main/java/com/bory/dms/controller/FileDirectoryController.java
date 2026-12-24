package com.bory.dms.controller;

import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.dms.domain.dto.DirectoryCreateRequest;
import com.bory.dms.domain.dto.DirectoryMoveRequest;
import com.bory.dms.domain.dto.DirectoryStatusRequest;
import com.bory.dms.domain.dto.DirectoryUpdateRequest;
import com.bory.dms.domain.vo.FileDirectoryVO;
import com.bory.dms.service.FileDirectoryService;

/**
 * 统一文件目录树接口：查询复用 common:file:query，写操作要求 common:file:directory。
 */
@RestController
@ConditionalOnProperty(prefix = "bory.file", name = "enabled", havingValue = "true", matchIfMissing = true)
@RequestMapping("/api/common/v1/files/directories")
public class FileDirectoryController
{
    private final FileDirectoryService directoryService;

    public FileDirectoryController(FileDirectoryService directoryService)
    {
        this.directoryService = directoryService;
    }

    @PreAuthorize("@ss.hasPermi('common:file:query')")
    @GetMapping("/tree")
    public AjaxResult tree(@RequestParam(value = "includeDisabled", defaultValue = "true") boolean includeDisabled)
    {
        List<FileDirectoryVO> tree = directoryService.tree(includeDisabled);
        return AjaxResult.success(tree);
    }

    @PreAuthorize("@ss.hasPermi('common:file:query')")
    @GetMapping("/{directoryId}")
    public AjaxResult detail(@PathVariable("directoryId") Long directoryId)
    {
        return AjaxResult.success(directoryService.detail(directoryId));
    }

    @PreAuthorize("@ss.hasPermi('common:file:directory')")
    @PostMapping
    public AjaxResult create(@RequestBody DirectoryCreateRequest request)
    {
        return AjaxResult.success(directoryService.create(request));
    }

    @PreAuthorize("@ss.hasPermi('common:file:directory')")
    @PutMapping("/{directoryId}")
    public AjaxResult update(@PathVariable("directoryId") Long directoryId,
            @RequestBody DirectoryUpdateRequest request)
    {
        return AjaxResult.success(directoryService.update(directoryId, request));
    }

    @PreAuthorize("@ss.hasPermi('common:file:directory')")
    @PostMapping("/{directoryId}/move")
    public AjaxResult move(@PathVariable("directoryId") Long directoryId, @RequestBody DirectoryMoveRequest request)
    {
        directoryService.move(directoryId, request);
        return AjaxResult.success("已移动");
    }

    @PreAuthorize("@ss.hasPermi('common:file:directory')")
    @PostMapping("/{directoryId}/status")
    public AjaxResult changeStatus(@PathVariable("directoryId") Long directoryId,
            @RequestBody DirectoryStatusRequest request)
    {
        return AjaxResult.success(directoryService.changeStatus(directoryId, request));
    }

    @PreAuthorize("@ss.hasPermi('common:file:directory')")
    @DeleteMapping("/{directoryId}")
    public AjaxResult delete(@PathVariable("directoryId") Long directoryId)
    {
        directoryService.delete(directoryId);
        return AjaxResult.success("已删除");
    }
}
