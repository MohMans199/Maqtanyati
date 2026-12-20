package com.mans.maqtanyati.ui;

import android.content.Context;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.mans.maqtanyati.R;
import com.mans.maqtanyati.security.PinLock;

/**
 * نافذة تحديد رمز الدخول. الحد اللي في الرسالة هو نفسه الحد اللي الخانة بتقبله،
 * فالرسالة والتحقق بيتفقوا: مفيش خانة بتاخد أكتر من ٨ أرقام ومفيش رسالة بتقول حد تاني.
 */
public final class PinDialog {

    public interface Done {
        void run();
    }

    private PinDialog() {
    }

    public static void show(Context context, Done onSet, Done onCancel) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * context.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);

        EditText first = field(context, context.getString(R.string.settings_pin_new));
        EditText second = field(context, context.getString(R.string.settings_pin_repeat));
        TextView error = new TextView(context);
        error.setTextColor(context.getResources().getColor(R.color.danger));
        error.setTextSize(13f);
        error.setPadding(0, pad / 2, 0, 0);
        // الرسالة الحمرا تحت مابتظهرش غير لما يكون فيه خطأ فعلي — مش سطر متكرر فوق وتحت.
        error.setVisibility(android.view.View.GONE);
        box.addView(first);
        box.addView(second);
        box.addView(error);

        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                int text = problem(first, second);
                if (text == 0 || value(first).isEmpty()) {
                    error.setVisibility(android.view.View.GONE);
                } else {
                    error.setText(text);
                    error.setVisibility(android.view.View.VISIBLE);
                }
            }
        };
        first.addTextChangedListener(watcher);
        second.addTextChangedListener(watcher);

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(R.string.settings_pin_set)
                .setMessage(R.string.settings_pin_rule)
                .setView(box)
                .setNegativeButton(R.string.cancel, (d, w) -> {
                    if (onCancel != null) onCancel.run();
                })
                .setPositiveButton(R.string.save, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            int text = problem(first, second);
            if (text != 0) {
                error.setText(text);
                error.setVisibility(android.view.View.VISIBLE);
                Toast.makeText(context, text, Toast.LENGTH_SHORT).show();
                return;
            }
            PinLock.setPin(context, value(first));
            dialog.dismiss();
            if (onSet != null) onSet.run();
        }));
        dialog.show();
    }

    private static EditText field(Context context, String hint) {
        EditText field = new EditText(context);
        field.setHint(hint);
        field.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        field.setMaxLines(1);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(PinLock.MAX_DIGITS)});
        return field;
    }

    private static String value(EditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }

    /** 0 لو الرمز سليم، أو رقم رسالة المشكلة. */
    private static int problem(EditText firstField, EditText secondField) {
        String first = value(firstField);
        String second = value(secondField);
        if (first.length() < PinLock.MIN_DIGITS) return R.string.settings_pin_short;
        if (!PinLock.isValidFormat(first)) return R.string.settings_pin_rule;
        if (!second.isEmpty() && !first.equals(second)) return R.string.settings_pin_mismatch;
        return 0;
    }
}
