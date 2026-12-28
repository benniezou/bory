package com.bory.dms.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.bory.dms.config.FileProperties;
import com.bory.dms.domain.entity.SysFile;
import com.bory.dms.domain.vo.FileAdminDetailVO;
import com.bory.dms.domain.vo.FileUploadUserVO;
import com.bory.dms.mapper.SysFileBlobMapper;
import com.bory.dms.mapper.SysFileDirectoryMapper;
import com.bory.dms.mapper.SysFileMapper;
import com.bory.dms.mapper.SysFileOperationLogMapper;
import com.bory.dms.mapper.SysFileRelationMapper;

class FileAdminServiceUploadUserTest
{
    private SysFileMapper fileMapper;

    private SysFileBlobMapper blobMapper;

    private SysFileRelationMapper relationMapper;

    private SysFileOperationLogMapper logMapper;

    private FileAdminService service;

    @BeforeEach
    void setUp()
    {
        FileProperties properties = new FileProperties();
        properties.setCompanyId(1L);
        fileMapper = mock(SysFileMapper.class);
        blobMapper = mock(SysFileBlobMapper.class);
        relationMapper = mock(SysFileRelationMapper.class);
        logMapper = mock(SysFileOperationLogMapper.class);
        service = new FileAdminService(properties, null, fileMapper, blobMapper, relationMapper, logMapper, null, null,
                null, mock(SysFileDirectoryMapper.class), null);
    }

    @Test
    void searchUploadUsersTrimsKeywordAndDelegatesWithLimit()
    {
        FileUploadUserVO user = uploadUser(9L, "张三", "E001");
        when(fileMapper.selectUploadUserOptions("张三", 20)).thenReturn(List.of(user));

        List<FileUploadUserVO> result = service.searchUploadUsers("  张三  ");

        assertEquals(1, result.size());
        assertEquals("张三", result.get(0).getCnName());
        assertEquals("E001", result.get(0).getJobCode());
        verify(fileMapper).selectUploadUserOptions("张三", 20);
    }

    @Test
    void searchUploadUsersTreatsBlankKeywordAsNull()
    {
        when(fileMapper.selectUploadUserOptions(null, 20)).thenReturn(List.of());

        service.searchUploadUsers("   ");

        verify(fileMapper).selectUploadUserOptions(null, 20);
    }

    @Test
    void detailEnrichesUploaderNameAndJobCode()
    {
        SysFile file = new SysFile();
        file.setId(100L);
        file.setCompanyId(1L);
        file.setBlobId(200L);
        file.setFileStatus("ACTIVE");
        file.setUploadUserId(9L);
        when(fileMapper.selectByIdAndCompany(100L, 1L)).thenReturn(file);
        when(fileMapper.selectUploadUserById(9L)).thenReturn(uploadUser(9L, "张三", "E001"));
        when(blobMapper.selectByIdAndCompany(200L, 1L)).thenReturn(null);
        when(relationMapper.countActiveByFileId(1L, 100L)).thenReturn(0);
        when(relationMapper.selectRecordsByFileId(1L, 100L)).thenReturn(List.of());
        when(logMapper.selectList(any())).thenReturn(List.of());

        FileAdminDetailVO detail = service.detail(100L);

        assertEquals("张三", detail.getUploadUserName());
        assertEquals("E001", detail.getUploadUserJobCode());
        verify(fileMapper).selectUploadUserById(9L);
    }

    @Test
    void mapperXmlJoinsSysUserAndSearchesByNameOrJobCode() throws Exception
    {
        String xml;
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("mapper/file/SysFileMapper.xml"))
        {
            assertTrue(in != null, "classpath 缺少 mapper/file/SysFileMapper.xml");
            xml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertTrue(xml.contains("LEFT JOIN sys_user u ON u.user_id = f.upload_user_id"));
        assertTrue(xml.contains("u.cn_name AS uploadUserName"));
        assertTrue(xml.contains("u.job_code AS uploadUserJobCode"));
        assertTrue(xml.contains("id=\"selectUploadUserOptions\""));
        assertTrue(xml.contains("u.cn_name LIKE CONCAT('%', #{keyword}, '%')"));
        assertTrue(xml.contains("u.job_code LIKE CONCAT('%', #{keyword}, '%')"));
        assertTrue(xml.contains("id=\"selectUploadUserById\""));
    }

    private FileUploadUserVO uploadUser(long userId, String cnName, String jobCode)
    {
        FileUploadUserVO user = new FileUploadUserVO();
        user.setUserId(userId);
        user.setCnName(cnName);
        user.setJobCode(jobCode);
        return user;
    }
}
