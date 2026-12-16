package com.bory.web.controller.common.file;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Comparator;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.bory.common.config.BoryConfig;
import com.bory.common.constant.Constants;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;

/**
 * /common/download 下载后删除的权限守卫：非管理员不得删除共享导出文件。
 */
class CommonControllerDownloadGuardTest
{
    private static final String FILE_NAME = "export_20261210.xlsx";

    private Path root;
    private String originalProfile;
    private CommonController controller;

    @BeforeEach
    void setUp() throws Exception
    {
        originalProfile = BoryConfig.getProfile();
        root = Files.createTempDirectory("bory-download-guard");
        new BoryConfig().setProfile(root.toString());
        controller = new CommonController();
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

    @Test
    void nonAdminCannotDeleteAfterDownload() throws Exception
    {
        Path file = seedFile();
        loginAs(2L);
        controller.fileDownload(FILE_NAME, Boolean.TRUE, new MockHttpServletResponse(), new MockHttpServletRequest());
        assertTrue(Files.exists(file), "非管理员携带 delete=true 只允许下载，不得删除文件");
    }

    @Test
    void adminCanDeleteAfterDownload() throws Exception
    {
        Path file = seedFile();
        loginAs(Constants.ADMIN_USER_ID);
        controller.fileDownload(FILE_NAME, Boolean.TRUE, new MockHttpServletResponse(), new MockHttpServletRequest());
        assertFalse(Files.exists(file), "管理员携带 delete=true 应删除文件");
    }

    @Test
    void missingDeleteParamKeepsFile() throws Exception
    {
        Path file = seedFile();
        loginAs(2L);
        controller.fileDownload(FILE_NAME, null, new MockHttpServletResponse(), new MockHttpServletRequest());
        assertTrue(Files.exists(file), "未传 delete 不应触发删除，也不应因拆箱 NPE 中断");
    }

    private Path seedFile() throws Exception
    {
        Path dir = Path.of(BoryConfig.getDownloadPath());
        Files.createDirectories(dir);
        Path file = dir.resolve(FILE_NAME);
        Files.writeString(file, "probe");
        return file;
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
