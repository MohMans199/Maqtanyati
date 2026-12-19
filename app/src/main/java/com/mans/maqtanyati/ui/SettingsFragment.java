package com.mans.maqtanyati.ui;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.mans.maqtanyati.R;
import com.mans.maqtanyati.data.Item;
import com.mans.maqtanyati.data.ItemsRepository;
import com.mans.maqtanyati.databinding.FragmentSettingsBinding;
import com.mans.maqtanyati.update.ApkProvider;
import com.mans.maqtanyati.update.UpdateChecker;
import com.mans.maqtanyati.util.Backup;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Update from GitHub, backup and restore, and the app's details. */
public class SettingsFragment extends Fragment {

    private FragmentSettingsBinding binding;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private UpdateChecker.Release pendingRelease;
    private File downloadedApk;

    private final ActivityResultLauncher<String> createBackup = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/json"), this::writeBackup);

    private final ActivityResultLauncher<String[]> openBackup = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), this::readBackup);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding.tvVersion.setText(getString(R.string.update_current, versionName()));
        binding.btnUpdate.setOnClickListener(v -> {
            if (pendingRelease != null && !pendingRelease.apkUrl.isEmpty()) downloadUpdate();
            else checkUpdate();
        });
        binding.btnExport.setOnClickListener(v -> {
            String stamp = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
            createBackup.launch("maqtanyati-" + stamp + ".json");
        });
        binding.btnImport.setOnClickListener(v ->
                openBackup.launch(new String[]{"application/json", "text/plain", "application/octet-stream"}));
        binding.linkGithub.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(UpdateChecker.RELEASES_PAGE));
            startActivity(intent);
        });
    }

    private String versionName() {
        try {
            Context context = requireContext();
            return context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "1.0.0";
        }
    }

    // ---- update -----------------------------------------------------------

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
                    } else {
                        pendingRelease = null;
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
        binding.btnUpdate.setEnabled(false);
        binding.tvUpdateStatus.setVisibility(View.VISIBLE);
        binding.tvUpdateStatus.setText(R.string.update_downloading);
        binding.updateProgress.setVisibility(View.VISIBLE);
        binding.updateProgress.setIndeterminate(false);
        binding.updateProgress.setProgress(0);

        final String url = pendingRelease.apkUrl;
        final File target = new File(app.getCacheDir(), "maqtanyati-update.apk");
        worker.execute(() -> {
            try {
                UpdateChecker.download(url, target, percent ->
                        main.post(() -> {
                            if (binding != null) {
                                binding.updateProgress.setIndeterminate(false);
                                binding.updateProgress.setProgress(percent);
                                binding.tvUpdateStatus.setText(getString(R.string.update_downloading, percent));
                            }
                        }));
                main.post(() -> {
                    if (binding == null) return;
                    binding.btnUpdate.setEnabled(true);
                    binding.updateProgress.setVisibility(View.GONE);
                    binding.btnUpdate.setText(R.string.update_check);
                    pendingRelease = null;
                    downloadedApk = target;
                    install(target);
                });
            } catch (Exception e) {
                main.post(() -> {
                    if (binding == null) return;
                    binding.btnUpdate.setEnabled(true);
                    binding.updateProgress.setVisibility(View.GONE);
                    binding.tvUpdateStatus.setText(R.string.update_failed);
                });
            }
        });
    }

    private void install(File apk) {
        Context context = requireContext();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !context.getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(context, R.string.update_install_blocked, Toast.LENGTH_LONG).show();
            try {
                Intent settings = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + context.getPackageName()));
                startActivity(settings);
            } catch (Exception ignored) {
                // Some phones have no such settings screen; nothing more we can do here.
            }
            return;
        }
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(ApkProvider.uriFor(context, apk), "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    // ---- backup -----------------------------------------------------------

    private void writeBackup(Uri uri) {
        if (uri == null) return;
        final Context app = requireContext().getApplicationContext();
        worker.execute(() -> {
            String message;
            try {
                ItemsRepository repository = new ItemsRepository(app);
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
            String message;
            try {
                String text = Backup.read(app, uri);
                List<Item> items = Backup.fromJson(text);
                if (items.isEmpty()) {
                    message = getString(R.string.backup_import_none);
                } else {
                    ItemsRepository repository = new ItemsRepository(app);
                    int added;
                    try {
                        added = repository.insertAll(items);
                    } finally {
                        repository.close();
                    }
                    message = getString(R.string.backup_import_done, added);
                }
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
