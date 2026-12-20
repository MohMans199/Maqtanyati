package com.mans.maqtanyati.ui;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.mans.maqtanyati.R;
import com.mans.maqtanyati.databinding.ActivityLockBinding;
import com.mans.maqtanyati.security.BaseActivity;
import com.mans.maqtanyati.security.FingerprintAuth;
import com.mans.maqtanyati.security.LockState;
import com.mans.maqtanyati.security.PinLock;
import com.mans.maqtanyati.util.Prefs;

/** شاشة القفل: بصمة الإصبع، ولو مش متاحة أو فشلت، رمز PIN. */
public class LockActivity extends BaseActivity {

    private ActivityLockBinding binding;
    private CancellationSignal signal;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int failures = 0;
    private boolean countingDown = false;

    private final Runnable countdown = new Runnable() {
        @Override
        public void run() {
            int left = PinLock.lockedSecondsLeft(LockActivity.this);
            if (left <= 0) {
                countingDown = false;
                binding.tvLockStatus.setText(R.string.lock_try_again);
                binding.btnUnlock.setEnabled(true);
                binding.etPin.setEnabled(true);
                return;
            }
            countingDown = true;
            binding.btnUnlock.setEnabled(false);
            binding.etPin.setEnabled(false);
            binding.tvLockStatus.setText(getString(R.string.lock_wait_seconds, left));
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLockBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setFinishOnTouchOutside(false);

        // الحد الأقصى للرمز زي ما هو مكتوب في الرسالة بالظبط: ٨ أرقام.
        binding.etPin.setFilters(new InputFilter[]{new InputFilter.LengthFilter(PinLock.MAX_DIGITS)});
        binding.etPin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);

        binding.btnUnlock.setOnClickListener(v -> tryPin());
        binding.etPin.setOnEditorActionListener((v, actionId, event) -> {
            tryPin();
            return true;
        });
        binding.btnFinger.setOnClickListener(v -> startFingerprint());
        binding.tvForgot.setOnClickListener(v -> forgotPin());
        binding.etPin.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (countingDown) return;
                binding.btnUnlock.setEnabled(PinLock.isValidFormat(s == null ? "" : s.toString()));
            }
        });
        binding.btnUnlock.setEnabled(false);

        if (FingerprintAuth.available(this) && Prefs.fingerEnabled(this)) {
            binding.btnFinger.setVisibility(View.VISIBLE);
            binding.tvLockHint.setText(R.string.lock_finger_hint);
        } else {
            binding.btnFinger.setVisibility(View.GONE);
            binding.tvLockHint.setText(R.string.lock_pin_hint);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (PinLock.lockedSecondsLeft(this) > 0) {
            handler.post(countdown);
        }
        if (FingerprintAuth.available(this) && Prefs.fingerEnabled(this)) {
            binding.getRoot().postDelayed(this::startFingerprint, 350);
        } else {
            binding.etPin.requestFocus();
        }
    }

    private void startFingerprint() {
        if (signal != null || countingDown) return;
        binding.tvLockStatus.setText(R.string.lock_finger_waiting);
        signal = FingerprintAuth.prompt(this, new FingerprintAuth.Callback() {
            @Override
            public void onSuccess() {
                signal = null;
                unlock();
            }

            @Override
            public void onError(String message) {
                signal = null;
                binding.tvLockStatus.setText(message);
            }
        });
    }

    private void tryPin() {
        String pin = binding.etPin.getText() == null ? "" : binding.etPin.getText().toString().trim();
        if (!PinLock.isValidFormat(pin)) {
            binding.tvLockStatus.setText(R.string.settings_pin_rule);
            return;
        }
        PinLock.Result result = PinLock.verify(this, pin);
        if (result == PinLock.Result.OK) {
            unlock();
            return;
        }
        if (result == PinLock.Result.LOCKED) {
            binding.etPin.setText("");
            binding.btnFinger.setVisibility(View.GONE);
            handler.post(countdown);
            return;
        }
        failures++;
        binding.etPin.setText("");
        binding.tvLockStatus.setText(R.string.lock_wrong_pin);
        if (failures >= 3) {
            binding.btnFinger.setVisibility(View.GONE);
        }
        hideKeyboard();
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(binding.etPin.getWindowToken(), 0);
    }

    private void unlock() {
        LockState.markUnlocked();
        BaseActivity.lockScreenClosed();
        setResult(RESULT_OK);
        finish();
    }

    /**
     * نسيت الرمز: التأكيد بقفل التليفون نفسه (بصمة/نمط/باسورد الجهاز).
     * لو التليفون مفيهوش قفل، بنقفل الحساب ونطلب تسجيل دخول من جديد
     * (البيانات بتترجع من السحابة).
     */
    private void forgotPin() {
        KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
        if (km != null && km.isKeyguardSecure()) {
            Intent intent = km.createConfirmDeviceCredentialIntent(
                    getString(R.string.lock_forgot_title), getString(R.string.lock_forgot_body));
            if (intent != null) {
                startActivityForResult(intent, 7001);
                return;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.lock_forgot_title)
                .setMessage(R.string.lock_forgot_no_device_lock)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.lock_reset_confirm, (d, w) -> {
                    PinLock.clear(this);
                    LockState.reset();
                    BaseActivity.lockScreenClosed();
                    finish();
                })
                .show();
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 7001) {
            if (resultCode == RESULT_OK) {
                // المستخدم أكد إنه صاحب التليفون: بنطلب رمز جديد من الإعدادات
                PinLock.clear(this);
                LockState.markUnlocked();
                BaseActivity.lockScreenClosed();
                finish();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(countdown);
        if (signal != null) {
            try {
                signal.cancel();
            } catch (Exception ignored) {
            }
            signal = null;
        }
    }
}
