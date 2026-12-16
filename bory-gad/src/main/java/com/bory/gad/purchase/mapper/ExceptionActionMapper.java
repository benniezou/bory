package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.ExceptionAction;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 异常动作留痕取数（表 gad_exception_action，只追加）。
 *
 * <p>本 Mapper 不提供 UPDATE / DELETE：动作记录是「谁在什么时候做了什么」的原始凭证，
 * 改一条就等于改历史（GAD-02.1.10 §14）。
 */
@Mapper
public interface ExceptionActionMapper extends BaseMapper<ExceptionAction> {

    /** 单张工单的完整动作轨迹，按时间正序（详情页时间线直出）。 */
    @Select("SELECT * FROM gad_exception_action WHERE company_id = #{companyId} AND exception_id = #{exceptionId}"
            + " ORDER BY created_at ASC, id ASC")
    List<ExceptionAction> selectByException(@Param("companyId") Long companyId,
                                            @Param("exceptionId") Long exceptionId);

    /** 该工单的重开次数（以动作记录为准，与主表 reopen_count 互校）。 */
    @Select("SELECT COUNT(1) FROM gad_exception_action WHERE company_id = #{companyId}"
            + " AND exception_id = #{exceptionId} AND action_code = 'REOPEN'")
    long countReopenActions(@Param("companyId") Long companyId, @Param("exceptionId") Long exceptionId);
}
