package com.bory.dms.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.dms.domain.entity.SysFileVersion;

public interface SysFileVersionMapper extends BaseMapper<SysFileVersion>
{
    @Select("SELECT * FROM sys_file_version WHERE file_id = #{fileId} AND company_id = #{companyId} "
            + "ORDER BY version_no DESC")
    List<SysFileVersion> selectByFileId(@Param("fileId") Long fileId, @Param("companyId") Long companyId);

    @Select("SELECT * FROM sys_file_version WHERE file_id = #{fileId} AND company_id = #{companyId} "
            + "AND version_no = #{versionNo} LIMIT 1")
    SysFileVersion selectByFileIdAndVersionNo(@Param("fileId") Long fileId, @Param("companyId") Long companyId,
            @Param("versionNo") Integer versionNo);

    @Select("SELECT MAX(version_no) FROM sys_file_version WHERE file_id = #{fileId} AND company_id = #{companyId}")
    Integer selectMaxVersionNo(@Param("fileId") Long fileId, @Param("companyId") Long companyId);

    @Select("SELECT COUNT(*) FROM sys_file_version WHERE file_id = #{fileId} AND company_id = #{companyId}")
    int countByFileId(@Param("fileId") Long fileId, @Param("companyId") Long companyId);

    @Select("SELECT COUNT(*) FROM sys_file_version WHERE blob_id = #{blobId} AND company_id = #{companyId}")
    int countByBlobId(@Param("blobId") Long blobId, @Param("companyId") Long companyId);
}
