package com.bory.dms.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;

import com.bory.dms.service.DmsService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 版本链接口契约：换版沿用绑定权限、列表沿用查询权限、历史版下载沿用下载权限，不新增未登记的权限点。
 */
class FileVersionEndpointContractTest
{
    @Test
    void replaceVersionUsesBindPermissionOnVersionsPost() throws Exception
    {
        Method method = DmsController.class.getDeclaredMethod("replaceVersion", Long.class, String.class,
                String.class);
        PostMapping post = method.getAnnotation(PostMapping.class);

        assertNotNull(post, "换版接口缺少 POST 映射");
        assertEquals("/{fileId}/versions", post.value()[0]);
        assertPermi(method, "common:file:bind");
    }

    @Test
    void listVersionsUsesQueryPermissionOnVersionsGet() throws Exception
    {
        Method method = DmsController.class.getDeclaredMethod("listVersions", Long.class);
        GetMapping get = method.getAnnotation(GetMapping.class);

        assertNotNull(get, "版本列表接口缺少 GET 映射");
        assertEquals("/{fileId}/versions", get.value()[0]);
        assertPermi(method, "common:file:query");
    }

    @Test
    void downloadVersionUsesDownloadPermission() throws Exception
    {
        Method method = DmsController.class.getDeclaredMethod("downloadVersion", Long.class, Integer.class,
                HttpServletRequest.class, HttpServletResponse.class);
        GetMapping get = method.getAnnotation(GetMapping.class);

        assertNotNull(get, "历史版下载接口缺少 GET 映射");
        assertEquals("/{fileId}/versions/{versionNo}/content", get.value()[0]);
        assertPermi(method, "common:file:download");
    }

    @Test
    void facadeExposesVersionWriteAndRead()
    {
        assertFacadeMethod("replaceVersion", 3);
        assertFacadeMethod("listVersions", 1);
    }

    private void assertFacadeMethod(String name, int parameterCount)
    {
        boolean declared = Arrays.stream(DmsService.class.getDeclaredMethods())
                .anyMatch(m -> m.getName().equals(name) && m.getParameterCount() == parameterCount);
        assertTrue(declared, "DmsService 门面缺少 " + name + "/" + parameterCount);
    }

    private void assertPermi(Method method, String permission)
    {
        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
        assertNotNull(preAuthorize, method.getName() + " 缺少权限注解");
        assertEquals("@ss.hasPermi('" + permission + "')", preAuthorize.value());
    }
}
