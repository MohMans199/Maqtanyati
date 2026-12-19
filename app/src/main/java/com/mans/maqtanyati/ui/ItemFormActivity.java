package com.mans.maqtanyati.ui;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.mans.maqtanyati.R;
import com.mans.maqtanyati.data.Item;
import com.mans.maqtanyati.data.ItemsRepository;
import com.mans.maqtanyati.databinding.ActivityItemFormBinding;
import com.mans.maqtanyati.util.LocaleHelper;
import com.mans.maqtanyati.util.Ar;

import java.util.Calendar;

/** Add a belonging, or change one that is already saved. */
public class ItemFormActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.wrap(newBase));
    }

    public static final String EXTRA_ITEM_ID = "item_id";

    private ActivityItemFormBinding binding;
    private ItemsRepository repository;
    private Item editing;
    private long itemId = -1L;
    private long dateOut = System.currentTimeMillis();
    private Long dateDue = null;
    private String category = Item.CAT_TOOLS;
    private String place = Item.PLACE_HOME;

    public static void start(Context context, long itemId) {
        Intent intent = new Intent(context, ItemFormActivity.class);
        intent.putExtra(EXTRA_ITEM_ID, itemId);
        context.startActivity(intent);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityItemFormBinding.inflate(getLayoutInflater());
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        setContentView(binding.getRoot());
        repository = new ItemsRepository(this);

        itemId = getIntent().getLongExtra(EXTRA_ITEM_ID, -1L);
        if (itemId > 0) {
            editing = repository.find(itemId);
        }

        binding.btnBack.setOnClickListener(v -> finish());
        binding.chipsCategory.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipDevices) category = Item.CAT_DEVICES;
            else if (id == R.id.chipSupplies) category = Item.CAT_SUPPLIES;
            else if (id == R.id.chipOtherCat) category = Item.CAT_OTHER;
            else category = Item.CAT_TOOLS;
        });
        binding.chipsPlace.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipWork) place = Item.PLACE_WORK;
            else if (id == R.id.chipPlaceOther) place = Item.PLACE_OTHER;
            else place = Item.PLACE_HOME;
            binding.tilPlaceOther.setVisibility(place == Item.PLACE_OTHER ? View.VISIBLE : View.GONE);
        });

        binding.rowDateOut.setOnClickListener(v -> pickDate(false));
        binding.rowDateDue.setOnClickListener(v -> pickDate(true));
        binding.btnClearDue.setOnClickListener(v -> {
            dateDue = null;
            updateDates();
        });

        binding.btnSave.setOnClickListener(v -> save());
        binding.btnDelete.setOnClickListener(v -> confirmDelete());

        if (editing != null) {
            fillForm(editing);
        } else {
            binding.tvFormTitle.setText(R.string.new_item);
            binding.btnDelete.setVisibility(View.GONE);
            binding.chipsCategory.check(R.id.chipTools);
            binding.chipsPlace.check(R.id.chipHome);
            updateDates();
        }
    }

    private void fillForm(Item item) {
        binding.tvFormTitle.setText(R.string.edit_item);
        binding.btnDelete.setVisibility(View.VISIBLE);
        binding.etName.setText(item.name);
        binding.etBorrower.setText(item.borrower);
        binding.etPhone.setText(item.phone);
        binding.etNote.setText(item.note);
        category = item.category;
        place = item.place;
        dateOut = item.dateOut;
        dateDue = item.dateDue;

        if (Item.CAT_DEVICES.equals(category)) binding.chipsCategory.check(R.id.chipDevices);
        else if (Item.CAT_SUPPLIES.equals(category)) binding.chipsCategory.check(R.id.chipSupplies);
        else if (Item.CAT_OTHER.equals(category)) binding.chipsCategory.check(R.id.chipOtherCat);
        else binding.chipsCategory.check(R.id.chipTools);

        if (Item.PLACE_WORK.equals(place)) binding.chipsPlace.check(R.id.chipWork);
        else if (Item.PLACE_OTHER.equals(place)) binding.chipsPlace.check(R.id.chipPlaceOther);
        else binding.chipsPlace.check(R.id.chipHome);

        if (Item.PLACE_OTHER.equals(place)) {
            binding.tilPlaceOther.setVisibility(View.VISIBLE);
            binding.etPlaceOther.setText(item.placeOther);
        }
        updateDates();
    }

    private void updateDates() {
        binding.tvDateOut.setText(Ar.date(dateOut));
        if (dateDue == null) {
            binding.tvDateDue.setText("مش محدد");
            binding.tvDateDue.setTextColor(getColor(R.color.text_muted));
            binding.btnClearDue.setVisibility(View.GONE);
        } else {
            binding.tvDateDue.setText(Ar.date(dateDue));
            binding.tvDateDue.setTextColor(getColor(R.color.text));
            binding.btnClearDue.setVisibility(View.VISIBLE);
        }
    }

    private void pickDate(boolean forDue) {
        Calendar calendar = Calendar.getInstance();
        long base = forDue ? (dateDue != null ? dateDue : dateOut) : dateOut;
        calendar.setTimeInMillis(base);
        DatePickerDialog dialog = new DatePickerDialog(this, (view, year, month, day) -> {
            Calendar picked = Calendar.getInstance();
            picked.set(year, month, day, 12, 0, 0);
            picked.set(Calendar.MILLISECOND, 0);
            if (forDue) dateDue = picked.getTimeInMillis();
            else dateOut = picked.getTimeInMillis();
            updateDates();
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH));
        dialog.show();
    }

    private static String textOf(android.widget.EditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }

    private void save() {
        String name = textOf(binding.etName);
        String borrower = textOf(binding.etBorrower);
        binding.tilName.setError(null);
        binding.tilBorrower.setError(null);
        boolean valid = true;
        if (name.isEmpty()) {
            binding.tilName.setError(getString(R.string.required_name));
            valid = false;
        }
        if (borrower.isEmpty()) {
            binding.tilBorrower.setError(getString(R.string.required_borrower));
            valid = false;
        }
        if (!valid) return;

        Item item = editing != null ? editing : new Item();
        item.name = name;
        item.category = category;
        item.borrower = borrower;
        item.phone = textOf(binding.etPhone);
        item.place = place;
        item.placeOther = textOf(binding.etPlaceOther);
        item.dateOut = dateOut;
        item.dateDue = dateDue;
        item.note = textOf(binding.etNote);

        if (editing == null) {
            item.status = Item.STATUS_OUT;
            repository.insert(item);
        } else {
            repository.update(item);
        }
        setResult(RESULT_OK);
        finish();
    }

    private void confirmDelete() {
        if (editing == null) return;
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.confirm_delete_title, editing.name))
                .setMessage(R.string.confirm_delete_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.yes_delete, (dialog, which) -> {
                    repository.delete(editing.id);
                    setResult(RESULT_OK);
                    finish();
                })
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (repository != null) repository.close();
    }
}
