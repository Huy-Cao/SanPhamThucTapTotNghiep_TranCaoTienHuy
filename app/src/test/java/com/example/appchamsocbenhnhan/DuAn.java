package com.example.appchamsocbenhnhan;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

final class DuAn {

    private static File goc;

    private DuAn() {
    }

    static File goc() {
        if (goc != null) {
            return goc;
        }
        File d = new File(System.getProperty("user.dir")).getAbsoluteFile();
        for (int i = 0; i < 8 && d != null; i++) {
            File thu = new File(d, "app/src/main/res/layout");
            if (thu.isDirectory()) {
                goc = new File(d, "app");
                return goc;
            }
            d = d.getParentFile();
        }

        File duDoan = new File("E:/BaoCaoThucTap/Dot2/Project_App/app");
        if (new File(duDoan, "src/main/res/layout").isDirectory()) {
            goc = duDoan;
            return goc;
        }
        return null;
    }

    static boolean coMaNguon() {
        return goc() != null;
    }

    static File thuMucLayout() {
        return new File(goc(), "src/main/res/layout");
    }

    static File thuMucGiaoDien() {
        return new File(goc(), "src/main/java/com/example/appchamsocbenhnhan/ui");
    }

    static List<File> layoutManHinh() {
        List<File> ra = new ArrayList<>();
        File[] ds = thuMucLayout().listFiles();
        if (ds == null) {
            return ra;
        }
        for (File f : ds) {
            if (f.getName().startsWith("activity_") && f.getName().endsWith(".xml")) {
                ra.add(f);
            }
        }
        ra.sort((a, b) -> a.getName().compareTo(b.getName()));
        return ra;
    }

    static List<File> moiLayout() {
        List<File> ra = new ArrayList<>();
        File[] ds = thuMucLayout().listFiles();
        if (ds == null) {
            return ra;
        }
        for (File f : ds) {
            if (f.getName().endsWith(".xml")) {
                ra.add(f);
            }
        }
        ra.sort((a, b) -> a.getName().compareTo(b.getName()));
        return ra;
    }

    static List<File> maGiaoDien() {
        List<File> ra = new ArrayList<>();
        gom(thuMucGiaoDien(), ra);
        ra.sort((a, b) -> a.getName().compareTo(b.getName()));
        return ra;
    }

    private static void gom(File d, List<File> ra) {
        File[] ds = d.listFiles();
        if (ds == null) {
            return;
        }
        for (File f : ds) {
            if (f.isDirectory()) {
                gom(f, ra);
            } else if (f.getName().endsWith(".java")) {
                ra.add(f);
            }
        }
    }

    static String doc(File f) {
        try {
            return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Không đọc được " + f, e);
        }
    }

    static String maCuaLayout(String tenLayout) {
        String khoa = "R.layout." + tenLayout;
        for (File f : maGiaoDien()) {
            String s = doc(f);
            if (s.contains(khoa) && s.contains("setContentView")) {
                return s;
            }
        }
        return null;
    }
}
