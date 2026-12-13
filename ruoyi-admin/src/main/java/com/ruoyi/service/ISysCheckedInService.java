package com.ruoyi.service;

import java.util.List;
import com.ruoyi.domain.SysCheckedIn;

/**
 * 考勤打卡Service接口
 * 
 * @author ruoyi
 * @date 2026-05-07
 */
public interface ISysCheckedInService 
{
    /** Insert the first verified check-in for this account on the database's local day. */
    String recordFaceAttendance(String loginName);

    /**
     * 查询考勤打卡
     * 
     * @param id 考勤打卡主键
     * @return 考勤打卡
     */
    public SysCheckedIn selectSysCheckedInById(Long id);

    /**
     * 查询考勤打卡列表
     * 
     * @param sysCheckedIn 考勤打卡
     * @return 考勤打卡集合
     */
    public List<SysCheckedIn> selectSysCheckedInList(SysCheckedIn sysCheckedIn);

    /**
     * 新增考勤打卡
     * 
     * @param sysCheckedIn 考勤打卡
     * @return 结果
     */
    public int insertSysCheckedIn(SysCheckedIn sysCheckedIn);

    /**
     * 修改考勤打卡
     * 
     * @param sysCheckedIn 考勤打卡
     * @return 结果
     */
    public int updateSysCheckedIn(SysCheckedIn sysCheckedIn);

    /**
     * 批量删除考勤打卡
     * 
     * @param ids 需要删除的考勤打卡主键集合
     * @return 结果
     */
    public int deleteSysCheckedInByIds(String ids);

    /**
     * 删除考勤打卡信息
     * 
     * @param id 考勤打卡主键
     * @return 结果
     */
    public int deleteSysCheckedInById(Long id);
}
