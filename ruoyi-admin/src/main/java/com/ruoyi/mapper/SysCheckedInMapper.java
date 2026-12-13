package com.ruoyi.mapper;

import java.util.List;
import com.ruoyi.domain.SysCheckedIn;

/**
 * 考勤打卡Mapper接口
 * 
 * @author ruoyi
 * @date 2026-05-07
 */
public interface SysCheckedInMapper 
{
    SysCheckedIn lockActiveUserForAttendance(String loginName);

    boolean hasAttendanceOnDate(SysCheckedIn attendance);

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
     * 删除考勤打卡
     * 
     * @param id 考勤打卡主键
     * @return 结果
     */
    public int deleteSysCheckedInById(Long id);

    /**
     * 批量删除考勤打卡
     * 
     * @param ids 需要删除的数据主键集合
     * @return 结果
     */
    public int deleteSysCheckedInByIds(String[] ids);
}
