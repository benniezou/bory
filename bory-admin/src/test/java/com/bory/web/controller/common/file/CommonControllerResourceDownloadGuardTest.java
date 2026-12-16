package com.bory.web.controller.common.file;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.bory.common.config.BoryConfig;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.utils.SecurityUtils;
import com.bory.framework.config.ServerConfig;
import com.bory.system.domain.SysUploadFile;
import com.bory.system.service.ISysUploadFileService;

/**
 * BORY-12-0066 通用上传/下载端点越权守卫单测。
 * <p>
 * 判定口径（前提句）：任意低权限账号不得再按服务端路径下载上传目录任意文件。
 * 覆盖：归属人放行、他人登记文件拒绝、未登记文件（路径直取）拒绝、管理员应急放行、
 * 中段前缀绕过拒绝、符号链接逃逸拒绝、上传登记与非法路径拒绝。
 * </p>
 */
class CommonControllerResourceDownloadGuardTest
{
    private Path root;
    private String originalProfile;
    private CommonController controller;
    private final Map<String, SysUploadFile> registry = new HashMap<>();
    private final AtomicLong fileIdSeq = new AtomicLong(1000L);

    @BeforeEach
    void setUp() throws Exception
    {
        originalProfile = BoryConfig.getProfile();
        root = Files.createTempDirectory("bory-resource-guard");
        new BoryConfig().setProfile(root.toString());
        controller = new CommonController();

        // 模拟登记服务：授权口径与 SysUploadFileServiceImpl 一致（管理员放行/未登记拒绝/归属人放行）
        ISysUploadFileService service = mock(ISysUploadFileService.class);
        when(service.register(any(), any(), any())).thenAnswer(inv ->
        {
            SysUploadFile f = new SysUploadFile();
            f.setFileId(fileIdSeq.incrementAndGet());
            f.setResourcePath(inv.getArgument(0));
            f.setOriginalName(inv.getArgument(1));
            f.setBusinessType(inv.getArgument(2) == null ? "common" : inv.getArgument(2));
            f.setOwnerUserId(SecurityUtils.getUserId());
            registry.put(f.getResourcePath(), f);
            return f;
        });
        when(service.getByResourcePath(any())).thenAnswer(inv -> registry.get((String) inv.getArgument(0)));
        when(service.allowsDownload(any())).thenAnswer(inv ->
        {
            SysUploadFile f = inv.getArgument(0);
            if (SecurityUtils.isAdmin())
            {
                return true;
            }
            return f != null && f.getOwnerUserId() != null && f.getOwnerUserId().equals(SecurityUtils.getUserId());
        });
        inject("uploadFileService", service);
        ServerConfig serverConfig = mock(ServerConfig.class);
        when(serverConfig.getUrl()).thenReturn("http://test.local");
        inject("serverConfig", serverConfig);
    }

    @AfterEach
    void tearDown() throws Exception
    {
        SecurityContextHolder.clearContext();
        new BoryConfig().setProfile(originalProfile);
        try (Stream<Path> walk = Files.walk(root))
        {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        }
    }

    private void inject(String field, Object value) throws Exception
    {
        Field f = CommonController.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(controller, value);
    }

    @Test
    void ownerCanDownloadRegisteredFile() throws Exception
    {
        String path = uploadAs(101L, "report.xlsx");
        loginAs(101L);
        MockHttpServletResponse response = new MockHttpServletResponse();
        controller.resourceDownload(path, new MockHttpServletRequest(), response);
        assertEquals(200, response.getStatus());
        assertTrue(response.getContentAsByteArray().length > 0, "归属人应能下载自己登记的上传文件");
    }

    @Test
    void otherUserCannotDownloadRegisteredFile() throws Exception
    {
        String path = uploadAs(101L, "report.xlsx");
        loginAs(102L);
        MockHttpServletResponse response = new MockHttpServletResponse();
        controller.resourceDownload(path, new MockHttpServletRequest(), response);
        assertEquals(403, response.getStatus(), "横向越权：他人登记文件必须按登记归属拒绝");
        assertEquals(0, response.getContentAsByteArray().length);
    }

    @Test
    void unregisteredPathCannotBeFetchedDirectly() throws Exception
    {
        // 未经 /common/upload 登记的文件（存量数据或绕过上传写入）不允许按路径直取
        Path dir = Path.of(BoryConfig.getUploadPath());
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("legacy.pdf"), "secret-bytes");
        loginAs(102L);
        MockHttpServletResponse response = new MockHttpServletResponse();
        controller.resourceDownload("/profile/upload/legacy.pdf", new MockHttpServletRequest(), response);
        assertEquals(403, response.getStatus(), "未登记文件禁止路径直取（BORY-12-0066 核心断言）");
        assertEquals(0, response.getContentAsByteArray().length);
    }

    @Test
    void adminCanDownloadUnregisteredFile() throws Exception
    {
        Path dir = Path.of(BoryConfig.getUploadPath());
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("legacy2.pdf"), "ops-audit");
        loginAs(com.bory.common.constant.Constants.ADMIN_USER_ID);
        MockHttpServletResponse response = new MockHttpServletResponse();
        controller.resourceDownload("/profile/upload/legacy2.pdf", new MockHttpServletRequest(), response);
        assertEquals(200, response.getStatus(), "管理员保留应急兜底通道");
        assertTrue(response.getContentAsByteArray().length > 0);
    }

    @Test
    void midStringPrefixCannotBypassNormalization() throws Exception
    {
        String path = uploadAs(101L, "a.png");
        loginAs(101L);
        // "x" + "/profile/upload/..."：旧 stripPrefix(substringAfter) 会剥出合法尾段，收紧为前缀起始校验
        MockHttpServletResponse response = new MockHttpServletResponse();
        controller.resourceDownload("evil" + path, new MockHttpServletRequest(), response);
        assertEquals(403, response.getStatus(), "中段 /profile 拼接必须拒绝");
    }

    @Test
    void traversalAndDotlessEscapeRejected() throws Exception
    {
        loginAs(101L);
        MockHttpServletResponse r1 = new MockHttpServletResponse();
        controller.resourceDownload("/profile/upload/../../import/leak.txt", new MockHttpServletRequest(), r1);
        assertEquals(403, r1.getStatus(), "目录上跳必须拒绝");

        MockHttpServletResponse r2 = new MockHttpServletResponse();
        controller.resourceDownload("/etc/passwd.txt", new MockHttpServletRequest(), r2);
        assertEquals(403, r2.getStatus(), "资源前缀之外的服务端路径必须拒绝");
    }

    @Test
    void symlinkEscapeInsideUploadDirRejected() throws Exception
    {
        Path uploadDir = Path.of(BoryConfig.getUploadPath());
        Files.createDirectories(uploadDir);
        // 链接目标必须位于 profile 之外（root 本身即 profile 根）
        Path external = Files.createTempDirectory("bory-external-target");
        Path outside = Files.createFile(external.resolve("crown.png"));
        Files.writeString(outside, "top-secret");
        try
        {
            Path link = uploadDir.resolve("mine.png");
            Files.createSymbolicLink(link, outside);
        }
        catch (UnsupportedOperationException | java.io.IOException e)
        {
            org.junit.jupiter.api.Assumptions.assumeTrue(false, "文件系统不支持符号链接");
        }
        finally
        {
            external.toFile().delete();
        }
        // 已登记且归属本人：仍必须被规范化包含校验拦截（解析后越出 profile）
        loginAs(101L);
        SysUploadFile f = new SysUploadFile();
        f.setFileId(1L);
        f.setResourcePath("/profile/upload/mine.png");
        f.setOwnerUserId(101L);
        registry.put("/profile/upload/mine.png", f);

        MockHttpServletResponse response = new MockHttpServletResponse();
        controller.resourceDownload("/profile/upload/mine.png", new MockHttpServletRequest(), response);
        assertEquals(403, response.getStatus(), "符号链接解析后越出资源目录必须拒绝");
        assertEquals(0, response.getContentAsByteArray().length);
    }

    @Test
    void uploadRegistersOwnershipAndReturnsFileId() throws Exception
    {
        loginAs(101L);
        AjaxResult result = controller.uploadFile(new MockMultipartFile("file", "单据.pdf",
                "application/pdf", "data".getBytes()), "finance");
        assertEquals(200, result.get(AjaxResult.CODE_TAG));
        String fileName = (String) result.get("fileName");
        assertTrue(registry.containsKey(fileName), "上传必须登记 file_id/owner/业务类型");
        assertEquals(101L, registry.get(fileName).getOwnerUserId());
        assertEquals("finance", registry.get(fileName).getBusinessType());
        assertTrue(result.get("fileId").toString().startsWith("100"), "响应应携带登记 file_id");
    }

    @Test
    void fileDownloadRejectsIllegalNameAndEscapes() throws Exception
    {
        loginAs(101L);
        MockHttpServletResponse badExt = new MockHttpServletResponse();
        controller.fileDownload("export_x.exe", null, badExt, new MockHttpServletRequest());
        assertEquals(400, badExt.getStatus(), "非白名单后缀必须显式拒绝而不是空 200");

        MockHttpServletResponse traversal = new MockHttpServletResponse();
        controller.fileDownload("../secret_x.txt", null, traversal, new MockHttpServletRequest());
        assertEquals(400, traversal.getStatus(), "含 .. 的路径必须显式拒绝而不是空 200");
        assertEquals(0, traversal.getContentAsByteArray().length);

        // 符号链接解析后越出下载目录：规范化包含校验兜底
        Path downloadDir = Path.of(BoryConfig.getDownloadPath());
        Files.createDirectories(downloadDir);
        Path crown = Files.createFile(root.resolve("other_user_export.xlsx"));
        Files.writeString(crown, "someone-else-export");
        try
        {
            Files.createSymbolicLink(downloadDir.resolve("9_uuid_export_x.xlsx"), crown);
        }
        catch (UnsupportedOperationException | java.io.IOException e)
        {
            org.junit.jupiter.api.Assumptions.assumeTrue(false, "文件系统不支持符号链接");
        }
        MockHttpServletResponse escaped = new MockHttpServletResponse();
        controller.fileDownload("9_uuid_export_x.xlsx", null, escaped, new MockHttpServletRequest());
        assertEquals(403, escaped.getStatus(), "下载目录内符号链接逃逸必须拒绝");
        assertEquals(0, escaped.getContentAsByteArray().length);
    }

    /** 以指定用户经 /common/upload 上传，返回登记的资源路径 */
    private String uploadAs(long userId, String originalName) throws Exception
    {
        loginAs(userId);
        AjaxResult result = controller.uploadFile(new MockMultipartFile("file", originalName,
                "application/octet-stream", "payload".getBytes()), null);
        return (String) result.get("fileName");
    }

    private void loginAs(long userId)
    {
        SysUser user = new SysUser();
        user.setUserId(userId);
        user.setUserName("user" + userId);
        LoginUser loginUser = new LoginUser(userId, 100L, user, Collections.emptySet());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));
    }
}
