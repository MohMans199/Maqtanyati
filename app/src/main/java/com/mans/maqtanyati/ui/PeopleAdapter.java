package com.mans.maqtanyati.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.mans.maqtanyati.R;
import com.mans.maqtanyati.data.Item;
import com.mans.maqtanyati.data.PersonGroup;
import com.mans.maqtanyati.databinding.PersonRowBinding;
import com.mans.maqtanyati.util.Ar;

import java.util.ArrayList;
import java.util.List;

public class PeopleAdapter extends RecyclerView.Adapter<PeopleAdapter.Holder> {

    private final List<PersonGroup> groups = new ArrayList<>();

    public void submit(List<PersonGroup> list) {
        groups.clear();
        groups.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(PersonRowBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        holder.bind(groups.get(position));
    }

    @Override
    public int getItemCount() {
        return groups.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        private final PersonRowBinding binding;

        Holder(PersonRowBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(PersonGroup group) {
            binding.tvInitial.setText(Ar.firstLetter(group.name));
            binding.tvPersonName.setText(group.name);

            if (group.openItems.isEmpty()) {
                binding.tvPersonCount.setText("مفيش حاجة معاه دلوقتي");
                binding.tvPersonItems.setVisibility(View.GONE);
            } else {
                binding.tvPersonCount.setText(Ar.heldCount(group.openItems.size()));
                binding.tvPersonItems.setVisibility(View.VISIBLE);
                StringBuilder names = new StringBuilder();
                for (Item item : group.openItems) {
                    if (names.length() > 0) names.append("، ");
                    names.append(item.name);
                }
                binding.tvPersonItems.setText(names.toString());
            }

            if (group.lateCount > 0) {
                binding.tvPersonLate.setVisibility(View.VISIBLE);
                binding.tvPersonLate.setText(Ar.lateCount(group.lateCount));
            } else {
                binding.tvPersonLate.setVisibility(View.GONE);
            }
        }
    }
}
