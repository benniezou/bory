package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.PurchaseTaskAssignee;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Map;

/** 采购任务参与人 Mapper。 */
@Mapper
public interface PurchaseTaskAssigneeMapper extends BaseMapper<PurchaseTaskAssignee> {

    /** 平台用户快照（登录名/显示名），仅取有效在职用户。 */
    @Select("SELECT u.user_id AS userId, u.user_name AS userName, u.nick_name AS nickName FROM sys_user u"
            + " WHERE u.user_id = #{userId} AND u.del_flag = '0' AND u.status = '0' LIMIT 1")
    Map<String, Object> selectUserSnapshot(@Param("userId") Long userId);
}
