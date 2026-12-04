package com.bory.system.service.impl;

import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import com.bory.common.constant.UserConstants;
import com.bory.common.utils.StringUtils;
import com.bory.system.domain.SysCodeRule;
import com.bory.system.mapper.SysCodeRuleMapper;
import com.bory.system.service.ISysCodeRuleService;

/**
 * 业务编码规则 服务层实现
 * <p>
 * 维护面只负责规则行本身：写路径走 MP 自动 SQL（insert/updateById/deleteByIds），
 * 不再补一份 XML 语句——本表没有 create_by/update_by/remark 这些审计列，
 * RISK-LEDGER 里「保留原 XML insert 以免审计列落空」的顾虑在这里不适用（根本没有这几列），
 * create_time/update_time 由建表脚本的 default current_timestamp 给出。
 * 主键是雪花（IdType.ASSIGN_ID），由 MP 在 insert 前生成，不需要 useGeneratedKeys 回读。
 *
 * @author bory
 */
@Service
public class SysCodeRuleServiceImpl extends ServiceImpl<SysCodeRuleMapper, SysCodeRule> implements ISysCodeRuleService
{
    @Autowired
    private SysCodeRuleMapper codeRuleMapper;

    /**
     * 通过主键查询编码规则
     *
     * @param id 规则主键
     * @return 编码规则信息
     */
    @Override
    public SysCodeRule selectCodeRuleById(Long id)
    {
        return codeRuleMapper.selectById(id);
    }

    /**
     * 查询编码规则列表（不分页，导出用）
     *
     * @param rule 查询条件
     * @return 编码规则集合
     */
    @Override
    public List<SysCodeRule> selectCodeRuleList(SysCodeRule rule)
    {
        return codeRuleMapper.selectCodeRuleList(rule);
    }

    /**
     * 分页查询编码规则列表
     * <p>
     * records 必须写回同一个 page 再返回：MP 拦截器只在这一条语句上补 LIMIT 并算 total，
     * 直接返回 mapper 的 List 会让响应里 total=0（文档 §5.2）。
     */
    @Override
    public IPage<SysCodeRule> selectCodeRulePage(IPage<SysCodeRule> page, SysCodeRule rule)
    {
        page.setRecords(codeRuleMapper.selectCodeRulePage(page, rule));
        return page;
    }

    /**
     * 校验规则标识是否唯一
     * <p>
     * 与 uk_code_rule 同一口径：改自己的同标识放行，撞别人的同标识拒绝。
     */
    @Override
    public boolean checkRuleCodeUnique(SysCodeRule rule)
    {
        Long ruleId = StringUtils.isNull(rule.getId()) ? -1L : rule.getId();
        SysCodeRule info = codeRuleMapper.checkRuleCodeUnique(rule.getRuleCode());
        if (StringUtils.isNotNull(info) && info.getId().longValue() != ruleId.longValue())
        {
            return UserConstants.NOT_UNIQUE;
        }
        return UserConstants.UNIQUE;
    }

    /**
     * 新增编码规则
     *
     * @param rule 编码规则信息
     * @return 结果
     */
    @Override
    public int insertCodeRule(SysCodeRule rule)
    {
        return codeRuleMapper.insert(rule);
    }

    /**
     * 修改编码规则
     * <p>
     * 不在这里重复校验 reset_type / sequence_length / date_format：那三条的判据在
     * BusinessCodeServiceImpl 的发号五步里（normalizeResetType / requireSequenceLength / resolveDatePart），
     * 在这里抄一份会分成两处口径、迟早对不上。代价是保存成功但首次取号才报错，已登记进 RISK-LEDGER。
     *
     * @param rule 编码规则信息
     * @return 结果
     */
    @Override
    public int updateCodeRule(SysCodeRule rule)
    {
        return codeRuleMapper.updateById(rule);
    }

    /**
     * 批量删除编码规则
     * <p>
     * 本表没有 del_flag（R13 的逻辑删除只覆盖带该列的表），所以是物理删除。
     * sys_code_sequence 里同 rule_code 的历史流水行**不回滚也不清理**：号已经发出去过，
     * 删规则不能让号回收；日后重建同标识规则会从当期流水重新起号，与「允许空号」是同一类已接受语义。
     *
     * @param ids 需要删除的规则主键
     * @return 结果
     */
    @Override
    public int deleteCodeRuleByIds(Long[] ids)
    {
        return codeRuleMapper.deleteByIds(Arrays.asList(ids));
    }
}
