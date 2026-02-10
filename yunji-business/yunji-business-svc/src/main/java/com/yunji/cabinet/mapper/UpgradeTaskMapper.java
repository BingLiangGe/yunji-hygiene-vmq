package com.yunji.cabinet.mapper;


import com.github.yulichang.base.MPJBaseMapper;
import com.yunji.cabinet.domain.UpgradeTaskDO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.Date;

public interface UpgradeTaskMapper extends MPJBaseMapper<UpgradeTaskDO> {
    @Select({"UPDATE tt_upgrade_task ts SET ts.task_status = 3,ts.close_time = NOW() " ,
            " WHERE ts.task_code = ( SELECT task_code FROM tb_upgrade_info WHERE info_id=#{infoId}) " ,
            " AND NOT EXISTS ( SELECT  inf.info_id FROM tb_upgrade_info inf WHERE ts.task_code = inf.task_code" ,
            " AND inf.info_status IN (0,1,2) )"})
    void finishTask(Long infoId);

    @Select({"UPDATE tt_upgrade_task ts SET ts.task_status = 2,ts.start_time = NOW() " ,
            " WHERE ts.task_code = (SELECT task_code FROM tb_upgrade_info WHERE info_id=#{infoId}) " ,
            " AND ts.task_status IN (1) "})
    void startUpgrade(Long infoId);


    /**
     *  CAS：只允许 task_status=1 -> 2
     */
    @Update(
            "UPDATE tt_upgrade_task ts " +
                    "   SET ts.task_status = 2, " +
                    "       ts.start_time  = #{now} " +
                    " WHERE ts.task_code = (SELECT task_code FROM tb_upgrade_info WHERE info_id = #{infoId}) " +
                    "   AND ts.task_status IN (1)"
    )
    int startUpgradeCas(@Param("infoId") Long infoId, @Param("now") Date now);

    /**
     *  CAS：只允许 task_status IN (1,2) -> 3
     * 且 NOT EXISTS 未完成 info（0,1,2）
     */
    @Update(
            "UPDATE tt_upgrade_task ts " +
                    "   SET ts.task_status = 3, " +
                    "       ts.close_time  = #{now} " +
                    " WHERE ts.task_code = (SELECT task_code FROM tb_upgrade_info WHERE info_id = #{infoId}) " +
                    "   AND ts.task_status IN (1,2) " +
                    "   AND NOT EXISTS ( " +
                    "        SELECT 1 " +
                    "          FROM tb_upgrade_info inf " +
                    "         WHERE inf.task_code = ts.task_code " +
                    "           AND inf.info_status IN (0,1,2) " +
                    "   )"
    )
    int finishTaskCas(@Param("infoId") Long infoId, @Param("now") Date now);

}
