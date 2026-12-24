package com.bory.dms.mapper;

import java.util.Date;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.dms.domain.entity.SysFileDirectory;

public interface SysFileDirectoryMapper extends BaseMapper<SysFileDirectory>
{
    @Select("SELECT * FROM sys_file_directory WHERE id = #{id} AND company_id = #{companyId} LIMIT 1")
    SysFileDirectory selectAnyByIdAndCompany(@Param("id") Long id, @Param("companyId") Long companyId);

    @Select("SELECT * FROM sys_file_directory WHERE id = #{id} AND company_id = #{companyId} AND del_flag = '0' LIMIT 1")
    SysFileDirectory selectActiveByIdAndCompany(@Param("id") Long id, @Param("companyId") Long companyId);

    @Select("SELECT * FROM sys_file_directory WHERE id = #{id} AND company_id = #{companyId} AND del_flag = '0' LIMIT 1 FOR UPDATE")
    SysFileDirectory selectActiveForUpdate(@Param("id") Long id, @Param("companyId") Long companyId);

    @Select("SELECT * FROM sys_file_directory WHERE company_id = #{companyId} AND directory_code = #{code} AND del_flag = '0' LIMIT 1")
    SysFileDirectory selectActiveByCode(@Param("companyId") Long companyId, @Param("code") String code);

    @Select("SELECT d.*, (SELECT COUNT(*) FROM sys_file f WHERE f.company_id = d.company_id AND f.directory_id = d.id "
            + "AND f.file_status <> 'DELETED') AS fileCount "
            + "FROM sys_file_directory d WHERE d.company_id = #{companyId} AND d.del_flag = '0' "
            + "ORDER BY d.parent_id, d.sort_order, d.id")
    List<SysFileDirectory> selectActiveByCompanyWithFileCount(@Param("companyId") Long companyId);

    @Select("SELECT d.*, (SELECT COUNT(*) FROM sys_file f WHERE f.company_id = d.company_id AND f.directory_id = d.id "
            + "AND f.file_status <> 'DELETED') AS fileCount "
            + "FROM sys_file_directory d WHERE d.id = #{id} AND d.company_id = #{companyId} AND d.del_flag = '0' LIMIT 1")
    SysFileDirectory selectActiveByIdWithFileCount(@Param("id") Long id, @Param("companyId") Long companyId);

    @Select("SELECT COUNT(*) FROM sys_file_directory WHERE company_id = #{companyId} AND parent_id = #{parentId} AND del_flag = '0'")
    int countActiveChildren(@Param("companyId") Long companyId, @Param("parentId") Long parentId);

    @Select("SELECT COUNT(*) FROM sys_file_directory WHERE company_id = #{companyId} AND parent_id = #{parentId} "
            + "AND directory_name = #{directoryName} AND del_flag = '0' AND id <> #{excludeId}")
    int countSiblingName(@Param("companyId") Long companyId, @Param("parentId") Long parentId,
            @Param("directoryName") String directoryName, @Param("excludeId") Long excludeId);

    @Select("SELECT COALESCE(MAX(CHAR_LENGTH(ancestors)), 0) FROM sys_file_directory WHERE company_id = #{companyId} "
            + "AND del_flag = '0' AND FIND_IN_SET(#{directoryId}, ancestors)")
    long maxDescendantAncestorsLength(@Param("companyId") Long companyId, @Param("directoryId") Long directoryId);

    @Update("UPDATE sys_file_directory SET parent_id = #{parentId}, ancestors = #{ancestors}, update_by = #{updateBy}, "
            + "update_time = #{updateTime} WHERE id = #{id} AND company_id = #{companyId} AND del_flag = '0'")
    int updateParentAndAncestors(@Param("id") Long id, @Param("companyId") Long companyId,
            @Param("parentId") Long parentId, @Param("ancestors") String ancestors,
            @Param("updateBy") String updateBy, @Param("updateTime") Date updateTime);

    @Update("UPDATE sys_file_directory SET ancestors = CONCAT(#{newSelfPath}, SUBSTRING(ancestors, CHAR_LENGTH(#{oldSelfPath}) + 1)), "
            + "update_by = #{updateBy}, update_time = #{updateTime} "
            + "WHERE company_id = #{companyId} AND del_flag = '0' AND FIND_IN_SET(#{directoryId}, ancestors)")
    int updateDescendantAncestors(@Param("companyId") Long companyId, @Param("directoryId") Long directoryId,
            @Param("oldSelfPath") String oldSelfPath, @Param("newSelfPath") String newSelfPath,
            @Param("updateBy") String updateBy, @Param("updateTime") Date updateTime);
}
