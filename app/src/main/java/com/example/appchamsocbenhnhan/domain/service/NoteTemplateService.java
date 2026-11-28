package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.db.Tx;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.core.util.Validate;
import com.example.appchamsocbenhnhan.data.dao.AuditDao;
import com.example.appchamsocbenhnhan.data.dao.NoteTemplateDao;
import com.example.appchamsocbenhnhan.data.model.NoteTemplate;
import com.example.appchamsocbenhnhan.domain.Rules;

import java.util.List;

public class NoteTemplateService {

    private final NoteTemplateDao dao = new NoteTemplateDao();
    private final AuditDao auditDao = new AuditDao();

    public List<NoteTemplate> forShift(long shiftId) {
        Session.requireCaregiver();
        return Tx.read(c -> dao.forShift(c, shiftId));
    }

    public List<NoteTemplate> list(Integer serviceTypeId) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.activeFor(c, serviceTypeId));
    }

    public List<NoteTemplate> history() {
        Session.requireCoordinator();
        return Tx.read(dao::history);
    }

    public int copiedTemplateCount(long caregiverId, int days) {
        Session.requireCoordinator();
        return Tx.read(c -> dao.copiedTemplateCount(c, caregiverId, days));
    }

    public long create(Integer serviceTypeId, String title, String body) {
        Session.requireCoordinator();
        long actor = Session.userId();

        String cleanTitle = Validate.requiredMax(Validate.clean(title), 150, "tên mẫu");
        String cleanBody = Validate.requiredMax(Validate.clean(body), 1000, "nội dung mẫu");
        if (cleanBody.length() < Rules.MIN_REASON_LENGTH) {
            throw Validate.error("Nội dung mẫu quá ngắn. Mẫu vài chữ không giúp được gì "
                    + "cho người ghi chú, mà lại làm danh sách mẫu dài thêm.");
        }

        return Tx.write(c -> {
            for (NoteTemplate t : dao.activeFor(c, serviceTypeId)) {
                boolean sameScope = (t.serviceTypeId == null && serviceTypeId == null)
                        || (t.serviceTypeId != null && t.serviceTypeId.equals(serviceTypeId));
                if (sameScope && t.title.equalsIgnoreCase(cleanTitle)) {
                    throw new AppException(ErrorCode.CONFLICT,
                            "Đã có mẫu tên “" + t.title + "” cho phạm vi này. "
                          + "Hãy đặt tên khác, hoặc ngừng dùng mẫu cũ trước.");
                }
            }
            long id = dao.insert(c, serviceTypeId, cleanTitle, cleanBody, actor);
            auditDao.log(c, actor, AuditDao.CREATE, "NOTE_TEMPLATE", id,
                    "Thêm mẫu ghi chú “" + cleanTitle + "”");
            return id;
        });
    }

    public void retire(long templateId, String reason) {
        Session.requireCoordinator();
        long actor = Session.userId();

        String why = Validate.requiredMax(Validate.clean(reason), 500, "lý do ngừng dùng");
        if (why.length() < Rules.MIN_REASON_LENGTH) {
            throw Validate.error("Lý do ngừng dùng phải rõ ràng, ít nhất "
                    + Rules.MIN_REASON_LENGTH + " ký tự.");
        }

        Tx.writeVoid(c -> {
            NoteTemplate t = dao.byId(c, templateId);
            if (t == null) {
                throw new AppException(ErrorCode.BUSINESS_RULE, "Mẫu ghi chú không tồn tại.");
            }
            if (!t.active) {
                throw new AppException(ErrorCode.CONFLICT, "Mẫu này đã ngừng dùng rồi.");
            }
            if (dao.retire(c, templateId, actor, why) == 0) {
                throw new AppException(ErrorCode.CONFLICT,
                        "Mẫu vừa được người khác ngừng. Hãy mở lại danh sách.");
            }
            auditDao.log(c, actor, AuditDao.UPDATE, "NOTE_TEMPLATE", templateId,
                    "Ngừng dùng mẫu “" + t.title + "”: " + why);
        });
    }
}
