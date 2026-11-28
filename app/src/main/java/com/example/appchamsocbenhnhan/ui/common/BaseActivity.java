package com.example.appchamsocbenhnhan.ui.common;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.concurrent.AppExecutors;
import com.example.appchamsocbenhnhan.core.concurrent.Callback;
import com.example.appchamsocbenhnhan.core.concurrent.Result;
import com.example.appchamsocbenhnhan.core.error.AppException;
import com.example.appchamsocbenhnhan.core.error.ErrorCode;
import com.example.appchamsocbenhnhan.core.session.Session;
import com.example.appchamsocbenhnhan.ui.auth.LoginActivity;

import java.util.ArrayList;
import java.util.List;

public abstract class BaseActivity extends AppCompatActivity {

    protected boolean requiresLogin() {
        return true;
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (requiresLogin() && !Session.isLoggedIn()) {
            goToLogin();
        }
    }

    protected <T> void callService(AppExecutors.Job<T> job, OnSuccess<T> onSuccess) {
        callService(job, onSuccess, null);
    }

    protected <T> void callService(AppExecutors.Job<T> job, OnSuccess<T> onSuccess,
                                   @Nullable Runnable onFinally) {
        callService(job, onSuccess, onFinally, null);
    }

    protected <T> void callService(AppExecutors.Job<T> job, OnSuccess<T> onSuccess,
                                   @Nullable Runnable onFinally,
                                   @Nullable ErrorHandler onError) {
        dangChay++;
        hienThanhDangTai(true);
        AppExecutors.run(job, new Callback<T>() {
            @Override
            public void onResult(Result<T> result) {
                dangChay--;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                hienThanhDangTai(dangChay > 0);
                if (onFinally != null) {
                    onFinally.run();
                }
                if (result.isOk()) {
                    onSuccess.run(result.data());
                } else if (onError == null || !onError.handle(result.error())) {
                    showError(result.error());
                }
            }
        });
    }

    public interface ErrorHandler {
        boolean handle(AppException e);
    }

    public interface OnSuccess<T> {
        void run(T data);
    }

    protected void showError(AppException e) {
        if (e.code() == ErrorCode.AUTH && !Session.isLoggedIn()) {
            toast(e.getMessage());
            goToLogin();
            return;
        }
        if (e.code() == ErrorCode.VALIDATION) {
            snack(e.getMessage());
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(titleFor(e.code()))
                .setMessage(e.getMessage())
                .setPositiveButton(R.string.action_close, null)
                .show();
    }

    private String titleFor(ErrorCode code) {
        switch (code) {
            case PERMISSION:
                return getString(R.string.err_title_permission);
            case CONFLICT:
                return getString(R.string.err_title_conflict);
            case CONNECTION:
                return getString(R.string.err_title_connection);
            case BUSINESS_RULE:
                return getString(R.string.err_title_business);
            default:
                return getString(R.string.err_title_unexpected);
        }
    }

    protected void snack(String message) {
        View root = findViewById(android.R.id.content);
        if (root != null) {
            Snackbar.make(root, message, Snackbar.LENGTH_LONG).show();
        } else {
            toast(message);
        }
    }

    protected void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    protected void confirm(String title, String message, String okLabel, Runnable onOk) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(okLabel, (d, which) -> onOk.run())
                .show();
    }

    protected void goToLogin() {
        Session.clear();
        Intent i = new Intent(this, LoginActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }

    protected void open(Class<? extends Activity> target) {
        startActivity(new Intent(this, target));
    }

    protected void openTab(Class<? extends Activity> target) {
        if (target.isInstance(this)) {
            return;
        }
        Intent i = new Intent(this, target);
        i.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(i);
        overridePendingTransition(0, 0);
    }

    protected void open(Class<? extends Activity> target, String key, long value) {
        Intent i = new Intent(this, target);
        i.putExtra(key, value);
        startActivity(i);
    }

    protected void hideKeyboard() {
        View v = getCurrentFocus();
        if (v != null) {
            InputMethodManager imm =
                    (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
            }
        }
    }

    protected void setBusy(View button, boolean busy) {
        if (button != null) {
            button.setEnabled(!busy);
            button.setAlpha(busy ? 0.6f : 1f);
        }
    }

    protected void withPermissions(String[] permissions, Runnable onDone) {
        List<String> thieu = new ArrayList<>();
        for (String p : permissions) {
            if (ContextCompat.checkSelfPermission(this, p)
                    != PackageManager.PERMISSION_GRANTED) {
                thieu.add(p);
            }
        }
        if (thieu.isEmpty()) {
            onDone.run();
            return;
        }
        pendingAfterPermission = onDone;
        ActivityCompat.requestPermissions(
                this, thieu.toArray(new String[0]), REQ_PERMISSION);
    }

    private static final int REQ_PERMISSION = 9001;
    private Runnable pendingAfterPermission;

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_PERMISSION) {
            return;
        }
        Runnable r = pendingAfterPermission;
        pendingAfterPermission = null;

        if (r != null) {
            r.run();
        }
    }

    @Override
    public void setContentView(int layoutResID) {
        super.setContentView(layoutResID);
        chuaChoThanhHeThong();
        ganMuiTenQuayLai();
    }

    private void ganMuiTenQuayLai() {
        View v = findViewById(R.id.toolbar);
        if (!(v instanceof androidx.appcompat.widget.Toolbar)) {
            return;
        }
        androidx.appcompat.widget.Toolbar tb = (androidx.appcompat.widget.Toolbar) v;

        if (tb.getNavigationIcon() == null) {
            return;
        }
        tb.setNavigationOnClickListener(x -> finish());
    }

    private void chuaChoThanhHeThong() {
        ViewGroup content = findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0) {
            return;
        }
        final View root = content.getChildAt(0);

        final View header = root.findViewById(R.id.screen_header);
        final View thanhDuoi = timThanhDuoi(root);
        final View vungCuon = timVungCuon(root);
        final List<View> nutNoi = timNutNoi(root);
        thuGonNutNoiKhiCuon(vungCuon, nutNoi);
        final boolean coAppBar = timTheoLoai(root, AppBarLayout.class) != null;

        final int demHeader = header != null ? header.getPaddingTop() : 0;
        final int demThanh = thanhDuoi != null ? thanhDuoi.getPaddingBottom() : 0;
        final int demCuon = vungCuon != null ? vungCuon.getPaddingBottom() : 0;
        final int demRoot = root.getPaddingBottom();
        final List<Integer> leNut = new ArrayList<>();
        for (View v : nutNoi) {
            leNut.add(((ViewGroup.MarginLayoutParams) v.getLayoutParams()).bottomMargin);
        }

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, wi) -> {
            Insets thanh = wi.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets banPhim = wi.getInsets(WindowInsetsCompat.Type.ime());

            int duoi = Math.max(thanh.bottom, banPhim.bottom);

            if (!coAppBar && header != null) {
                header.setPadding(header.getPaddingLeft(), demHeader + thanh.top,
                        header.getPaddingRight(), header.getPaddingBottom());
            }
            if (thanhDuoi != null) {
                thanhDuoi.setPadding(thanhDuoi.getPaddingLeft(), thanhDuoi.getPaddingTop(),
                        thanhDuoi.getPaddingRight(), demThanh + duoi);
            }
            if (vungCuon != null) {
                vungCuon.setPadding(vungCuon.getPaddingLeft(), vungCuon.getPaddingTop(),
                        vungCuon.getPaddingRight(), demCuon + duoi);
            }
            if (thanhDuoi == null && vungCuon == null) {
                root.setPadding(root.getPaddingLeft(), root.getPaddingTop(),
                        root.getPaddingRight(), demRoot + duoi);
            }

            for (int i = 0; i < nutNoi.size(); i++) {
                View nut = nutNoi.get(i);
                ViewGroup.MarginLayoutParams lp =
                        (ViewGroup.MarginLayoutParams) nut.getLayoutParams();
                lp.bottomMargin = leNut.get(i) + duoi;
                nut.setLayoutParams(lp);
            }
            return wi;
        });
    }

    @Nullable
    private View timThanhDuoi(View root) {
        if (!(root instanceof CoordinatorLayout)) {
            return null;
        }
        ViewGroup vg = (ViewGroup) root;
        View ketQua = null;
        for (int i = 0; i < vg.getChildCount(); i++) {
            View con = vg.getChildAt(i);
            if (con instanceof FloatingActionButton
                    || con instanceof ExtendedFloatingActionButton) {
                continue;
            }
            if (!(con.getLayoutParams() instanceof CoordinatorLayout.LayoutParams)) {
                continue;
            }
            int neo = ((CoordinatorLayout.LayoutParams) con.getLayoutParams()).gravity;
            if ((neo & Gravity.BOTTOM) == Gravity.BOTTOM) {

                ketQua = con;
            }
        }
        return ketQua;
    }

    private List<View> timNutNoi(View root) {
        List<View> ds = new ArrayList<>();
        if (!(root instanceof ViewGroup)) {
            return ds;
        }
        ViewGroup vg = (ViewGroup) root;
        for (int i = 0; i < vg.getChildCount(); i++) {
            View con = vg.getChildAt(i);
            if ((con instanceof FloatingActionButton
                    || con instanceof ExtendedFloatingActionButton)
                    && con.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                ds.add(con);
            }
        }
        return ds;
    }

    @Nullable
    private View timVungCuon(View root) {
        if (root instanceof android.widget.ScrollView
                || root instanceof androidx.core.widget.NestedScrollView) {
            return root;
        }
        View v = timTheoLoai(root, androidx.core.widget.NestedScrollView.class);
        if (v == null) {
            v = timTheoLoai(root, android.widget.ScrollView.class);
        }
        if (v == null) {
            v = timTheoLoai(root, androidx.recyclerview.widget.RecyclerView.class);
        }
        return v;
    }

    @Nullable
    private View timTheoLoai(View root, Class<?> loai) {
        List<View> hangCho = new ArrayList<>();
        hangCho.add(root);
        for (int i = 0; i < hangCho.size(); i++) {
            View v = hangCho.get(i);
            if (loai.isInstance(v)) {
                return v;
            }
            if (v instanceof ViewGroup) {
                ViewGroup vg = (ViewGroup) v;
                for (int j = 0; j < vg.getChildCount(); j++) {
                    hangCho.add(vg.getChildAt(j));
                }
            }
        }
        return null;
    }

    private int dangChay;
    private LinearProgressIndicator thanhDangTai;

    private void hienThanhDangTai(boolean dangTai) {
        if (thanhDangTai == null) {
            if (!dangTai) {
                return;
            }
            thanhDangTai = taoThanhDangTai();
            if (thanhDangTai == null) {
                return;
            }
        }
        thanhDangTai.setVisibility(dangTai ? View.VISIBLE : View.GONE);
    }

    @Nullable
    private LinearProgressIndicator taoThanhDangTai() {
        ViewGroup content = findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0) {
            return null;
        }
        View root = content.getChildAt(0);
        View appBar = timTheoLoai(root, AppBarLayout.class);
        if (appBar == null) {
            return null;
        }
        LinearProgressIndicator bar = new LinearProgressIndicator(this);
        bar.setIndeterminate(true);
        bar.setVisibility(View.GONE);

        ((AppBarLayout) appBar).addView(bar, new AppBarLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return bar;
    }

    private void thuGonNutNoiKhiCuon(View vungCuon, List<View> nutNoi) {
        if (vungCuon == null || nutNoi.isEmpty()) {
            return;
        }
        final List<ExtendedFloatingActionButton> nutDai = new ArrayList<>();
        for (View v : nutNoi) {
            if (v instanceof ExtendedFloatingActionButton) {
                nutDai.add((ExtendedFloatingActionButton) v);
            }
        }
        if (nutDai.isEmpty()) {
            return;
        }

        if (vungCuon instanceof androidx.recyclerview.widget.RecyclerView) {
            ((androidx.recyclerview.widget.RecyclerView) vungCuon).addOnScrollListener(
                    new androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
                        @Override
                        public void onScrolled(
                                androidx.recyclerview.widget.RecyclerView rv,
                                int dx, int dy) {
                            doiHinhNut(nutDai, dy);
                        }
                    });
        } else if (vungCuon instanceof androidx.core.widget.NestedScrollView) {
            ((androidx.core.widget.NestedScrollView) vungCuon).setOnScrollChangeListener(
                    (androidx.core.widget.NestedScrollView.OnScrollChangeListener)
                    (v, x, y, xCu, yCu) -> doiHinhNut(nutDai, y - yCu));
        }
    }

    private static void doiHinhNut(List<ExtendedFloatingActionButton> nut, int huong) {

        if (huong > 4) {
            for (ExtendedFloatingActionButton n : nut) {
                if (n.isExtended()) {
                    n.shrink();
                }
            }
        } else if (huong < -4) {
            for (ExtendedFloatingActionButton n : nut) {
                if (!n.isExtended()) {
                    n.extend();
                }
            }
        }
    }
}
