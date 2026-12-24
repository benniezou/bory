package com.bory.dms.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.dms.domain.entity.SysFileBlob;

public interface SysFileBlobMapper extends BaseMapper<SysFileBlob>
{
    @Select("SELECT * FROM sys_file_blob WHERE id = #{id} AND company_id = #{companyId} LIMIT 1")
    SysFileBlob selectByIdAndCompany(@Param("id") Long id, @Param("companyId") Long companyId);

    @Select("SELECT * FROM sys_file_blob WHERE company_id = #{companyId} AND file_hash = #{fileHash} AND file_size = #{fileSize} LIMIT 1")
    SysFileBlob selectByHash(@Param("companyId") Long companyId, @Param("fileHash") String fileHash,
            @Param("fileSize") Long fileSize);

    @Select("SELECT * FROM sys_file_blob WHERE id = #{id} AND company_id = #{companyId} LIMIT 1 FOR UPDATE")
    SysFileBlob selectForUpdate(@Param("id") Long id, @Param("companyId") Long companyId);

    @Select("SELECT b.* FROM sys_file_blob b WHERE b.company_id = #{companyId} AND b.blob_status = 'ACTIVE' "
            + "AND NOT EXISTS (SELECT 1 FROM sys_file f WHERE f.blob_id = b.id AND f.company_id = b.company_id "
            + "AND f.file_status <> 'DELETED') "
            + "AND NOT EXISTS (SELECT 1 FROM sys_file_version v WHERE v.blob_id = b.id AND v.company_id = b.company_id) "
            + "ORDER BY b.id LIMIT #{limit}")
    List<SysFileBlob> selectUnreferencedBlobs(@Param("companyId") Long companyId, @Param("limit") int limit);

    @Select("SELECT * FROM sys_file_blob WHERE blob_status = 'DELETING' ORDER BY id LIMIT #{limit}")
    List<SysFileBlob> selectDeletingBlobs(@Param("limit") int limit);

    @Update("UPDATE sys_file_blob SET blob_status = #{newStatus}, update_time = NOW() "
            + "WHERE id = #{id} AND company_id = #{companyId} AND blob_status = #{expectedStatus}")
    int updateStatus(@Param("id") Long id, @Param("companyId") Long companyId,
            @Param("expectedStatus") String expectedStatus, @Param("newStatus") String newStatus);

    @Update("UPDATE sys_file_blob SET blob_status = 'ACTIVE', storage_type = #{storageType}, "
            + "storage_key = #{storageKey}, update_time = NOW() "
            + "WHERE id = #{id} AND company_id = #{companyId} AND blob_status = 'DELETED'")
    int reactivate(@Param("id") Long id, @Param("companyId") Long companyId,
            @Param("storageType") String storageType, @Param("storageKey") String storageKey);
}
