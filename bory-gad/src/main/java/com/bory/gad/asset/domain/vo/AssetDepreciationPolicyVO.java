package com.bory.gad.asset.domain.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 固定资产折旧口径视图（分类页面底部口径卡片的展示数据）
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetDepreciationPolicyVO
{
    /** 税法口径分类表 */
    private List<PolicyCategory> categories = new ArrayList<>();

    /** 关键规则说明 */
    private List<PolicyRule> rules = new ArrayList<>();

    /** 口径来源说明 */
    private String source;

    /** 一行税法口径：类别 / 最低年限 / 年折旧率 / 政策依据 */
    public record PolicyCategory(String assetType, String minYears, String annualRate, String policyBasis)
    {
    }

    /** 一条关键规则：标题 / 说明 / 政策依据 */
    public record PolicyRule(String title, String description, String policyBasis)
    {
    }

    public List<PolicyCategory> getCategories() { return categories; }
    public void setCategories(List<PolicyCategory> categories) { this.categories = categories; }

    public List<PolicyRule> getRules() { return rules; }
    public void setRules(List<PolicyRule> rules) { this.rules = rules; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
}
