package com.bory.fms.gl.support;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.bory.fms.gl.domain.GlSubject;

/**
 * 科目树工具：72 个科目规模，全部在内存里做父子关系计算，不引入递归 SQL。
 */
public final class SubjectTreeUtils
{
    private SubjectTreeUtils()
    {
    }

    /** 挂 children 并按 subject_code 排序（入参须为平铺列表） */
    public static List<GlSubject> buildTree(List<GlSubject> subjects)
    {
        Map<Long, GlSubject> byId = new HashMap<>();
        for (GlSubject subject : subjects)
        {
            subject.setChildren(new ArrayList<>());
            byId.put(subject.getId(), subject);
        }
        List<GlSubject> roots = new ArrayList<>();
        for (GlSubject subject : subjects)
        {
            GlSubject parent = subject.getParentId() == null ? null : byId.get(subject.getParentId());
            if (parent == null)
            {
                roots.add(subject);
            }
            else
            {
                parent.getChildren().add(subject);
            }
        }
        Comparator<GlSubject> byCode = Comparator.comparing(GlSubject::getSubjectCode,
                Comparator.nullsLast(Comparator.naturalOrder()));
        sort(roots, byCode);
        return roots;
    }

    private static void sort(List<GlSubject> nodes, Comparator<GlSubject> comparator)
    {
        nodes.sort(comparator);
        for (GlSubject node : nodes)
        {
            if (node.getChildren() != null && !node.getChildren().isEmpty())
            {
                sort(node.getChildren(), comparator);
            }
        }
    }

    /**
     * 计算某科目及其全部末级后代 ID（含自身）；subjectId 为 null 返回 null 表示不过滤。
     */
    public static List<Long> selfAndDescendantIds(List<GlSubject> all, Long subjectId)
    {
        if (subjectId == null)
        {
            return null;
        }
        Map<Long, List<Long>> childrenByParent = new HashMap<>();
        for (GlSubject subject : all)
        {
            if (subject.getParentId() != null)
            {
                childrenByParent.computeIfAbsent(subject.getParentId(), key -> new ArrayList<>())
                        .add(subject.getId());
            }
        }
        List<Long> result = new ArrayList<>();
        Set<Long> visited = new HashSet<>();
        collect(subjectId, childrenByParent, result, visited);
        return result;
    }

    private static void collect(Long id, Map<Long, List<Long>> childrenByParent,
            List<Long> result, Set<Long> visited)
    {
        if (!visited.add(id))
        {
            return;
        }
        result.add(id);
        for (Long child : childrenByParent.getOrDefault(id, List.of()))
        {
            collect(child, childrenByParent, result, visited);
        }
    }
}
