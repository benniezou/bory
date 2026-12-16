package com.bory.web.controller.gad.visitor;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.visitor.constants.VisitorPermissions;
import com.bory.gad.visitor.dto.VisitorContactRequest;
import com.bory.gad.visitor.dto.VisitorIdentityRevealRequest;
import com.bory.gad.visitor.dto.VisitorMergeRequest;
import com.bory.gad.visitor.dto.VisitorProfileQuery;
import com.bory.gad.visitor.dto.VisitorProfileUpdateRequest;
import com.bory.gad.visitor.dto.VisitorQualificationRequest;
import com.bory.gad.visitor.service.VisitorProfileService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * GAD-05.1 访客档案接口。
 *
 * <p>列表与详情只返回脱敏数据（证件号/手机号掩码），敏感明文仅通过带有查看原因与数据访问审计的
 * reveal 端点获取。
 */
@RestController
@RequestMapping("/gad/visitor/profile")
public class VisitorProfileController extends BaseController {

    private final VisitorProfileService profileService;

    public VisitorProfileController(VisitorProfileService profileService) {
        this.profileService = profileService;
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.PROFILE_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VisitorProfileQuery query) {
        return getDataTable(profileService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.PROFILE_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(profileService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.PROFILE_EDIT + "')")
    @Log(title = "访客档案编辑", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VisitorProfileUpdateRequest request) {
        profileService.update(id, request);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.PROFILE_MERGE + "')")
    @Log(title = "访客档案合并", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/merge")
    public AjaxResult merge(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestParam("version") Integer version,
                            @RequestBody VisitorMergeRequest request) {
        profileService.merge(companyId, id, version, request);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.PROFILE_REMOVE + "')")
    @Log(title = "访客档案删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version) {
        profileService.remove(companyId, id, version);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.IDENTITY_VIEW + "')")
    @GetMapping("/{id}/identities")
    public AjaxResult listIdentities(@PathVariable("id") Long id,
                                     @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(profileService.listIdentities(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.IDENTITY_REVEAL + "')")
    @PostMapping("/{id}/identities/{identityId}/reveal")
    public AjaxResult revealIdentity(@PathVariable("id") Long id,
                                     @PathVariable("identityId") Long identityId,
                                     @RequestBody VisitorIdentityRevealRequest request) {
        return AjaxResult.success(profileService.revealIdentity(
                request.getCompanyId(), id, identityId, request.getReason()));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.IDENTITY_REVEAL + "')")
    @PostMapping("/{id}/mobile/reveal")
    public AjaxResult revealMobile(@PathVariable("id") Long id,
                                   @RequestBody VisitorIdentityRevealRequest request) {
        return AjaxResult.success(profileService.revealMobile(
                request.getCompanyId(), id, request.getReason()));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.PROFILE_QUERY + "')")
    @GetMapping("/{id}/qualifications")
    public AjaxResult listQualifications(@PathVariable("id") Long id,
                                         @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(profileService.listQualifications(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.QUALIFICATION_MANAGE + "')")
    @Log(title = "访客资质新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{id}/qualifications")
    public AjaxResult createQualification(@PathVariable("id") Long id,
                                          @RequestBody VisitorQualificationRequest request) {
        return AjaxResult.success(profileService.createQualification(id, request));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.QUALIFICATION_MANAGE + "')")
    @Log(title = "访客资质修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/qualifications/{qualificationId}")
    public AjaxResult updateQualification(@PathVariable("id") Long id,
                                          @PathVariable("qualificationId") Long qualificationId,
                                          @RequestBody VisitorQualificationRequest request) {
        profileService.updateQualification(id, qualificationId, request);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.QUALIFICATION_MANAGE + "')")
    @Log(title = "访客资质删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}/qualifications/{qualificationId}")
    public AjaxResult removeQualification(@PathVariable("id") Long id,
                                          @PathVariable("qualificationId") Long qualificationId,
                                          @RequestParam("companyId") Long companyId,
                                          @RequestParam("version") Integer version) {
        profileService.removeQualification(companyId, id, qualificationId, version);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.PROFILE_QUERY + "')")
    @GetMapping("/{id}/contacts")
    public AjaxResult listContacts(@PathVariable("id") Long id,
                                   @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(profileService.listContacts(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.CONTACT_MANAGE + "')")
    @Log(title = "访客单位联系人新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{id}/contacts")
    public AjaxResult createContact(@PathVariable("id") Long id,
                                    @RequestBody VisitorContactRequest request) {
        return AjaxResult.success(profileService.createContact(id, request));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.CONTACT_MANAGE + "')")
    @Log(title = "访客单位联系人修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/contacts/{contactId}")
    public AjaxResult updateContact(@PathVariable("id") Long id,
                                    @PathVariable("contactId") Long contactId,
                                    @RequestBody VisitorContactRequest request) {
        profileService.updateContact(id, contactId, request);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.CONTACT_MANAGE + "')")
    @Log(title = "访客单位联系人删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}/contacts/{contactId}")
    public AjaxResult removeContact(@PathVariable("id") Long id,
                                    @PathVariable("contactId") Long contactId,
                                    @RequestParam("companyId") Long companyId,
                                    @RequestParam("version") Integer version) {
        profileService.removeContact(companyId, id, contactId, version);
        return AjaxResult.success();
    }
}
