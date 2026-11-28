package com.example.appchamsocbenhnhan.domain.service;

import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.data.model.AssignmentSuggestion;
import com.example.appchamsocbenhnhan.data.model.CaregiverCandidate;
import com.example.appchamsocbenhnhan.domain.Rules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AssignmentRecommender {

    private final SchedulingService scheduling = new SchedulingService();

    public List<AssignmentSuggestion> suggest(long shiftId, int limit) {
        Session.requireCoordinator();

        List<AssignmentSuggestion> out = new ArrayList<>();
        for (CaregiverCandidate k : scheduling.candidatesFor(shiftId)) {
            if (!k.isAssignable()) {
                continue;
            }
            out.add(score(k));
        }
        Collections.sort(out, (a, b) -> b.score - a.score);
        return out.size() > limit ? out.subList(0, limit) : out;
    }

    public static AssignmentSuggestion score(CaregiverCandidate k) {
        AssignmentSuggestion s = new AssignmentSuggestion();
        s.candidate = k;
        s.reasons = new ArrayList<>();

        if (k.completedWithPatient > 0) {
            int pts = Math.min(k.completedWithPatient * Rules.SUGGEST_PER_PAST_SHIFT,
                    Rules.SUGGEST_CONTINUITY_CAP);
            s.score += pts;
            s.reasons.add("Đã chăm sóc người bệnh này " + k.completedWithPatient
                    + " ca (+" + pts + ")");
        }

        if (k.preferredByPatient) {
            s.score += Rules.SUGGEST_PREFERRED;
            s.reasons.add("Được người bệnh đánh dấu ưu tiên (+"
                    + Rules.SUGGEST_PREFERRED + ")");
        }

        if (!k.outsideDeclaredHours) {
            s.score += Rules.SUGGEST_IN_AVAILABILITY;
            s.reasons.add("Nằm trong khung giờ đã khai rảnh (+"
                    + Rules.SUGGEST_IN_AVAILABILITY + ")");
        } else {
            s.reasons.add("Ngoài khung giờ đã khai rảnh — vẫn giao được nhưng nên hỏi trước");
        }

        if (k.certificateValid) {
            s.score += Rules.SUGGEST_CERT_VALID;
            s.reasons.add("Chứng chỉ còn hạn (+" + Rules.SUGGEST_CERT_VALID + ")");
        } else {
            s.reasons.add("Không có chứng chỉ còn hạn tại thời điểm ca diễn ra");
        }

        if (k.restTooShort) {
            s.score -= Rules.SUGGEST_SHORT_REST_PENALTY;
            s.reasons.add("Khoảng nghỉ giữa hai ca dưới "
                    + Rules.MIN_REST_HOURS_BETWEEN_SHIFTS + " giờ (-"
                    + Rules.SUGGEST_SHORT_REST_PENALTY + ")");
        }

        if (k.hoursThatDay > Rules.MAX_HOURS_PER_DAY_WARNING) {
            s.score -= Rules.SUGGEST_HIGH_LOAD_PENALTY;
            s.reasons.add("Đã nhận " + k.hoursThatDay + " giờ trong ngày đó (-"
                    + Rules.SUGGEST_HIGH_LOAD_PENALTY + ")");
        }

        if (s.reasons.isEmpty()) {
            s.reasons.add("Đủ điều kiện, không có dấu hiệu nào nổi bật");
        }
        return s;
    }
}
