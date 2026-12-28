package com.bory.sop.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.domain.vo.SopReadStandardVO;
import com.bory.sop.domain.vo.SopStandardVO;

/**
 * sop_master Mapper（全局 @MapperScan 扫描 com.bory.**.mapper，无需 @Mapper）。
 */
public interface SopMasterMapper extends BaseMapper<SopMaster>
{
    /**
     * 发布/规则生效变更的串行化锚点：SELECT ... FOR UPDATE 锁主档行（规格 §6.1 T1 步骤 1）。
     */
    SopMaster selectForUpdate(@Param("id") Long id);

    /**
     * 切换当前有效版本指针（唯一指针；latest 指针已裁撤，C4）。
     */
    int updateEffectivePointer(@Param("id") Long id, @Param("versionId") Long versionId);

    /**
     * 标准列表分页（join 分类名 + 当前有效/草稿版本摘要；X10 状态分列）。
     */
    List<SopStandardVO> selectStandardPage(IPage<SopStandardVO> page, @Param("query") SopMaster query);

    /**
     * 员工侧阅读签收候选：仅 ACTIVE 主档且当前有效版本 EFFECTIVE（最小字段）。
     */
    List<SopReadStandardVO> selectActiveEffectiveStandards();
}
