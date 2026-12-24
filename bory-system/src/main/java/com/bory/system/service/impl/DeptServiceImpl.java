package com.bory.system.service.impl;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.annotation.DataScope;
import com.bory.common.constant.UserConstants;
import com.bory.common.core.domain.TreeSelect;
import com.bory.common.core.domain.entity.Dept;
import com.bory.common.core.domain.entity.Role;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.spring.SpringUtils;
import com.bory.system.mapper.DeptMapper;
import com.bory.system.mapper.RoleMapper;
import com.bory.system.organization.IOrgWriteGateway;
import com.bory.system.service.IDeptService;

/**
 * 部门管理 服务实现（P3 起读走 hr_org 兼容层，写走统一组织域网关）
 *
 * @author bory
 */
@Service
public class DeptServiceImpl implements IDeptService
{
    @Autowired
    private DeptMapper deptMapper;

    @Autowired
    private RoleMapper roleMapper;

    /** 查询列表/树默认只返回正常状态；显式传 status 可查停用，内部权限校验用 includeDisabled 绕过默认过滤 */
    private static final String STATUS_NORMAL = "0";

    private static final String PARAM_INCLUDE_DISABLED = "includeDisabled";

    @Autowired
    private IOrgWriteGateway orgWriteGateway;

    @Value("${bory.hrm.company-id:1}")
    private Long companyId;

    private Long currentCompanyId()
    {
        return companyId == null ? 1L : companyId;
    }

    private void applyDefaultActiveFilter(Dept dept)
    {
        if (StringUtils.isEmpty(dept.getStatus())
                && !Boolean.TRUE.equals(dept.getParams().get(PARAM_INCLUDE_DISABLED)))
        {
            dept.setStatus(STATUS_NORMAL);
        }
    }

    /**
     * 查询部门管理数据
     *
     * @param dept 部门信息
     * @return 部门信息集合
     */
    @Override
    @DataScope(deptAlias = "d")
    public List<Dept> selectDeptList(Dept dept)
    {
        dept.getParams().put("companyId", currentCompanyId());
        applyDefaultActiveFilter(dept);
        return deptMapper.selectDeptList(dept);
    }

    /**
     * 分页查询：records 回填到 page 上，total 由拦截器的 count 查询算出
     * <p>
     * @DataScope 这个注解不能省：XML 里的数据范围片段取的是切面写进
     * dept.params 的那段 SQL，注解漏了片段就是空串，分页查询会退化成不带数据权限的全量读取（越权）。
     */
    @Override
    @DataScope(deptAlias = "d")
    public IPage<Dept> selectDeptPage(IPage<Dept> page, Dept dept)
    {
        dept.getParams().put("companyId", currentCompanyId());
        applyDefaultActiveFilter(dept);
        page.setRecords(deptMapper.selectDeptPage(page, dept));
        return page;
    }

    /**
     * 查询部门树结构信息
     *
     * @param dept 部门信息
     * @return 部门树信息集合
     */
    @Override
    public List<TreeSelect> selectDeptTreeList(Dept dept)
    {
        List<Dept> depts = SpringUtils.getAopProxy(this).selectDeptList(dept);
        return buildDeptTreeSelect(depts);
    }

    /**
     * 构建前端所需要树结构
     *
     * @param depts 部门列表
     * @return 树结构列表
     */
    @Override
    public List<Dept> buildDeptTree(List<Dept> depts)
    {
        List<Dept> returnList = new ArrayList<Dept>();
        List<Long> tempList = depts.stream().map(Dept::getDeptId).collect(Collectors.toList());
        for (Dept dept : depts)
        {
            // 如果是顶级节点, 遍历该父节点的所有子节点
            if (!tempList.contains(dept.getParentId()))
            {
                recursionFn(depts, dept);
                returnList.add(dept);
            }
        }
        if (returnList.isEmpty())
        {
            returnList = depts;
        }
        return returnList;
    }

    /**
     * 构建前端所需要下拉树结构
     *
     * @param depts 部门列表
     * @return 下拉树结构列表
     */
    @Override
    public List<TreeSelect> buildDeptTreeSelect(List<Dept> depts)
    {
        List<Dept> deptTrees = buildDeptTree(depts);
        return deptTrees.stream().map(TreeSelect::new).collect(Collectors.toList());
    }

    /**
     * 根据角色ID查询部门树信息
     *
     * @param roleId 角色ID
     * @return 选中部门列表
     */
    @Override
    public List<Long> selectDeptListByRoleId(Long roleId)
    {
        Role role = roleMapper.selectRoleById(roleId);
        return deptMapper.selectDeptListByRoleId(roleId, role.isDeptCheckStrictly(), currentCompanyId());
    }

    /**
     * 根据部门ID查询信息
     *
     * @param deptId 部门ID
     * @return 部门信息
     */
    @Override
    public Dept selectDeptById(Long deptId)
    {
        return deptMapper.selectDeptById(deptId, currentCompanyId());
    }

    /**
     * 根据ID查询所有子部门（正常状态）
     *
     * @param deptId 部门ID
     * @return 子部门数
     */
    @Override
    public int selectNormalChildrenDeptById(Long deptId)
    {
        return deptMapper.selectNormalChildrenDeptById(deptId, currentCompanyId());
    }

    /**
     * 是否存在子节点
     *
     * @param deptId 部门ID
     * @return 结果
     */
    @Override
    public boolean hasChildByDeptId(Long deptId)
    {
        int result = deptMapper.hasChildByDeptId(deptId, currentCompanyId());
        return result > 0;
    }

    /**
     * 查询部门是否存在用户
     *
     * @param deptId 部门ID
     * @return 结果 true 存在 false 不存在
     */
    @Override
    public boolean checkDeptExistUser(Long deptId)
    {
        int result = deptMapper.checkDeptExistUser(deptId);
        return result > 0;
    }

    /**
     * 校验部门名称是否唯一
     *
     * @param dept 部门信息
     * @return 结果
     */
    @Override
    public boolean checkDeptNameUnique(Dept dept)
    {
        Long deptId = StringUtils.isNull(dept.getDeptId()) ? -1L : dept.getDeptId();
        String deptName = dept.getDeptName() == null ? null : dept.getDeptName().trim();
        Dept info = deptMapper.checkDeptNameUnique(deptName, dept.getParentId(), currentCompanyId());
        if (StringUtils.isNotNull(info) && info.getDeptId().longValue() != deptId.longValue())
        {
            return UserConstants.NOT_UNIQUE;
        }
        return UserConstants.UNIQUE;
    }

    /**
     * 校验部门编号是否唯一
     *
     * @param dept 部门信息
     * @return 结果
     */
    @Override
    public boolean checkDeptCodeUnique(Dept dept)
    {
        Long deptId = StringUtils.isNull(dept.getDeptId()) ? -1L : dept.getDeptId();
        Dept info = deptMapper.checkDeptCodeUnique(dept.getDeptCode(), currentCompanyId());
        if (StringUtils.isNotNull(info) && info.getDeptId().longValue() != deptId.longValue())
        {
            return UserConstants.NOT_UNIQUE;
        }
        return UserConstants.UNIQUE;
    }

    /**
     * 校验部门是否有数据权限
     *
     * @param deptId 部门id
     */
    @Override
    public void checkDeptDataScope(Long deptId)
    {
        if (!SecurityUtils.isAdmin() && StringUtils.isNotNull(deptId))
        {
            Dept dept = new Dept();
            dept.setDeptId(deptId);
            dept.getParams().put(PARAM_INCLUDE_DISABLED, Boolean.TRUE);
            List<Dept> depts = SpringUtils.getAopProxy(this).selectDeptList(dept);
            if (StringUtils.isEmpty(depts))
            {
                throw new ServiceException("没有权限访问部门数据！");
            }
        }
    }

    /**
     * 新增保存部门信息（桥接到 HRM 组织域）
     *
     * @param dept 部门信息
     * @return 结果
     */
    @Override
    public int insertDept(Dept dept)
    {
        return orgWriteGateway.insertDept(dept);
    }

    /**
     * 修改保存部门信息（桥接到 HRM 组织域）
     *
     * @param dept 部门信息
     * @return 结果
     */
    @Override
    public int updateDept(Dept dept)
    {
        return orgWriteGateway.updateDept(dept);
    }

    /**
     * 保存部门排序
     *
     * @param deptIds 部门ID数组
     * @param orderNums 排序数组
     */
    @Override
    @Transactional
    public void updateDeptSort(String[] deptIds, String[] orderNums)
    {
        try
        {
            orgWriteGateway.updateDeptSort(deptIds, orderNums);
        }
        catch (Exception e)
        {
            if (e instanceof ServiceException)
            {
                throw e;
            }
            throw new ServiceException("保存排序异常，请联系管理员");
        }
    }

    /**
     * 删除部门管理信息（桥接到 HRM 组织域）
     *
     * @param deptId 部门ID
     * @return 结果
     */
    @Override
    public int deleteDeptById(Long deptId)
    {
        return orgWriteGateway.deleteDept(deptId);
    }

    /**
     * 递归列表
     */
    private void recursionFn(List<Dept> list, Dept t)
    {
        // 得到子节点列表
        List<Dept> childList = getChildList(list, t);
        t.setChildren(childList);
        for (Dept tChild : childList)
        {
            if (hasChild(list, tChild))
            {
                recursionFn(list, tChild);
            }
        }
    }

    /**
     * 得到子节点列表
     */
    private List<Dept> getChildList(List<Dept> list, Dept t)
    {
        List<Dept> tlist = new ArrayList<Dept>();
        Iterator<Dept> it = list.iterator();
        while (it.hasNext())
        {
            Dept n = (Dept) it.next();
            if (StringUtils.isNotNull(n.getParentId()) && n.getParentId().longValue() == t.getDeptId().longValue())
            {
                tlist.add(n);
            }
        }
        return tlist;
    }

    /**
     * 判断是否有子节点
     */
    private boolean hasChild(List<Dept> list, Dept t)
    {
        return getChildList(list, t).size() > 0;
    }
}
