package com.bory.dms.mapper;

import java.util.Date;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.dms.domain.dto.FileAdminQuery;
import com.bory.dms.domain.entity.SysFile;
import com.bory.dms.domain.vo.FileAdminStatsVO;
import com.bory.dms.domain.vo.FileAdminVO;
import com.bory.dms.domain.vo.FileUploadUserVO;

public interface SysFileMapper extends BaseMapper<SysFile>
{
    @Select("SELECT * FROM sys_file WHERE id = #{id} AND company_id = #{companyId} LIMIT 1")
    SysFile selectByIdAndCompany(@Param("id") Long id, @Param("companyId") Long companyId);

    @Select("SELECT * FROM sys_file WHERE id = #{id} AND company_id = #{companyId} LIMIT 1 FOR UPDATE")
    SysFile selectForUpdate(@Param("id") Long id, @Param("companyId") Long companyId);

    @Select("SELECT COUNT(*) FROM sys_file WHERE blob_id = #{blobId} AND company_id = #{companyId}")
    int countByBlobId(@Param("blobId") Long blobId, @Param("companyId") Long companyId);

    @Select("SELECT COUNT(*) FROM sys_file WHERE blob_id = #{blobId} AND company_id = #{companyId} AND file_status <> 'DELETED'")
    int countLiveByBlobId(@Param("blobId") Long blobId, @Param("companyId") Long companyId);

    @Select("SELECT COUNT(*) FROM sys_file WHERE company_id = #{companyId} AND directory_id = #{directoryId} AND file_status <> 'DELETED'")
    long countLiveByDirectory(@Param("companyId") Long companyId, @Param("directoryId") Long directoryId);

    @Update("UPDATE sys_file SET directory_id = #{directoryId}, update_time = #{updateTime} "
            + "WHERE id = #{fileId} AND company_id = #{companyId}")
    int updateDirectory(@Param("fileId") Long fileId, @Param("companyId") Long companyId,
            @Param("directoryId") Long directoryId, @Param("updateTime") Date updateTime);

    @Update("UPDATE sys_file SET file_status = #{newStatus}, temp_expire_time = NULL, update_time = NOW() "
            + "WHERE id = #{id} AND company_id = #{companyId} AND file_status = #{expectedStatus}")
    int updateStatus(@Param("id") Long id, @Param("companyId") Long companyId,
            @Param("expectedStatus") String expectedStatus, @Param("newStatus") String newStatus);

    @Select("SELECT * FROM sys_file WHERE file_status = 'TEMPORARY' AND temp_expire_time <= #{now} ORDER BY id LIMIT #{limit}")
    List<SysFile> selectExpiredTemporary(@Param("now") Date now, @Param("limit") int limit);

    @Select("SELECT f.* FROM sys_file f WHERE f.file_status = 'ACTIVE' AND f.create_time <= #{cutoff} "
            + "AND NOT EXISTS (SELECT 1 FROM sys_file_relation r WHERE r.file_id = f.id "
            + "AND r.company_id = f.company_id AND r.relation_status = 'ACTIVE') "
            + "AND NOT EXISTS (SELECT 1 FROM sys_file_version v WHERE v.file_id = f.id AND v.company_id = f.company_id) "
            + "ORDER BY f.id LIMIT #{limit}")
    List<SysFile> selectOrphanCandidates(@Param("cutoff") Date cutoff, @Param("limit") int limit);

    @Select("SELECT f.* FROM sys_file f WHERE f.file_status = 'DELETING' ORDER BY f.id LIMIT #{limit}")
    List<SysFile> selectDeletingFiles(@Param("limit") int limit);

    IPage<FileAdminVO> selectAdminPage(Page<FileAdminVO> page, @Param("query") FileAdminQuery query,
            @Param("companyId") Long companyId);

    List<FileUploadUserVO> selectUploadUserOptions(@Param("keyword") String keyword, @Param("limit") int limit);

    FileUploadUserVO selectUploadUserById(@Param("userId") Long userId);

    @Select("SELECT f.* FROM sys_file f WHERE f.id = #{fileId} AND f.company_id = #{companyId} LIMIT 1")
    SysFile selectDetail(@Param("fileId") Long fileId, @Param("companyId") Long companyId);

    FileAdminStatsVO selectStats(@Param("companyId") Long companyId, @Param("orphanCutoff") Date orphanCutoff);

    @Select("SELECT COUNT(*) FROM sys_file f WHERE f.file_status = 'ACTIVE' AND f.create_time <= #{cutoff} "
            + "AND NOT EXISTS (SELECT 1 FROM sys_file_relation r WHERE r.file_id = f.id "
            + "AND r.company_id = f.company_id AND r.relation_status = 'ACTIVE') "
            + "AND NOT EXISTS (SELECT 1 FROM sys_file_version v WHERE v.file_id = f.id AND v.company_id = f.company_id)")
    long countOrphanFiles(@Param("cutoff") Date cutoff);

    @Update("UPDATE sys_file SET blob_id = #{blobId}, update_time = NOW() "
            + "WHERE id = #{id} AND company_id = #{companyId}")
    int updateBlobId(@Param("id") Long id, @Param("companyId") Long companyId, @Param("blobId") Long blobId);
}
