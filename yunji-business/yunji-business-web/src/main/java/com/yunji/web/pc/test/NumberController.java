package com.yunji.web.pc.test;

import com.yunji.common.base.response.Response;
import com.yunji.common.base.response.ResponseHelper;
import com.yunji.common.exception.error.BizException;
import com.yunji.common.exception.error.UnifiedErrorCode;
import com.yunji.test.NumberService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * @description : NumberController，调用 NumberService 实现具体功能，统一返回响应
 */
@RestController
@RequestMapping("/number")
public class NumberController {

    @Autowired
    private NumberService numberService;

    // 添加数字
    @PostMapping("/add")
    public Response addNumber(@RequestParam Integer number) {
        try {
            numberService.addNumber(number);  // 调用业务层
            return ResponseHelper.success("Number added successfully");
        } catch (BizException e) {
            // 捕获业务异常，返回统一错误响应
            return ResponseHelper.failure(e.getErrorCode(), e.getMessage());
        } catch (Exception e) {
            // 其他异常
            return ResponseHelper.failure(UnifiedErrorCode.SYS_INTERNAL_ERROR,e.getMessage());
        }
    }

    // 删除数字
    @DeleteMapping("/delete")
    public Response deleteNumber(@RequestParam Integer number) {
        try {
            numberService.deleteNumber(number);  // 调用业务层
            return ResponseHelper.success("Number deleted successfully");
        } catch (BizException e) {
            return ResponseHelper.failure(e.getErrorCode(), e.getMessage());
        } catch (Exception e) {
            return ResponseHelper.failure(UnifiedErrorCode.SYS_INTERNAL_ERROR, e.getMessage());
        }
    }

    // 更新数字
    @PutMapping("/update")
    public Response updateNumber(@RequestParam Integer oldNumber, @RequestParam Integer newNumber) {
        try {
            numberService.updateNumber(oldNumber, newNumber);  // 调用业务层
            return ResponseHelper.success("Number updated successfully");
        } catch (BizException e) {
            return ResponseHelper.failure(e.getErrorCode(), e.getMessage());
        } catch (Exception e) {
            return ResponseHelper.failure(UnifiedErrorCode.SYS_INTERNAL_ERROR, e.getMessage());
        }
    }

    // 获取数字
    @GetMapping("/get")
    public Response getNumber(@RequestParam Integer number) {
        try {
            Integer result = numberService.getNumber(number);  // 调用业务层
            return ResponseHelper.success(result, "Number fetched successfully");
        } catch (BizException e) {
            return ResponseHelper.failure(e.getErrorCode(), e.getMessage());
        } catch (Exception e) {
            return ResponseHelper.failure(UnifiedErrorCode.SYS_INTERNAL_ERROR, e.getMessage());
        }
    }
}
