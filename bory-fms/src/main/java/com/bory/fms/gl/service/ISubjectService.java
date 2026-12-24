package com.bory.fms.gl.service;

import java.util.List;
import com.bory.fms.gl.domain.GlSubject;
import com.bory.fms.gl.domain.GlSubjectAuxRule;
import com.bory.fms.gl.domain.dto.SubjectAuxRuleSaveRequest;

/** 会计科目服务 */
public interface ISubjectService
{
    /** 平铺列表（按科目编码升序），enabledOnly=true 只取启用科目 */
    List<GlSubject> selectAll(boolean enabledOnly);

    /** 树形结构（只含启用科目常用于下拉；传 false 返回全部） */
    List<GlSubject> selectTree(boolean enabledOnly);

    GlSubject selectById(Long id);

    /** 凭证保存用：要求存在且为启用末级科目 */
    GlSubject requireEnabledLeaf(Long id);

    Long create(GlSubject subject);

    void update(GlSubject subject);

    void delete(Long id);

    void updateEnabled(Long id, Integer enabled);

    List<GlSubjectAuxRule> selectAuxRules(Long subjectId);

    void saveAuxRules(Long subjectId, List<SubjectAuxRuleSaveRequest.Item> rules);
}
