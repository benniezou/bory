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
 * 查询与批量写入走 XML 显式列语句，返回不可变 {@link ClosureRow}。
 * MyBatis 构造器按<b>列顺序</b>映射（argName 未开启），XML 的 SELECT 列序必须与
 * ClosureRow 构造参数顺序一致（ancestorId, descendantId, depth）。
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
     * 移动前摘除「子树成员在子树外的祖先链」：
     * 删除 descendant ∈ subtree(orgId) 且 ancestor ∉ subtree(orgId) 的闭包行；
     * 子树内部关系（ancestor、descendant 均 ∈ subtree）保留，不随移动失效。
     */
    int deleteAncestorLinks(@Param("companyId") Long companyId, @Param("orgId") Long orgId);

    /** 批量写入闭包行（新组织关系 / 移动后的重建关系）。 */
    int batchInsert(@Param("companyId") Long companyId,
                    @Param("rows") List<ClosureRow> rows);
}
