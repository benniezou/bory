package com.bory.dms.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import org.apache.ibatis.annotations.Select;
import org.junit.jupiter.api.Test;

import com.bory.dms.domain.entity.SysFile;
import com.bory.dms.domain.entity.SysFileBlob;
import com.bory.dms.domain.enums.BlobStatus;
import com.bory.dms.domain.enums.FileStatus;
import com.bory.dms.mapper.SysFileBlobMapper;
import com.bory.dms.mapper.SysFileMapper;
import com.bory.dms.mapper.SysFileRelationMapper;
import com.bory.dms.mapper.SysFileVersionMapper;

/**
 * 版本留证回收豁免：已写入 sys_file_version 的文件与物理对象不得被孤儿回收或 blob 解引用删除。
 */
class FileVersionRecycleGuardTest
{
    private static final String VERSION_TABLE = "sys_file_version";

    private static final Long COMPANY_ID = 1L;

    private static final long FILE_ID = 100L;

    private static final long BLOB_ID = 200L;

    // ---------- SQL 判词形状 ----------

    @Test
    void orphanFileQueriesExcludeFilesWithVersions() throws Exception
    {
        assertExemptsVersions(selectSql(SysFileMapper.class, "selectOrphanCandidates", Date.class, int.class),
                "selectOrphanCandidates");
        assertExemptsVersions(selectSql(SysFileMapper.class, "countOrphanFiles", Date.class), "countOrphanFiles");
    }

    @Test
    void unreferencedBlobQueryExcludesBlobsWithVersions() throws Exception
    {
        assertExemptsVersions(selectSql(SysFileBlobMapper.class, "selectUnreferencedBlobs", Long.class, int.class),
                "selectUnreferencedBlobs");
    }

    @Test
    void adminOrphanScopeAndStatsExcludeVersionedFiles() throws Exception
    {
        String xml = readClasspath("mapper/file/SysFileMapper.xml");
        assertEquals(2, occurrences(xml, VERSION_TABLE),
                "管理端 ORPHAN 过滤与 selectStats 孤儿计数需要各有一处版本豁免");
    }

    private void assertExemptsVersions(String sql, String label)
    {
        assertTrue(sql.contains(VERSION_TABLE), label + " 缺少 " + VERSION_TABLE + " 豁免");
        assertTrue(sql.contains("NOT EXISTS"), label + " 豁免必须用 NOT EXISTS 子查询");
    }

    private String selectSql(Class<?> mapper, String method, Class<?>... params) throws NoSuchMethodException
    {
        Method declared = mapper.getMethod(method, params);
        Select select = declared.getAnnotation(Select.class);
        assertTrue(select != null && select.value().length > 0, mapper.getSimpleName() + "." + method + " 无 @Select");
        return String.join(" ", select.value());
    }

    private String readClasspath(String path) throws Exception
    {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(path))
        {
            assertTrue(in != null, "classpath 缺少 " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private int occurrences(String text, String token)
    {
        int count = 0;
        int at = text.indexOf(token);
        while (at >= 0)
        {
            count++;
            at = text.indexOf(token, at + token.length());
        }
        return count;
    }

    // ---------- 行锁复核行为 ----------

    @Test
    void orphanMarkingSkipsFileThatCarriesVersions()
    {
        SysFileMapper fileMapper = mock(SysFileMapper.class);
        SysFileRelationMapper relationMapper = mock(SysFileRelationMapper.class);
        SysFileVersionMapper versionMapper = mock(SysFileVersionMapper.class);
        when(fileMapper.selectForUpdate(FILE_ID, COMPANY_ID)).thenReturn(activeFile());
        when(relationMapper.countActiveByFileId(COMPANY_ID, FILE_ID)).thenReturn(0);
        when(versionMapper.countByFileId(FILE_ID, COMPANY_ID)).thenReturn(1);

        boolean marked = lifecycle(fileMapper, relationMapper, versionMapper)
                .markOrphanDeleting(FILE_ID, COMPANY_ID, new Date());

        assertFalse(marked);
        verify(fileMapper, never()).updateStatus(anyLong(), anyLong(), anyString(), anyString());
    }

    @Test
    void orphanMarkingStillCollectsFileVersionlessFile()
    {
        SysFileMapper fileMapper = mock(SysFileMapper.class);
        SysFileRelationMapper relationMapper = mock(SysFileRelationMapper.class);
        SysFileVersionMapper versionMapper = mock(SysFileVersionMapper.class);
        when(fileMapper.selectForUpdate(FILE_ID, COMPANY_ID)).thenReturn(activeFile());
        when(relationMapper.countActiveByFileId(COMPANY_ID, FILE_ID)).thenReturn(0);
        when(versionMapper.countByFileId(FILE_ID, COMPANY_ID)).thenReturn(0);
        when(fileMapper.updateStatus(FILE_ID, COMPANY_ID, FileStatus.ACTIVE.name(), FileStatus.DELETING.name()))
                .thenReturn(1);

        assertTrue(lifecycle(fileMapper, relationMapper, versionMapper)
                .markOrphanDeleting(FILE_ID, COMPANY_ID, new Date()));
    }

    @Test
    void detachKeepsBlobReferencedOnlyByVersions()
    {
        SysFileMapper fileMapper = mock(SysFileMapper.class);
        SysFileBlobMapper blobMapper = mock(SysFileBlobMapper.class);
        SysFileVersionMapper versionMapper = mock(SysFileVersionMapper.class);
        when(blobMapper.selectForUpdate(BLOB_ID, COMPANY_ID)).thenReturn(activeBlob());
        when(fileMapper.countLiveByBlobId(BLOB_ID, COMPANY_ID)).thenReturn(0);
        when(versionMapper.countByBlobId(BLOB_ID, COMPANY_ID)).thenReturn(1);

        assertNull(lifecycle(fileMapper, blobMapper, versionMapper).detachUnreferencedBlob(BLOB_ID, COMPANY_ID));
        verify(blobMapper, never()).updateStatus(anyLong(), anyLong(), anyString(), anyString());
    }

    @Test
    void deletionDetachKeepsVersionedBlob()
    {
        SysFileMapper fileMapper = mock(SysFileMapper.class);
        SysFileBlobMapper blobMapper = mock(SysFileBlobMapper.class);
        SysFileVersionMapper versionMapper = mock(SysFileVersionMapper.class);
        SysFile deleting = activeFile();
        deleting.setFileStatus(FileStatus.DELETING.name());
        when(fileMapper.selectForUpdate(FILE_ID, COMPANY_ID)).thenReturn(deleting);
        when(fileMapper.updateStatus(FILE_ID, COMPANY_ID, FileStatus.DELETING.name(), FileStatus.DELETED.name()))
                .thenReturn(1);
        when(blobMapper.selectForUpdate(BLOB_ID, COMPANY_ID)).thenReturn(activeBlob());
        when(fileMapper.countLiveByBlobId(BLOB_ID, COMPANY_ID)).thenReturn(0);
        when(blobMapper.updateStatus(BLOB_ID, COMPANY_ID, BlobStatus.ACTIVE.name(), BlobStatus.DELETING.name()))
                .thenReturn(1);
        when(versionMapper.countByBlobId(BLOB_ID, COMPANY_ID)).thenReturn(1);

        FileLifecycleTxService.DeletionOutcome outcome = lifecycle(fileMapper, blobMapper, versionMapper)
                .markFileDeletedAndDetachBlob(FILE_ID, COMPANY_ID);

        assertTrue(outcome.isDeleted());
        assertNull(outcome.getDetachedBlob(), "旧版内容仍被版本行引用，不得进入物理删除队列");
    }

    private FileLifecycleTxService lifecycle(SysFileMapper fileMapper, SysFileRelationMapper relationMapper,
            SysFileVersionMapper versionMapper)
    {
        return new FileLifecycleTxService(fileMapper, mock(SysFileBlobMapper.class), relationMapper, versionMapper);
    }

    private FileLifecycleTxService lifecycle(SysFileMapper fileMapper, SysFileBlobMapper blobMapper,
            SysFileVersionMapper versionMapper)
    {
        return new FileLifecycleTxService(fileMapper, blobMapper, mock(SysFileRelationMapper.class), versionMapper);
    }

    private SysFile activeFile()
    {
        SysFile file = new SysFile();
        file.setId(FILE_ID);
        file.setCompanyId(COMPANY_ID);
        file.setBlobId(BLOB_ID);
        file.setFileStatus(FileStatus.ACTIVE.name());
        file.setCreateTime(new Date(System.currentTimeMillis() - 86400000L));
        return file;
    }

    private SysFileBlob activeBlob()
    {
        SysFileBlob blob = new SysFileBlob();
        blob.setId(BLOB_ID);
        blob.setCompanyId(COMPANY_ID);
        blob.setBlobStatus(BlobStatus.ACTIVE.name());
        blob.setStorageType("local");
        blob.setStorageKey("2026/12/24/x.bin");
        return blob;
    }

}
