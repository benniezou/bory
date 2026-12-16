package com.bory.mes.mold.domain.dto;

/**
 * 寿命预警列表查询（design §7.3）：默认只返回 WARNING/ALARM/CRITICAL，
 * 按 CRITICAL → ALARM → WARNING、寿命比例降序排序。
 *
 * @author bory
 * @date 2026-12-05
 */
public class MoldWarningQuery
{
    /** 关键字（模具编号 OR 名称模糊） */
    private String keyword;

    /** 预警等级（精确；空=全部有预警的模具） */
    private String lifeWarningLevel;

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }

    public String getLifeWarningLevel() { return lifeWarningLevel; }
    public void setLifeWarningLevel(String lifeWarningLevel) { this.lifeWarningLevel = lifeWarningLevel; }
}
