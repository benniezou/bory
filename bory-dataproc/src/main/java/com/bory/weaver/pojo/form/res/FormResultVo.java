
package com.bory.weaver.pojo.form.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.form.res.vo.*;

import java.util.List;

public class FormResultVo
extends MessageResult {
    private Long reportId;
    private List<FormCategory> formCategories;
    private List<FormCategory> forms;
    private List<FormField> formFields;
    private Integer nextPage;
    private Integer pageNo;
    private Integer pageSize;
    private List<FormData> formDatas;
    private DataReport dataReport;
    private FormData formData;
    private List<DataReport> reports;
    private List<FormData> delList;
    private List<FormData> updateList;
    private List<FormData> addList;
    private String formId;
    private List<FieldOption> fieldOptionList;
    private String userid;
    private String fieldId;

    public String getFormId() {
        return this.formId;
    }

    public void setFormId(String formId) {
        this.formId = formId;
    }

    public List<FieldOption> getFieldOptionList() {
        return this.fieldOptionList;
    }

    public void setFieldOptionList(List<FieldOption> fieldOptionList) {
        this.fieldOptionList = fieldOptionList;
    }

    public String getUserid() {
        return this.userid;
    }

    public void setUserid(String userid) {
        this.userid = userid;
    }

    public String getFieldId() {
        return this.fieldId;
    }

    public void setFieldId(String fieldId) {
        this.fieldId = fieldId;
    }

    public List<FormData> getDelList() {
        return this.delList;
    }

    public void setDelList(List<FormData> delList) {
        this.delList = delList;
    }

    public List<FormData> getUpdateList() {
        return this.updateList;
    }

    public void setUpdateList(List<FormData> updateList) {
        this.updateList = updateList;
    }

    public List<FormData> getAddList() {
        return this.addList;
    }

    public void setAddList(List<FormData> addList) {
        this.addList = addList;
    }

    public List<DataReport> getReports() {
        return this.reports;
    }

    public void setReports(List<DataReport> reports) {
        this.reports = reports;
    }

    public Long getReportId() {
        return this.reportId;
    }

    public void setReportId(Long reportId) {
        this.reportId = reportId;
    }

    public List<FormCategory> getFormCategories() {
        return this.formCategories;
    }

    public void setFormCategories(List<FormCategory> formCategories) {
        this.formCategories = formCategories;
    }

    public List<FormCategory> getForms() {
        return this.forms;
    }

    public void setForms(List<FormCategory> forms) {
        this.forms = forms;
    }

    public List<FormField> getFormFields() {
        return this.formFields;
    }

    public void setFormFields(List<FormField> formFields) {
        this.formFields = formFields;
    }

    public Integer getNextPage() {
        return this.nextPage;
    }

    public void setNextPage(Integer nextPage) {
        this.nextPage = nextPage;
    }

    public Integer getPageNo() {
        return this.pageNo;
    }

    public void setPageNo(Integer pageNo) {
        this.pageNo = pageNo;
    }

    public Integer getPageSize() {
        return this.pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }

    public List<FormData> getFormDatas() {
        return this.formDatas;
    }

    public void setFormDatas(List<FormData> formDatas) {
        this.formDatas = formDatas;
    }

    public DataReport getDataReport() {
        return this.dataReport;
    }

    public void setDataReport(DataReport dataReport) {
        this.dataReport = dataReport;
    }

    public FormData getFormData() {
        return this.formData;
    }

    public void setFormData(FormData formData) {
        this.formData = formData;
    }
}

