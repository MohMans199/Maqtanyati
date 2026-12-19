package com.mans.maqtanyati;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.mans.maqtanyati.databinding.ActivityMainBinding;
import com.mans.maqtanyati.util.LocaleHelper;
import com.mans.maqtanyati.ui.ItemFormActivity;
import com.mans.maqtanyati.ui.ItemsFragment;
import com.mans.maqtanyati.ui.PeopleFragment;
import com.mans.maqtanyati.ui.SettingsFragment;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.wrap(newBase));
    }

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
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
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
    }
}
