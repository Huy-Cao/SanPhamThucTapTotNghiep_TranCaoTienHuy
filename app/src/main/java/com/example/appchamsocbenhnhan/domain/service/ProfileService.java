package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Validate;
import com.example.appchamsocbenhnhan.data.dao.AuditDao;
import com.example.appchamsocbenhnhan.data.model.SessionUser;

public class ProfileService {

    private final AuditDao auditDao = new AuditDao();

    public static class MyProfile {
        public long userId;
        public String username;
        public String email;
        public String fullName;
        public String phone;
        public String avatarUrl;
        public String addressLine;
        public Integer districtId;
        public String districtName;
        public String provinceName;
        public String roles;
    }

    public MyProfile myProfile() {
        long uid = Session.userId();
        return Tx.read(c -> Sql.queryOne(c,
                "SELECT u.user_id, u.username, u.email, u.full_name, u.phone, u.avatar_url, "
              + "       u.address_line, u.district_id, d.district_name, p.province_name, "
              + "       STUFF((SELECT ',' + r.role_code FROM user_roles ur "
              + "              JOIN roles r ON r.role_id = ur.role_id "
              + "              WHERE ur.user_id = u.user_id FOR XML PATH('')), 1, 1, '') AS roles "
              + "FROM users u "
              + "LEFT JOIN districts d ON d.district_id = u.district_id "
              + "LEFT JOIN provinces p ON p.province_id = d.province_id "
              + "WHERE u.user_id = ? AND u.deleted_at IS NULL", rs -> {
                    MyProfile m = new MyProfile();
                    m.userId = rs.getLong("user_id");
                    m.username = rs.getString("username");
                    m.email = rs.getString("email");
                    m.fullName = rs.getString("full_name");
                    m.phone = rs.getString("phone");
                    m.avatarUrl = rs.getString("avatar_url");
                    m.addressLine = rs.getString("address_line");
                    int did = rs.getInt("district_id");
                    m.districtId = rs.wasNull() ? null : did;
                    m.districtName = rs.getString("district_name");
                    m.provinceName = rs.getString("province_name");
                    m.roles = rs.getString("roles");
                    return m;
                }, uid));
    }

    public void updateMyProfile(String fullName, String phone, String avatarUrl,
                                String addressLine, Integer districtId) {
        long uid = Session.userId();

        final String ten = Validate.requiredMax(fullName, 100, "Họ tên");
        Validate.requiredPhone(phone, "Số điện thoại");
        final String sdt = Validate.clean(phone);
        final String anh = Validate.maxLength(avatarUrl, 500, "Đường dẫn ảnh");
        final String diaChi = Validate.maxLength(addressLine, 255, "Địa chỉ");

        Tx.writeVoid(c -> {

            if (districtId != null) {
                long ok = Sql.queryLong(c,
                        "SELECT COUNT(*) FROM districts WHERE district_id = ?", districtId);
                if (ok == 0) {
                    throw Validate.error("Quận/huyện được chọn không có trong danh mục. "
                            + "Hãy chọn lại từ danh sách.");
                }
            }
            Sql.update(c,
                    "UPDATE users SET full_name = ?, phone = ?, avatar_url = ?, "
                  + "address_line = ?, district_id = ?, updated_at = SYSDATETIME() "
                  + "WHERE user_id = ?",
                    ten, sdt, anh, diaChi, districtId, uid);
            auditDao.log(c, uid, AuditDao.UPDATE, "USER", uid,
                    "Tự cập nhật thông tin cá nhân");
        });

        SessionUser u = Session.userOrNull();
        if (u != null && u.userId == uid) {
            u.fullName = ten;
            u.phone = sdt;
            u.avatarUrl = anh;
        }
    }
}
