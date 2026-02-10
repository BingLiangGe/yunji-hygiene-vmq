package com.yunji.cabinet.dao.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.yunji.cabinet.bo.UpgradeTaskListBO;
import com.yunji.cabinet.dao.IUpgradeTaskDao;
import com.yunji.cabinet.domain.UpgradeTaskDO;
import com.yunji.cabinet.enums.UpgradeTaskStatus;
import com.yunji.cabinet.mapper.UpgradeTaskMapper;
import com.yunji.cabinet.params.UpgradeTaskParam;
import com.yunji.common.base.BaseDaoImpl;
import com.yunji.common.base.IModifyStatusBaseBO;
import com.yunji.common.utils.TimeUtils;
import com.yunji.common.utils.bean.BeanUtils;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.List;

@Repository
public class UpgradeTaskDaoImpl extends BaseDaoImpl<UpgradeTaskMapper, UpgradeTaskDO> implements IUpgradeTaskDao {
    @Override
    public boolean modifyStatus(IModifyStatusBaseBO bo) {
        return modifyStatusById(bo, UpgradeTaskDO::getTaskCode, UpgradeTaskDO::getTaskStatus);
    }

    @Override
    public boolean startTask(String taskCode) {
        return update(new LambdaUpdateWrapper<UpgradeTaskDO>()
                .set(UpgradeTaskDO::getStartTime, TimeUtils.getNowDate())
                .eq(UpgradeTaskDO::getTaskCode, taskCode));
    }

    @Override
    public boolean closeTask(String taskCode) {
        return update(new LambdaUpdateWrapper<UpgradeTaskDO>()
                .set(UpgradeTaskDO::getCloseTime, TimeUtils.getNowDate())
                .eq(UpgradeTaskDO::getTaskCode, taskCode));
    }

    @Override
    public List<UpgradeTaskDO> searchPageList(UpgradeTaskParam param) {
        return pageList(param, new LambdaQueryWrapper<UpgradeTaskDO>()
                .eq(BeanUtils.isNotNull(param.getTaskCode()), UpgradeTaskDO::getTaskCode, param.getTaskCode())
                .eq(BeanUtils.isNotNull(param.getChipType()), UpgradeTaskDO::getChipType, param.getChipType())
                .eq(BeanUtils.isNotNull(param.getTaskStatus()), UpgradeTaskDO::getTaskStatus, param.getTaskStatus())
                .like(BeanUtils.isNotNull(param.getTaskName()), UpgradeTaskDO::getTaskName, param.getTaskName())
                .like(BeanUtils.isNotNull(param.getVersion()), UpgradeTaskDO::getVersion, param.getVersion())
                .orderByDesc(UpgradeTaskDO::getCreateTime));
    }

    @Override
    public List<UpgradeTaskDO> search(UpgradeTaskListBO bo) {
        return list(new LambdaQueryWrapper<UpgradeTaskDO>()
                .eq(BeanUtils.isNotNull(bo.getTaskStatus()), UpgradeTaskDO::getTaskStatus, bo.getTaskStatus())
                .orderByAsc(UpgradeTaskDO::getCreateTime));
    }

    @Override
    public boolean isCompleted(String taskCode) {
        return lambdaQuery().eq(UpgradeTaskDO::getTaskCode, taskCode).ne(UpgradeTaskDO::getTaskStatus, UpgradeTaskStatus.BE_FINISHED.getCode()).exists();
    }

    @Override
    public void finishTask(Long infoId) {
        baseMapper.finishTask(infoId);
    }

    @Override
    public void startUpgrade(Long infoId) {
        baseMapper.startUpgrade(infoId);
    }

    /**
     * ✅ CAS：只允许 task_status=TO_BE_START(1) -> IN_PROGRESS(2)
     * 返回影响行数：1=成功更新；0=未更新（可能已被处理/乱序/重复投递）
     */
    @Override
    public int startUpgradeCas(Long infoId, Date now) {
        if (infoId == null || infoId <= 0) return 0;
        if (now == null) now = new Date();
        return baseMapper.startUpgradeCas(infoId, now);
    }

    /**
     * ✅ CAS：只允许 task_status IN (TO_BE_START(1), IN_PROGRESS(2)) -> BE_FINISHED(3)
     * 且 NOT EXISTS(该 task_code 下仍有 info_status IN (0,1,2) 的 upgrade_info)
     * 返回影响行数：1=成功更新；0=未更新（可能还有 info 未完成，或已完成/已取消）
     */
    @Override
    public int finishTaskCas(Long infoId, Date now) {
        if (infoId == null || infoId <= 0) return 0;
        if (now == null) now = new Date();
        return baseMapper.finishTaskCas(infoId, now);
    }
}
