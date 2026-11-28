package com.example.appchamsocbenhnhan.data.offline;

import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.offline.OfflineQueue;
import com.example.appchamsocbenhnhan.core.offline.PendingAction;
import com.example.appchamsocbenhnhan.domain.service.ShiftExecutionService;

public class ShiftActionSender implements OfflineQueue.Sender {

    private final ShiftExecutionService execution = new ShiftExecutionService();

    @Override
    public void send(PendingAction a) throws AppException {
        if (a == null || a.type == null) {
            throw new AppException(ErrorCode.VALIDATION, "Thao tác không hợp lệ.");
        }
        switch (a.type) {
            case "CHECK_IN":
                execution.syncOfflineCheckIn(a.shiftId, a.deviceAt, a.reason, a.actionId);
                return;
            default:

                throw new AppException(ErrorCode.BUSINESS_RULE,
                        "Loại thao tác “" + a.type + "” chưa gửi lên được. "
                      + "Hãy báo điều phối viên nhập tay giúp.");
        }
    }
}
