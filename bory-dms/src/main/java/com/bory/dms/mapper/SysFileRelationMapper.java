package com.bory.dms.mapper;

import java.util.Collection;
import java.util.Date;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.dms.domain.entity.SysFileRelation;
import com.bory.dms.domain.vo.FileAttachmentVO;
import com.bory.dms.domain.vo.FileRelationRecordVO;

public interface SysFileRelationMapper extends BaseMapper<SysFileRelation>
{
    @Select("SELECT * FROM sys_file_relation WHERE id = #{id} AND company_id = #{companyId} LIMIT 1 FOR UPDATE")
    SysFileRelation selectForUpdate(@Param("id") Long id, @Param("companyId") Long companyId);

    @Select("SELECT * FROM sys_file_relation WHERE company_id = #{companyId} AND file_id = #{fileId} "
            + "AND business_type = #{businessType} AND business_id = #{businessId} "
            + "AND attachment_type = #{attachmentType} AND relation_status = 'ACTIVE' LIMIT 1")
    SysFileRelation selectActiveBinding(@Param("companyId") Long companyId, @Param("fileId") Long fileId,
            @Param("businessType") String businessType, @Param("businessId") Long businessId,
            @Param("attachmentType") String attachmentType);

    @Select("SELECT * FROM sys_file_relation WHERE company_id = #{companyId} AND business_type = #{businessType} "
            + "AND business_id = #{businessId} AND attachment_type = #{attachmentType} AND relation_status = 'ACTIVE' "
            + "ORDER BY sort_order, create_time FOR UPDATE")
    List<SysFileRelation> selectActiveForUpdate(@Param("companyId") Long companyId, @Param("businessType") String businessType,
            @Param("businessId") Long businessId, @Param("attachmentType") String attachmentType);

    @Select("SELECT * FROM sys_file_relation WHERE company_id = #{companyId} AND business_type = #{businessType} "
            + "AND business_id = #{businessId} AND relation_status = 'ACTIVE' "
            + "ORDER BY sort_order, create_time FOR UPDATE")
    List<SysFileRelation> selectActiveByBusinessForUpdate(@Param("companyId") Long companyId,
            @Param("businessType") String businessType, @Param("businessId") Long businessId);

    @Select("SELECT * FROM sys_file_relation WHERE company_id = #{companyId} AND business_type = #{businessType} "
            + "AND business_id = #{businessId} AND relation_status = 'ACTIVE' ORDER BY attachment_type, sort_order, create_time")
    List<SysFileRelation> selectActiveByBusiness(@Param("companyId") Long companyId,
            @Param("businessType") String businessType, @Param("businessId") Long businessId);

    @Select("SELECT * FROM sys_file_relation WHERE company_id = #{companyId} AND file_id = #{fileId} "
            + "AND relation_status = 'ACTIVE'")
    List<SysFileRelation> selectActiveByFileId(@Param("companyId") Long companyId, @Param("fileId") Long fileId);

    @Update("UPDATE sys_file_relation SET relation_status = 'REMOVED', remove_by = #{removeBy}, remove_time = #{removeTime} "
            + "WHERE id = #{id} AND company_id = #{companyId} AND relation_status = 'ACTIVE'")
    int markRemoved(@Param("id") Long id, @Param("companyId") Long companyId,
            @Param("removeBy") Long removeBy, @Param("removeTime") Date removeTime);

    @Update("UPDATE sys_file_relation SET is_primary = 0 WHERE company_id = #{companyId} "
            + "AND business_type = #{businessType} AND business_id = #{businessId} "
            + "AND attachment_type = #{attachmentType} AND relation_status = 'ACTIVE' "
            + "AND is_primary = 1 AND id <> #{excludeId}")
    int clearPrimary(@Param("companyId") Long companyId, @Param("businessType") String businessType,
            @Param("businessId") Long businessId, @Param("attachmentType") String attachmentType,
            @Param("excludeId") Long excludeId);

    @Update("UPDATE sys_file_relation SET attachment_name = #{attachmentName}, sort_order = #{sortOrder}, "
            + "is_primary = #{isPrimary} WHERE id = #{id} AND company_id = #{companyId} AND relation_status = 'ACTIVE'")
    int updateRelationMeta(@Param("id") Long id, @Param("companyId") Long companyId,
            @Param("attachmentName") String attachmentName, @Param("sortOrder") Integer sortOrder,
            @Param("isPrimary") Integer isPrimary);

    List<FileAttachmentVO> selectAttachmentRows(@Param("companyId") Long companyId,
            @Param("businessType") String businessType, @Param("businessId") Long businessId,
            @Param("attachmentType") String attachmentType);

    List<FileRelationRecordVO> selectRecordsByIds(@Param("companyId") Long companyId,
            @Param("ids") Collection<Long> ids);

    List<FileRelationRecordVO> selectRecordsByFileId(@Param("companyId") Long companyId, @Param("fileId") Long fileId);

    @Select("SELECT COUNT(*) FROM sys_file_relation WHERE company_id = #{companyId} AND file_id = #{fileId} "
            + "AND relation_status = 'ACTIVE'")
    int countActiveByFileId(@Param("companyId") Long companyId, @Param("fileId") Long fileId);

    @Select("SELECT COUNT(*) FROM sys_file_relation WHERE company_id = #{companyId} AND business_type = #{businessType} "
            + "AND business_id = #{businessId} AND relation_status = 'ACTIVE'")
    int countActiveByBusiness(@Param("companyId") Long companyId, @Param("businessType") String businessType,
            @Param("businessId") Long businessId);
}
