package com.bory.fms.service;

import java.util.List;
import com.bory.fms.domain.FmGlSubject;
import com.bory.fms.domain.FmGlSubjectAuxRule;
import com.bory.fms.domain.dto.SubjectAuxRuleSaveRequest;

/** 会计科目服务 */
public interface IFmSubjectService
{
    /** 平铺列表（按科目编码升序），enabledOnly=true 只取启用科目 */
    List<FmGlSubject> selectAll(boolean enabledOnly);

    /** 树形结构（只含启用科目常用于下拉；传 false 返回全部） */
    List<FmGlSubject> selectTree(boolean enabledOnly);

    FmGlSubject selectById(Long id);

    /** 凭证保存用：要求存在且为启用末级科目 */
    FmGlSubject requireEnabledLeaf(Long id);

    Long create(FmGlSubject subject);

    void update(FmGlSubject subject);

    void delete(Long id);

    void updateEnabled(Long id, Integer enabled);

    List<FmGlSubjectAuxRule> selectAuxRules(Long subjectId);

    void saveAuxRules(Long subjectId, List<SubjectAuxRuleSaveRequest.Item> rules);
}
