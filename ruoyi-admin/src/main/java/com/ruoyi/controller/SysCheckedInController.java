package com.ruoyi.controller;

import java.util.List;
import java.util.Map;

import com.ruoyi.common.constant.UserConstants;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.service.FaceServiceClient;
import com.ruoyi.service.FaceServiceClient.Face;
import com.ruoyi.system.service.ISysUserService;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.domain.SysCheckedIn;
import com.ruoyi.service.ISysCheckedInService;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.utils.poi.ExcelUtil;
import com.ruoyi.common.core.page.TableDataInfo;

/**
 * 考勤打卡Controller
 * 
 * @author ruoyi
 * @date 2026-05-07
 */
@Controller
@RequestMapping("/system/checkedin")
public class SysCheckedInController extends BaseController
{
    private String prefix = "system/checkedin";

    @Autowired
    private ISysCheckedInService sysCheckedInService;
    @Autowired
    private ISysUserService userService;
    @Autowired
    private FaceServiceClient faceService;

    @RequiresPermissions("system:checkedin:view")
    @GetMapping()
    public String checkedin()
    {
        return prefix + "/checkedin";
    }

    /**
     * 查询考勤打卡列表
     */
    @RequiresPermissions("system:checkedin:list")
    @PostMapping("/list")
    @ResponseBody
    public TableDataInfo list(SysCheckedIn sysCheckedIn)
    {
        startPage();
        List<SysCheckedIn> list = sysCheckedInService.selectSysCheckedInList(sysCheckedIn);
        return getDataTable(list);
    }

    /**
     * 导出考勤打卡列表
     */
    @RequiresPermissions("system:checkedin:export")
    @Log(title = "考勤打卡", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    @ResponseBody
    public AjaxResult export(SysCheckedIn sysCheckedIn)
    {
        List<SysCheckedIn> list = sysCheckedInService.selectSysCheckedInList(sysCheckedIn);
        ExcelUtil<SysCheckedIn> util = new ExcelUtil<SysCheckedIn>(SysCheckedIn.class);
        return util.exportExcel(list, "考勤打卡数据");
    }

    /**
     * 新增考勤打卡
     */
    @RequiresPermissions("system:checkedin:manual")
    @GetMapping("/add")
    public String add()
    {
        return prefix + "/add";
    }

    /**
     * 新增保存考勤打卡
     */
    @RequiresPermissions("system:checkedin:manual")
    @Log(title = "手工补录考勤", businessType = BusinessType.INSERT)
    @PostMapping(value = "/add", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    @ResponseBody
    public AjaxResult addSave(SysCheckedIn attendance)
    {
        if (!validManualAttendance(attendance))
        {
            return AjaxResult.error("请填写有效的用户 ID 和考勤时间");
        }
        return toAjax(sysCheckedInService.insertSysCheckedIn(attendance));
    }

    private boolean validManualAttendance(SysCheckedIn attendance)
    {
        return attendance.getUserId() != null && attendance.getTime() != null
                && userService.selectUserById(attendance.getUserId()) != null;
    }

    @RequiresPermissions("system:checkedin:add")
    @PostMapping(value = "/recognize", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            headers = "X-Requested-With=XMLHttpRequest")
    @ResponseBody
    public AjaxResult recognize(@RequestParam("file") MultipartFile file)
    {
        List<Face> faces = faceService.recognize(file);
        String status = "unknown";
        if (faces.isEmpty())
        {
            status = "no_face";
        }
        else if (faces.size() > 1)
        {
            status = "multiple_faces";
        }
        else if (faces.get(0).matched())
        {
            status = sysCheckedInService.recordFaceAttendance(faces.get(0).name());
        }
        return AjaxResult.success(Map.of("faces", faces, "attendanceStatus", status));
    }

    @RequiresPermissions("system:checkedin:enroll")
    @PostMapping(value = "/enroll", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            headers = "X-Requested-With=XMLHttpRequest")
    @ResponseBody
    public AjaxResult enroll(@RequestParam("person_id") String loginName, @RequestParam("file") MultipartFile file)
    {
        if (!FaceServiceClient.validPersonId(loginName))
        {
            return AjaxResult.error("请填写有效的若依登录账号");
        }
        SysUser user = userService.selectUserByLoginName(loginName);
        if (user == null || !UserConstants.NORMAL.equals(user.getStatus()))
        {
            return AjaxResult.error("请输入已启用的若依登录账号");
        }
        int saved = faceService.enroll(user.getLoginName(), file);
        return AjaxResult.success(Map.of("savedCount", saved));
    }

    /**
     * 修改考勤打卡
     */
    @RequiresPermissions("system:checkedin:edit")
    @GetMapping("/edit/{id}")
    public String edit(@PathVariable("id") Long id, ModelMap mmap)
    {
        SysCheckedIn sysCheckedIn = sysCheckedInService.selectSysCheckedInById(id);
        mmap.put("sysCheckedIn", sysCheckedIn);
        return prefix + "/edit";
    }

    /**
     * 修改保存考勤打卡
     */
    @RequiresPermissions("system:checkedin:edit")
    @Log(title = "考勤打卡", businessType = BusinessType.UPDATE)
    @PostMapping("/edit")
    @ResponseBody
    public AjaxResult editSave(SysCheckedIn sysCheckedIn)
    {
        if (sysCheckedIn.getId() == null || !validManualAttendance(sysCheckedIn))
        {
            return AjaxResult.error("请填写有效的用户 ID 和考勤时间");
        }
        return toAjax(sysCheckedInService.updateSysCheckedIn(sysCheckedIn));
    }

    /**
     * 删除考勤打卡
     */
    @RequiresPermissions("system:checkedin:remove")
    @Log(title = "考勤打卡", businessType = BusinessType.DELETE)
    @PostMapping( "/remove")
    @ResponseBody
    public AjaxResult remove(String ids)
    {
        return toAjax(sysCheckedInService.deleteSysCheckedInByIds(ids));
    }

    /**
     * 新增考勤注人员信息
     */
    @RequiresPermissions("system:checkedin:enroll")
    @GetMapping("/register")
    public String register()
    {
        return prefix + "/register";
    }

    /**
     * 新增考勤记录
     */
    @RequiresPermissions("system:checkedin:add")
    @GetMapping("/checkedInNew")
    public String checkedInNew()
    {
        return prefix + "/checkedInNew";
    }
}
