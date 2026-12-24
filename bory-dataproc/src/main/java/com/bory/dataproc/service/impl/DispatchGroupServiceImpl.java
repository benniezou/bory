package com.bory.dataproc.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.dataproc.domain.DispatchInfo;
import com.bory.dataproc.domain.DispatchGroup;
import com.bory.dataproc.mapper.DispatchGroupMapper;
import com.bory.dataproc.mapper.DispatchInfoMapper;
import com.bory.dataproc.service.IDispatchGroupService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 数据调度-分组树 Service实现
 *
 * @author bory
 */
@Service
public class DispatchGroupServiceImpl implements IDispatchGroupService
{
    @Autowired
    private DispatchGroupMapper diDispatchGroupMapper;

    @Autowired
    private DispatchInfoMapper diDispatchMapper;

    @Override
    public DispatchGroup selectDispatchGroupById(Long id)
    {
        return diDispatchGroupMapper.selectById(id);
    }

    @Override
    public List<DispatchGroup> selectDispatchGroupList(DispatchGroup group)
    {
        return diDispatchGroupMapper.selectList(buildQueryWrapper(group));
    }

    @Override
    public List<DispatchGroup> selectDispatchGroupTree(DispatchGroup group)
    {
        List<DispatchGroup> all = diDispatchGroupMapper.selectList(buildQueryWrapper(group));
        // 按 parentId 分组，一次组装树，避免 N+1
        Map<Long, List<DispatchGroup>> childrenMap = all.stream()
                .collect(Collectors.groupingBy(g -> g.getParentId() == null ? 0L : g.getParentId()));
        for (DispatchGroup g : all)
        {
            g.setChildren(childrenMap.getOrDefault(g.getId(), new ArrayList<>()));
        }
        // 顶级：parentId 为 0/null，或其上级不在结果集中(作为根呈现)
        java.util.Set<Long> ids = all.stream().map(DispatchGroup::getId).collect(Collectors.toSet());
        List<DispatchGroup> roots = new ArrayList<>();
        for (DispatchGroup g : all)
        {
            Long pid = g.getParentId();
            if (pid == null || pid == 0L || !ids.contains(pid))
            {
                roots.add(g);
            }
        }
        return roots;
    }

    @Override
    public int insertDispatchGroup(DispatchGroup group)
    {
        validateName(group, true);
        if (group.getParentId() == null)
        {
            group.setParentId(0L);
        }
        if (group.getOrderNum() == null)
        {
            group.setOrderNum(0);
        }
        if (StringUtils.isEmpty(group.getStatus()))
        {
            group.setStatus("0");
        }
        return diDispatchGroupMapper.insert(group);
    }

    @Override
    public int updateDispatchGroup(DispatchGroup group)
    {
        validateName(group, false);
        // 防环：上级不能是自己或自己的子孙
        if (group.getId() != null && group.getParentId() != null && group.getParentId().equals(group.getId()))
        {
            throw new ServiceException("上级分组不能选择自己");
        }
        return diDispatchGroupMapper.updateById(group);
    }

    @Override
    public int deleteDispatchGroupByIds(Long[] ids)
    {
        if (ids == null || ids.length == 0)
        {
            return 0;
        }
        List<Long> idList = java.util.Arrays.asList(ids);
        // 存在子分组则拒绝
        Long childCount = diDispatchGroupMapper.selectCount(new LambdaQueryWrapper<DispatchGroup>()
                .in(DispatchGroup::getParentId, idList));
        if (childCount != null && childCount > 0)
        {
            throw new ServiceException("请先删除子分组");
        }
        // 分组下存在调度项则拒绝
        Long dispatchCount = diDispatchMapper.selectCount(new LambdaQueryWrapper<DispatchInfo>()
                .in(DispatchInfo::getGroupId, idList));
        if (dispatchCount != null && dispatchCount > 0)
        {
            throw new ServiceException("分组下存在调度项，无法删除");
        }
        return diDispatchGroupMapper.deleteBatchIds(idList);
    }

    /**
     * 分组名称是库里的 NOT NULL 列且无默认值：名称漏传时 MyBatis-Plus 会把它从 INSERT 里省掉，
     * 最终只报“数据处理失败，请联系管理员”。这里提前拦成可读的业务错误，
     * 同时也兜住前端字段名写错（如 groupName）导致 name 丢失的情况。
     */
    private void validateName(DispatchGroup group, boolean required)
    {
        String name = group.getName();
        if (name == null)
        {
            if (required)
            {
                throw new ServiceException("分组名称不能为空");
            }
            return;
        }
        name = name.trim();
        if (name.isEmpty())
        {
            throw new ServiceException("分组名称不能为空");
        }
        if (name.length() > 100)
        {
            throw new ServiceException("分组名称最多 100 字符");
        }
        group.setName(name);
    }

    private LambdaQueryWrapper<DispatchGroup> buildQueryWrapper(DispatchGroup group)
    {
        LambdaQueryWrapper<DispatchGroup> wrapper = new LambdaQueryWrapper<>();
        if (group != null)
        {
            wrapper.like(StringUtils.isNotEmpty(group.getName()), DispatchGroup::getName, group.getName());
            wrapper.eq(StringUtils.isNotEmpty(group.getStatus()), DispatchGroup::getStatus, group.getStatus());
        }
        wrapper.orderByAsc(DispatchGroup::getParentId).orderByAsc(DispatchGroup::getOrderNum).orderByAsc(DispatchGroup::getId);
        return wrapper;
    }
}
