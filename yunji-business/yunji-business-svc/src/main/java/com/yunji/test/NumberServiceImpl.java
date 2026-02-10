package com.yunji.test;

import com.yunji.common.exception.error.BizException;
import com.yunji.common.exception.error.UnifiedErrorCode;
import org.springframework.stereotype.Service;

@Service
public class NumberServiceImpl implements NumberService {

    @Override
    public void addNumber(Integer number) {
        // 检查 number 是否为 null
        if (number == null) {
            throw new BizException(UnifiedErrorCode.COMMON_PARAM_INVALID, "Number cannot be null or empty");
        }

        // 检查 number 是否为负数
        if (number < 0) {
            throw new BizException(UnifiedErrorCode.COMMON_PARAM_INVALID, "Number cannot be negative");
        }

        // 模拟将数字添加到数据库或列表
        System.out.println("Added number: " + number);
    }

    @Override
    public void deleteNumber(Integer number) {
        // 检查 number 是否为 null
        if (number == null) {
            throw new BizException(UnifiedErrorCode.COMMON_PARAM_INVALID, "Number cannot be null");
        }

        // 模拟删除数字
        System.out.println("Deleted number: " + number);
    }

    @Override
    public void updateNumber(Integer oldNumber, Integer newNumber) {
        // 检查 oldNumber 是否为 null
        if (oldNumber == null) {
            throw new BizException(UnifiedErrorCode.COMMON_PARAM_INVALID, "Old number cannot be null");
        }

        // 检查 newNumber 是否为 null
        if (newNumber == null) {
            throw new BizException(UnifiedErrorCode.COMMON_PARAM_INVALID, "New number cannot be null");
        }

        // 检查 newNumber 是否为负数
        if (newNumber < 0) {
            throw new BizException(UnifiedErrorCode.COMMON_PARAM_INVALID, "New number cannot be negative");
        }

        // 模拟更新数字
        System.out.println("Updated number from " + oldNumber + " to " + newNumber);
    }

    @Override
    public Integer getNumber(Integer number) {
        // 检查 number 是否为 null
        if (number == null) {
            throw new BizException(UnifiedErrorCode.COMMON_PARAM_INVALID, "Number cannot be null");
        }

        // 模拟获取数字（通常从数据库或列表中获取）
        return number;
    }
}
