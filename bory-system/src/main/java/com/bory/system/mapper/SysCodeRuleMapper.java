package com.bory.system.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.system.domain.SysCodeRule;

/**
 * 业务编码规则 数据层
 *
 * @author bory
 */
public interface SysCodeRuleMapper extends BaseMapper<SysCodeRule>
{
    /**
     * 按规则标识取启用中的编码规则（status = '0'）
     * <p>
     * 取不到就当作「规则缺失或已停用」，由服务层抛出，不参与发号；
     * 停用规则不参与取号是文档 §6.6 要求的规则停用检查，不能靠业务侧自觉。
     *
     * @param ruleCode 规则标识
     * @return 启用中的编码规则，无则 null
     */

    public SysCodeRule selectEnabledByRuleCode(@Param("ruleCode") String ruleCode);

    /**
     * 查询编码规则列表（不分页，导出走这条）
     *
     * @param rule 查询条件
     * @return 编码规则集合
     */
    public List<SysCodeRule> selectCodeRuleList(SysCodeRule rule);

    /**
     * 分页查询编码规则列表
     * <p>
     * 与 selectConfigPage 同形：page 放第一位，查询对象必须带 @Param("rule")——多参数会被打包成
     * ParamMap，XML 里的裸属性名解析不到、<if> 条件静默恒假（闸门 R27 逐条核对根名）。
     * 规则行没有 create_by/update_by，所以本实体不继承 BaseEntity（闸门 R21），
     * 也就没有 params 载体，列表不提供时间区间检索，只按 规则标识/规则名称/状态 过滤。
     *
     * @param page 分页参数
     * @param rule 查询条件
     * @return 编码规则集合（写回 page.records）
     */
    public List<SysCodeRule> selectCodeRulePage(IPage<SysCodeRule> page, @Param("rule") SysCodeRule rule);

    /**
     * 按规则标识取规则行（唯一性校验用，含停用行）
     * <p>
     * uk_code_rule 是唯一索引，重复标识会在 INSERT 时才撞库错误；新增/修改前先查一次，
     * 把「标识已存在」报成可读的提示而不是 500。
     *
     * @param ruleCode 规则标识
     * @return 同标识的规则，无则 null
     */
    public SysCodeRule checkRuleCodeUnique(String ruleCode);
}

