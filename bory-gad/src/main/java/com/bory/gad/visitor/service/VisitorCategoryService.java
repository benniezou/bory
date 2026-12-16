package com.bory.gad.visitor.service;

import com.bory.gad.visitor.dto.VisitorCategoryRequest;
import com.bory.gad.visitor.vo.VisitorCategoryVO;

import java.util.List;

/**
 * 访客分类字典维护（GAD-05.1）。
 */
public interface VisitorCategoryService {

    List<VisitorCategoryVO> list(Long companyId, String status, String keyword);

    Long create(VisitorCategoryRequest request);

    void update(Long id, VisitorCategoryRequest request);
}
