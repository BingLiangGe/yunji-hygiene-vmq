package com.yunji.cabinet.dao.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.github.yulichang.wrapper.MPJLambdaWrapper;
import com.yunji.cabinet.bo.UpgradeInfoListBO;
import com.yunji.cabinet.dao.IUpgradeInfoDao;
import com.yunji.cabinet.domain.ContainerDO;
import com.yunji.cabinet.domain.UpgradeInfoDO;
import com.yunji.cabinet.enums.UpgradeTaskStatus;
import com.yunji.cabinet.mapper.UpgradeInfoMapper;
import com.yunji.cabinet.params.UpgradeInfoParam;
import com.yunji.common.base.BaseDaoImpl;
import com.yunji.common.base.IModifyStatusBaseBO;
import com.yunji.common.constant.LogicCode;
import com.yunji.common.utils.Pair;
import com.yunji.common.utils.TimeUtils;
import com.yunji.common.utils.bean.BeanUtils;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

@Repository
public class UpgradeInfoDaoImpl extends BaseDaoImpl<UpgradeInfoMapper, UpgradeInfoDO> implements IUpgradeInfoDao {
    @Override
    public boolean checkWaitInfo(String taskCode) {
        return lambdaQuery().eq(UpgradeInfoDO::getTaskCode, taskCode).eq(UpgradeInfoDO::getInfoStatus, UpgradeTaskStatus.TO_BE_START.getCode()).exists();
    }

    @Override
    public boolean startTask(Long infoId) {
        return update(new LambdaUpdateWrapper<UpgradeInfoDO>()
                .set(UpgradeInfoDO::getStartTime, TimeUtils.getNowDate())
                .set(UpgradeInfoDO::getInfoStatus, UpgradeTaskStatus.IN_PROGRESS.getCode())
                .eq(UpgradeInfoDO::getInfoId, infoId));
    }

    @Override
    public List<UpgradeInfoDO> search(UpgradeInfoListBO bo) {
        return list(new LambdaQueryWrapper<UpgradeInfoDO>()
                .eq(BeanUtils.isNotNull(bo.getTaskCode()), UpgradeInfoDO::getTaskCode, bo.getTaskCode())
                .in(BeanUtils.isNotNull(bo.getCodeList()), UpgradeInfoDO::getTaskCode, bo.getCodeList())
                .eq(BeanUtils.isNotNull(bo.getWhetherRetry()), UpgradeInfoDO::getWhetherRetry, bo.getWhetherRetry()));
    }

    @Override
    public List<UpgradeInfoDO> getUpgradeInfoList(UpgradeInfoListBO bo) {
        MPJLambdaWrapper<UpgradeInfoDO> wrapper = new MPJLambdaWrapper<>();
        return selectJoinList(UpgradeInfoDO.class, wrapper.selectAll(UpgradeInfoDO.class)
                .leftJoin(ContainerDO.class, ContainerDO::getContainerId, UpgradeInfoDO::getContainerId)
                .eq(ContainerDO::getOnlineStatus, LogicCode.YES)
                .eq(BeanUtils.isNotNull(bo.getTaskCode()), UpgradeInfoDO::getTaskCode, bo.getTaskCode())
                .in(BeanUtils.isNotNull(bo.getCodeList()), UpgradeInfoDO::getTaskCode, bo.getCodeList())
                .eq(BeanUtils.isNotNull(bo.getWhetherRetry()), UpgradeInfoDO::getWhetherRetry, bo.getWhetherRetry()));
    }

    @Override
    public boolean isCompleted(String taskCode) {
        return lambdaQuery().eq(UpgradeInfoDO::getTaskCode, taskCode).ne(UpgradeInfoDO::getInfoStatus, UpgradeTaskStatus.BE_FINISHED.getCode()).exists();
    }

    @Override
    public boolean modifyStatus(IModifyStatusBaseBO<Long> iModifyStatusBaseBO) {
        return modifyStatusById(iModifyStatusBaseBO, UpgradeInfoDO::getInfoId, UpgradeInfoDO::getInfoStatus);
    }

    @Override
    public List<Pair<String, Long>> searchUpgradeImei(String taskCode) {
        List<UpgradeInfoDO> list = lambdaQuery().eq(UpgradeInfoDO::getTaskCode, taskCode).select(UpgradeInfoDO::getChipImei)
                .list();
        return list.stream().map(a -> new Pair<>(a.getChipImei(), a.getInfoId())).collect(Collectors.toList());
    }

    @Override
    public Long getFileIdByInfoId(Long infoId) {
        return lambdaQuery().eq(UpgradeInfoDO::getInfoId, infoId).select(UpgradeInfoDO::getFileId).oneOpt()
                .map(UpgradeInfoDO::getFileId).orElse(null);
    }

    @Override
    public Long selectFileIdByInfoId(Long infoId) {
        return lambdaQuery().eq(UpgradeInfoDO::getInfoId, infoId).select(UpgradeInfoDO::getFileId).oneOpt()
                .map(UpgradeInfoDO::getFileId).orElse(null);
    }


    @Override
    public Integer countNumsByStatus(String taskCode, Integer status) {
        return lambdaQuery().eq(UpgradeInfoDO::getTaskCode, taskCode).eq(UpgradeInfoDO::getInfoStatus, status).count().intValue();
    }

    @Override
    public List<UpgradeInfoDO> searchPageList(UpgradeInfoParam param) {
        return pageList(param, new LambdaQueryWrapper<UpgradeInfoDO>()
                .eq(BeanUtils.isNotNull(param.getTaskCode()), UpgradeInfoDO::getTaskCode, param.getTaskCode())
                .eq(BeanUtils.isNotNull(param.getInfoStatus()), UpgradeInfoDO::getInfoStatus, param.getInfoStatus())
                .like(BeanUtils.isNotNull(param.getVersion()), UpgradeInfoDO::getVersion, param.getVersion())
                .like(BeanUtils.isNotNull(param.getChipType()), UpgradeInfoDO::getChipType, param.getChipType())
                .like(BeanUtils.isNotNull(param.getSiteName()), UpgradeInfoDO::getSiteName, param.getSiteName())
                .like(BeanUtils.isNotNull(param.getAgentName()), UpgradeInfoDO::getAgentName, param.getAgentName())
                .like(BeanUtils.isNotNull(param.getContainerName()), UpgradeInfoDO::getContainerName, param.getContainerName()));
    }

    @Override
    public boolean modifyWhetherRetry(IModifyStatusBaseBO bo) {
        return modifyStatusById(bo, UpgradeInfoDO::getInfoId, UpgradeInfoDO::getInfoStatus);
    }

    @Override
    public boolean checkCancel(Long infoId) {
        return lambdaQuery().eq(UpgradeInfoDO::getInfoStatus, UpgradeTaskStatus.BE_CANCEL.getCode()).eq(UpgradeInfoDO::getInfoId, infoId).exists();
    }

    @Override
    public boolean closeTaskByTaskCode(String taskCode) {
        return update(new LambdaUpdateWrapper<UpgradeInfoDO>()
                .set(UpgradeInfoDO::getInfoStatus, UpgradeTaskStatus.BE_CANCEL.getCode())
                .eq(UpgradeInfoDO::getTaskCode, taskCode));
    }



    @Override
    public int startUpgradeCas(Long infoId, Integer code, Date now) {
        if (infoId == null || infoId <= 0) {
            return 0;
        }

        // now 为空就用统一工具时间
        Date time = (now != null) ? now : TimeUtils.getNowDate();

        // code 为空时：默认只允许 TO_BE_START -> IN_PROGRESS
        Integer expectStatus = (code != null) ? code : UpgradeTaskStatus.TO_BE_START.getCode();

        LambdaUpdateWrapper<UpgradeInfoDO> uw = new LambdaUpdateWrapper<UpgradeInfoDO>()
                .set(UpgradeInfoDO::getStartTime, time)
                .set(UpgradeInfoDO::getInfoStatus, UpgradeTaskStatus.IN_PROGRESS.getCode())
                .eq(UpgradeInfoDO::getInfoId, infoId)
                // CAS：旧状态必须匹配
                .eq(UpgradeInfoDO::getInfoStatus, expectStatus);

        // baseMapper.update 返回影响行数：1=更新成功；0=未更新（已被处理/重复消息/乱序）
        return baseMapper.update(null, uw);
    }

    @Override
    public int finishTaskCas(Long infoId, Integer code, Date now) {
        if (infoId == null || infoId <= 0) {
            return 0;
        }

        Date time = (now != null) ? now : TimeUtils.getNowDate();

        LambdaUpdateWrapper<UpgradeInfoDO> uw = new LambdaUpdateWrapper<UpgradeInfoDO>()
                .set(UpgradeInfoDO::getCloseTime, time)
                .set(UpgradeInfoDO::getInfoStatus, UpgradeTaskStatus.BE_FINISHED.getCode())
                .eq(UpgradeInfoDO::getInfoId, infoId);

        // CAS 条件：
        // - 如果传了 code：就严格要求 info_status == code
        // - 如果没传 code：默认允许 (TO_BE_START, IN_PROGRESS) -> BE_FINISHED（兼容乱序/补偿）
        if (code != null) {
            uw.eq(UpgradeInfoDO::getInfoStatus, code);
        } else {
            uw.in(UpgradeInfoDO::getInfoStatus,
                    UpgradeTaskStatus.TO_BE_START.getCode(),
                    UpgradeTaskStatus.IN_PROGRESS.getCode()
            );
        }

        return baseMapper.update(null, uw);
    }


}
