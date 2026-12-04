package com.bory.system.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.system.domain.SysCodeRule;

/**
 * 业务编码规则 服务层
 * <p>
 * 本接口只管规则行本身（增删改查 + 分页），取号仍走 {@link IBusinessCodeService}：
 * 发号的五步与事务传播（REQUIRES_NEW）是编码中心的内部契约，不因维护面而改动。
 * 规则改完即刻生效——发号每次都按 rule_code 现读规则行，本轮没有做规则缓存（见 out/RISK-LEDGER.md 登记项），
 * 所以这里不需要、也不要加"刷新缓存"那类接口。
 *
 * @author bory
 */
public interface ISysCodeRuleService
{
    /**
     * 通过主键查询编码规则
     *
     * @param id 规则主键（雪花 id）
     * @return 编码规则信息
     */
    public SysCodeRule selectCodeRuleById(Long id);

    /**
     * 查询编码规则列表（不分页，导出用）
     *
     * @param rule 查询条件
     * @return 编码规则集合
     */
    public List<SysCodeRule> selectCodeRuleList(SysCodeRule rule);

    /**
     * 分页查询编码规则列表
     *
     * @param page 分页参数（由 Controller 的 startPage 给出）
     * @param rule 查询条件
     * @return 带 records 与 total 的 page
     */
    public IPage<SysCodeRule> selectCodeRulePage(IPage<SysCodeRule> page, SysCodeRule rule);

    /**
     * 校验规则标识是否唯一
     *
     * @param rule 编码规则信息
     * @return 结果（true 唯一）
     */
    public boolean checkRuleCodeUnique(SysCodeRule rule);

    /**
     * 新增编码规则
     *
     * @param rule 编码规则信息
     * @return 结果
     */
    public int insertCodeRule(SysCodeRule rule);

    /**
     * 修改编码规则
     *
     * @param rule 编码规则信息
     * @return 结果
     */
    public int updateCodeRule(SysCodeRule rule);

    /**
     * 批量删除编码规则
     *
     * @param ids 需要删除的规则主键
     * @return 结果
     */
    public int deleteCodeRuleByIds(Long[] ids);
}
