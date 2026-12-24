package com.bory.scm.supplier.qualification.mapper;

import java.time.LocalDateTime;
import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationScope;

public interface ScmSupplierQualificationScopeMapper extends BaseMapper<ScmSupplierQualificationScope>
{
    @Select("SELECT * FROM scm_supplier_qualification_scope WHERE qualification_id = #{qualificationId} "
            + "ORDER BY id")
    List<ScmSupplierQualificationScope> selectByQualificationId(@Param("qualificationId") Long qualificationId);

    @Update("UPDATE scm_supplier_qualification_scope SET scope_status = 'INACTIVE', expire_at = #{expireAt} "
            + "WHERE qualification_id = #{qualificationId} AND scope_status = 'ACTIVE'")
    int deactivateActiveByQualificationId(@Param("qualificationId") Long qualificationId,
            @Param("expireAt") LocalDateTime expireAt);
}
