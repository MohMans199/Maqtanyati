package com.mans.maqtanyati.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.mans.maqtanyati.MainActivity;
import com.mans.maqtanyati.cloud.Cloud;
import com.mans.maqtanyati.data.ItemsRepository;
import com.mans.maqtanyati.data.PersonGroup;
import com.mans.maqtanyati.databinding.FragmentPeopleBinding;

import java.util.List;

/** Who is holding what right now. */
public class PeopleFragment extends Fragment implements MainActivity.Refreshable {

    private FragmentPeopleBinding binding;
    private ItemsRepository repository;
    private PeopleAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentPeopleBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        adapter = new PeopleAdapter(group -> PersonSheet.show(this, group, this::refresh));
        binding.listPeople.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.listPeople.setAdapter(adapter);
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
        List<PersonGroup> groups = repo().people(System.currentTimeMillis());
        adapter.submit(groups);
        boolean empty = groups.isEmpty();
        binding.tvPeopleEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.listPeople.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (repository != null) repository.close();
        repository = null;
        binding = null;
    }
}
