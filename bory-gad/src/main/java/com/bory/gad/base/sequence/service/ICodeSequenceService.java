package com.bory.gad.base.sequence.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.base.sequence.dto.CodeSequenceCreateRequest;
import com.bory.gad.base.sequence.dto.CodeSequenceNextRequest;
import com.bory.gad.base.sequence.dto.CodeSequenceQuery;
import com.bory.gad.base.sequence.dto.CodeSequenceUpdateRequest;
import com.bory.gad.base.sequence.vo.CodeSequenceNextVO;
import com.bory.gad.base.sequence.vo.CodeSequenceVO;

/** GAD 公共编码流水服务：流水维护与并发生成下一业务编码。 */
public interface ICodeSequenceService {

    IPage<CodeSequenceVO> page(CodeSequenceQuery query);

    CodeSequenceVO detail(Long id);

    CodeSequenceVO create(CodeSequenceCreateRequest request);

    CodeSequenceVO update(Long id, CodeSequenceUpdateRequest request);

    CodeSequenceNextVO next(CodeSequenceNextRequest request);
}
