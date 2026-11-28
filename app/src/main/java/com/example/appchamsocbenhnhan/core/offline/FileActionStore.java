package com.example.appchamsocbenhnhan.core.offline;

import com.example.appchamsocbenhnhan.core.util.Dates;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class FileActionStore implements ActionStore {

    private static final String SEP = "\u001F";

    private final File file;

    private int skippedLines;

    public FileActionStore(File file) {
        this.file = file;
    }

    public int skippedLines() {
        return skippedLines;
    }

    @Override
    public List<PendingAction> readAll() {
        skippedLines = 0;
        List<PendingAction> out = new ArrayList<>();
        if (!file.exists()) {
            return out;
        }

        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.trim().isEmpty()) {
                    continue;
                }
                PendingAction a = decode(line);
                if (a == null) {
                    skippedLines++;
                } else {
                    out.add(a);
                }
            }
        } catch (IOException e) {

            return new ArrayList<>();
        }
        return out;
    }

    @Override
    public void writeAll(List<PendingAction> actions) {
        File tmp = new File(file.getParentFile(), file.getName() + ".tmp");
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }

            try (Writer w = new OutputStreamWriter(
                    new FileOutputStream(tmp), StandardCharsets.UTF_8)) {
                for (PendingAction a : actions) {
                    w.write(encode(a));
                    w.write('\n');
                }
            }

            if (file.exists() && !file.delete()) {
                throw new IOException("Khong xoa duoc tep hang doi cu");
            }
            if (!tmp.renameTo(file)) {
                throw new IOException("Khong doi ten duoc tep hang doi");
            }
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Khong ghi duoc hang doi ngoai tuyen: " + e.getMessage(), e);
        }
    }

    @Override
    public void clear() {
        if (file.exists()) {
            file.delete();
        }
    }

    private static String encode(PendingAction a) {
        return String.join(SEP,
                nz(a.actionId),
                nz(a.type),
                String.valueOf(a.shiftId),
                a.deviceAt == null ? "" : a.deviceAt.toString(),
                esc(a.reason),
                esc(a.payload),
                String.valueOf(a.attempts),
                esc(a.lastError),
                a.dead ? "1" : "0");
    }

    private static PendingAction decode(String line) {
        String[] p = line.split(SEP, -1);
        if (p.length != 9) {
            return null;
        }
        try {
            PendingAction a = new PendingAction();
            a.actionId = p[0];
            a.type = p[1];
            a.shiftId = Long.parseLong(p[2]);
            a.deviceAt = p[3].isEmpty() ? null : LocalDateTime.parse(p[3]);
            a.reason = unesc(p[4]);
            a.payload = unesc(p[5]);
            a.attempts = Integer.parseInt(p[6]);
            a.lastError = unesc(p[7]);
            a.dead = "1".equals(p[8]);

            return a.actionId == null || a.actionId.isEmpty() ? null : a;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r");
    }

    private static String unesc(String s) {
        if (s == null || s.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                if (n == 'n') {
                    sb.append('\n');
                } else if (n == 'r') {
                    sb.append('\r');
                } else {
                    sb.append(n);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    static String isoOf(LocalDateTime t) {
        return t == null ? "" : Dates.fmtDateTime(t);
    }
}
