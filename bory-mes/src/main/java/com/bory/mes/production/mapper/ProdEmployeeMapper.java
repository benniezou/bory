package com.bory.mes.production.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mes.production.domain.ProdEmployee;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 生产人员扩展主档 Mapper（Q090 / BORY-12-0169）。
 * <p>
 * 单表读写走 MyBatis-Plus；跨表事实（编码流水对齐、按用户取档案、报工引用计数）
 * 写在 ProdEmployeeMapper.xml。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@Mapper
public interface ProdEmployeeMapper extends BaseMapper<ProdEmployee>
{
    /**
     * 当前编码前缀下已使用的最大流水（含历史逻辑删除行：逻辑删除不释放唯一键），
     * 用于取号前抬升序列下界（口径同 Q089 work_center，BORY-12-0119）。
     */
    Long selectMaxEmpSerial(@Param("prefix") String prefix);

    /**
     * 按 sys_user.user_id 取有效人员档案（报工接线与建档唯一性守卫用）。
     */
    ProdEmployee selectByUserId(@Param("userId") Long userId);

    /**
     * 入参档案对应人员中被有效报工单引用的 user_id（删除守卫：报工落过 operator_id 即拒删）。
     */
    List<Long> selectReportReferencedUserIds(@Param("userIds") List<Long> userIds);
}
