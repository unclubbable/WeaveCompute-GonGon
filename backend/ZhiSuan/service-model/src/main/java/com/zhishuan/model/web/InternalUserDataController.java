package com.zhishuan.model.web;

import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.Result;
import com.zhishuan.common.result.ResultCode;
import com.zhishuan.model.service.UserDataCleanupService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** service-user 删除用户时清理 model 库数据；内部口令必须与 bill internal token 一致。 */
@RestController
@RequestMapping("/api/model/internal/users")
public class InternalUserDataController {

    private final UserDataCleanupService cleanupService;
    private final String internalToken;

    public InternalUserDataController(UserDataCleanupService cleanupService,
                                      @Value("${zhishuan.bill.internal-token:CHANGE_ME}") String internalToken) {
        this.cleanupService = cleanupService;
        this.internalToken = internalToken;
    }

    @DeleteMapping("/{userId}/data")
    public Result<Map<String, Object>> deleteUserData(
            @RequestHeader(value = "X-Zhishuan-Internal-Token", required = false) String token,
            @PathVariable long userId) {
        if (internalToken == null || !internalToken.equals(token)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "内部接口口令无效");
        }
        return Result.ok(cleanupService.deleteAll(userId));
    }
}
