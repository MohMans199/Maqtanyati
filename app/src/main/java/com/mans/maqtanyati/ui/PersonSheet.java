package com.mans.maqtanyati.ui;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.mans.maqtanyati.R;
import com.mans.maqtanyati.cloud.Cloud;
import com.mans.maqtanyati.data.Item;
import com.mans.maqtanyati.data.ItemsRepository;
import com.mans.maqtanyati.data.PersonGroup;
import com.mans.maqtanyati.databinding.SheetPersonBinding;
import com.mans.maqtanyati.util.Ar;
import com.mans.maqtanyati.util.Labels;

/** كارت الشخص: كل اللي معاه، وسجله، ورقمه لو موجود. */
public final class PersonSheet {

    private PersonSheet() {
    }

    public static void show(Fragment host, PersonGroup group, Runnable onChanged) {
        Context context = host.requireContext();
        SheetPersonBinding binding = SheetPersonBinding.inflate(LayoutInflater.from(context));
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        dialog.setContentView(binding.getRoot());

        binding.tvPersonSheetName.setText(group.name);
        binding.tvPersonSheetCount.setText(Ar.heldCount(group.openItems.size()));

        // الرقم: من أول مقتنية معاها رقم
        String phone = "";
        for (Item item : group.openItems) {
            if (item.phone != null && !item.phone.trim().isEmpty()) {
                phone = item.phone.trim();
                break;
            }
        }
        if (phone.isEmpty()) {
            ItemsRepository repo = new ItemsRepository(context, Cloud.owner(context));
            try {
                for (Item item : repo.query(null, null)) {
                    if (item.cleanBorrower().equals(group.name)
                            && item.phone != null && !item.phone.trim().isEmpty()) {
                        phone = item.phone.trim();
                        break;
                    }
                }
            } finally {
                repo.close();
            }
        }
        final String number = phone;
        if (number.isEmpty()) {
            binding.personPhoneRow.setVisibility(View.GONE);
        } else {
            binding.personPhoneRow.setVisibility(View.VISIBLE);
            binding.tvPersonSheetPhone.setText(number);
            binding.btnPersonCall.setOnClickListener(v -> dial(context, "tel:" + number));
            binding.btnPersonWhatsApp.setOnClickListener(v -> {
                String digits = number.replaceAll("[^0-9]", "");
                if (digits.startsWith("00")) digits = digits.substring(2);
                if (digits.startsWith("0")) digits = "20" + digits.substring(1);
                dial(context, "https://wa.me/" + digits);
            });
        }

        // المقتنيات المفتوحة
        addItems(context, binding.personItemsContainer, group, dialog, host, onChanged, true);
        addItems(context, binding.personItemsContainer, group, dialog, host, onChanged, false);

        dialog.show();
    }

    private static void addItems(Context context, LinearLayout container, PersonGroup group,
                                 BottomSheetDialog dialog, Fragment host, Runnable onChanged,
                                 boolean openOnly) {
        ItemsRepository repo = new ItemsRepository(context, Cloud.owner(context));
        try {
            for (Item item : repo.query(null, null)) {
                if (!item.cleanBorrower().equals(group.name)) continue;
                if (openOnly != item.isOpen()) continue;
                container.addView(row(context, item, dialog, host, onChanged));
            }
        } finally {
            repo.close();
        }
    }

    private static View row(Context context, Item item, BottomSheetDialog dialog,
                            Fragment host, Runnable onChanged) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, 18, 0, 18);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView name = new TextView(context);
        name.setText(item.name);
        name.setTextSize(16);
        name.setTextColor(context.getColor(R.color.text));
        name.setTypeface(context.getResources().getFont(R.font.tajawal_bold));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        name.setLayoutParams(lp);

        TextView status = new TextView(context);
        String label = Labels.status(context, item.status);
        if (item.isOpen() && item.hasDue()) {
            label = label + " · " + Ar.shortDate(item.dateDue);
        }
        status.setText(label);
        status.setTextSize(13);
        status.setTextColor(context.getColor(item.isDamaged() ? R.color.danger : R.color.text_muted));

        row.addView(name);
        row.addView(status);
        row.setOnClickListener(v -> {
            dialog.dismiss();
            ItemSheet.show(host, item, onChanged);
        });
        return row;
    }

    private static void dial(Context context, String uri) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
            context.startActivity(intent);
        } catch (Exception ignored) {
            // مفيش تطبيق يفتح اللينك
        }
    }
}
