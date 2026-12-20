package com.mans.maqtanyati.ui;

import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.mans.maqtanyati.R;
import com.mans.maqtanyati.cloud.Cloud;
import com.mans.maqtanyati.cloud.SyncManager;
import com.mans.maqtanyati.data.Item;
import com.mans.maqtanyati.data.ItemsRepository;
import com.mans.maqtanyati.databinding.SheetItemBinding;
import com.mans.maqtanyati.util.Ar;
import com.mans.maqtanyati.util.Labels;

import java.util.Calendar;

/** The card that opens when a belonging is tapped: details plus the actions that change its state. */
public final class ItemSheet {

    private ItemSheet() {
    }

    public static void show(Fragment host, Item item, Runnable onChanged) {
        Context context = host.requireContext();
        SheetItemBinding binding = SheetItemBinding.inflate(LayoutInflater.from(context));
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        dialog.setContentView(binding.getRoot());

        bind(context, binding, item);

        // الرقم: اتصال أو واتساب
        final String phone = item.phone == null ? "" : item.phone.trim();
        if (phone.isEmpty()) {
            binding.rowPhone.setVisibility(View.GONE);
        } else {
            binding.rowPhone.setVisibility(View.VISIBLE);
            binding.tvSheetPhone.setText(phone);
            binding.btnCall.setOnClickListener(v -> open(context, "tel:" + phone));
            binding.btnWhatsApp.setOnClickListener(v -> open(context, "https://wa.me/" + international(phone)));
        }

        binding.btnReturned.setOnClickListener(v -> {
            if (item.isOpen()) {
                pickReturnDate(context, item, dialog, onChanged);
            } else {
                confirmReopen(context, item, dialog, onChanged);
            }
        });

        if (item.isDamaged()) {
            binding.btnDamaged.setVisibility(View.GONE);
        } else {
            binding.btnDamaged.setVisibility(View.VISIBLE);
            binding.btnDamaged.setOnClickListener(v -> new AlertDialog.Builder(context)
                    .setTitle(context.getString(R.string.confirm_damaged_title, item.name))
                    .setMessage(R.string.confirm_damaged_body)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.mark_damaged, (d, w) -> {
                        apply(context, item, Item.STATUS_DAMAGED, System.currentTimeMillis());
                        dialog.dismiss();
                        onChanged.run();
                    })
                    .show());
        }

        binding.btnEdit.setOnClickListener(v -> {
            dialog.dismiss();
            ItemFormActivity.start(host.requireContext(), item.id);
        });

        binding.btnDeleteItem.setOnClickListener(v -> {
            dialog.dismiss();
            new AlertDialog.Builder(context)
                    .setTitle(context.getString(R.string.confirm_delete_title, item.name))
                    .setMessage(R.string.confirm_delete_body)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.yes_delete, (d, which) -> {
                        ItemsRepository repository = new ItemsRepository(context, Cloud.owner(context));
                        try {
                            repository.delete(item.id);
                        } finally {
                            repository.close();
                        }
                        SyncManager.syncQuietly(context);
                        onChanged.run();
                    })
                    .show();
        });

        dialog.show();
    }

    /** «رجعت» مع اختيار تاريخ الرجوع الفعلي، مش «النهارده» دايمًا. */
    private static void pickReturnDate(Context context, Item item, BottomSheetDialog dialog, Runnable onChanged) {
        Calendar now = Calendar.getInstance();
        DatePickerDialog picker = new DatePickerDialog(context, (view, year, month, day) -> {
            Calendar picked = Calendar.getInstance();
            picked.set(year, month, day, 12, 0, 0);
            picked.set(Calendar.MILLISECOND, 0);
            apply(context, item, Item.STATUS_RETURNED, picked.getTimeInMillis());
            dialog.dismiss();
            onChanged.run();
        }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH));
        picker.setTitle(R.string.pick_return_date);
        picker.show();
    }

    private static void confirmReopen(Context context, Item item, BottomSheetDialog dialog, Runnable onChanged) {
        new AlertDialog.Builder(context)
                .setTitle(R.string.confirm_reopen_title)
                .setMessage(R.string.confirm_reopen_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.mark_out, (d, w) -> {
                    apply(context, item, Item.STATUS_OUT, 0L);
                    dialog.dismiss();
                    onChanged.run();
                })
                .show();
    }

    private static void bind(Context context, SheetItemBinding binding, Item item) {
        binding.tvSheetName.setText(item.name);
        binding.tvSheetPerson.setText(context.getString(R.string.borrower_label, item.cleanBorrower()));
        binding.tvSheetPlace.setText("من: " + Labels.place(context, item));

        StringBuilder dates = new StringBuilder("اتاخدت: ").append(Ar.date(item.dateOut));
        if (item.hasDue()) {
            dates.append("\nالرجوع المتوقع: ").append(Ar.date(item.dateDue));
        }
        if (item.dateClosed != null) {
            dates.append(item.isDamaged() ? "\nاتلفتت: " : "\nرجعت: ").append(Ar.date(item.dateClosed));
        }
        binding.tvSheetDates.setText(dates.toString());

        if (item.isReturned()) {
            binding.tvSheetStatus.setText(R.string.status_returned);
            binding.tvSheetStatus.setTextColor(context.getColor(R.color.primary));
            binding.tvSheetStatus.setBackgroundResource(R.drawable.bg_chip_green);
        } else if (item.isDamaged()) {
            binding.tvSheetStatus.setText(R.string.status_damaged);
            binding.tvSheetStatus.setTextColor(context.getColor(R.color.danger));
            binding.tvSheetStatus.setBackgroundResource(R.drawable.bg_chip_red);
        } else {
            binding.tvSheetStatus.setText(R.string.status_out);
            binding.tvSheetStatus.setTextColor(context.getColor(R.color.text));
            binding.tvSheetStatus.setBackgroundResource(R.drawable.bg_chip_gold);
        }

        if (item.isOpen()) {
            binding.btnReturned.setText(R.string.mark_returned);
        } else {
            binding.btnReturned.setText(R.string.mark_out);
        }

        if (item.isLate(System.currentTimeMillis())) {
            binding.tvSheetLate.setVisibility(View.VISIBLE);
            binding.tvSheetLate.setText(Ar.daysLate(item.daysLate(System.currentTimeMillis())));
        } else {
            binding.tvSheetLate.setVisibility(View.GONE);
        }

        String note = item.note == null ? "" : item.note.trim();
        if (note.isEmpty()) {
            binding.tvSheetNote.setVisibility(View.GONE);
        } else {
            binding.tvSheetNote.setVisibility(View.VISIBLE);
            binding.tvSheetNote.setText(note);
        }
    }

    private static void apply(Context context, Item item, String status, long when) {
        if (Item.STATUS_RETURNED.equals(status)) {
            item.markReturned(when);
        } else if (Item.STATUS_DAMAGED.equals(status)) {
            item.markDamaged(when);
        } else {
            item.reopen();
        }
        ItemsRepository repository = new ItemsRepository(context, Cloud.owner(context));
        try {
            repository.update(item);
        } finally {
            repository.close();
        }
        SyncManager.syncQuietly(context);
    }

    private static String international(String phone) {
        String digits = phone.replaceAll("[^0-9]", "");
        if (digits.startsWith("00")) return digits.substring(2);
        if (digits.startsWith("0")) return "20" + digits.substring(1);
        return digits;
    }

    private static void open(Context context, String uri) {
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(uri)));
        } catch (Exception ignored) {
        }
    }
}
