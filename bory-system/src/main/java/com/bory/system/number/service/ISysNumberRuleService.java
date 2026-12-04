package com.bory.system.number.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.system.number.domain.SysNumberRule;
import com.bory.system.number.domain.SysNumberRuleSegment;
import com.bory.system.number.dto.NumberPreviewRequest;
import com.bory.system.number.dto.NumberRuleDesign;

/**
 * 统一业务编码规则 维护服务（规则列表 / 设计器 / 版本 / 发布）
 * <p>
 * 版本语义：同一 rule_code 多行多版本，只有草稿可编辑；发布 = 草稿置启用并停用同族其他版本，
 * 已启用/已停用版本视为不可变快照，修改一律先 {@link #copyRule} 生成新版本草稿。
 *
 * @author bory
 */
public interface ISysNumberRuleService
{
    /**
     * 分页查询规则
     */
    IPage<SysNumberRule> selectRulePage(Page<SysNumberRule> page, SysNumberRule rule);

    /**
     * 按主键查规则
     */
    SysNumberRule selectRuleById(Long id);

    /**
     * 查规则版本的片段组合（按 segment_order 升序）
     */
    List<SysNumberRuleSegment> selectSegmentsByRuleId(Long ruleId);

    /**
     * 查某规则标识的全部版本（版本降序）
     */
    List<SysNumberRule> selectVersionsByRuleCode(String ruleCode);

    /**
     * 编码预览（设计器未保存规则优先；不消耗流水）
     */
    String preview(NumberPreviewRequest request);

    /**
     * 保存草稿（新增版本草稿或修改现有草稿；已发布/停用版本仅管理员可直接修订）
     */
    int saveDraft(NumberRuleDesign design);

    /**
     * 删除草稿（只允许草稿）
     */
    int deleteDraft(Long id);

    /**
     * 复制为下一版本草稿
     *
     * @return 新草稿主键
     */
    Long copyRule(Long id);

    /**
     * 发布草稿：完整校验 → 启用 → 停用同族其他版本
     */
    int publish(Long id);

    /**
     * 停用启用中的规则版本
     */
    int disable(Long id);

    /**
     * 规则完整性校验（保存与发布共用同一口径）
     */
    void validateRule(NumberRuleDesign design);
}
