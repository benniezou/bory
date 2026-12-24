package com.bory.dms.mapper;

import java.util.Date;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.dms.domain.entity.SysFileUploadSession;

public interface SysFileUploadSessionMapper extends BaseMapper<SysFileUploadSession>
{
    @Select("SELECT * FROM sys_file_upload_session WHERE id = #{id} AND company_id = #{companyId} LIMIT 1")
    SysFileUploadSession selectByIdAndCompany(@Param("id") Long id, @Param("companyId") Long companyId);

    @Select("SELECT * FROM sys_file_upload_session WHERE id = #{id} AND company_id = #{companyId} LIMIT 1 FOR UPDATE")
    SysFileUploadSession selectForUpdate(@Param("id") Long id, @Param("companyId") Long companyId);

    @Select("SELECT * FROM sys_file_upload_session WHERE session_status IN ('INITIALIZED','UPLOADING','FAILED') "
            + "AND expire_time <= #{now} ORDER BY id LIMIT #{limit}")
    List<SysFileUploadSession> selectExpired(@Param("now") Date now, @Param("limit") int limit);

    @Update("UPDATE sys_file_upload_session SET session_status = #{newStatus}, uploaded_chunks = #{uploadedChunks}, "
            + "update_time = NOW() WHERE id = #{id} AND company_id = #{companyId}")
    int updateProgress(@Param("id") Long id, @Param("companyId") Long companyId,
            @Param("newStatus") String newStatus, @Param("uploadedChunks") Integer uploadedChunks);
}
