package com.bory.hrm.organization.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.organization.domain.HrOrgClosure;
import com.bory.hrm.organization.support.OrgClosureSupport.ClosureRow;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 组织闭包关系 Mapper。
 * <p>
 * 继承 BaseMapper 只为拿到 {@code delete(wrapper)}（按公司+祖先/后代物理删除闭包行）；
 * 查询与批量写入走 XML 显式列语句，返回不可变 {@link ClosureRow}（构造器映射，
 * 依赖根 pom 的 {@code <parameters>true</parameters>} 保留参数名）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Mapper
public interface HrOrgClosureMapper extends BaseMapper<HrOrgClosure>
{
    /** 祖先行：descendant_id = orgId 的全部闭包行（含自身 depth 0）。 */
    List<ClosureRow> selectAncestorRows(@Param("companyId") Long companyId,
                                        @Param("orgId") Long orgId);

    /** 子树行：ancestor_id = orgId 的全部闭包行（含自身 depth 0），后代按 descendantId 判定。 */
    List<ClosureRow> selectSubtreeRows(@Param("companyId") Long companyId,
                                       @Param("orgId") Long orgId);

    /**
     * 移动前摘除该节点子树的全部「外部祖先」关系：
     * 删除 ancestor != orgId 且 descendant ∈ subtree(orgId) 的闭包行；子树内部关系（ancestor ∈ subtree）保留。
     */
    int deleteAncestorLinks(@Param("companyId") Long companyId, @Param("orgId") Long orgId);

    /** 批量写入闭包行（新组织关系 / 移动后的重建关系）。 */
    int batchInsert(@Param("companyId") Long companyId,
                    @Param("rows") List<ClosureRow> rows);
}
