package com.mans.maqtanyati.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.mans.maqtanyati.R;
import com.mans.maqtanyati.data.Item;
import com.mans.maqtanyati.databinding.ItemRowBinding;
import com.mans.maqtanyati.util.Ar;
import com.mans.maqtanyati.util.Labels;

import java.util.ArrayList;
import java.util.List;

public class ItemsAdapter extends RecyclerView.Adapter<ItemsAdapter.Holder> {

    public interface OnItemClick {
        void onClick(Item item);
    }

    private final List<Item> items = new ArrayList<>();
    private final OnItemClick onClick;

    public ItemsAdapter(OnItemClick onClick) {
        this.onClick = onClick;
    }

    public void submit(List<Item> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemRowBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        holder.bind(items.get(position), onClick);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        private final ItemRowBinding binding;

        Holder(ItemRowBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(Item item, OnItemClick onClick) {
            Context context = binding.getRoot().getContext();
            binding.tvName.setText(item.name);

            String borrower = item.cleanBorrower();
            String person = borrower.isEmpty()
                    ? "من " + Labels.place(context, item)
                    : borrower + " · من " + Labels.place(context, item);
            binding.tvPerson.setText(person);

            StringBuilder dates = new StringBuilder("اتاخدت: ").append(Ar.shortDate(item.dateOut));
            if (item.hasDue()) {
                dates.append(" · الرجوع: ").append(Ar.shortDate(item.dateDue));
            }
            binding.tvDates.setText(dates.toString());

            binding.ivCategory.setImageResource(iconFor(item.category));

            if (item.isReturned()) {
                binding.tvStatus.setText(R.string.status_returned);
                binding.tvStatus.setTextColor(context.getColor(R.color.primary));
                binding.tvStatus.setBackgroundResource(R.drawable.bg_chip_green);
            } else if (item.isDamaged()) {
                binding.tvStatus.setText(R.string.status_damaged);
                binding.tvStatus.setTextColor(context.getColor(R.color.danger));
                binding.tvStatus.setBackgroundResource(R.drawable.bg_chip_red);
            } else {
                binding.tvStatus.setText(R.string.status_out);
                binding.tvStatus.setTextColor(context.getColor(R.color.text));
                binding.tvStatus.setBackgroundResource(R.drawable.bg_chip_gold);
            }

            boolean late = item.isLate(System.currentTimeMillis());
            binding.tvLate.setVisibility(late ? View.VISIBLE : View.GONE);
            if (late) {
                binding.tvLate.setText(Ar.daysLate(item.daysLate(System.currentTimeMillis())));
            }

            binding.getRoot().setOnClickListener(v -> onClick.onClick(item));
        }

        private int iconFor(String category) {
            if (Item.CAT_DEVICES.equals(category)) return R.drawable.ic_device;
            if (Item.CAT_SUPPLIES.equals(category)) return R.drawable.ic_supplies;
            if (Item.CAT_OTHER.equals(category)) return R.drawable.ic_tag;
            return R.drawable.ic_tools;
        }
    }
}
