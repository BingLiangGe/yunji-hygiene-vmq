package com.yunji.cabinet.event.listener;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.google.common.base.Joiner;
import com.google.common.collect.Lists;
import com.rabbitmq.client.Channel;
import com.yunji.cabinet.bo.CabinetCellListQueryBO;
import com.yunji.cabinet.cache.CabinetCache;
import com.yunji.cabinet.context.calculate.CabinetCalculate;
import com.yunji.cabinet.device.DeviceCacheCode;
import com.yunji.cabinet.device.DeviceCommandEngine;
import com.yunji.cabinet.device.DeviceConvert;
import com.yunji.cabinet.device.DeviceInfoCache;
import com.yunji.cabinet.domain.ContainerCell;
import com.yunji.cabinet.domain.ContainerDO;
import com.yunji.cabinet.domain.UpgradeFileDO;
import com.yunji.cabinet.dto.device.DeviceCellDetailDTO;
import com.yunji.cabinet.dto.device.UpgradeCommandDTO;
import com.yunji.cabinet.enums.UpgradeTaskStatus;
import com.yunji.cabinet.mapper.CabinetMapper;
import com.yunji.cabinet.service.impl.ContainerCellService;
import com.yunji.cabinet.service.impl.ContainerService;
import com.yunji.cabinet.service.impl.DeviceService;
import com.yunji.common.cache.RedisCache;
import com.yunji.common.constant.DeviceLockCode;
import com.yunji.common.constant.MqQueueConstant;
import com.yunji.common.enums.common.NoticeTypes;
import com.yunji.common.exception.device.DeviceErrorEnum;
import com.yunji.common.model.cache.CabinetCacheDTO;
import com.yunji.common.model.cache.ProductCacheDTO;
import com.yunji.common.utils.ConvertDataUtil;
import com.yunji.common.utils.JsonUtil;
import com.yunji.hygiene.entity.dto.*;
import com.yunji.hygiene.entity.enums.TransStrategyEnum;
import com.yunji.product.cache.ProductCache;
import com.yunji.system.context.SystemUtil;
import com.yunji.system.service.NoticeImeiService;
import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.statement.select.KSQLWindow;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import javax.annotation.Resource;
import java.text.MessageFormat;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;

import static java.util.concurrent.TimeUnit.HOURS;

/**
 * @author : peter-zhu
 * @date : 2025/9/28 17:09
 * @description : TODO
 **/
@Slf4j
@Component("deviceMqListener")
public class DeviceMqListener {

    private static final long EVENT_DIFF_TIME = 10 * 60 * 1000;
    private static final String STATUS_NORMAL = "正常";
    private static final String STATUS_ABNORMAL = "异常";
    private static final String ERROR_EXCEPTION = "商品数量异常";


    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss:SSS");

    /**
     * 睡眠状态缓存时长（小时）
     * - 当设备上报 sleepStatus=1 时，在 Redis 写入 DEVICE_SLEEP:{imei}，TTL=2000 小时
     * - 当设备上报 sleepStatus!=1 时，删除该 key（视为唤醒）
     * <p>
     * 注意：2000 小时 ≈ 83 天，属于“超长睡眠标记”，具体取值应与业务策略一致。
     */
    private static final int SLEEP_HOURS = 2000;

    @Resource
    private ContainerService cabinetService;
    @Resource
    private ContainerCellService cellService;
    @Resource
    private DeviceService deviceService;
    @Resource
    private NoticeImeiService noticeImeiService;

    @Resource
    private CabinetMapper cabinetMapper;

    // -------------------------
    // 手动ACK工具（不影响业务逻辑）
    // -------------------------
    private void ack(Message message, Channel channel) throws Exception {
        if (message == null || channel == null) return;
        MessageProperties props = message.getMessageProperties();
        if (props == null) return;
        long tag = props.getDeliveryTag();
        channel.basicAck(tag, false);
    }

    private String traceId(Message message) {
        if (message == null || message.getMessageProperties() == null) return null;
        MessageProperties props = message.getMessageProperties();
        Object xCid = (props.getHeaders() == null) ? null : props.getHeaders().get("x-correlation-id");
        if (xCid != null) return String.valueOf(xCid);
        // Spring AMQP 里 correlationId 可能是 byte[]，优先用 correlationIdString
        String cid = props.getMessageId();
        if (cid != null) return cid;
        return props.getMessageId();
    }

    // -------------------------
    // 1) 卫生柜状态上报（消费 device.hygiene.queue）
    // -------------------------
    @RabbitListener(queues = MqQueueConstant.Q_DEVICE_HYGIENE)
    public void hygieneReport(HygieneInfoDTO devInfo, Message message, Channel channel) throws Exception {
        String tid = traceId(message);
        try {
            boolean updateEvent = false, eventFinish = false;
            String imei = devInfo.getImei();
            log.info("接收到卫生报告消息，设备IMEI: {}", imei);
            log.info("报告内容: {}", JsonUtil.toJsonString(devInfo));

            if (devInfo.getEventId() != null && devInfo.getEventId() > 0) {
                Date updateTime = deviceService.getUpdateTime(devInfo.getEventId());
                updateTime = updateTime == null ? new Date() : updateTime;
                long diffTime = System.currentTimeMillis() - updateTime.getTime();
                log.debug("事件更新时间与当前时间差: {}", diffTime);
                if (diffTime < EVENT_DIFF_TIME) {
                    updateEvent = true;
                    if (devInfo.getLockStatus() == 1) {
                        eventFinish = true;
                        log.debug("事件已完成，锁定状态: {}", devInfo.getLockStatus());
                    }
                }
            }

            CabinetCacheDTO cabinetDTO = CabinetCache.getCabinet(imei);
            if (cabinetDTO != null) {
                log.info("找到柜子信息，ContainerId: {}", cabinetDTO.getContainerId());
                List<DeviceDetailInfoDTO> infoList = devInfo.getInfoList();
                List<String> errorMsg = Lists.newArrayList();
                Map<Integer, ContainerCell> cellMap = ConvertDataUtil.getDataMap(() ->
                                cellService.search(CabinetCellListQueryBO.builder().containerId(cabinetDTO.getContainerId()).build()),
                        ContainerCell::getOrdinal);

                for (DeviceDetailInfoDTO detailInfo : infoList) {
                    Integer distance = detailInfo.getDistance();
                    Integer motorStatus = detailInfo.getMotorStatus();
                    boolean isInfraredNormal = !distance.equals(-1);
                    boolean isMotorNormal = motorStatus.equals(1);

                    String infraredMessage = isInfraredNormal ? STATUS_NORMAL : STATUS_ABNORMAL;
                    String motorMessage = isMotorNormal ? STATUS_NORMAL : STATUS_ABNORMAL;

                    log.debug("设备格子数据 - 红外状态: {}, 电机状态: {}", infraredMessage, motorMessage);

                    int runtimeStatus = (!isInfraredNormal || !isMotorNormal) ? 0 : 1;
                    if (runtimeStatus == 0) {
                        errorMsg.add(MessageFormat.format(DeviceErrorEnum.CHECKED_202513.getMessage(),
                                detailInfo.getOrdinal(), infraredMessage, motorMessage));
                        log.warn("发现设备异常，Ordinal: {}, InfraredStatus: {}, MotorStatus: {}",
                                detailInfo.getOrdinal(), infraredMessage, motorMessage);
                    }

                    ContainerCell cellPO = cellMap.get(detailInfo.getOrdinal());
                    ProductCacheDTO product = ProductCache.getProduct(cellPO.getProductId());
                    DeviceCellDetailDTO eventQuantity = CabinetCalculate.getEventQuantity(
                            cellPO, detailInfo.getDistance(), cabinetDTO.getTypeHeight(), product);

                    DeviceConvert.setCellMsg(detailInfo, eventQuantity, cellPO);

                    ContainerCell updateCell = new ContainerCell();
                    updateCell.setCellId(cellPO.getCellId());
                    updateCell.setDeviceQuantity(eventQuantity.getDeviceQuantity());
                    updateCell.setDistance(distance);
                    updateCell.setInfraredStatus(isInfraredNormal ? 0 : 1);
                    log.debug("更新格子信息，CellId: {}, DeviceQuantity: {}", cellPO.getCellId(), eventQuantity.getDeviceQuantity());
                    cellService.update(updateCell);
                }

                ContainerDO updateContainer = new ContainerDO();
                updateContainer.setContainerId(cabinetDTO.getContainerId());
                updateContainer.setRssi(devInfo.getRssi());
                updateContainer.setLockStatus(devInfo.getLockStatus());
                updateContainer.setRuntimeStatus(errorMsg.isEmpty() ? 1 : 0);
                updateContainer.setRuntimeError(Joiner.on(',').join(errorMsg));
                cabinetService.update(updateContainer);
                log.info("更新柜子状态，ContainerId: {}, RuntimeStatus: {}, 错误信息: {}",
                        cabinetDTO.getContainerId(), updateContainer.getRuntimeStatus(), updateContainer.getRuntimeError());
            }

            if (updateEvent)
                deviceService.updateEvent(devInfo.getEventId(), JsonUtil.toJsonString(devInfo));
            if (eventFinish)
                deviceService.eventFinish(devInfo.getEventId());
            log.info("设备事件更新完成，EventId: {}", devInfo.getEventId());

            DeviceInfoCache.createInfo(devInfo);
            log.info("设备信息已保存到缓存，IMEI: {}", imei);

            //手动ACK（业务成功）
            ack(message, channel);
            log.info("[MQ][ACK][hygieneReport] queue={}, traceId={}", MqQueueConstant.Q_DEVICE_HYGIENE, tid);
        } catch (Exception e) {
            // ❗不要在这里 ack/nack；直接抛异常给容器，让 retry + DLQ 生效
            log.error("[MQ][FAIL][hygieneReport] queue={}, traceId={}, payload={}",
                    MqQueueConstant.Q_DEVICE_HYGIENE, tid, JsonUtil.toJsonString(devInfo), e);
            throw e;
        }
    }


//    // -------------------------
//    // 2) 湿纸巾状态上报（消费 device.tissue.queue）
//    // -------------------------
//    @RabbitListener(queues = MqQueueConstant.Q_DEVICE_TISSUE)
//    public void tissueReport(WipeDeviceInfoDTO devInfo, Message message, Channel channel) throws Exception {
//        String tid = traceId(message);
//        try {
//            boolean updateEvent = false, eventFinish = false;
//
//            String imei = devInfo.getImei();
//            log.info("接收到湿纸机设备状态上报报告消息，IMEI: {}", imei);
//            log.info("报告内容: {}", JsonUtil.toJsonString(devInfo));
//
//            // ======================================================
//            // 【新增】睡眠状态缓存：写 Redis（与旧 Netty 逻辑保持一致）
//            // key: DEVICE_SLEEP:{imei}
//            // value: new Date()
//            // TTL: 2000 hours
//            // ======================================================
//            syncSleepCache(imei, devInfo.getSleepStatus());
//
//            // ======================================================
//            // 1) 事件逻辑：判断是否更新事件、是否完成事件
//            // ======================================================
//            if (devInfo.getEventId() != null && devInfo.getEventId() > 0) {
//                Date updateTime = deviceService.getUpdateTime(devInfo.getEventId());
//                updateTime = updateTime == null ? new Date() : updateTime;
//                long diffTime = System.currentTimeMillis() - updateTime.getTime();
//                log.debug("湿纸巾事件更新时间与当前时间差: {}", diffTime);
//
//                if (diffTime < EVENT_DIFF_TIME) {
//                    updateEvent = true;
//                    if (devInfo.getInLimitStatus() == 1 && devInfo.getLockStatus() == 1) {
//                        eventFinish = true;
//                    }
//                }
//            }
//
//            // ======================================================
//            // 2) 业务：更新柜子/格子状态
//            // ======================================================
//            CabinetCacheDTO cabinetDTO = CabinetCache.getCabinet(imei);
//            if (cabinetDTO != null) {
//                log.info("找到柜子信息，ContainerId: {}", cabinetDTO.getContainerId());
//
//                ContainerDO updateContainer = new ContainerDO();
//                Integer battleStatus = cabinetDTO.getBattleStatus();
//
//                if (battleStatus == 1 && devInfo.getBattleLevel() <= 30) {
//                    updateContainer.setBattleStatus(0);
//                    updateContainer.setUpdateBattleTime(new Date());
//                    noticeImeiService.noticeImei(imei, NoticeTypes.LOW_BATTLE.getCode());
//                    log.warn("设备电池电量低，IMEI: {}, BattleLevel: {}", imei, devInfo.getBattleLevel());
//                } else if (battleStatus == 0 && devInfo.getBattleLevel() > 30) {
//                    updateContainer.setBattleStatus(1);
//                    updateContainer.setUpdateBattleTime(new Date());
//                }
//
//                updateContainer.setBattleLevel(devInfo.getBattleLevel());
//                updateContainer.setSleepStatus(devInfo.getSleepStatus());
//                updateContainer.setLockStatus(devInfo.getLockStatus());
//                updateContainer.setInLimitStatus(devInfo.getInLimitStatus());
//                updateContainer.setOutLimitStatus(devInfo.getOutLimitStatus());
//                updateContainer.setRssi(devInfo.getRssi());
//
//                log.debug("更新容器状态，BattleStatus: {}, SleepStatus: {}",
//                        updateContainer.getBattleStatus(), updateContainer.getSleepStatus());
//
//                // 这里你原来写的是 cellService.getCell(containerId, 1)
//                ContainerCell cellPO = cellService.getCell(cabinetDTO.getContainerId(), 1);
//                if (cellPO != null) {
//                    ProductCacheDTO product = ProductCache.getProduct(cellPO.getProductId());
//
//                    DeviceCellDetailDTO eventQuantity = CabinetCalculate.getEventQuantity(
//                            cellPO, null, cabinetDTO.getTypeHeight(), product);
//
//                    ContainerCell updateCell = new ContainerCell();
//                    updateCell.setDeviceQuantity(devInfo.getTissueStatus());
//
//                    //  注意：你原代码 devInfo.setProductQuantity(...) 在 update 前后都行
//                    devInfo.setProductQuantity(cellPO.getProductQuantity());
//
//                    cellService.update(updateCell);
//
//                    if ((devInfo.getProductQuantity() > 0 && devInfo.getTissueStatus() == 0) ||
//                            (devInfo.getProductQuantity() == 0 && devInfo.getTissueStatus() == 1)) {
//                        updateContainer.setRuntimeStatus(0);
//                        updateContainer.setRuntimeError(ERROR_EXCEPTION);
//                        noticeImeiService.noticeImei(imei, NoticeTypes.ABNORMAL_DEVICE_WARM.getCode());
//                    } else {
//                        updateContainer.setRuntimeStatus(1);
//                        updateContainer.setRuntimeError("");
//                    }
//
//                    DeviceConvert.setCellMsg(devInfo, eventQuantity, cellPO);
//                } else {
//                    log.error("湿纸巾报告: 找不到格子信息，ContainerId: {}", cabinetDTO.getContainerId());
//                }
//
//                cabinetService.update(updateContainer);
//            }
//
//            // ======================================================
//            // 3) 事件更新/完成/异常开门
//            // ======================================================
//            if (updateEvent) {
//                deviceService.updateEvent(devInfo.getEventId(), JsonUtil.toJsonString(devInfo));
//            }
//            if (eventFinish) {
//                deviceService.eventFinish(devInfo.getEventId());
//            }
//            if (devInfo.getUnexpectedOpen() == 1) {
//                deviceService.addStealEvent(devInfo.getImei(), JsonUtil.toJsonString(devInfo));
//            }
//
//            // ======================================================
//            // 4) 缓存设备信息（你原逻辑）
//            // ======================================================
//            log.info("湿纸巾设备信息更新并保存到缓存，IMEI: {}", imei);
//            DeviceInfoCache.createInfo(devInfo);
//
//            // 手动ACK
//            ack(message, channel);
//            log.info("[MQ][ACK][tissueReport] queue={}, traceId={}", MqQueueConstant.Q_DEVICE_TISSUE, tid);
//
//        } catch (Exception e) {
//            log.error("[MQ][FAIL][tissueReport] queue={}, traceId={}, payload={}",
//                    MqQueueConstant.Q_DEVICE_TISSUE, tid, JsonUtil.toJsonString(devInfo), e);
//            throw e;
//        }
//    }
//
//    /**
//     * 完全按旧 WetWipeInfoReport 写法迁移的“睡眠状态缓存”逻辑
//     * - sleepStatus == 1：写 DEVICE_SLEEP:{imei}，TTL=2000小时
//     * - sleepStatus != 1：删除该 key（视为唤醒）
//     */
//    private void syncSleepCache(String imei, Integer sleepStatus) {
//
//        if (imei == null || imei.isEmpty()) {
//            return;
//        }
//        try {
//            // =========================
//            // 2) 睡眠状态缓存：写 Redis（用于后台判断设备是否处于休眠）
//            // =========================
//            if (sleepStatus != null && sleepStatus == 1) {
//                // key: DEVICE_SLEEP:{imei}
//                // value: new Date()（记录进入睡眠的时间点）
//                // TTL: 2000 hours
//                SystemUtil.redisCache.set(DeviceCacheCode.DEVICE_SLEEP + imei, new Date(), SLEEP_HOURS, HOURS);
//                log.info("WetWipeInfoReport sleep imei {}", imei);
//            } else {
//                // 唤醒：直接删 key
//                SystemUtil.redisCache.delete(DeviceCacheCode.DEVICE_SLEEP + imei);
//                log.info("WetWipeInfoReport wakeup imei {}", imei);
//            }
//        } catch (Exception e) {
//            // 保持消费健壮性：缓存失败不影响 MQ 主流程
//            log.warn("WetWipeInfoReport syncSleepCache fail imei={}, sleepStatus={}, err={}",
//                    imei, sleepStatus, e.getMessage(), e);
//        }
//    }


    // -------------------------
    // 设备状态上报（消费 device.tissue.queue）
    // -------------------------
    @RabbitListener(queues = MqQueueConstant.Q_DEVICE_TISSUE)
    public void tissueReport(WipeDeviceInfoDTO devInfo, Message message, Channel channel) throws Exception {
        String tid = traceId(message);

        try {
            boolean updateEvent = false;
            boolean eventFinish = false;

            String imei = devInfo.getImei();
            log.info("接收到湿纸机设备状态上报报告消息，IMEI: {},时间:{}", imei, LocalTime.now().format(TIME_FMT));
            log.info("报告内容: {}", JsonUtil.toJsonString(devInfo));

            // =========================================================
            // 1) 事件窗口判断（对齐原逻辑）
            // =========================================================
            if (devInfo.getEventId() != null && devInfo.getEventId() > 0) {
                Date updateTime = deviceService.getUpdateTime(devInfo.getEventId());
                updateTime = (updateTime == null ? new Date() : updateTime);

                long diffTime = System.currentTimeMillis() - updateTime.getTime();
                log.debug("湿纸巾事件更新时间与当前时间差: {}", diffTime);

                if (diffTime < EVENT_DIFF_TIME) {
                    updateEvent = true;

                    // 门全部关上 + 锁住 => 事件完成（对齐原逻辑）
                    if (devInfo.getInLimitStatus() == 1 && devInfo.getLockStatus() == 1) {
                        eventFinish = true;
                    }
                }
            }

            // =========================================================
            // 2) 睡眠状态缓存（对齐原逻辑）
            //    sleep=1 => 写 DEVICE_SLEEP:{imei} TTL=2000小时
            //    else    => 删除 key
            // =========================================================
            if (devInfo.getSleepStatus() == 1) {
                SystemUtil.redisCache().set(DeviceCacheCode.DEVICE_SLEEP + imei, new Date(), SLEEP_HOURS, HOURS);
                log.info("WetWipeInfoReport sleep imei {}", imei);
            } else {
                SystemUtil.redisCache().delete(DeviceCacheCode.DEVICE_SLEEP + imei);
                log.info("WetWipeInfoReport wakeup imei {}", imei);
            }

            // =========================================================
            // 3) 更新柜子主表状态（对齐原逻辑）
            //    原逻辑：findByChipImei -> 更新 battleStatus/battleLevel/sleep/lock/in/out/rssi
            // =========================================================
            CabinetCacheDTO cabinetDTO = CabinetCache.getCabinet(imei);
            if (cabinetDTO != null) {

                Long containerId = cabinetDTO.getContainerId();
                Integer battleStatus = cabinetDTO.getBattleStatus();

                // 用于更新柜子（注意：必须带上主键/条件，否则 update 不知道更新谁）
                ContainerDO updateContainer = new ContainerDO();
                updateContainer.setContainerId(containerId);

                // 3.1) 电量/战斗状态逻辑（对齐原 WetWipeInfoReport 的语义）
                // 原逻辑是：
                // if battleStatus==1 && battleLevel<=30 -> battleStatus=0 + notice(7)
                // else if battleStatus==0 && battleLevel>30 -> battleStatus=1
                if (battleStatus != null) {
                    if (battleStatus == 1 && devInfo.getBattleLevel() <= 30) {
                        updateContainer.setBattleStatus(0);
                        updateContainer.setUpdateBattleTime(new Date());

                        // 原代码：deviceService.noticeImei(imei, 7)
                        // 你 MQ 版里是 NoticeTypes.LOW_BATTLE
                        noticeImeiService.noticeImei(imei, NoticeTypes.LOW_BATTLE.getCode());

                        log.warn("设备电池电量低，IMEI: {}, BattleLevel: {}", imei, devInfo.getBattleLevel());

                    } else if (battleStatus == 0 && devInfo.getBattleLevel() > 30) {
                        updateContainer.setBattleStatus(1);
                        updateContainer.setUpdateBattleTime(new Date());
                    }
                }

                // 3.2) 同步基础状态字段（对齐原逻辑）
                updateContainer.setBattleLevel(devInfo.getBattleLevel());
                updateContainer.setSleepStatus(devInfo.getSleepStatus());
                updateContainer.setLockStatus(devInfo.getLockStatus());
                updateContainer.setInLimitStatus(devInfo.getInLimitStatus());
                updateContainer.setOutLimitStatus(devInfo.getOutLimitStatus());
                updateContainer.setRssi(devInfo.getRssi());

                // =========================================================
                // 4) 更新格子 & 库存校验（对齐原逻辑）
                // =========================================================
                // 原逻辑：getCell(containerPO.getId())；你这里用缓存 containerId 查格子
                ContainerCell cellPO = cellService.getCell(containerId, 1);
                if (cellPO != null) {

                    // 4.1) 取商品信息（对齐原：deviceService.getProduct(...)）
                    ProductCacheDTO product = ProductCache.getProduct(cellPO.getProductId());

                    // 4.2) 计算事件数量（对齐原：CabinetCalculate.getEventQuantity(cellPO, null, typeHeight, product)）
                    // 原逻辑 typeHeight 是从配置/服务取；你缓存里已有 typeHeight 就直接用
                    DeviceCellDetailDTO eventQuantity =
                            CabinetCalculate.getEventQuantity(cellPO, null, cabinetDTO.getTypeHeight(), product);

                    // 4.3) 写设备检测数量到格子（对齐原：cellPO.setDeviceQuantity(...) + updateCell）
                    ContainerCell updateCell = new ContainerCell();
                    updateCell.setCellId(cellPO.getCellId()); // 必须带 id，避免“更新全表/更新不了”
                    updateCell.setDeviceQuantity(devInfo.getTissueStatus());
                    cellService.update(updateCell);

                    // 4.4) 将系统库存数量写回 devInfo（对齐原：devInfo.setProductQuantity(cellPO.getProductQuantity())）
                    devInfo.setProductQuantity(cellPO.getProductQuantity());

                    // 4.5) 库存与设备检测不一致 => 运行异常（对齐原逻辑）
                    if ((devInfo.getProductQuantity() > 0 && devInfo.getTissueStatus() == 0)
                            || (devInfo.getProductQuantity() == 0 && devInfo.getTissueStatus() == 1)) {

                        updateContainer.setRuntimeStatus(0);
                        updateContainer.setRuntimeError(ERROR_EXCEPTION);

                        // 原代码：deviceService.noticeImei(imei, 4)
                        // MQ 版：NoticeTypes.ABNORMAL_DEVICE_WARM
                        noticeImeiService.noticeImei(imei, NoticeTypes.ABNORMAL_DEVICE_WARM.getCode());

                    } else {
                        updateContainer.setRuntimeStatus(1);
                        updateContainer.setRuntimeError("");
                    }

                    // 4.6) 合并格子信息回 devInfo（对齐原：DeviceConvert.setCellMsg(devInfo, eventQuantity)）
                    // 你们 MQ 版提供了 cellPO 版本，就用它
                    DeviceConvert.setCellMsg(devInfo, eventQuantity, cellPO);

                } else {
                    log.error("湿纸巾报告: 找不到格子信息，ContainerId: {}", containerId);
                }

                // 4.7) 更新柜子表（对齐原：deviceService.updateCabinet(containerPO)）
                // 这里确保 updateContainer 已带 containerId
                cabinetService.update(updateContainer);
            }

            // =========================================================
            // 5) 事件更新/完成/异常开门（对齐原逻辑）
            // =========================================================
            if (updateEvent) {
                deviceService.updateEvent(devInfo.getEventId(), JsonUtil.toJsonString(devInfo));
            }

            if (eventFinish) {
                deviceService.eventFinish(devInfo.getEventId());
            }

            if (devInfo.getUnexpectedOpen() == 1) {
                // 原逻辑：deviceService.addEvent(...)
                // 你 MQ 版目前用 addStealEvent，按你项目实际保留
                deviceService.addStealEvent(devInfo.getImei(), JsonUtil.toJsonString(devInfo));
            }

            // =========================================================
            // 6) 设备信息缓存（对齐原逻辑）
            // =========================================================
            DeviceInfoCache.createInfo(devInfo);
            log.info("湿纸巾设备信息更新并保存到缓存，IMEI: {}", imei);

            // 手动ACK
            ack(message, channel);
            log.info("[MQ][ACK][tissueReport] queue={}, traceId={}", MqQueueConstant.Q_DEVICE_TISSUE, tid);

        } catch (Exception e) {
            log.error("[MQ][FAIL][tissueReport] queue={}, traceId={}, payload={}",
                    MqQueueConstant.Q_DEVICE_TISSUE, tid, JsonUtil.toJsonString(devInfo), e);
            throw e;
        }
    }

    // -------------------------
    // 3) 上线/离线（消费 device.queue）
    // -------------------------
    @RabbitListener(queues = MqQueueConstant.Q_DEVICE)
    public void deviceReport(DeviceQueueDTO dto, Message message, Channel channel) throws Exception {
        String tid = traceId(message);
        try {
            log.info("上线/离线接收到设备报告消息: {}, time={}",
                    JsonUtil.toJsonString(dto),
                    LocalTime.now().format(TIME_FMT));

            // 1) 基础数据
            String imei = dto.getImei();
            boolean online = Boolean.TRUE.equals(dto.getOnline());
            if (online) {
                // ================================
                //  这里开始：用旧 AuthMsgHandler 的逻辑“完整覆盖”
                // ================================
                RedisCache redisCache = SystemUtil.redisCache();

                // 旧逻辑：scan 所有升级任务 key
                List<String> imeiInfoIdKeys = redisCache.scanPattern(
                        DeviceCacheCode.DEVICE_UPGRADE_TASK + imei + ":*"
                );

                // 旧逻辑：keys 非空 && 不存在升级锁 CABINET_UPGRADE_LOCK 才触发
                if (!CollectionUtils.isEmpty(imeiInfoIdKeys)
                        && !redisCache.hasKey(DeviceLockCode.CABINET_UPGRADE_LOCK + imei)) {

                    log.info("AuthMsgHandler readData scanPattern imei:{} ", imeiInfoIdKeys);

                    // 旧逻辑：找最大 key
                    String maxImeiInfoIdKey = imeiInfoIdKeys.stream()
                            .max(Comparator.naturalOrder())
                            .orElse(null);

                    if (maxImeiInfoIdKey != null) {

                        // 旧逻辑：删除其它 key（只保留最大那个）
                        for (String imeiInfoIdKey : imeiInfoIdKeys) {
                            if (!imeiInfoIdKey.equals(maxImeiInfoIdKey)) {
                                redisCache.delete(imeiInfoIdKey);
                            }
                        }
                        // 旧逻辑：从 key 解析 infoId
                        String replace = maxImeiInfoIdKey.replace(
                                DeviceCacheCode.DEVICE_UPGRADE_TASK + imei + ":", ""
                        );
                        Long infoId;
                        try {
                            infoId = Long.parseLong(replace);
                        } catch (Exception parseEx) {
                            log.error("解析升级 infoId 失败，imei={}, key={}, replace={}",
                                    imei, maxImeiInfoIdKey, replace, parseEx);
                            infoId = null;
                        }
                        if (infoId != null) {
                            // 旧逻辑：infoId -> fileId
                            Long fileId = deviceService.getFileByInfoId(infoId);

                            // 旧逻辑：创建升级缓存（返回 UpGradeFileDTO）
                            UpGradeFileDTO info = deviceService.createUpgradeCache(imei, infoId, fileId);

                            log.info("AuthMsgHandler hasKey DEVICE_UPGRADE_TASK start upgrade,imei:{} info:{}",
                                    imei, JsonUtil.toJsonString(info));

                            // 旧逻辑：下发升级命令（deviceCallService.command）
                            if (info != null) {
                                DeviceCommandEngine.executeCommand(new UpgradeCommandDTO(
                                        TransStrategyEnum.DEVICE_GRADE.name(),
                                        -1,
                                        imei,
                                        info.getFileId(),
                                        info.getInfoId()
                                ));
                            }
                        }
                    }
                }
                // 旧逻辑：上线落库（注意这里是 cabinetOnline）
                deviceService.cabinetOnlineDevice(imei);
            } else {
                // 离线逻辑保持：落库离线
                deviceService.cabinetOfflineDevice(imei);
            }
            // 手动 ACK
            ack(message, channel);
            log.info("[MQ][ACK][deviceReport] queue={}, traceId={}", MqQueueConstant.Q_DEVICE, tid);

        } catch (Exception e) {
            log.error("[MQ][FAIL][deviceReport] queue={}, traceId={}, payload={}",
                    MqQueueConstant.Q_DEVICE, tid, JsonUtil.toJsonString(dto), e);
            throw e;
        }
    }


    // -------------------------
    // 4) 版本上报（消费 device.version.queue）
    //   完全对齐旧 VersionInfoReport 的行为
    // -------------------------
    @RabbitListener(queues = MqQueueConstant.Q_DEVICE_VERSION)
    public void versionReport(DeviceVersionDTO dto, Message message, Channel channel) throws Exception {
        String tid = traceId(message);

        try {
            String imei = dto.getImei();
            String reportVersion = dto.getVersion();
            log.info("接收到湿纸机设备版本报告消息，IMEI: {}, 版本: {},时间:{}", imei, reportVersion, LocalTime.now().format(TIME_FMT));

            // 旧逻辑里没有依赖 CabinetCache；这里你要留也可以
            //    如果你要“严格对齐旧行为”，可以删掉这段 CabinetCache 判断
            CabinetCacheDTO cabinetDTO = CabinetCache.getCabinet(imei);
            if (cabinetDTO == null) {
                ack(message, channel);
                log.info("[MQ][ACK][versionReport][cabinetDTO==null] queue={}, traceId={}",
                        MqQueueConstant.Q_DEVICE_VERSION, tid);
                return;
            }

            // 1) DB 更新版本（MyBatis-Plus Wrapper 写法）
            //    等价旧逻辑：deviceService.updateVersion(imei, reportVersion)
            int rows = updateDeviceVersionByWrapper(imei, reportVersion);
            log.info("[versionReport][DB] imei={}, reportVersion={}, rows={}", imei, reportVersion, rows);

            // 2)  写 Redis（完全对齐旧逻辑）
            SystemUtil.redisCache().set(DeviceCacheCode.DEVICE_VERSION + imei, reportVersion);

            // 3)  查最新升级文件（完全对齐旧逻辑）
            //旧逻辑：deviceService.getFileByFileCodeLike(DeviceService.getVersionPrefix(vsp.getVersion()))
            String prefix = DeviceService.getVersionPrefix(reportVersion); // 你旧代码就是这么用的
            UpgradeFileDO newest = deviceService.getFileByFileCodeLike(prefix);

            // 4) 版本判断 + 触发升级（完全对齐旧逻辑）
            if (newest != null) {
                if (versionCompare(reportVersion, newest.getVersion())) {
                    log.info("VersionInfoReport versionCompare level up imei:{} reportVersion:{} currentVersion:{}",
                            imei, reportVersion, newest.getVersion());

                    UpgradeCommandDTO cmd = new UpgradeCommandDTO(
                            TransStrategyEnum.DEVICE_GRADE.name(),
                            -1,
                            imei,
                            newest.getFileId(),   // fileId（旧逻辑用 newest.getId()）
                            -1L               // infoId（旧逻辑固定 -1L）
                    );
                    //旧逻辑触发方式：缓存升级任务（不直接 upgrade）
                    deviceService.cacheFileUpgrade(cmd);
                } else {
                    log.info("VersionInfoReport versionCompare none imei:{} reportVersion:{} currentVersion:{}",
                            imei, reportVersion, newest.getVersion());
                }
            } else {
                log.info("[versionReport] newest file is null, imei={}, prefix={}", imei, prefix);
            }
            //手动ACK
            ack(message, channel);
            log.info("[MQ][ACK][versionReport] queue={}, traceId={}", MqQueueConstant.Q_DEVICE_VERSION, tid);

        } catch (Exception e) {
            log.error("[MQ][FAIL][versionReport] queue={}, traceId={}, payload={}",
                    MqQueueConstant.Q_DEVICE_VERSION, tid, JsonUtil.toJsonString(dto), e);
            throw e;
        }
    }

    /**
     * MyBatis-Plus Wrapper 更新版本（对齐旧 deviceService.updateVersion）
     * 等价 SQL：
     * update container set version = ? where chip_imei = ? and del_flag = 0
     */
    private int updateDeviceVersionByWrapper(String imei, String version) {
        return cabinetMapper.update(null, new LambdaUpdateWrapper<ContainerDO>()
                .set(ContainerDO::getVersion, version)
                .eq(ContainerDO::getChipImei, imei)
                .eq(ContainerDO::getDelFlag, 0)
        );
    }

    /**
     * 完全复用旧 VersionInfoReport 的版本比较算法
     * fileVersion: "V25032817"
     * reportVersion: "LC-SZJ-01-030-V25022819"
     */
    private static boolean versionCompare(String reportVersion, String fileVersion) {
        if (reportVersion == null || fileVersion == null) return false;

        // fileVersion 去掉开头 V
        String currentV = fileVersion.substring(1);

        int idx = reportVersion.lastIndexOf("-V");
        if (idx < 0 || idx + 2 >= reportVersion.length()) return false;

        String reportV = reportVersion.substring(idx + 2);
        log.info("reportVersion:{} ====> currentVersion:{}", reportV, currentV);

        return currentV.compareTo(reportV) > 0;
    }


    @RabbitListener(queues = MqQueueConstant.Q_DEVICE_UPGRADE)
    public void upgradeReport(DeviceTaskDTO dto, Message message, com.rabbitmq.client.Channel channel) throws Exception {
        String tid = traceId(message);

        long tag = message.getMessageProperties().getDeliveryTag();
        boolean redelivered = message.getMessageProperties().isRedelivered();
        String queue = message.getMessageProperties().getConsumerQueue();
        String exchange = message.getMessageProperties().getReceivedExchange();
        String routingKey = message.getMessageProperties().getReceivedRoutingKey();

        try {
            log.info("【升级上报-收到消息】queue={}, exchange={}, routingKey={}, traceId={}, tag={}, redelivered={}, payload={}",
                    queue, exchange, routingKey, tid, tag, redelivered, JsonUtil.toJsonString(dto));

            // 1) DTO 基础校验
            if (dto == null) {
                log.warn("【升级上报-dto为空】直接ACK丢弃 queue={}, traceId={}, tag={}", queue, tid, tag);
                ack(message, channel);
                return;
            }

            Long infoId = dto.getInfoId();
            Integer status = dto.getStatus();
            String imei = dto.getImei();

            if (infoId == null || infoId <= 0 || status == null) {
                log.warn("【升级上报-参数非法】直接ACK丢弃 infoId={}, status={}, imei={}, traceId={}, tag={}",
                        infoId, status, imei, tid, tag);
                ack(message, channel);
                return;
            }

            // 2) 按状态处理（关键：DB 更新要幂等 + 单调）
            if (UpgradeTaskStatus.BE_FINISHED.getCode().equals(status)) {

                log.info("【升级上报-升级完成】准备finishTask(CAS) infoId={}, imei={}, traceId={}, tag={}",
                        infoId, imei, tid, tag);

                // CAS：只允许从 (0/1/2) -> 3，已经是3则不再重复写
                deviceService.finishTaskUpGradle(infoId);

                // Redis 删除：失败不影响ACK
                if (imei != null && !imei.isEmpty()) {
                    String redisKey = DeviceCacheCode.DEVICE_UPGRADE_TASK + imei + ":" + infoId;
                    try {
                        SystemUtil.redisCache().delete(redisKey);
                        log.info("【升级上报-删除Redis完成】redisKey={}, traceId={}, tag={}", redisKey, tid, tag);
                    } catch (Exception re) {
                        log.info("【升级上报-删除Redis失败】redisKey={}, traceId={}, tag={}, err={}",
                                redisKey, tid, tag, re.getMessage(), re);
                    }
                } else {
                    log.info("【升级上报-删除Redis跳过】imei为空，无法拼key infoId={}, traceId={}, tag={}", infoId, tid, tag);
                }
            } else if (UpgradeTaskStatus.IN_PROGRESS.getCode().equals(status)) {
                log.info("【升级上报-升级进行中】准备startUpgrade(CAS) infoId={}, imei={}, traceId={}, tag={}",
                        infoId, imei, tid, tag);
                // CAS：只允许从 (0/1) -> 2，已经2/3则不动
                deviceService.startUpgrade(infoId);

            } else {
                // 未知状态：建议 ACK 丢弃 + 告警
                log.info("【升级上报-未知状态】ACK丢弃 infoId={}, status={}, imei={}, traceId={}, tag={}, payload={}",
                        infoId, status, imei, tid, tag, JsonUtil.toJsonString(dto));
            }

            // 3) 手动 ACK
            ack(message, channel);
            log.info("【升级上报-ACK成功】queue={}, traceId={}, tag={}, infoId={}, status={}, imei={}",
                    MqQueueConstant.Q_DEVICE_UPGRADE, tid, tag, infoId, status, imei);

        } catch (Exception e) {
            log.error("【升级上报-处理异常】queue={}, traceId={}, tag={}, payload={}, err={}",
                    MqQueueConstant.Q_DEVICE_UPGRADE, tid, tag, JsonUtil.toJsonString(dto), e.getMessage(), e);

            // 这里你现在 throw e，让容器决定重试/回队列/进DLQ，这是可以的
            throw e;
        }
    }


}
