package com.bory.system.number.mapper;

import java.util.Date;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.system.number.domain.SysNumberRule;

/**
 * 统一业务编码规则 Mapper
 *
 * @author bory
 */
public interface SysNumberRuleMapper extends BaseMapper<SysNumberRule>
{
    /**
     * 查询某业务类型当前可参与取号的规则（status=1 且在生效期内），按优先级升序、版本降序
     */
    List<SysNumberRule> selectEnabledByBusinessType(@Param("businessType") String businessType, @Param("now") Date now);

    /**
     * 按规则标识 + 版本查规则（含停用/草稿，供详情与版本页）
     */
    SysNumberRule selectByRuleCodeAndVersion(@Param("ruleCode") String ruleCode, @Param("version") Integer version);

    /**
     * 规则分页查询
     */
    IPage<SysNumberRule> selectRulePage(Page<SysNumberRule> page, @Param("rule") SysNumberRule rule);

    /**
     * 某规则标识当前最大版本号（无记录返回 NULL）
     */
    Integer selectMaxVersion(@Param("ruleCode") String ruleCode);

    /**
     * 发布新版本时停用同标识的其他版本（不动新版本自身）
     */
    int disableOtherVersions(@Param("ruleCode") String ruleCode, @Param("exceptId") Long exceptId);
}
