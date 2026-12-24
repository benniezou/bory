package com.bory.dms.controller;

import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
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
import org.springframework.web.multipart.MultipartFile;
import com.bory.common.core.domain.AjaxResult;
import com.bory.dms.domain.dto.ChunkInitRequest;
import com.bory.dms.domain.dto.FileBindCommand;
import com.bory.dms.domain.dto.FileBusinessQuery;
import com.bory.dms.domain.dto.FileInfoBatchRequest;
import com.bory.dms.domain.dto.FileUnbindCommand;
import com.bory.dms.domain.dto.FileUploadCommand;
import com.bory.dms.domain.vo.FileAttachmentVO;
import com.bory.dms.domain.vo.FileRelationsVO;
import com.bory.dms.service.DmsService;
import com.bory.dms.service.FileBusinessConfigService;
import com.bory.dms.service.FileChunkUploadService;
import com.bory.dms.service.FileContentService;

/**
 * 统一文件接口：上传、查询、绑定/解绑、下载/预览、业务配置与分片上传。
 */
@RestController
@ConditionalOnProperty(prefix = "bory.file", name = "enabled", havingValue = "true", matchIfMissing = true)
@RequestMapping("/api/common/v1/files")
public class DmsController
{
    private final DmsService dmsService;

    private final FileChunkUploadService chunkUploadService;

    private final FileContentService contentService;

    private final FileBusinessConfigService businessConfigService;

    public DmsController(DmsService dmsService, FileChunkUploadService chunkUploadService,
            FileContentService contentService, FileBusinessConfigService businessConfigService)
    {
        this.dmsService = dmsService;
        this.chunkUploadService = chunkUploadService;
        this.contentService = contentService;
        this.businessConfigService = businessConfigService;
    }

    @PreAuthorize("@ss.hasPermi('common:file:upload')")
    @PostMapping("/upload")
    public AjaxResult upload(@RequestParam("file") MultipartFile file,
            @RequestParam(value = "uploadPurpose", required = false) String uploadPurpose,
            @RequestParam(value = "businessType", required = false) String businessType,
            @RequestParam(value = "attachmentType", required = false) String attachmentType,
            @RequestParam(value = "directoryId", required = false) Long directoryId)
    {
        FileUploadCommand command = new FileUploadCommand();
        command.setFile(file);
        command.setUploadPurpose(uploadPurpose);
        command.setBusinessType(businessType);
        command.setAttachmentType(attachmentType);
        command.setDirectoryId(directoryId);
        return AjaxResult.success("上传成功", dmsService.upload(command));
    }

    @PreAuthorize("@ss.hasPermi('common:file:upload')")
    @PostMapping("/batch-upload")
    public AjaxResult batchUpload(@RequestParam("files") MultipartFile[] files,
            @RequestParam(value = "uploadPurpose", required = false) String uploadPurpose,
            @RequestParam(value = "businessType", required = false) String businessType,
            @RequestParam(value = "attachmentType", required = false) String attachmentType,
            @RequestParam(value = "directoryId", required = false) Long directoryId)
    {
        List<MultipartFile> fileList = files == null ? List.of() : List.of(files);
        return AjaxResult.success("批量上传完成",
                dmsService.batchUpload(fileList, uploadPurpose, businessType, attachmentType, directoryId));
    }

    @PreAuthorize("@ss.hasPermi('common:file:query')")
    @GetMapping("/{fileId}")
    public AjaxResult getFileInfo(@PathVariable("fileId") Long fileId)
    {
        return AjaxResult.success(dmsService.getFileInfo(fileId));
    }

    @PreAuthorize("@ss.hasPermi('common:file:query')")
    @PostMapping("/batch-info")
    public AjaxResult batchInfo(@RequestBody FileInfoBatchRequest request)
    {
        return AjaxResult.success(dmsService.getBatchInfo(request == null ? null : request.getFileIds()));
    }

    @PreAuthorize("@ss.hasPermi('common:file:bind')")
    @PostMapping("/bind")
    public AjaxResult bind(@RequestBody FileBindCommand command)
    {
        return AjaxResult.success("绑定成功", dmsService.bind(command));
    }

    @PreAuthorize("@ss.hasPermi('common:file:bind')")
    @PostMapping("/batch-bind")
    public AjaxResult batchBind(@RequestBody FileBindCommand command)
    {
        return AjaxResult.success("绑定成功", dmsService.bind(command));
    }

    @PreAuthorize("@ss.hasPermi('common:file:unbind')")
    @PostMapping("/unbind")
    public AjaxResult unbind(@RequestBody FileUnbindCommand command)
    {
        dmsService.unbind(command);
        return AjaxResult.success("解绑成功");
    }

    @PreAuthorize("@ss.hasPermi('common:file:bind')")
    @PostMapping("/{fileId}/versions")
    public AjaxResult replaceVersion(@PathVariable("fileId") Long fileId,
            @RequestParam("incomingFileId") String incomingFileId,
            @RequestParam(value = "changeRemark", required = false) String changeRemark)
    {
        return AjaxResult.success("换版成功", dmsService.replaceVersion(String.valueOf(fileId), incomingFileId,
                changeRemark));
    }

    @PreAuthorize("@ss.hasPermi('common:file:query')")
    @GetMapping("/{fileId}/versions")
    public AjaxResult listVersions(@PathVariable("fileId") Long fileId)
    {
        return AjaxResult.success(dmsService.listVersions(String.valueOf(fileId)));
    }

    @PreAuthorize("@ss.hasPermi('common:file:query')")
    @GetMapping("/relations")
    public AjaxResult relations(@RequestParam("businessType") String businessType,
            @RequestParam("businessId") String businessId,
            @RequestParam(value = "attachmentType", required = false) String attachmentType,
            @RequestParam(value = "includePreview", required = false) Boolean includePreview)
    {
        FileBusinessQuery query = new FileBusinessQuery();
        query.setBusinessType(businessType);
        query.setBusinessId(businessId);
        query.setAttachmentType(attachmentType);
        query.setIncludePreview(includePreview);
        List<FileAttachmentVO> attachments = dmsService.listByBusiness(query);
        FileRelationsVO vo = new FileRelationsVO();
        vo.setBusinessType(businessType);
        vo.setBusinessId(businessId);
        vo.setAttachments(attachments);
        return AjaxResult.success(vo);
    }

    @PreAuthorize("@ss.hasPermi('common:file:download')")
    @GetMapping("/{fileId}/download")
    public void download(@PathVariable("fileId") Long fileId, HttpServletRequest request,
            HttpServletResponse response)
    {
        contentService.download(fileId, request, response);
    }

    @PreAuthorize("@ss.hasPermi('common:file:preview')")
    @GetMapping("/{fileId}/preview")
    public void preview(@PathVariable("fileId") Long fileId, HttpServletRequest request,
            HttpServletResponse response)
    {
        contentService.preview(fileId, request, response);
    }

    @PreAuthorize("@ss.hasPermi('common:file:download')")
    @GetMapping("/{fileId}/versions/{versionNo}/content")
    public void downloadVersion(@PathVariable("fileId") Long fileId, @PathVariable("versionNo") Integer versionNo,
            HttpServletRequest request, HttpServletResponse response)
    {
        contentService.downloadVersion(fileId, versionNo, request, response);
    }

    @PreAuthorize("@ss.hasPermi('common:file:query')")
    @GetMapping("/business-types")
    public AjaxResult businessTypes()
    {
        return AjaxResult.success(businessConfigService.listBusinessTypes());
    }

    @PreAuthorize("@ss.hasPermi('common:file:query')")
    @GetMapping("/attachment-types")
    public AjaxResult attachmentTypes(@RequestParam("businessType") String businessType)
    {
        return AjaxResult.success(businessConfigService.listAttachmentTypes(businessType));
    }

    @PreAuthorize("@ss.hasPermi('common:file:upload')")
    @PostMapping("/upload/init")
    public AjaxResult initChunkUpload(@RequestBody ChunkInitRequest request)
    {
        return AjaxResult.success("初始化成功", chunkUploadService.init(request));
    }

    @PreAuthorize("@ss.hasPermi('common:file:upload')")
    @PostMapping("/upload/{sessionId}/chunk")
    public AjaxResult uploadChunk(@PathVariable("sessionId") Long sessionId,
            @RequestParam("chunkIndex") Integer chunkIndex, @RequestParam("chunk") MultipartFile chunk)
    {
        return AjaxResult.success("分片上传成功", chunkUploadService.uploadChunk(sessionId, chunkIndex, chunk));
    }

    @PreAuthorize("@ss.hasPermi('common:file:upload')")
    @GetMapping("/upload/{sessionId}/status")
    public AjaxResult chunkStatus(@PathVariable("sessionId") Long sessionId)
    {
        return AjaxResult.success(chunkUploadService.status(sessionId));
    }

    @PreAuthorize("@ss.hasPermi('common:file:upload')")
    @PostMapping("/upload/{sessionId}/complete")
    public AjaxResult completeChunkUpload(@PathVariable("sessionId") Long sessionId)
    {
        return AjaxResult.success("上传成功", chunkUploadService.complete(sessionId));
    }

    @PreAuthorize("@ss.hasPermi('common:file:upload')")
    @DeleteMapping("/upload/{sessionId}")
    public AjaxResult cancelChunkUpload(@PathVariable("sessionId") Long sessionId)
    {
        chunkUploadService.cancel(sessionId);
        return AjaxResult.success("已取消上传");
    }
}
