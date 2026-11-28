package com.example.appchamsocbenhnhan.ui.common;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;

import androidx.annotation.Nullable;

import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import com.example.appchamsocbenhnhan.R;
import com.example.appchamsocbenhnhan.core.util.Dates;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public abstract class FormActivity extends BaseActivity {

    protected String textOf(int editTextId) {
        android.widget.TextView et = findViewById(editTextId);
        if (et == null || et.getText() == null) {
            return null;
        }
        String s = et.getText().toString().trim();
        return s.isEmpty() ? null : s;
    }

    protected void setText(int editTextId, String value) {
        android.widget.TextView et = findViewById(editTextId);
        if (et != null) {
            et.setText(value == null ? "" : value);
        }
    }

    protected Integer intOf(int editTextId) {
        String s = textOf(editTextId);
        if (s == null) {
            return null;
        }
        try {
            return Integer.parseInt(s.replaceAll("[^0-9-]", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    protected BigDecimal moneyOf(int editTextId) {
        String s = textOf(editTextId);
        if (s == null) {
            return null;
        }
        try {
            return new BigDecimal(s.replaceAll("[^0-9.]", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    protected BigDecimal decimalOf(int editTextId) {
        String s = textOf(editTextId);
        if (s == null) {
            return null;
        }
        try {
            return new BigDecimal(s.replace(',', '.').replaceAll("[^0-9.]", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    protected void setError(int layoutId, @Nullable String message) {
        TextInputLayout til = findViewById(layoutId);
        if (til != null) {
            til.setError(message);
        }
    }

    private final java.util.HashMap<Integer, LocalDate> pickedDates = new java.util.HashMap<>();
    private final java.util.HashMap<Integer, LocalTime> pickedTimes = new java.util.HashMap<>();

    protected void bindDatePicker(int editTextId, @Nullable LocalDate min,
                                  @Nullable LocalDate max) {

        android.widget.TextView et = findViewById(editTextId);
        if (et == null) {
            return;
        }
        et.setFocusable(false);
        et.setClickable(true);
        View.OnClickListener open = v -> {
            LocalDate cur = pickedDates.containsKey(editTextId)
                    ? pickedDates.get(editTextId) : LocalDate.now();
            DatePickerDialog dlg = new DatePickerDialog(this,
                    (view, y, m, d) -> {
                        LocalDate picked = LocalDate.of(y, m + 1, d);
                        pickedDates.put(editTextId, picked);
                        et.setText(Dates.fmtDate(picked));
                        setError(layoutOf(editTextId), null);
                    },
                    cur.getYear(), cur.getMonthValue() - 1, cur.getDayOfMonth());
            if (min != null) {
                dlg.getDatePicker().setMinDate(
                        min.atStartOfDay(java.time.ZoneId.systemDefault())
                                .toInstant().toEpochMilli());
            }
            if (max != null) {
                dlg.getDatePicker().setMaxDate(
                        max.atStartOfDay(java.time.ZoneId.systemDefault())
                                .toInstant().toEpochMilli());
            }
            dlg.show();
        };
        et.setOnClickListener(open);
        TextInputLayout til = findViewById(layoutOf(editTextId));
        if (til != null) {
            til.setEndIconOnClickListener(open);
        }
    }

    protected void bindTimePicker(int editTextId) {
        android.widget.TextView et = findViewById(editTextId);
        if (et == null) {
            return;
        }
        et.setFocusable(false);
        et.setClickable(true);
        et.setOnClickListener(v -> {
            LocalTime cur = pickedTimes.containsKey(editTextId)
                    ? pickedTimes.get(editTextId) : LocalTime.of(8, 0);
            new TimePickerDialog(this,
                    (view, h, m) -> {
                        LocalTime picked = LocalTime.of(h, m);
                        pickedTimes.put(editTextId, picked);
                        et.setText(picked.format(Dates.T_VN));
                        setError(layoutOf(editTextId), null);
                    },
                    cur.getHour(), cur.getMinute(), true).show();
        });
    }

    protected LocalDate dateOf(int editTextId) {
        return pickedDates.get(editTextId);
    }

    protected LocalTime timeOf(int editTextId) {
        return pickedTimes.get(editTextId);
    }

    protected void presetDate(int editTextId, LocalDate value) {
        if (value == null) {
            return;
        }
        pickedDates.put(editTextId, value);
        setText(editTextId, Dates.fmtDate(value));
    }

    protected void presetTime(int editTextId, LocalTime value) {
        if (value == null) {
            return;
        }
        pickedTimes.put(editTextId, value);
        setText(editTextId, value.format(Dates.T_VN));
    }

    protected LocalDateTime dateTimeOf(int dateFieldId, int timeFieldId) {
        LocalDate d = dateOf(dateFieldId);
        LocalTime t = timeOf(timeFieldId);
        if (d == null || t == null) {
            return null;
        }
        return d.atTime(t);
    }

    private int layoutOf(int editTextId) {
        String name = getResources().getResourceEntryName(editTextId);
        if (name == null) {
            return View.NO_ID;
        }
        String bare = name.startsWith("et_") ? name.substring(3)
                : name.startsWith("act_") ? name.substring(4) : null;
        if (bare != null) {
            int id = getResources().getIdentifier("til_" + bare, "id", getPackageName());
            if (id != 0) {
                return id;
            }
        }
        return View.NO_ID;
    }

    public static class Option {
        public final long id;
        public final String label;

        public Option(long id, String label) {
            this.id = id;
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final java.util.HashMap<Integer, List<Option>> options = new java.util.HashMap<>();
    private final java.util.HashMap<Integer, Long> chosen = new java.util.HashMap<>();

    protected void bindDropdown(int viewId, List<Option> items) {
        MaterialAutoCompleteTextView view = findViewById(viewId);
        if (view == null) {
            return;
        }
        options.put(viewId, items);
        List<String> labels = new ArrayList<>();
        for (Option o : items) {
            labels.add(o.label);
        }
        view.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, labels));
        view.setOnItemClickListener((parent, v, position, id) ->
                chosen.put(viewId, items.get(position).id));
    }

    protected Long chosenOf(int viewId) {
        return chosen.get(viewId);
    }

    protected void presetChoice(int viewId, long id) {
        List<Option> items = options.get(viewId);
        if (items == null) {
            return;
        }
        for (Option o : items) {
            if (o.id == id) {
                chosen.put(viewId, id);
                MaterialAutoCompleteTextView view = findViewById(viewId);
                if (view != null) {
                    view.setText(o.label, false);
                }
                return;
            }
        }
    }

    protected boolean isBlank(String s) {
        return TextUtils.isEmpty(s);
    }
}
