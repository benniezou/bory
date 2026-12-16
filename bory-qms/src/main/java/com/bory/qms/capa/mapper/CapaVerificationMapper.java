package com.bory.qms.capa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.capa.domain.CapaVerification;
import org.apache.ibatis.annotations.Mapper;

/**
 * CAPA效果验证记录 Mapper，对应数据库表 qm_capa_verification
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface CapaVerificationMapper extends BaseMapper<CapaVerification>
{
}
