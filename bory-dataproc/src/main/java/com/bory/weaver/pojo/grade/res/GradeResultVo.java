
package com.bory.weaver.pojo.grade.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.grade.res.vo.Grade;

import java.util.List;

public class GradeResultVo
extends MessageResult {
    private List<Grade> grade;

    public List<Grade> getGrade() {
        return this.grade;
    }

    public void setGrade(List<Grade> grade) {
        this.grade = grade;
    }
}

