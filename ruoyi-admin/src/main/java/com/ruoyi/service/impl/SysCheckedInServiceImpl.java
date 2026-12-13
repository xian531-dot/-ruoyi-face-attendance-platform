package com.ruoyi.service.impl;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.mapper.SysCheckedInMapper;
import com.ruoyi.domain.SysCheckedIn;
import com.ruoyi.service.ISysCheckedInService;
import com.ruoyi.common.core.text.Convert;

/**
 * 考勤打卡Service业务层处理
 * 
 * @author ruoyi
 * @date 2026-05-07
 */
@Service
public class SysCheckedInServiceImpl implements ISysCheckedInService 
{
    @Autowired
    private SysCheckedInMapper sysCheckedInMapper;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public String recordFaceAttendance(String loginName)
    {
        // Serialize terminal requests for the same account, including the first check-in of the day.
        SysCheckedIn attendance = sysCheckedInMapper.lockActiveUserForAttendance(loginName);
        if (attendance == null)
        {
            return "unregistered";
        }
        if (sysCheckedInMapper.hasAttendanceOnDate(attendance))
        {
            return "already_recorded";
        }
        sysCheckedInMapper.insertSysCheckedIn(attendance);
        return "recorded";
    }

    /**
     * 查询考勤打卡
     * 
     * @param id 考勤打卡主键
     * @return 考勤打卡
     */
    @Override
    public SysCheckedIn selectSysCheckedInById(Long id)
    {
        return sysCheckedInMapper.selectSysCheckedInById(id);
    }

    /**
     * 查询考勤打卡列表
     * 
     * @param sysCheckedIn 考勤打卡
     * @return 考勤打卡
     */
    @Override
    public List<SysCheckedIn> selectSysCheckedInList(SysCheckedIn sysCheckedIn)
    {
        return sysCheckedInMapper.selectSysCheckedInList(sysCheckedIn);
    }

    /**
     * 新增考勤打卡
     * 
     * @param sysCheckedIn 考勤打卡
     * @return 结果
     */
    @Override
    public int insertSysCheckedIn(SysCheckedIn sysCheckedIn)
    {
        return sysCheckedInMapper.insertSysCheckedIn(sysCheckedIn);
    }

    /**
     * 修改考勤打卡
     * 
     * @param sysCheckedIn 考勤打卡
     * @return 结果
     */
    @Override
    public int updateSysCheckedIn(SysCheckedIn sysCheckedIn)
    {
        return sysCheckedInMapper.updateSysCheckedIn(sysCheckedIn);
    }

    /**
     * 批量删除考勤打卡
     * 
     * @param ids 需要删除的考勤打卡主键
     * @return 结果
     */
    @Override
    public int deleteSysCheckedInByIds(String ids)
    {
        return sysCheckedInMapper.deleteSysCheckedInByIds(Convert.toStrArray(ids));
    }

    /**
     * 删除考勤打卡信息
     * 
     * @param id 考勤打卡主键
     * @return 结果
     */
    @Override
    public int deleteSysCheckedInById(Long id)
    {
        return sysCheckedInMapper.deleteSysCheckedInById(id);
    }
}
