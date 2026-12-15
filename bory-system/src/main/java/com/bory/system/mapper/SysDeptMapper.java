package com.bory.system.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.common.core.domain.entity.SysDept;

/**
 * 部门管理 数据层（P3 起只读兼容层，数据源为 hr_org + hr_org_closure）。
 * <p>写操作统一走 IOrgWriteGateway -> HRM IOrganizationService，本 Mapper 不再提供 sys_dept 写语句。</p>
 *
 * @author bory
 */
public interface SysDeptMapper
{
    /**
     * 查询部门管理数据（调用前须在 dept.params 放入 companyId）
     *
     * @param dept 部门信息
     * @return 部门信息集合
     */
    public List<SysDept> selectDeptList(SysDept dept);

    /**
     * 分页查询部门列表
     * <p>
     * page 必须是**第一个**参数：MP 的分页拦截器只在方法签名里出现 IPage 时才改写 SQL，
     * 少了它这条就是全表查询且不报错。
     * 查询对象要加 @Param：多参数方法会被打包成 ParamMap，XML 里的裸属性名（#{deptName}）
     * 解析不到，且 test 条件会静默恒假（闸门 R27）。
     * 数据权限片段 ${dept.params.dataScope} 必须保留，丢了就是越权读取（闸门 R20）。
     * selectDeptList 保留给树形结构与不分页场景用（treeselect / list 都靠它拼树）。
     */
    public List<SysDept> selectDeptPage(IPage<SysDept> page, @Param("dept") SysDept dept);

    /**
     * 根据角色ID查询部门树信息
     *
     * @param roleId 角色ID
     * @param deptCheckStrictly 部门树选择项是否关联显示
     * @param companyId 公司ID
     * @return 选中部门列表
     */
    public List<Long> selectDeptListByRoleId(@Param("roleId") Long roleId, @Param("deptCheckStrictly") boolean deptCheckStrictly,
                                             @Param("companyId") Long companyId);

    /**
     * 根据部门ID查询信息
     *
     * @param deptId 部门ID
     * @param companyId 公司ID
     * @return 部门信息
     */
    public SysDept selectDeptById(@Param("deptId") Long deptId, @Param("companyId") Long companyId);

    /**
     * 根据ID查询所有子部门（正常状态）
     *
     * @param deptId 部门ID
     * @param companyId 公司ID
     * @return 子部门数
     */
    public int selectNormalChildrenDeptById(@Param("deptId") Long deptId, @Param("companyId") Long companyId);

    /**
     * 是否存在子节点
     *
     * @param deptId 部门ID
     * @param companyId 公司ID
     * @return 结果
     */
    public int hasChildByDeptId(@Param("deptId") Long deptId, @Param("companyId") Long companyId);

    /**
     * 查询部门是否存在用户
     *
     * @param deptId 部门ID
     * @return 结果
     */
    public int checkDeptExistUser(Long deptId);

    /**
     * 校验部门名称是否唯一
     *
     * @param deptName 部门名称
     * @param parentId 父部门ID
     * @param companyId 公司ID
     * @return 结果
     */
    public SysDept checkDeptNameUnique(@Param("deptName") String deptName, @Param("parentId") Long parentId,
                                       @Param("companyId") Long companyId);

    /**
     * 校验部门编号是否唯一
     *
     * @param deptCode 部门编号
     * @param companyId 公司ID
     * @return 结果
     */
    public SysDept checkDeptCodeUnique(@Param("deptCode") String deptCode, @Param("companyId") Long companyId);
}
