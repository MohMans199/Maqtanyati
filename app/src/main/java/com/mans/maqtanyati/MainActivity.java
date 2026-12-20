package com.mans.maqtanyati;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.mans.maqtanyati.cloud.Cloud;
import com.mans.maqtanyati.cloud.SyncManager;
import com.mans.maqtanyati.databinding.ActivityMainBinding;
import com.mans.maqtanyati.security.BaseActivity;
import com.mans.maqtanyati.ui.ItemFormActivity;
import com.mans.maqtanyati.ui.ItemsFragment;
import com.mans.maqtanyati.ui.PeopleFragment;
import com.mans.maqtanyati.ui.SettingsFragment;

public class MainActivity extends BaseActivity {

    /** Screens that reload their data when they come back into view. */
    public interface Refreshable {
        void refresh();
    }

    private ActivityMainBinding binding;
    private int currentTab = R.id.nav_items;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.bottomNav.setOnItemSelectedListener(item -> {
            select(item.getItemId());
            return true;
        });

        binding.fab.setOnClickListener(v ->
                startActivity(new Intent(this, ItemFormActivity.class)));

        int startTab = savedInstanceState != null
                ? savedInstanceState.getInt("tab", R.id.nav_items)
                : R.id.nav_items;
        binding.bottomNav.setSelectedItemId(startTab);
        if (binding.bottomNav.getSelectedItemId() != startTab) {
            select(startTab);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("tab", currentTab);
    }

    private void select(int tabId) {
        if (tabId == currentTab && getSupportFragmentManager().findFragmentById(R.id.container) != null) {
            binding.fab.setVisibility(tabId == R.id.nav_items ? View.VISIBLE : View.GONE);
            return;
        }
        Fragment fragment;
        if (tabId == R.id.nav_people) {
            fragment = new PeopleFragment();
        } else if (tabId == R.id.nav_settings) {
            fragment = new SettingsFragment();
        } else {
            fragment = new ItemsFragment();
        }
        currentTab = tabId;
        binding.fab.setVisibility(tabId == R.id.nav_items ? View.VISIBLE : View.GONE);
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.container, fragment)
                .commit();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Fragment fragment = getSupportFragmentManager().findFragmentById(R.id.container);
        if (fragment instanceof Refreshable) {
            ((Refreshable) fragment).refresh();
        }
        // مزامنة صامتة كل ما التطبيق يرجع للمقدمة (لو فيه حساب ونت)
        if (Cloud.available(this) && !Cloud.owner(this).equals(com.mans.maqtanyati.data.Item.OWNER_LOCAL)) {
            SyncManager.syncQuietly(this);
        }
    }
}
