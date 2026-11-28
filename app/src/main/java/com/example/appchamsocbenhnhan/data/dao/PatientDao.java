package com.example.appchamsocbenhnhan.data.dao;

import com.example.appchamsocbenhnhan.core.db.Sql;
import com.example.appchamsocbenhnhan.core.util.Dates;
import com.example.appchamsocbenhnhan.data.model.Patient;
import com.example.appchamsocbenhnhan.data.model.PatientContact;
import com.example.appchamsocbenhnhan.domain.model.EntityStatus;
import com.example.appchamsocbenhnhan.domain.model.Gender;
import com.example.appchamsocbenhnhan.domain.model.Relationship;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class PatientDao {

    private static final String COLS =
            "p.patient_id, p.patient_code, p.full_name, p.date_of_birth, p.gender, "
          + "p.phone, p.address_line, p.district_id, d.district_name, p.note, "
          + "p.status, p.photo_url, p.created_at, p.latitude, p.longitude";

    private static final String FROM =
            " FROM patients p LEFT JOIN districts d ON d.district_id = p.district_id ";

    public List<Patient> search(Connection c, String keyword, EntityStatus status, int limit)
            throws SQLException {
        StringBuilder sb = new StringBuilder("SELECT TOP (?) " + COLS + FROM + "WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        args.add(limit);

        if (keyword != null && !keyword.trim().isEmpty()) {
            sb.append(" AND (p.full_name LIKE ? OR p.patient_code LIKE ? OR p.phone LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
        }
        if (status != null) {
            sb.append(" AND p.status = ?");
            args.add(status.name());
        }
        sb.append(" ORDER BY p.full_name");
        return Sql.query(c, sb.toString(), PatientDao::map, args.toArray());
    }

    public Patient byId(Connection c, long patientId) throws SQLException {
        return Sql.queryOne(c, "SELECT " + COLS + FROM + "WHERE p.patient_id = ?",
                PatientDao::map, patientId);
    }

    public List<Patient> forFamilyUser(Connection c, long userId) throws SQLException {
        return Sql.query(c,
                "SELECT " + COLS + FROM
              + "JOIN patient_contacts pc ON pc.patient_id = p.patient_id "
              + "WHERE pc.user_id = ? AND pc.can_view_care = 1 "
              + "ORDER BY p.full_name",
                PatientDao::map, userId);
    }

    public boolean familyCanView(Connection c, long userId, long patientId) throws SQLException {
        return Sql.queryLong(c,
                "SELECT COUNT(*) FROM patient_contacts "
              + "WHERE user_id = ? AND patient_id = ? AND can_view_care = 1",
                userId, patientId) > 0;
    }

    public List<Patient> findPossibleDuplicates(Connection c, String fullName,
                                                java.time.LocalDate dob, String phone)
            throws SQLException {
        return Sql.query(c,
                "SELECT " + COLS + FROM
              + "WHERE (p.full_name = ? AND p.date_of_birth = ?) "
              + "   OR (? IS NOT NULL AND p.phone = ?)",
                PatientDao::map, fullName, dob, phone, phone);
    }

    public long insert(Connection c, Patient p, long createdBy) throws SQLException {
        return Sql.insert(c,
                "INSERT INTO patients (patient_code, full_name, date_of_birth, gender, phone, "
              + "address_line, district_id, note, status, photo_url, created_by) "
              + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                p.patientCode, p.fullName, p.dateOfBirth,
                p.gender == null ? null : p.gender.name(), p.phone, p.addressLine,
                p.districtId, p.note,
                p.status == null ? EntityStatus.ACTIVE.name() : p.status.name(),
                p.photoUrl, createdBy);
    }

    public void update(Connection c, Patient p) throws SQLException {
        Sql.update(c,
                "UPDATE patients SET full_name = ?, date_of_birth = ?, gender = ?, phone = ?, "
              + "address_line = ?, district_id = ?, note = ?, photo_url = ?, "
              + "updated_at = SYSDATETIME() WHERE patient_id = ?",
                p.fullName, p.dateOfBirth, p.gender == null ? null : p.gender.name(),
                p.phone, p.addressLine, p.districtId, p.note, p.photoUrl, p.patientId);
    }

    public void setStatus(Connection c, long patientId, EntityStatus status) throws SQLException {
        Sql.update(c,
                "UPDATE patients SET status = ?, updated_at = SYSDATETIME() WHERE patient_id = ?",
                status.name(), patientId);
    }

    public int countFutureShifts(Connection c, long patientId) throws SQLException {
        return (int) Sql.queryLong(c,
                "SELECT COUNT(*) FROM shifts WHERE patient_id = ? "
              + "AND status NOT IN ('COMPLETED', 'CANCELLED') AND start_datetime > SYSDATETIME()",
                patientId);
    }

    public List<PatientContact> contacts(Connection c, long patientId) throws SQLException {
        return Sql.query(c,
                "SELECT contact_id, patient_id, user_id, full_name, relationship, phone, "
              + "email, is_primary, can_view_care FROM patient_contacts "
              + "WHERE patient_id = ? ORDER BY is_primary DESC, full_name",
                PatientDao::mapContact, patientId);
    }

    public PatientContact primaryContact(Connection c, long patientId) throws SQLException {
        return Sql.queryOne(c,
                "SELECT contact_id, patient_id, user_id, full_name, relationship, phone, "
              + "email, is_primary, can_view_care FROM patient_contacts "
              + "WHERE patient_id = ? AND is_primary = 1",
                PatientDao::mapContact, patientId);
    }

    public void clearPrimaryContact(Connection c, long patientId, long exceptContactId)
            throws SQLException {
        Sql.update(c,
                "UPDATE patient_contacts SET is_primary = 0 "
              + "WHERE patient_id = ? AND contact_id <> ? AND is_primary = 1",
                patientId, exceptContactId);
    }

    public long insertContact(Connection c, PatientContact k) throws SQLException {
        return Sql.insert(c,
                "INSERT INTO patient_contacts (patient_id, user_id, full_name, relationship, "
              + "phone, email, is_primary, can_view_care) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                k.patientId, k.userId, k.fullName,
                k.relationship == null ? null : k.relationship.name(),
                k.phone, k.email, k.isPrimary, k.canViewCare);
    }

    public void updateContact(Connection c, PatientContact k) throws SQLException {
        Sql.update(c,
                "UPDATE patient_contacts SET full_name = ?, relationship = ?, phone = ?, "
              + "email = ?, is_primary = ?, can_view_care = ?, user_id = ? WHERE contact_id = ?",
                k.fullName, k.relationship == null ? null : k.relationship.name(),
                k.phone, k.email, k.isPrimary, k.canViewCare, k.userId, k.contactId);
    }

    static Patient map(ResultSet rs) throws SQLException {
        Patient p = new Patient();
        p.patientId = rs.getLong("patient_id");
        p.patientCode = rs.getString("patient_code");
        p.fullName = rs.getString("full_name");
        p.dateOfBirth = Dates.toDate(rs.getDate("date_of_birth"));
        p.gender = Gender.from(rs.getString("gender"));
        p.phone = rs.getString("phone");
        p.addressLine = rs.getString("address_line");
        int d = rs.getInt("district_id");
        p.districtId = rs.wasNull() ? null : d;
        p.districtName = rs.getString("district_name");
        p.note = rs.getString("note");
        p.status = EntityStatus.from(rs.getString("status"));
        p.photoUrl = rs.getString("photo_url");
        p.createdAt = Dates.toDateTime(rs.getTimestamp("created_at"));
        double lat = rs.getDouble("latitude");
        p.latitude = rs.wasNull() ? null : lat;
        double lng = rs.getDouble("longitude");
        p.longitude = rs.wasNull() ? null : lng;
        return p;
    }

    static PatientContact mapContact(ResultSet rs) throws SQLException {
        PatientContact k = new PatientContact();
        k.contactId = rs.getLong("contact_id");
        k.patientId = rs.getLong("patient_id");
        long u = rs.getLong("user_id");
        k.userId = rs.wasNull() ? null : u;
        k.fullName = rs.getString("full_name");
        k.relationship = Relationship.from(rs.getString("relationship"));
        k.phone = rs.getString("phone");
        k.email = rs.getString("email");
        k.isPrimary = rs.getInt("is_primary") == 1;
        k.canViewCare = rs.getInt("can_view_care") == 1;
        return k;
    }
}
