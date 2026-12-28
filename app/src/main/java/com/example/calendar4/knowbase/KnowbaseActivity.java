package com.example.calendar4.knowbase;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ListView;

import java.util.ArrayList;

import com.example.calendar4.BaseScreenActivity;
import com.example.calendar4.MessageListItem;
import com.example.calendar4.localsql.ManageSQLDatabase;
import com.example.calendar4.records.KnowbaseRecord;
import com.example.calendar4.R;

public class KnowbaseActivity extends BaseScreenActivity {

    private ListView listViewKnowbase;
    private EditText editTextFilter;
    private ImageButton btnNew;
    private ImageButton btnBack;

    private ManageSQLDatabase owerDb;
    private ArrayAdapter<KnowbaseRecord> adapter;
    private ArrayList<KnowbaseRecord> allRecords;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_knowbase);

        listViewKnowbase = findViewById(R.id.listViewKnowbase);
        editTextFilter = findViewById(R.id.editTextFilter);
        btnNew = findViewById(R.id.btnNew);
        btnBack = findViewById(R.id.btnBack);

        owerDb = ManageSQLDatabase.getInstance(this);

        allRecords = new ArrayList<>();
        loadKnowbases("");

        adapter = new ArrayAdapter<KnowbaseRecord>(this, 0, allRecords) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                MessageListItem row;
                if (convertView instanceof MessageListItem) {
                    row = (MessageListItem) convertView;
                } else {
                    row = new MessageListItem(KnowbaseActivity.this);
                }
                final KnowbaseRecord record = allRecords.get(position);
                row.setTopText(record.Title != null ? record.Title : "");
                row.setBottomText(record.Category != null ? record.Category : "");
                row.setTypeIcon(R.drawable.ic_help);
                row.setOnEditNewIcon("Посмотреть", R.drawable.ic_view, 3);
                row.setOnEditClickListener(v -> openView(record));
                row.setOnDeleteClickListener(v -> confirmDeleteKnowbase(record));
                row.setPosition(position);
                return row;
            }
        };
        listViewKnowbase.setAdapter(adapter);

        listViewKnowbase.setOnItemClickListener(null);

        editTextFilter.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String filter = s.toString().trim();
                loadKnowbases(filter);
                adapter.notifyDataSetChanged();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        btnNew.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(KnowbaseActivity.this, EditKnowbaseActivity.class);
                startActivityForResult(intent, 1);
            }
        });

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
    }

    @Override
    public void onBackPressed() {
        if (getIntent().getBooleanExtra(com.example.calendar4.records.CalParamRecord.EXTRA_IS_START_PAGE, false)) {
            finishAndRemoveTask();
        } else {
            super.onBackPressed();
        }
    }

    private void openView(KnowbaseRecord record) {
        Intent intent = new Intent(KnowbaseActivity.this, ViewKnowbaseActivity.class);
        intent.putExtra("knowbaseId", record.id);
        startActivityForResult(intent, 1);
    }

    private void confirmDeleteKnowbase(final KnowbaseRecord record) {
        if (record == null || record.id == null) return;
        String title = record.Title != null ? record.Title : "";
        new AlertDialog.Builder(this)
                .setTitle("Удалить")
                .setMessage("Удалить запись? (" + title + ")")
                .setPositiveButton("Ок", (d, w) -> {
                    owerDb.deleteKnowbase(record.id);
                    loadKnowbases(editTextFilter.getText().toString().trim());
                    adapter.notifyDataSetChanged();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void loadKnowbases(String filter) {
        KnowbaseRecord[] records = owerDb.getKnowbases(filter);
        allRecords.clear();
        for (KnowbaseRecord record : records) {
            allRecords.add(record);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1) {
            String currentFilter = editTextFilter.getText().toString().trim();
            loadKnowbases(currentFilter);
            adapter.notifyDataSetChanged();
        }
    }
}
