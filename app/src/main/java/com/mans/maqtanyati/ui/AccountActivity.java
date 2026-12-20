package com.mans.maqtanyati.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.google.firebase.auth.FirebaseUser;
import com.mans.maqtanyati.R;
import com.mans.maqtanyati.cloud.AuthManager;
import com.mans.maqtanyati.cloud.Cloud;
import com.mans.maqtanyati.cloud.SyncManager;
import com.mans.maqtanyati.data.Item;
import com.mans.maqtanyati.data.ItemsRepository;
import com.mans.maqtanyati.databinding.ActivityAccountBinding;
import com.mans.maqtanyati.security.BaseActivity;
import com.mans.maqtanyati.security.FingerprintAuth;
import com.mans.maqtanyati.security.LockState;
import com.mans.maqtanyati.security.PinLock;
import com.mans.maqtanyati.util.Ar;
import com.mans.maqtanyati.util.Prefs;

/** الحساب: دخول، حساب جديد، دخول بجوجل، مزامنة، خروج. */
public class AccountActivity extends BaseActivity {

    private ActivityAccountBinding binding;

    public static void start(Context context) {
        context.startActivity(new Intent(context, AccountActivity.class));
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAccountBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnAccountBack.setOnClickListener(v -> finish());
        binding.btnSignIn.setOnClickListener(v -> doSignIn());
        binding.btnSignUp.setOnClickListener(v -> doSignUp());
        binding.btnGoogle.setOnClickListener(v -> doGoogle());
        binding.tvReset.setOnClickListener(v -> doReset());
        binding.btnSignOut.setOnClickListener(v -> confirmSignOut());
        binding.btnSyncNow.setOnClickListener(v -> doSync());
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        if (!Cloud.available(this)) {
            binding.groupSignedOut.setVisibility(View.GONE);
            binding.groupSignedIn.setVisibility(View.GONE);
            binding.tvAuthStatus.setText(R.string.account_no_firebase);
            return;
        }
        FirebaseUser user = Cloud.user(this);
        if (user == null) {
            binding.groupSignedIn.setVisibility(View.GONE);
            binding.groupSignedOut.setVisibility(View.VISIBLE);
            binding.tvAuthTitle.setText(R.string.account_body);
            binding.tvAuthStatus.setText("");
            return;
        }
        binding.groupSignedOut.setVisibility(View.GONE);
        binding.groupSignedIn.setVisibility(View.VISIBLE);
        binding.tvAuthTitle.setText(R.string.account_signed_in_body);
        binding.tvAccountEmail.setText(user.getEmail() == null ? "" : user.getEmail());
        binding.tvAccountVerified.setText(user.isEmailVerified()
                ? getString(R.string.account_verified)
                : getString(R.string.account_not_verified));
        long last = Prefs.lastSync(this);
        String error = Prefs.lastSyncError(this);
        String status = last <= 0
                ? getString(R.string.account_never_synced)
                : getString(R.string.account_last_sync, Ar.dateTime(last));
        if (!TextUtils.isEmpty(error)) status = status + "\n" + error;
        binding.tvSyncStatus.setText(status);
    }

    private void busy(boolean on) {
        binding.btnSignIn.setEnabled(!on);
        binding.btnSignUp.setEnabled(!on);
        binding.btnGoogle.setEnabled(!on);
        binding.tvReset.setEnabled(!on);
        binding.btnSyncNow.setEnabled(!on);
    }

    private void doSignIn() {
        busy(true);
        binding.tvAuthStatus.setText(R.string.account_working);
        AuthManager.signIn(text(binding.etEmail), text(binding.etPassword), new AuthManager.Callback() {
            @Override
            public void ok(FirebaseUser user) {
                busy(false);
                afterAuth();
            }

            @Override
            public void fail(String message) {
                busy(false);
                binding.tvAuthStatus.setText(message);
            }
        });
    }

    private void doSignUp() {
        busy(true);
        binding.tvAuthStatus.setText(R.string.account_working);
        AuthManager.signUp(text(binding.etEmail), text(binding.etPassword), new AuthManager.Callback() {
            @Override
            public void ok(FirebaseUser user) {
                busy(false);
                Toast.makeText(AccountActivity.this, R.string.account_verify_sent, Toast.LENGTH_LONG).show();
                afterAuth();
            }

            @Override
            public void fail(String message) {
                busy(false);
                binding.tvAuthStatus.setText(message);
            }
        });
    }

    private void doGoogle() {
        busy(true);
        binding.tvAuthStatus.setText(R.string.account_working);
        AuthManager.signInWithGoogle(this, new AuthManager.Callback() {
            @Override
            public void ok(FirebaseUser user) {
                busy(false);
                afterAuth();
            }

            @Override
            public void fail(String message) {
                busy(false);
                binding.tvAuthStatus.setText(message);
            }
        });
    }

    private void doReset() {
        String email = text(binding.etEmail);
        if (TextUtils.isEmpty(email)) {
            binding.tvAuthStatus.setText(R.string.account_email_first);
            return;
        }
        busy(true);
        AuthManager.resetPassword(email, new AuthManager.Callback() {
            @Override
            public void ok(FirebaseUser user) {
                busy(false);
                binding.tvAuthStatus.setText(R.string.account_reset_sent);
            }

            @Override
            public void fail(String message) {
                busy(false);
                binding.tvAuthStatus.setText(message);
            }
        });
    }

    /** بعد أي دخول: نقل بيانات «local» للحساب، وبعدها مزامنة. */
    private void afterAuth() {
        String uid = Cloud.owner(this);
        ItemsRepository repo = new ItemsRepository(this, uid);
        int claimed = 0;
        try {
            claimed = repo.claimLocal(uid);
        } finally {
            repo.close();
        }
        if (claimed > 0) {
            Toast.makeText(this, getString(R.string.account_claimed, claimed), Toast.LENGTH_LONG).show();
        }
        binding.tvAuthStatus.setText(R.string.account_working);
        render();
        SyncManager.sync(this, result -> {
            render();
            if (!result.ok && !TextUtils.isEmpty(result.message)) {
                binding.tvAuthStatus.setText(result.message);
            } else {
                binding.tvAuthStatus.setText(getString(R.string.account_sync_done, result.pushed, result.pulled));
            }
            maybeOfferSecurity();
        });
    }

    /**
     * أول ما يدخل بحساب: نعرض عليه تأمين التطبيق مرة واحدة.
     * لحد دلوقتي كان الدخول بحساب جوجل بس، والتطبيق نفسه مفتوح لأي حد يمسك التليفون.
     */
    private void maybeOfferSecurity() {
        if (isFinishing()) return;
        if (PinLock.hasPin(this) && Prefs.lockEnabled(this)) return;
        if (Prefs.securityOffered(this)) return;
        if (!FingerprintAuth.available(this)) return;
        Prefs.markSecurityOffered(this);
        new AlertDialog.Builder(this)
                .setTitle(R.string.security_offer_title)
                .setMessage(R.string.security_offer_body)
                .setNegativeButton(R.string.security_offer_later, null)
                .setPositiveButton(R.string.security_offer_yes, (d, w) -> confirmFingerprint())
                .show();
    }

    private void confirmFingerprint() {
        FingerprintAuth.prompt(this, new FingerprintAuth.Callback() {
            @Override
            public void onSuccess() {
                Prefs.get(AccountActivity.this).edit()
                        .putBoolean(Prefs.KEY_LOCK_FINGER, true)
                        .putBoolean(Prefs.KEY_LOCK_ENABLED, true)
                        .apply();
                LockState.reset();
                if (PinLock.hasPin(AccountActivity.this)) {
                    Toast.makeText(AccountActivity.this, R.string.security_finger_enabled, Toast.LENGTH_LONG).show();
                    render();
                    return;
                }
                // البصمة محتاجة رمز احتياطي: لو المستشعر رفض في يوم يقدر يدخل.
                PinDialog.show(AccountActivity.this, () -> {
                    Prefs.get(AccountActivity.this).edit()
                            .putBoolean(Prefs.KEY_LOCK_ENABLED, true)
                            .putBoolean(Prefs.KEY_LOCK_FINGER, true)
                            .apply();
                    render();
                    Toast.makeText(AccountActivity.this, R.string.security_finger_enabled, Toast.LENGTH_LONG).show();
                }, () -> Prefs.get(AccountActivity.this).edit()
                        .putBoolean(Prefs.KEY_LOCK_FINGER, false)
                        .putBoolean(Prefs.KEY_LOCK_ENABLED, false)
                        .apply());
            }

            @Override
            public void onError(String message) {
                Toast.makeText(AccountActivity.this, R.string.security_finger_not_confirmed, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void doSync() {
        busy(true);
        binding.tvAuthStatus.setText(R.string.account_working);
        SyncManager.sync(this, result -> {
            busy(false);
            render();
            if (!result.ok) {
                binding.tvAuthStatus.setText(TextUtils.isEmpty(result.message)
                        ? getString(R.string.account_sync_failed) : result.message);
            } else {
                binding.tvAuthStatus.setText(getString(R.string.account_sync_done, result.pushed, result.pulled));
            }
        });
    }

    private void confirmSignOut() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.account_sign_out)
                .setMessage(R.string.account_sign_out_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.account_sign_out, (d, w) -> {
                    AuthManager.signOut();
                    render();
                })
                .show();
    }

    private static String text(EditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }
}
