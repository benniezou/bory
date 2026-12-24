package com.bory.web.controller.common.file;

import java.util.ArrayList;
import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import com.bory.common.config.BoryConfig;
import com.bory.common.constant.Constants;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.exception.ServiceException;
import com.bory.common.exception.base.BaseException;
import com.bory.common.exception.file.FileUploadException;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.file.FileUploadUtils;
import com.bory.common.utils.file.FileUtils;
import com.bory.framework.config.ServerConfig;
import com.bory.system.domain.UploadFile;
import com.bory.system.service.IUploadFileService;

/**
 * 通用请求处理
 * <p>
 * BORY-12-0066 越权收敛：上传文件在本控制器登记归属（file_id/owner/业务类型），
 * 资源下载端点不再按客户端传入的服务端路径直取文件，改为登记授权——
 * 仅管理员或文件归属人可经通用端点下载；下载端点补充服务端目录规范化包含校验。
 * </p>
 *
 * @author bory
 */
@RestController
@RequestMapping("/common")
public class CommonController
{
    private static final Logger log = LoggerFactory.getLogger(CommonController.class);

    @Autowired
    private ServerConfig serverConfig;

    @Autowired
    private IUploadFileService uploadFileService;

    private static final String FILE_DELIMITER = ",";

    /**
     * 通用下载请求（导出临时文件目录）
     *
     * @param fileName 文件名称
     * @param delete 是否删除
     */
    @GetMapping("/download")
    public void fileDownload(String fileName, Boolean delete, HttpServletResponse response, HttpServletRequest request)
    {
        try
        {
            if (!FileUtils.checkAllowDownload(fileName))
            {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                log.warn("用户[{}]请求下载文件名({})非法，不允许下载。", SecurityUtils.getUsername(), fileName);
                return;
            }
            String filePath = BoryConfig.getDownloadPath() + fileName;
            // 移除路径直取：规范化解析后必须仍位于服务端下载目录内（拒绝 ..、绝对路径拼接、符号链接逃逸）
            if (!FileUtils.isPathWithinDirectory(BoryConfig.getDownloadPath(), filePath))
            {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                log.warn("用户[{}]请求下载非法路径[{}]，已拒绝", SecurityUtils.getUsername(), fileName);
                return;
            }
            // 下载后删除属于共享目录写操作：仅管理员允许，避免任意登录用户删他人导出文件
            boolean deleteAfterDownload = Boolean.TRUE.equals(delete);
            if (deleteAfterDownload && !SecurityUtils.isAdmin())
            {
                log.warn("用户[{}]请求下载[{}]后删除文件，非管理员操作已忽略", SecurityUtils.getUsername(), fileName);
                deleteAfterDownload = false;
            }
            String realFileName = System.currentTimeMillis() + fileName.substring(fileName.indexOf("_") + 1);
            // 仅取文件名部分作为下载名，避免客户端借路径分隔符注入 Content-Disposition
            realFileName = FileUtils.getName(realFileName);

            response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
            FileUtils.setAttachmentResponseHeader(response, realFileName);
            FileUtils.writeBytes(filePath, response.getOutputStream());
            if (deleteAfterDownload)
            {
                FileUtils.deleteFile(filePath);
            }
        }
        catch (Exception e)
        {
            log.error("下载文件失败", e);
        }
    }

    /**
     * 通用上传请求（单个）
     *
     * @param bizType 业务类型（可选，缺省 common），用于下载授权与后续业务接入
     */
    @PostMapping("/upload")
    public AjaxResult uploadFile(MultipartFile file,
            @RequestParam(value = "bizType", required = false) String bizType) throws Exception
    {
        try
        {
            // 上传文件路径
            String filePath = BoryConfig.getUploadPath();
            // 上传并返回新文件名称
            String fileName = FileUploadUtils.upload(filePath, file);
            // 登记归属：file_id/owner/业务类型，下载端点据此授权
            UploadFile registered = uploadFileService.register(fileName, file.getOriginalFilename(), bizType);
            String url = serverConfig.getUrl() + fileName;
            AjaxResult ajax = AjaxResult.success();
            ajax.put("url", url);
            ajax.put("fileName", fileName);
            ajax.put("newFileName", FileUtils.getName(fileName));
            ajax.put("originalFilename", file.getOriginalFilename());
            ajax.put("fileId", String.valueOf(registered.getFileId()));
            return ajax;
        }
        catch (Exception e)
        {
            return AjaxResult.error(uploadErrorMessage(e, file.getOriginalFilename()));
        }
    }

    /**
     * 通用上传请求（多个）
     *
     * @param bizType 业务类型（可选，缺省 common），用于下载授权与后续业务接入
     */
    @PostMapping("/uploads")
    public AjaxResult uploadFiles(List<MultipartFile> files,
            @RequestParam(value = "bizType", required = false) String bizType) throws Exception
    {
        String currentOriginalFilename = null;
        try
        {
            // 上传文件路径
            String filePath = BoryConfig.getUploadPath();
            List<String> urls = new ArrayList<String>();
            List<String> fileNames = new ArrayList<String>();
            List<String> newFileNames = new ArrayList<String>();
            List<String> originalFilenames = new ArrayList<String>();
            List<String> fileIds = new ArrayList<String>();
            for (MultipartFile file : files)
            {
                currentOriginalFilename = file.getOriginalFilename();
                // 上传并返回新文件名称
                String fileName = FileUploadUtils.upload(filePath, file);
                // 逐个登记归属（BORY-12-0066）
                UploadFile registered = uploadFileService.register(fileName, file.getOriginalFilename(), bizType);
                String url = serverConfig.getUrl() + fileName;
                urls.add(url);
                fileNames.add(fileName);
                newFileNames.add(FileUtils.getName(fileName));
                originalFilenames.add(file.getOriginalFilename());
                fileIds.add(String.valueOf(registered.getFileId()));
            }
            AjaxResult ajax = AjaxResult.success();
            ajax.put("urls", StringUtils.join(urls, FILE_DELIMITER));
            ajax.put("fileNames", StringUtils.join(fileNames, FILE_DELIMITER));
            ajax.put("newFileNames", StringUtils.join(newFileNames, FILE_DELIMITER));
            ajax.put("originalFilenames", StringUtils.join(originalFilenames, FILE_DELIMITER));
            ajax.put("fileIds", StringUtils.join(fileIds, FILE_DELIMITER));
            return ajax;
        }
        catch (Exception e)
        {
            return AjaxResult.error(uploadErrorMessage(e, currentOriginalFilename));
        }
    }

    private String uploadErrorMessage(Exception e, String originalFilename)
    {
        for (Throwable current = e; current != null; current = current.getCause())
        {
            if (current instanceof ServiceException || current instanceof BaseException
                    || current instanceof FileUploadException)
            {
                String message = current.getMessage();
                if (StringUtils.isNotEmpty(message))
                {
                    return message;
                }
            }
        }
        log.error("文件上传失败：originalFilename={}", originalFilename, e);
        return "文件上传失败，请稍后重试";
    }

    /**
     * 本地资源通用下载
     * <p>
     * 收敛前：任意认证用户可按服务端路径（/profile/**）直取上传目录任意文件（横向越权）。
     * 收敛后：路径必须规范且位于资源目录内，并经 sys_upload_file 登记授权——
     * 仅归属人或管理员可下载；未登记文件（含存量数据、非通用上传写入的文件）一律拒绝。
     * </p>
     */
    @GetMapping("/download/resource")
    public void resourceDownload(String resource, HttpServletRequest request, HttpServletResponse response)
            throws Exception
    {
        try
        {
            if (!FileUtils.checkAllowDownload(resource))
            {
                rejectDownload(response, resource, "资源文件后缀或名称非法");
                return;
            }
            String normalized = normalizeResourcePath(resource);
            if (normalized == null)
            {
                rejectDownload(response, resource, "资源路径格式非法");
                return;
            }
            // 本地资源路径
            String localPath = BoryConfig.getProfile();
            String downloadPath = localPath + FileUtils.stripPrefix(normalized);
            // 规范化包含校验：拒绝 ..、符号链接等解析后越出服务端资源目录的取径
            if (!FileUtils.isPathWithinDirectory(localPath, downloadPath))
            {
                rejectDownload(response, resource, "资源路径越出服务端目录");
                return;
            }
            // 登记授权：移除“按路径直取”，按 file 登记归属校验（owner/管理员）
            UploadFile registered = uploadFileService.getByResourcePath(normalized);
            if (!uploadFileService.allowsDownload(registered))
            {
                rejectDownload(response, resource, registered == null ? "文件未登记或不属于当前用户" : "无权下载他人文件");
                return;
            }
            // 下载名称
            String downloadName = FileUtils.getName(downloadPath);
            response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
            FileUtils.setAttachmentResponseHeader(response, downloadName);
            FileUtils.writeBytes(downloadPath, response.getOutputStream());
        }
        catch (Exception e)
        {
            log.error("下载文件失败", e);
        }
    }

    /**
     * 归一化资源路径：反斜杠转斜杠、压缩重复斜杠；必须严格以资源前缀（/profile）段起始。
     *
     * @param resource 客户端传入的资源路径
     * @return 规范化路径，非法返回 null
     */
    private String normalizeResourcePath(String resource)
    {
        if (StringUtils.isEmpty(resource))
        {
            return null;
        }
        String path = resource.replace('\\', '/').replaceAll("/+", "/");
        // 必须整体以资源前缀起始（stripPrefix 的 substringAfter 允许 "x/profile/a" 这类中段前缀，收紧为前缀匹配）
        if (!path.startsWith(Constants.RESOURCE_PREFIX + "/"))
        {
            return null;
        }
        return path;
    }

    private void rejectDownload(HttpServletResponse response, String resource, String reason)
    {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        log.warn("用户[{}]请求下载资源[{}]被拒绝：{}", SecurityUtils.getUsername(), resource, reason);
    }
}
