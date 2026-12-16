package com.bory.gad.base.audit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.base.audit.domain.GadOperationAudit;
import org.apache.ibatis.annotations.Mapper;

/** GAD 公共操作审计 Mapper。 */
@Mapper
public interface GadOperationAuditMapper extends BaseMapper<GadOperationAudit> {
}
