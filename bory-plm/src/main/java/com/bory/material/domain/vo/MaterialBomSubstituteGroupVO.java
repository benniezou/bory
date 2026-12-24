package com.bory.material.domain.vo;

import java.util.ArrayList;
import java.util.List;

import com.bory.material.domain.MaterialBomSubstitute;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * BOM 展开结果中的替代组视图（BORY-12-0131）
 * <p>
 * 附加结构：主料需求节点照常输出，替代信息仅挂在节点上供前端/MRP 选料参考，
 * 不参与既有的层级/用量/损耗计算。成员按 priority 升序，已完成有效期与非法比例过滤。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
public class MaterialBomSubstituteGroupVO
{
    /** 替代组编码（源数据为空时按模块缺省口径归入 A 组） */
    private String replaceGroup;

    /** 组内替代料成员，按 priority 升序（priority 为空的排最后） */
    private List<MaterialBomSubstitute> members = new ArrayList<>();

    public String getReplaceGroup() { return replaceGroup; }
    public void setReplaceGroup(String replaceGroup) { this.replaceGroup = replaceGroup; }

    public List<MaterialBomSubstitute> getMembers() { return members; }
    public void setMembers(List<MaterialBomSubstitute> members) { this.members = members; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("replaceGroup", getReplaceGroup())
                .append("members", getMembers())
                .toString();
    }
}
