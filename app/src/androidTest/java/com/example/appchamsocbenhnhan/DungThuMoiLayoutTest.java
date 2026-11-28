package com.example.appchamsocbenhnhan;

import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.widget.FrameLayout;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public class DungThuMoiLayoutTest {

    @Test
    public void moiLayoutDeuDungDuocTrenMay() {
        final List<String> loi = new ArrayList<>();
        final int[] dem = {0};

        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context goc = InstrumentationRegistry.getInstrumentation().getTargetContext();
            Context ctx = new ContextThemeWrapper(goc, R.style.Theme_Appchamsocbenhnhan);
            LayoutInflater inflater = LayoutInflater.from(ctx);
            FrameLayout khung = new FrameLayout(ctx);

            for (Field f : R.layout.class.getFields()) {
                int id;
                try {
                    id = f.getInt(null);
                } catch (IllegalAccessException e) {
                    continue;
                }
                dem[0]++;
                try {
                    inflater.inflate(id, khung, false);
                } catch (Throwable t) {
                    Throwable cuoi = t;
                    while (cuoi.getCause() != null) {
                        cuoi = cuoi.getCause();
                    }
                    loi.add(f.getName() + " — " + cuoi.getClass().getSimpleName()
                            + ": " + cuoi.getMessage());
                }
            }
        });

        assertTrue("Phải tìm thấy layout để dựng thử", dem[0] > 0);
        assertTrue("Layout không dựng được sẽ làm màn hình tắt ngay khi mở:\n"
                + String.join("\n", loi), loi.isEmpty());
    }
}
