package com.example.appchamsocbenhnhan.core.db;

import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;

import java.sql.SQLException;
import java.util.Locale;

public final class SqlErrors {

    public static final int ERR_SHIFT_OVERLAP        = 50001;
    public static final int ERR_SHIFT_NOT_FOUND      = 50010;
    public static final int ERR_SHIFT_BAD_STATUS     = 50011;
    public static final int ERR_CAREGIVER_UNAVAIL    = 50012;
    public static final int ERR_CAREGIVER_NO_SKILL   = 50013;
    public static final int ERR_ASSIGN_OVERLAP       = 50014;
    public static final int ERR_CHECKIN_NO_SHIFT     = 50020;
    public static final int ERR_NOT_IN_PROGRESS      = 50021;
    public static final int ERR_TASK_UNFINISHED      = 50022;

    public static final int ERR_CHECKIN_TOO_EARLY    = 50030;
    public static final int ERR_CHECKIN_TOO_LATE     = 50031;

    public static final int ERR_PWD_TOO_SHORT        = 51001;
    public static final int ERR_USER_NOT_FOUND       = 51002;
    public static final int ERR_BAD_CREDENTIALS      = 51010;
    public static final int ERR_ACCOUNT_LOCKED_TEMP  = 51011;
    public static final int ERR_ACCOUNT_DISABLED     = 51012;
    public static final int ERR_WRONG_OLD_PASSWORD   = 51013;
    public static final int ERR_SAME_PASSWORD        = 51014;

    private static final int SQL_UNIQUE_INDEX  = 2601;
    private static final int SQL_UNIQUE_KEY    = 2627;
    private static final int SQL_CONSTRAINT    = 547;
    private static final int SQL_NULL_NOT_ALLOWED = 515;
    private static final int SQL_STRING_TRUNC  = 8152;

    private static final int SQL_PERMISSION       = 229;
    private static final int SQL_PERMISSION_COL   = 230;
    private static final int SQL_CREATE_DENIED    = 262;
    private static final int SQL_LOGIN_FAILED  = 18456;
    private static final int SQL_DEADLOCK      = 1205;

    private SqlErrors() {
    }

    public static AppException translate(SQLException e) {
        int code = e.getErrorCode();

        switch (code) {
            case ERR_SHIFT_OVERLAP:
            case ERR_ASSIGN_OVERLAP:
                return biz("Người chăm sóc này đã có ca khác trùng khung giờ. "
                        + "Hãy chọn người khác hoặc đổi giờ ca.", e);

            case ERR_SHIFT_NOT_FOUND:
                return biz("Ca chăm sóc không còn tồn tại. Có thể vừa bị người khác huỷ.", e);

            case ERR_SHIFT_BAD_STATUS:
                return conflict("Trạng thái ca vừa thay đổi. Hãy tải lại rồi thử lại.", e);

            case ERR_CAREGIVER_UNAVAIL:
                return biz("Người chăm sóc đang nghỉ phép hoặc ngừng hoạt động.", e);

            case ERR_CAREGIVER_NO_SKILL:
                return biz("Người chăm sóc không đủ kỹ năng mà dịch vụ này yêu cầu.", e);

            case ERR_CHECKIN_NO_SHIFT:
                return biz("Không tìm thấy ca đã nhận của bạn. "
                        + "Hãy chắc chắn bạn đã bấm nhận ca trước khi bắt đầu.", e);

            case ERR_NOT_IN_PROGRESS:
                return conflict("Ca không ở trạng thái đang làm. Hãy tải lại màn hình.", e);

            case ERR_TASK_UNFINISHED:
                return biz("Vẫn còn công việc bắt buộc chưa hoàn thành.", e);

            case ERR_CHECKIN_TOO_EARLY:
                return biz("Chưa đến giờ bắt đầu ca. Giờ được tính theo đồng hồ máy chủ, "
                        + "không theo đồng hồ điện thoại.", e);

            case ERR_CHECKIN_TOO_LATE:
                return biz("Đã quá hạn bấm bắt đầu ca. Hãy báo điều phối viên xác nhận. "
                        + "Giờ được tính theo đồng hồ máy chủ.", e);

            case ERR_PWD_TOO_SHORT:
                return validation("Mật khẩu phải có ít nhất 8 ký tự.", e);

            case ERR_USER_NOT_FOUND:
                return biz("Không tìm thấy tài khoản.", e);

            case ERR_BAD_CREDENTIALS:
                return auth("Tên đăng nhập hoặc mật khẩu không đúng.", e);

            case ERR_ACCOUNT_LOCKED_TEMP:
                return auth("Tài khoản tạm khoá do đăng nhập sai nhiều lần. "
                        + "Vui lòng thử lại sau 15 phút.", e);

            case ERR_ACCOUNT_DISABLED:
                return auth("Tài khoản đã bị khoá hoặc ngừng hoạt động. "
                        + "Liên hệ quản trị viên để được mở lại.", e);

            case ERR_WRONG_OLD_PASSWORD:
                return validation("Mật khẩu hiện tại không đúng.", e);

            case ERR_SAME_PASSWORD:
                return validation("Mật khẩu mới phải khác mật khẩu cũ.", e);

            case SQL_UNIQUE_INDEX:
            case SQL_UNIQUE_KEY:
                return conflict(uniqueMessage(e.getMessage()), e);

            case SQL_CONSTRAINT:
                return biz(constraintMessage(e.getMessage()), e);

            case SQL_NULL_NOT_ALLOWED:
                return validation("Còn trường bắt buộc chưa điền.", e);

            case SQL_STRING_TRUNC:
                return validation("Nội dung nhập vào quá dài.", e);

            case SQL_PERMISSION:
            case SQL_PERMISSION_COL:
            case SQL_CREATE_DENIED:
                return new AppException(ErrorCode.PERMISSION,
                        "Tài khoản kết nối không có quyền thực hiện thao tác này.", e);

            case SQL_LOGIN_FAILED:
                return new AppException(ErrorCode.CONNECTION,
                        "Không đăng nhập được vào máy chủ dữ liệu. Kiểm tra lại cấu hình.", e);

            case SQL_DEADLOCK:
                return conflict("Hệ thống đang bận xử lý thao tác khác. Vui lòng thử lại.", e);

            default:

                if (isPermissionProblem(e)) {
                    return new AppException(ErrorCode.PERMISSION,
                            "Tài khoản kết nối không có quyền thực hiện thao tác này.", e);
                }
                if (isConnectionProblem(e)) {
                    return new AppException(ErrorCode.CONNECTION,
                            "Không kết nối được máy chủ dữ liệu. "
                          + "Kiểm tra mạng và thử lại.", e);
                }
                return new AppException(ErrorCode.UNEXPECTED,
                        "Đã xảy ra lỗi ngoài dự kiến. Vui lòng thử lại.", e);
        }
    }

    private static String uniqueMessage(String raw) {
        String m = raw == null ? "" : raw;
        if (m.contains("uq_users_username")) return "Tên đăng nhập này đã có người dùng.";
        if (m.contains("uq_users_email"))    return "Email này đã được đăng ký.";
        if (m.contains("uq_patients_code"))  return "Mã hồ sơ người bệnh đã tồn tại.";
        if (m.contains("uq_cg_code"))        return "Mã nhân sự đã tồn tại.";
        if (m.contains("uq_sr_code"))        return "Mã yêu cầu đã tồn tại.";
        if (m.contains("uq_inc_code"))       return "Mã sự cố đã tồn tại.";
        if (m.contains("uq_sa_active_per_shift"))
            return "Ca này vừa được phân công cho người khác. Hãy tải lại danh sách.";
        if (m.contains("uq_pc_primary_per_patient"))
            return "Người bệnh này đã có người liên hệ chính. Hãy bỏ đánh dấu ở người cũ trước.";
        if (m.contains("uq_ca_current_per_patient"))
            return "Đã có bản đánh giá đang hiệu lực cho người bệnh này.";
        if (m.contains("uq_se_shift"))       return "Ca này đã được bắt đầu rồi.";
        if (m.contains("uq_cr_shift"))       return "Ca này đã có bản ghi chăm sóc.";
        if (m.contains("uq_ho_from_shift"))  return "Ca này đã được bàn giao rồi.";
        return "Dữ liệu bị trùng với bản ghi đã có.";
    }

    private static String constraintMessage(String raw) {
        String m = raw == null ? "" : raw;
        if (m.contains("ck_shift_time"))    return "Giờ kết thúc phải sau giờ bắt đầu.";
        if (m.contains("ck_se_time"))
            return "Giờ kết thúc ca phải sau giờ bắt đầu ca.";
        if (m.contains("ck_cgsh_range"))    return "Khoảng hiệu lực trạng thái không hợp lệ.";
        if (m.contains("ck_cp_dates"))      return "Thời hạn kế hoạch không hợp lệ.";
        if (m.contains("ck_ho_not_self"))   return "Không thể bàn giao một ca cho chính nó.";
        if (m.contains("ck_sa_time"))       return "Khoảng thời gian ca không hợp lệ.";
        if (m.contains("ck_shift_cancel"))  return "Huỷ ca bắt buộc phải có lý do.";
        if (m.contains("ck_sa_reject"))     return "Từ chối ca bắt buộc phải có lý do.";
        if (m.contains("ck_sr_reject"))     return "Từ chối yêu cầu bắt buộc phải có lý do.";
        if (m.contains("ck_inc_resolved"))  return "Đánh dấu đã xử lý thì bắt buộc điền kết quả.";
        if (m.contains("ck_sr_dates"))      return "Ngày kết thúc phải sau hoặc bằng ngày bắt đầu.";
        if (m.contains("ck_sr_hours"))      return "Số giờ mỗi ngày phải trong khoảng 0 đến 24.";
        if (m.contains("ck_patients_dob"))  return "Ngày sinh không được ở tương lai.";
        if (m.contains("ck_cgc_dates"))     return "Ngày hết hạn phải sau ngày cấp.";
        if (m.contains("ck_cr_bp") || m.contains("ck_cr_pulse") || m.contains("ck_cr_temp"))
            return "Chỉ số sinh tồn nằm ngoài khoảng hợp lệ. Hãy kiểm tra lại số đã nhập.";
        if (m.contains("ck_str_done"))      return "Trạng thái công việc không hợp lệ.";
        if (m.contains("FOREIGN KEY") || m.contains("fk_"))
            return "Bản ghi liên quan không tồn tại hoặc vừa bị xoá.";
        return "Dữ liệu không thoả quy tắc của hệ thống.";
    }

    private static boolean isPermissionProblem(SQLException e) {
        String msg = e.getMessage() == null ? "" : e.getMessage().toLowerCase(Locale.ROOT);
        return msg.contains("permission was denied") || msg.contains("permission denied");
    }

    private static boolean isConnectionProblem(SQLException e) {
        String state = e.getSQLState();
        if (state != null && (state.startsWith("08") || state.equals("HY000"))) {
            return true;
        }
        String msg = e.getMessage() == null ? "" : e.getMessage().toLowerCase(Locale.ROOT);
        return msg.contains("network") || msg.contains("connect")
                || msg.contains("socket") || msg.contains("timed out")
                || msg.contains("refused") || msg.contains("host");
    }

    private static AppException biz(String msg, Throwable c) {
        return new AppException(ErrorCode.BUSINESS_RULE, msg, c);
    }

    private static AppException validation(String msg, Throwable c) {
        return new AppException(ErrorCode.VALIDATION, msg, c);
    }

    private static AppException auth(String msg, Throwable c) {
        return new AppException(ErrorCode.AUTH, msg, c);
    }

    private static AppException conflict(String msg, Throwable c) {
        return new AppException(ErrorCode.CONFLICT, msg, c);
    }
}
