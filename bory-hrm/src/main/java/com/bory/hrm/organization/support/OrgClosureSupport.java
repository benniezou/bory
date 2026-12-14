package com.bory.hrm.organization.support;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** 组织闭包行计算（纯函数，不碰库；移动/新增的行集合由 Service 交给 Mapper 落库）。 */
public final class OrgClosureSupport {

    private OrgClosureSupport() {
    }

    /**
     * 闭包行：祖先 → 后代及相对深度。
     * 用普通静态类而非 record：后续 MyBatis 结果映射走构造器/setter 更稳（Ruling A）。
     */
    public static final class ClosureRow {

        private final Long ancestorId;
        private final Long descendantId;
        private final int depth;

        public ClosureRow(Long ancestorId, Long descendantId, int depth) {
            this.ancestorId = ancestorId;
            this.descendantId = descendantId;
            this.depth = depth;
        }

        public Long ancestorId() {
            return ancestorId;
        }

        public Long descendantId() {
            return descendantId;
        }

        public int depth() {
            return depth;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof ClosureRow r)) {
                return false;
            }
            return depth == r.depth && Objects.equals(ancestorId, r.ancestorId)
                    && Objects.equals(descendantId, r.descendantId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(ancestorId, descendantId, depth);
        }
    }

    /** 新建组织：父的全部祖先行（含父自身 depth 0）depth+1 + 新组织自身行。 */
    public static List<ClosureRow> buildRowsForNewOrg(List<ClosureRow> parentAncestorRows, Long newOrgId) {
        List<ClosureRow> rows = new ArrayList<>(parentAncestorRows.size() + 1);
        for (ClosureRow r : parentAncestorRows) {
            rows.add(new ClosureRow(r.ancestorId(), newOrgId, r.depth() + 1));
        }
        rows.add(new ClosureRow(newOrgId, newOrgId, 0));
        return rows;
    }

    /** 移动子树：新父祖先集 × 子树节点集，depth = 新父祖先.depth + 1 + 子树.depth。 */
    public static List<ClosureRow> rebuildRowsForMove(List<ClosureRow> newParentAncestorRows,
                                                      List<ClosureRow> subtreeDescendantRows) {
        List<ClosureRow> rows = new ArrayList<>(newParentAncestorRows.size() * subtreeDescendantRows.size());
        for (ClosureRow a : newParentAncestorRows) {
            for (ClosureRow d : subtreeDescendantRows) {
                rows.add(new ClosureRow(a.ancestorId(), d.descendantId(), a.depth() + 1 + d.depth()));
            }
        }
        return rows;
    }

    public static boolean isInSubtree(List<ClosureRow> subtreeDescendantRows, Long targetOrgId) {
        for (ClosureRow r : subtreeDescendantRows) {
            if (Objects.equals(r.descendantId(), targetOrgId)) {
                return true;
            }
        }
        return false;
    }
}
