package com.mans.maqtanyati.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.mans.maqtanyati.MainActivity;
import com.mans.maqtanyati.R;
import com.mans.maqtanyati.cloud.Cloud;
import com.mans.maqtanyati.data.Item;
import com.mans.maqtanyati.data.ItemsRepository;
import com.mans.maqtanyati.databinding.FragmentItemsBinding;

import java.util.List;

/** The main screen: what is out, what came back, what is late and what broke. */
public class ItemsFragment extends Fragment implements MainActivity.Refreshable {

    private FragmentItemsBinding binding;
    private ItemsRepository repository;
    private ItemsAdapter adapter;
    private String statusFilter = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentItemsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        adapter = new ItemsAdapter(item -> ItemSheet.show(this, item, this::refresh));
        binding.list.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.list.setAdapter(adapter);

        binding.etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                refresh();
            }
        });

        binding.chipsFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            statusFilter = null;
            if (!checkedIds.isEmpty()) {
                int id = checkedIds.get(0);
                if (id == R.id.chipOut) statusFilter = Item.STATUS_OUT;
                else if (id == R.id.chipReturned) statusFilter = Item.STATUS_RETURNED;
                else if (id == R.id.chipDamaged) statusFilter = Item.STATUS_DAMAGED;
            }
            refresh();
        });

        refresh();
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    private ItemsRepository repo() {
        String owner = Cloud.owner(requireContext());
        if (repository == null || !owner.equals(repository.owner())) {
            if (repository != null) repository.close();
            repository = new ItemsRepository(requireContext(), owner);
        }
        return repository;
    }

    @Override
    public void refresh() {
        if (binding == null) return;
        ItemsRepository repository = repo();
        String text = binding.etSearch.getText() == null ? "" : binding.etSearch.getText().toString();
        List<Item> items = repository.query(text, statusFilter);
        adapter.submit(items);

        ItemsRepository.Stats stats = repository.stats(System.currentTimeMillis());
        binding.statOutValue.setText(String.valueOf(stats.out));
        binding.statReturnedValue.setText(String.valueOf(stats.returned));
        binding.statLateValue.setText(String.valueOf(stats.late));
        binding.statDamagedValue.setText(String.valueOf(stats.damaged));

        boolean empty = items.isEmpty();
        binding.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.list.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) {
            boolean filtered = statusFilter != null || !text.trim().isEmpty();
            binding.tvEmptyTitle.setText(filtered ? R.string.empty_filtered : R.string.empty_title);
            binding.tvEmptyBody.setText(filtered ? "" : getString(R.string.empty_body));
            binding.tvEmptyBody.setVisibility(filtered ? View.GONE : View.VISIBLE);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (repository != null) repository.close();
        repository = null;
        binding = null;
    }
}
