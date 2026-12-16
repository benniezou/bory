package com.bory.mes.production.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mes.production.domain.ProdTeamMember;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 班组成员历史 Mapper（Q090 / BORY-12-0169）。
 * <p>
 * 在组口径（leave_time IS NULL AND del_flag='0'）的守卫查询写在 ProdTeamMemberMapper.xml；
 * 履历列表走 MyBatis-Plus 条件查询。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@Mapper
public interface ProdTeamMemberMapper extends BaseMapper<ProdTeamMember>
{
    /**
     * 同班组同员工的当前在组记录（重复入组守卫），最多一条。
     */
    ProdTeamMember selectActiveMember(@Param("teamId") Long teamId, @Param("employeeId") Long employeeId);

    /**
     * 班组下的在组人员档案ID（删除守卫/在组人数回填用）。
     */
    List<Long> selectActiveEmployeeIds(@Param("teamId") Long teamId);

    /**
     * 入参人员档案中被任意班组当前在组占用的档案ID（人员删除守卫用）。
     */
    List<Long> selectActiveTeamRefEmployeeIds(@Param("employeeIds") List<Long> employeeIds);
}
