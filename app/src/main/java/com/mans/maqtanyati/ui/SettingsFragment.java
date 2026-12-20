package com.mans.maqtanyati.ui;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.mans.maqtanyati.R;
import com.mans.maqtanyati.cloud.Cloud;
import com.mans.maqtanyati.data.Item;
import com.mans.maqtanyati.data.ItemsRepository;
import com.mans.maqtanyati.databinding.FragmentSettingsBinding;
import com.mans.maqtanyati.security.FingerprintAuth;
import com.mans.maqtanyati.security.LockState;
import com.mans.maqtanyati.security.PinLock;
import com.mans.maqtanyati.update.ApkProvider;
import com.mans.maqtanyati.update.UpdateChecker;
import com.mans.maqtanyati.util.Ar;
import com.mans.maqtanyati.util.Backup;
import com.mans.maqtanyati.util.Prefs;
import com.mans.maqtanyati.work.OverdueCheck;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;


/** Update from GitHub, backup and restore, the account, the lock, and the app's details. */
public class SettingsFragment extends Fragment {

    private FragmentSettingsBinding binding;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private UpdateChecker.Release pendingRelease;
    private File downloadedApk;
    private boolean installBlocked = false;
    private boolean rendering = false;

    private final ActivityResultLauncher<String> createBackup = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/json"), this::writeBackup);

    private final ActivityResultLauncher<String[]> openBackup = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), this::readBackup);

    private final ActivityResultLauncher<String> askNotifications = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                Prefs.get(requireContext()).edit().putBoolean(Prefs.KEY_NOTIFY_OVERDUE, granted).apply();
                render();
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding.rowAccount.setOnClickListener(v -> AccountActivity.start(requireContext()));
        binding.linkGithub.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(UpdateChecker.RELEASES_PAGE));
            startActivity(intent);
        });

        binding.switchLock.setOnCheckedChangeListener((button, checked) -> {
            if (rendering) return;
            if (checked) enableLock();
            else disableLock();
        });
        binding.switchFinger.setOnCheckedChangeListener((button, checked) -> {
            if (rendering) return;
            Prefs.get(requireContext()).edit().putBoolean(Prefs.KEY_LOCK_FINGER, checked).apply();
        });
        binding.rowPin.setOnClickListener(v -> changePin());
        binding.rowTimeout.setOnClickListener(v -> pickTimeout());
        binding.switchNotify.setOnCheckedChangeListener((button, checked) -> {
            if (rendering) return;
            if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS);
            } else {
                Prefs.get(requireContext()).edit().putBoolean(Prefs.KEY_NOTIFY_OVERDUE, checked).apply();
                if (checked) runOverdueCheckNow();
                render();
            }
        });

        binding.btnExport.setOnClickListener(v -> {
            String stamp = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
            createBackup.launch("maqtanyati-" + stamp + ".json");
        });
        binding.btnImport.setOnClickListener(v ->
                openBackup.launch(new String[]{"application/json", "text/plain", "application/octet-stream"}));

        binding.btnUpdate.setOnClickListener(v -> {
            if (downloadedApk != null && downloadedApk.exists()) install(downloadedApk);
            else if (pendingRelease != null && !pendingRelease.apkUrl.isEmpty()) downloadUpdate();
            else checkUpdate();
        });
        render();
    }

    @Override
    public void onResume() {
        super.onResume();
        render();
        // لو المستخدم راح يسمح بالتثبيت ورجع، نكمّل على طول من غير تنزيل تاني
        if (installBlocked && downloadedApk != null && downloadedApk.exists()
                && canInstallPackages()) {
            installBlocked = false;
            install(downloadedApk);
        }
    }

    private void render() {
        if (binding == null) return;
        rendering = true;
        binding.tvVersion.setText(getString(R.string.update_current, versionName()));

        if (!Cloud.available(requireContext())) {
            binding.tvAccountLine.setText(R.string.settings_account_no_firebase);
        } else if (Cloud.user(requireContext()) == null) {
            binding.tvAccountLine.setText(R.string.settings_account_none);
        } else {
            long last = Prefs.lastSync(requireContext());
            String line = getString(R.string.settings_account_signed, Cloud.email(requireContext()));
            if (last > 0) line = line + " · " + getString(R.string.settings_sync_short, Ar.dateTime(last));
            binding.tvAccountLine.setText(line);
        }

        boolean lock = Prefs.lockEnabled(requireContext());
        binding.switchLock.setChecked(lock);
        binding.switchFinger.setChecked(Prefs.fingerEnabled(requireContext()));
        binding.tvPinState.setText(PinLock.hasPin(requireContext())
                ? R.string.settings_pin_set : R.string.settings_pin_none);
        boolean fingerAvailable = FingerprintAuth.available(requireContext());
        binding.rowFinger.setVisibility(fingerAvailable ? View.VISIBLE : View.GONE);
        binding.rowFinger.setAlpha(lock ? 1f : 0.4f);
        binding.switchFinger.setEnabled(lock);
        binding.switchNotify.setChecked(Prefs.notifyOverdue(requireContext()));
        binding.tvTimeout.setText(timeoutLabel(Prefs.lockTimeoutSeconds(requireContext())));
        rendering = false;
    }

    private String versionName() {
        try {
            Context context = requireContext();
            return context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "1.1.0";
        }
    }

    // ---- القفل -------------------------------------------------------------

    private void enableLock() {
        if (!PinLock.hasPin(requireContext())) {
            promptNewPin(() -> {
                Prefs.get(requireContext()).edit().putBoolean(Prefs.KEY_LOCK_ENABLED, true).apply();
                render();
            }, () -> {
                render();
            });
        } else {
            Prefs.get(requireContext()).edit().putBoolean(Prefs.KEY_LOCK_ENABLED, true).apply();
            render();
        }
    }

    private void disableLock() {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.settings_lock_off_title)
                .setMessage(R.string.settings_lock_off_body)
                .setNegativeButton(R.string.cancel, (d, w) -> render())
                .setPositiveButton(R.string.settings_lock_off, (d, w) -> {
                    Prefs.get(requireContext()).edit()
                            .putBoolean(Prefs.KEY_LOCK_ENABLED, false)
                            .putBoolean(Prefs.KEY_LOCK_FINGER, false)
                            .apply();
                    LockState.reset();
                    render();
                })
                .show();
    }

    private void changePin() {
        if (!PinLock.hasPin(requireContext())) {
            promptNewPin(this::render, this::render);
            return;
        }
        EditText old = pinField(requireContext().getString(R.string.settings_pin_old));
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.settings_pin_change)
                .setView(old)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String value = old.getText() == null ? "" : old.getText().toString().trim();
                    if (!PinLock.check(requireContext(), value)) {
                        Toast.makeText(requireContext(), R.string.settings_pin_wrong, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    promptNewPin(this::render, this::render);
                })
                .show();
    }

    private interface Done {
        void run();
    }

    private void promptNewPin(Done onDone, Done onCancel) {
        Context context = requireContext();
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        EditText first = pinField(context.getString(R.string.settings_pin_new));
        EditText second = pinField(context.getString(R.string.settings_pin_repeat));
        box.addView(first);
        box.addView(second);

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(R.string.settings_pin_set)
                .setMessage(R.string.settings_pin_rule)
                .setView(box)
                .setNegativeButton(R.string.cancel, (d, w) -> onCancel.run())
                .setPositiveButton(R.string.save, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String a = first.getText() == null ? "" : first.getText().toString().trim();
            String b = second.getText() == null ? "" : second.getText().toString().trim();
            if (!PinLock.isValidFormat(a)) {
                Toast.makeText(context, R.string.settings_pin_rule, Toast.LENGTH_SHORT).show();
                return;
            }
            if (!a.equals(b)) {
                Toast.makeText(context, R.string.settings_pin_mismatch, Toast.LENGTH_SHORT).show();
                return;
            }
            PinLock.setPin(context, a);
            dialog.dismiss();
            onDone.run();
        }));
        dialog.show();
    }

    private EditText pinField(String hint) {
        EditText field = new EditText(requireContext());
        field.setHint(hint);
        field.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        field.setMaxLines(1);
        return field;
    }

    private void pickTimeout() {
        final int[] values = {0, 60, 300};
        String[] labels = {
                getString(R.string.settings_timeout_now),
                getString(R.string.settings_timeout_minute),
                getString(R.string.settings_timeout_five)
        };
        int current = Prefs.lockTimeoutSeconds(requireContext());
        int checked = current == 0 ? 0 : (current == 60 ? 1 : 2);
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.settings_lock_timeout)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    Prefs.get(requireContext()).edit().putInt(Prefs.KEY_LOCK_TIMEOUT, values[which]).apply();
                    d.dismiss();
                    render();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private String timeoutLabel(int seconds) {
        if (seconds <= 0) return getString(R.string.settings_timeout_now);
        if (seconds < 300) return getString(R.string.settings_timeout_minute);
        return getString(R.string.settings_timeout_five);
    }

    private void runOverdueCheckNow() {
        final Context app = requireContext().getApplicationContext();
        worker.execute(() -> OverdueCheck.run(app));
    }

    // ---- التحديث ----------------------------------------------------------

    private void checkUpdate() {
        binding.btnUpdate.setEnabled(false);
        binding.updateProgress.setVisibility(View.VISIBLE);
        binding.updateProgress.setIndeterminate(true);
        binding.tvUpdateStatus.setVisibility(View.VISIBLE);
        binding.tvUpdateStatus.setText(R.string.update_checking);

        UpdateChecker.check(worker, new UpdateChecker.Callback() {
            @Override
            public void onResult(UpdateChecker.Release release) {
                main.post(() -> {
                    if (binding == null) return;
                    binding.btnUpdate.setEnabled(true);
                    binding.updateProgress.setVisibility(View.GONE);
                    binding.tvUpdateStatus.setVisibility(View.VISIBLE);
                    if (!release.versionName.isEmpty()
                            && UpdateChecker.isNewer(release.versionName, versionName())
                            && !release.apkUrl.isEmpty()) {
                        pendingRelease = release;
                        binding.tvUpdateStatus.setText(getString(R.string.update_available, release.versionName));
                        binding.btnUpdate.setText(R.string.update_download);
                        if (!TextUtils.isEmpty(release.notes)) {
                            binding.tvUpdateNotes.setVisibility(View.VISIBLE);
                            binding.tvUpdateNotes.setText(release.notes.trim());
                        }
                    } else {
                        pendingRelease = null;
                        binding.tvUpdateNotes.setVisibility(View.GONE);
                        binding.tvUpdateStatus.setText(R.string.update_none);
                        binding.btnUpdate.setText(R.string.update_check);
                    }
                });
            }

            @Override
            public void onError(Exception error) {
                main.post(() -> {
                    if (binding == null) return;
                    binding.btnUpdate.setEnabled(true);
                    binding.updateProgress.setVisibility(View.GONE);
                    binding.tvUpdateStatus.setVisibility(View.VISIBLE);
                    binding.tvUpdateStatus.setText(R.string.update_failed);
                });
            }
        });
    }

    private void downloadUpdate() {
        if (pendingRelease == null) return;
        final Context app = requireContext().getApplicationContext();
        final UpdateChecker.Release release = pendingRelease;
        binding.btnUpdate.setEnabled(false);
        binding.tvUpdateStatus.setVisibility(View.VISIBLE);
        binding.tvUpdateStatus.setText(R.string.update_downloading);
        binding.updateProgress.setVisibility(View.VISIBLE);
        binding.updateProgress.setIndeterminate(false);
        binding.updateProgress.setProgress(0);

        worker.execute(() -> {
            try {
                File target = new File(app.getCacheDir(), "maqtanyati-update.apk");
                if (target.exists() && !target.delete()) {
                    // مش مشكلة: هنكتب فوقه
                }
                UpdateChecker.download(release.apkUrl, target, percent ->
                        main.post(() -> {
                            if (binding != null) {
                                binding.updateProgress.setIndeterminate(false);
                                binding.updateProgress.setProgress(percent);
                                binding.tvUpdateStatus.setText(getString(R.string.update_downloading_percent, percent));
                            }
                        }));

                if (!UpdateChecker.looksLikeApk(target)) {
                    target.delete();
                    throw new IllegalStateException("الملف اللي اتنزّل مش APK سليم");
                }
                if (!TextUtils.isEmpty(release.digest) && release.digest.startsWith("sha256:")) {
                    String expected = release.digest.substring(7).trim().toLowerCase(Locale.US);
                    String actual = UpdateChecker.sha256(target);
                    if (!expected.equals(actual)) {
                        target.delete();
                        throw new IllegalStateException("الملف مش مطابق للنسخة المنشورة");
                    }
                }
                main.post(() -> {
                    if (binding == null) return;
                    binding.btnUpdate.setEnabled(true);
                    binding.updateProgress.setVisibility(View.GONE);
                    binding.btnUpdate.setText(R.string.update_install);
                    pendingRelease = null;
                    downloadedApk = target;
                    install(target);
                });
            } catch (Exception e) {
                main.post(() -> {
                    if (binding == null) return;
                    binding.btnUpdate.setEnabled(true);
                    binding.updateProgress.setVisibility(View.GONE);
                    binding.tvUpdateStatus.setText(e.getMessage() != null && e.getMessage().contains("مطابق")
                            ? getString(R.string.update_bad_file)
                            : getString(R.string.update_failed));
                });
            }
        });
    }

    private boolean canInstallPackages() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true;
        return requireContext().getPackageManager().canRequestPackageInstalls();
    }

    private void install(File apk) {
        Context context = requireContext();
        if (!canInstallPackages()) {
            installBlocked = true;
            Toast.makeText(context, R.string.update_install_blocked, Toast.LENGTH_LONG).show();
            binding.tvUpdateStatus.setText(R.string.update_install_blocked);
            try {
                Intent settings = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + context.getPackageName()));
                startActivity(settings);
            } catch (Exception ignored) {
                // Some phones have no such settings screen; nothing more we can do here.
            }
            return;
        }
        installBlocked = false;
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(ApkProvider.uriFor(context, apk), "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    // ---- النسخة الاحتياطية -------------------------------------------------

    private void writeBackup(Uri uri) {
        if (uri == null) return;
        final Context app = requireContext().getApplicationContext();
        worker.execute(() -> {
            String message;
            try {
                ItemsRepository repository = new ItemsRepository(app, Cloud.owner(app));
                List<Item> items;
                try {
                    items = repository.query(null, null);
                } finally {
                    repository.close();
                }
                Backup.write(app, uri, Backup.toJson(items));
                message = getString(R.string.backup_done, items.size());
            } catch (Exception e) {
                message = getString(R.string.backup_failed);
            }
            final String finalMessage = message;
            main.post(() -> Toast.makeText(app, finalMessage, Toast.LENGTH_LONG).show());
        });
    }

    private void readBackup(Uri uri) {
        if (uri == null) return;
        final Context app = requireContext().getApplicationContext();
        worker.execute(() -> {
            try {
                String text = Backup.read(app, uri);
                List<Item> items = Backup.fromJson(text);
                if (items.isEmpty()) {
                    main.post(() -> Toast.makeText(app, R.string.backup_import_none, Toast.LENGTH_LONG).show());
                    return;
                }
                main.post(() -> askImportMode(items));
            } catch (Exception e) {
                main.post(() -> Toast.makeText(app, R.string.backup_failed, Toast.LENGTH_LONG).show());
            }
        });
    }

    /** الاستيراد بيسأل الأول: استبدال كامل ولا إضافة. */
    private void askImportMode(List<Item> items) {
        if (binding == null) return;
        String[] options = {
                getString(R.string.backup_mode_replace),
                getString(R.string.backup_mode_merge)
        };
        new AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.backup_import_title, items.size()))
                .setItems(options, (d, which) -> applyImport(items, which == 0))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void applyImport(List<Item> items, boolean replace) {
        final Context app = requireContext().getApplicationContext();
        worker.execute(() -> {
            String message;
            try {
                ItemsRepository repository = new ItemsRepository(app, Cloud.owner(app));
                int added;
                try {
                    if (replace) {
                        repository.replaceAll(items);
                        added = items.size();
                    } else {
                        added = repository.insertAll(items);
                    }
                } finally {
                    repository.close();
                }
                com.mans.maqtanyati.cloud.SyncManager.syncQuietly(app);
                message = getString(replace ? R.string.backup_replace_done : R.string.backup_import_done, added);
            } catch (Exception e) {
                message = getString(R.string.backup_failed);
            }
            final String finalMessage = message;
            main.post(() -> Toast.makeText(app, finalMessage, Toast.LENGTH_LONG).show());
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
