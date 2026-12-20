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

    public interface OnPersonClick {
        void onClick(PersonGroup group);
    }

    private final List<PersonGroup> groups = new ArrayList<>();
    private final OnPersonClick onClick;

    public PeopleAdapter(OnPersonClick onClick) {
        this.onClick = onClick;
    }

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
        holder.bind(groups.get(position), onClick);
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

        void bind(PersonGroup group, OnPersonClick onClick) {
            binding.tvInitial.setText(Ar.firstLetter(group.name));
            binding.tvPersonName.setText(group.name);
            binding.tvPersonCount.setText(Ar.heldCount(group.openItems.size()));

            StringBuilder names = new StringBuilder();
            for (Item item : group.openItems) {
                if (names.length() > 0) names.append("، ");
                names.append(item.name);
            }
            binding.tvPersonItems.setText(names.toString());
            binding.tvPersonItems.setVisibility(names.length() == 0 ? View.GONE : View.VISIBLE);

            // سجل مختصر: اللي رجّع واللي باظ (مش بيتعرضوا في القايمة نفسها)
            StringBuilder history = new StringBuilder();
            if (group.returnedCount > 0) history.append("رجّع ").append(group.returnedCount);
            if (group.damagedCount > 0) {
                if (history.length() > 0) history.append(" · ");
                history.append("باظ ").append(group.damagedCount);
            }
            binding.tvPersonHistory.setText(history.toString());
            binding.tvPersonHistory.setVisibility(history.length() == 0 ? View.GONE : View.VISIBLE);

            if (group.lateCount > 0) {
                binding.tvPersonLate.setVisibility(View.VISIBLE);
                binding.tvPersonLate.setText(Ar.lateCount(group.lateCount));
            } else {
                binding.tvPersonLate.setVisibility(View.GONE);
            }

            binding.getRoot().setOnClickListener(v -> {
                if (onClick != null) onClick.onClick(group);
            });
        }
    }
}
