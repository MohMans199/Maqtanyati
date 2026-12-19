package com.mans.maqtanyati.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;

import androidx.fragment.app.Fragment;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.mans.maqtanyati.R;
import com.mans.maqtanyati.data.Item;
import com.mans.maqtanyati.data.ItemsRepository;
import com.mans.maqtanyati.databinding.SheetItemBinding;
import com.mans.maqtanyati.util.Ar;
import com.mans.maqtanyati.util.Labels;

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

        binding.btnReturned.setOnClickListener(v -> {
            apply(context, item, item.isOpen() ? Item.STATUS_RETURNED : Item.STATUS_OUT);
            dialog.dismiss();
            onChanged.run();
        });

        if (item.isDamaged()) {
            binding.btnDamaged.setVisibility(View.GONE);
        } else {
            binding.btnDamaged.setVisibility(View.VISIBLE);
            binding.btnDamaged.setOnClickListener(v -> {
                apply(context, item, Item.STATUS_DAMAGED);
                dialog.dismiss();
                onChanged.run();
            });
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
                        ItemsRepository repository = new ItemsRepository(context);
                        try {
                            repository.delete(item.id);
                        } finally {
                            repository.close();
                        }
                        onChanged.run();
                    })
                    .show();
        });

        dialog.show();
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

    private static void apply(Context context, Item item, String status) {
        if (Item.STATUS_RETURNED.equals(status)) {
            item.markReturned(System.currentTimeMillis());
        } else if (Item.STATUS_DAMAGED.equals(status)) {
            item.markDamaged(System.currentTimeMillis());
        } else {
            item.reopen();
        }
        ItemsRepository repository = new ItemsRepository(context);
        try {
            repository.update(item);
        } finally {
            repository.close();
        }
    }
}
